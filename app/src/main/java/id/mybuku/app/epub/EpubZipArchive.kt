package id.mybuku.app.epub

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.FileInputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import kotlin.math.min

/** Exception raised when an EPUB file cannot be opened, with a user-facing Indonesian message. */
class EpubOpenException(
    val userMessage: String,
    cause: Throwable? = null,
) : Exception(userMessage, cause)

/** Lightweight read-only ZIP reader operating directly on a SAF Uri without copying the file. */
class EpubZipArchive private constructor(
    private val appContext: Context,
    private val uri: Uri,
    private val entriesByPath: Map<String, ZipEntryRecord>,
    private val entriesLowercase: Map<String, ZipEntryRecord>,
    private val useSequentialFallback: Boolean,
) {
    @Volatile
    private var closed: Boolean = false

    fun hasEntry(path: String): Boolean {
        return resolveRecord(path) != null
    }

    fun resolveExistingPath(path: String): String? {
        return resolveRecord(path)?.name
    }

    fun openEntryStream(path: String): InputStream? {
        if (closed) return null
        val record = resolveRecord(path) ?: return null
        if (record.isEncrypted) {
            throw EpubOpenException(ERROR_LOCKED)
        }
        return if (useSequentialFallback) {
            openSequentialStream(record.name)
        } else {
            openSeekableStream(record)
        }
    }

    fun readEntryBytes(
        path: String,
        maxBytes: Int = DEFAULT_MAX_ENTRY_BYTES,
    ): ByteArray? {
        val stream = openEntryStream(path) ?: return null
        return stream.use { input ->
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            var total = 0
            while (true) {
                val read = input.read(chunk)
                if (read <= 0) break
                total += read
                if (total > maxBytes) {
                    throw EpubOpenException(ERROR_CORRUPT)
                }
                buffer.write(chunk, 0, read)
            }
            buffer.toByteArray()
        }
    }

    fun close() {
        closed = true
    }

    private fun resolveRecord(path: String): ZipEntryRecord? {
        val cleaned = path.trimStart('/')
        return entriesByPath[cleaned] ?: entriesLowercase[cleaned.lowercase()]
    }

    private fun openSeekableStream(record: ZipEntryRecord): InputStream {
        val pfd = try {
            appContext.contentResolver.openFileDescriptor(uri, "r")
        } catch (exception: SecurityException) {
            throw EpubOpenException(ERROR_MISSING_OR_UNREADABLE, exception)
        } catch (exception: IOException) {
            throw EpubOpenException(ERROR_MISSING_OR_UNREADABLE, exception)
        } ?: throw EpubOpenException(ERROR_MISSING_OR_UNREADABLE)

        var fis: FileInputStream? = null
        try {
            fis = FileInputStream(pfd.fileDescriptor)
            val channel = fis.channel
            val localHeader = ByteBuffer.allocate(30).order(ByteOrder.LITTLE_ENDIAN)
            readFully(channel, record.localHeaderOffset, localHeader)
            localHeader.flip()
            if (localHeader.int != LOCAL_FILE_HEADER_SIG) {
                throw EpubOpenException(ERROR_CORRUPT)
            }
            localHeader.position(26)
            val fileNameLen = localHeader.short.toInt() and 0xFFFF
            val extraLen = localHeader.short.toInt() and 0xFFFF
            val dataOffset = record.localHeaderOffset + 30L + fileNameLen + extraLen

            val boundedStream = BoundedChannelInputStream(
                pfd = pfd,
                fis = fis,
                channel = channel,
                startOffset = dataOffset,
                length = record.compressedSize,
            )

            return when (record.method) {
                METHOD_STORED -> boundedStream
                METHOD_DEFLATED -> {
                    val inflater = Inflater(true)
                    object : InflaterInputStream(boundedStream, inflater, 8192) {
                        override fun close() {
                            try {
                                super.close()
                            } finally {
                                inflater.end()
                            }
                        }
                    }
                }

                else -> {
                    boundedStream.close()
                    throw EpubOpenException(ERROR_CORRUPT)
                }
            }
        } catch (exception: Throwable) {
            runCatching { fis?.close() }
            runCatching { pfd.close() }
            if (exception is EpubOpenException) throw exception
            throw EpubOpenException(ERROR_CORRUPT, exception)
        }
    }

    private fun openSequentialStream(targetName: String): InputStream? {
        val rawStream = try {
            appContext.contentResolver.openInputStream(uri)
        } catch (exception: SecurityException) {
            throw EpubOpenException(ERROR_MISSING_OR_UNREADABLE, exception)
        } catch (exception: IOException) {
            throw EpubOpenException(ERROR_MISSING_OR_UNREADABLE, exception)
        } ?: throw EpubOpenException(ERROR_MISSING_OR_UNREADABLE)

        val zipStream = ZipInputStream(BufferedInputStream(rawStream, 16384))
        try {
            while (true) {
                val entry = zipStream.nextEntry ?: break
                if (entry.name.trimStart('/') == targetName) {
                    return object : FilterInputStream(zipStream) {
                        override fun close() {
                            runCatching { zipStream.closeEntry() }
                            runCatching { zipStream.close() }
                        }
                    }
                }
                zipStream.closeEntry()
            }
            zipStream.close()
            return null
        } catch (exception: ZipException) {
            runCatching { zipStream.close() }
            if (isEncryptedZipMessage(exception.message)) {
                throw EpubOpenException(ERROR_LOCKED, exception)
            }
            throw EpubOpenException(ERROR_CORRUPT, exception)
        } catch (exception: Throwable) {
            runCatching { zipStream.close() }
            if (exception is EpubOpenException) throw exception
            throw EpubOpenException(ERROR_CORRUPT, exception)
        }
    }

    data class ZipEntryRecord(
        val name: String,
        val method: Int,
        val compressedSize: Long,
        val uncompressedSize: Long,
        val localHeaderOffset: Long,
        val isEncrypted: Boolean,
    )

    private class BoundedChannelInputStream(
        private val pfd: ParcelFileDescriptor,
        private val fis: FileInputStream,
        private val channel: FileChannel,
        startOffset: Long,
        private val length: Long,
    ) : InputStream() {
        private var position: Long = startOffset
        private var remaining: Long = length
        private var isClosed: Boolean = false

        override fun read(): Int {
            val single = ByteArray(1)
            val count = read(single, 0, 1)
            return if (count == -1) -1 else single[0].toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (isClosed) throw IOException("Stream closed")
            if (len == 0) return 0
            if (remaining <= 0) return -1
            val toRead = min(len.toLong(), remaining).toInt()
            val buffer = ByteBuffer.wrap(b, off, toRead)
            var totalRead = 0
            while (buffer.hasRemaining()) {
                val readNow = channel.read(buffer, position)
                if (readNow <= 0) break
                position += readNow
                totalRead += readNow
            }
            if (totalRead == 0) return -1
            remaining -= totalRead
            return totalRead
        }

        override fun close() {
            if (isClosed) return
            isClosed = true
            runCatching { fis.close() }
            runCatching { pfd.close() }
        }
    }

    companion object {
        const val ERROR_MISSING_OR_UNREADABLE = "File EPUB tidak dapat dibuka atau tidak ditemukan"
        const val ERROR_LOCKED = "File EPUB terkunci atau dilindungi password"
        const val ERROR_CORRUPT = "File EPUB rusak atau format tidak valid"

        private const val DEFAULT_MAX_ENTRY_BYTES = 12 * 1024 * 1024
        private const val EOCD_SIG = 0x06054b50
        private const val CENTRAL_DIR_SIG = 0x02014b50
        private const val LOCAL_FILE_HEADER_SIG = 0x04034b50
        private const val METHOD_STORED = 0
        private const val METHOD_DEFLATED = 8
        private const val MAX_EOCD_SEARCH = 65557

        fun open(context: Context, uriString: String): EpubZipArchive {
            val appContext = context.applicationContext
            val uri = runCatching { Uri.parse(uriString) }.getOrNull()
                ?: throw EpubOpenException(ERROR_MISSING_OR_UNREADABLE)

            val indexed = tryOpenSeekableIndex(appContext, uri)
            if (indexed != null) {
                return indexed
            }
            return openSequentialIndex(appContext, uri)
        }

        private fun tryOpenSeekableIndex(appContext: Context, uri: Uri): EpubZipArchive? {
            val pfd = try {
                appContext.contentResolver.openFileDescriptor(uri, "r")
            } catch (exception: SecurityException) {
                throw EpubOpenException(ERROR_MISSING_OR_UNREADABLE, exception)
            } catch (exception: IOException) {
                throw EpubOpenException(ERROR_MISSING_OR_UNREADABLE, exception)
            } ?: return null

            return pfd.use { descriptor ->
                try {
                    FileInputStream(descriptor.fileDescriptor).use { fis ->
                        val channel = fis.channel
                        val fileSize = channel.size()
                        if (fileSize < 22L) {
                            throw EpubOpenException(ERROR_CORRUPT)
                        }
                        val tailSize = min(fileSize, MAX_EOCD_SEARCH.toLong()).toInt()
                        val tailOffset = fileSize - tailSize
                        val tailBuffer = ByteBuffer.allocate(tailSize).order(ByteOrder.LITTLE_ENDIAN)
                        readFully(channel, tailOffset, tailBuffer)
                        val tailBytes = tailBuffer.array()

                        var eocdIndex = -1
                        var i = tailSize - 22
                        while (i >= 0) {
                            if (
                                tailBytes[i] == 0x50.toByte() &&
                                tailBytes[i + 1] == 0x4B.toByte() &&
                                tailBytes[i + 2] == 0x05.toByte() &&
                                tailBytes[i + 3] == 0x06.toByte()
                            ) {
                                val commentLen = ((tailBytes[i + 21].toInt() and 0xFF) shl 8) or
                                    (tailBytes[i + 20].toInt() and 0xFF)
                                if (i + 22 + commentLen == tailSize) {
                                    eocdIndex = i
                                    break
                                }
                            }
                            i--
                        }
                        if (eocdIndex < 0) {
                            return null
                        }

                        val eocd = ByteBuffer.wrap(tailBytes, eocdIndex, 22).order(ByteOrder.LITTLE_ENDIAN)
                        eocd.position(10)
                        val totalEntries = eocd.short.toInt() and 0xFFFF
                        val cdSize = eocd.int.toLong() and 0xFFFFFFFFL
                        val cdOffset = eocd.int.toLong() and 0xFFFFFFFFL

                        if (
                            totalEntries == 0xFFFF ||
                            cdSize == 0xFFFFFFFFL ||
                            cdOffset == 0xFFFFFFFFL ||
                            cdSize > 32L * 1024L * 1024L ||
                            cdOffset + cdSize > fileSize
                        ) {
                            return null
                        }

                        val cdBuffer = ByteBuffer.allocate(cdSize.toInt()).order(ByteOrder.LITTLE_ENDIAN)
                        readFully(channel, cdOffset, cdBuffer)
                        cdBuffer.flip()

                        val byPath = LinkedHashMap<String, ZipEntryRecord>(totalEntries)
                        val byLower = LinkedHashMap<String, ZipEntryRecord>(totalEntries)

                        for (entryIdx in 0 until totalEntries) {
                            if (cdBuffer.remaining() < 46) {
                                throw EpubOpenException(ERROR_CORRUPT)
                            }
                            val sig = cdBuffer.int
                            if (sig != CENTRAL_DIR_SIG) {
                                throw EpubOpenException(ERROR_CORRUPT)
                            }
                            cdBuffer.position(cdBuffer.position() + 4) // version made + version needed
                            val flags = cdBuffer.short.toInt() and 0xFFFF
                            val method = cdBuffer.short.toInt() and 0xFFFF
                            cdBuffer.position(cdBuffer.position() + 8) // time, date, crc32
                            val compressedSize = cdBuffer.int.toLong() and 0xFFFFFFFFL
                            val uncompressedSize = cdBuffer.int.toLong() and 0xFFFFFFFFL
                            val nameLen = cdBuffer.short.toInt() and 0xFFFF
                            val extraLen = cdBuffer.short.toInt() and 0xFFFF
                            val commentLen = cdBuffer.short.toInt() and 0xFFFF
                            cdBuffer.position(cdBuffer.position() + 8) // disk, internal attrs, external attrs
                            val localHeaderOffset = cdBuffer.int.toLong() and 0xFFFFFFFFL

                            if (cdBuffer.remaining() < nameLen + extraLen + commentLen) {
                                throw EpubOpenException(ERROR_CORRUPT)
                            }
                            val nameBytes = ByteArray(nameLen)
                            cdBuffer.get(nameBytes)
                            cdBuffer.position(cdBuffer.position() + extraLen + commentLen)

                            val rawName = String(nameBytes, Charsets.UTF_8).trimStart('/')
                            if (rawName.isNotEmpty() && !rawName.endsWith('/')) {
                                val record = ZipEntryRecord(
                                    name = rawName,
                                    method = method,
                                    compressedSize = compressedSize,
                                    uncompressedSize = uncompressedSize,
                                    localHeaderOffset = localHeaderOffset,
                                    isEncrypted = (flags and 0x1) != 0,
                                )
                                byPath[rawName] = record
                                byLower[rawName.lowercase()] = record
                            }
                        }

                        if (byPath.isEmpty()) {
                            throw EpubOpenException(ERROR_CORRUPT)
                        }

                        EpubZipArchive(
                            appContext = appContext,
                            uri = uri,
                            entriesByPath = byPath,
                            entriesLowercase = byLower,
                            useSequentialFallback = false,
                        )
                    }
                } catch (exception: EpubOpenException) {
                    throw exception
                } catch (_: Exception) {
                    // Non-seekable stream or unusual container: fall back to sequential ZipInputStream scan.
                    null
                }
            }
        }

        private fun openSequentialIndex(appContext: Context, uri: Uri): EpubZipArchive {
            val rawStream = try {
                appContext.contentResolver.openInputStream(uri)
            } catch (exception: SecurityException) {
                throw EpubOpenException(ERROR_MISSING_OR_UNREADABLE, exception)
            } catch (exception: IOException) {
                throw EpubOpenException(ERROR_MISSING_OR_UNREADABLE, exception)
            } ?: throw EpubOpenException(ERROR_MISSING_OR_UNREADABLE)

            val byPath = LinkedHashMap<String, ZipEntryRecord>()
            val byLower = LinkedHashMap<String, ZipEntryRecord>()

            try {
                ZipInputStream(BufferedInputStream(rawStream, 16384)).use { zipStream ->
                    while (true) {
                        val entry = zipStream.nextEntry ?: break
                        val rawName = entry.name.trimStart('/')
                        if (rawName.isNotEmpty() && !entry.isDirectory) {
                            val record = ZipEntryRecord(
                                name = rawName,
                                method = entry.method,
                                compressedSize = entry.compressedSize,
                                uncompressedSize = entry.size,
                                localHeaderOffset = 0L,
                                isEncrypted = false,
                            )
                            byPath[rawName] = record
                            byLower[rawName.lowercase()] = record
                        }
                        zipStream.closeEntry()
                    }
                }
            } catch (exception: ZipException) {
                if (isEncryptedZipMessage(exception.message)) {
                    throw EpubOpenException(ERROR_LOCKED, exception)
                }
                throw EpubOpenException(ERROR_CORRUPT, exception)
            } catch (exception: IOException) {
                throw EpubOpenException(ERROR_CORRUPT, exception)
            }

            if (byPath.isEmpty()) {
                throw EpubOpenException(ERROR_CORRUPT)
            }

            return EpubZipArchive(
                appContext = appContext,
                uri = uri,
                entriesByPath = byPath,
                entriesLowercase = byLower,
                useSequentialFallback = true,
            )
        }

        private fun readFully(channel: FileChannel, startOffset: Long, buffer: ByteBuffer) {
            var pos = startOffset
            while (buffer.hasRemaining()) {
                val read = channel.read(buffer, pos)
                if (read <= 0) {
                    throw EpubOpenException(ERROR_CORRUPT)
                }
                pos += read
            }
        }

        private fun isEncryptedZipMessage(message: String?): Boolean {
            val lower = message?.lowercase() ?: return false
            return lower.contains("encrypt") || lower.contains("password")
        }
    }
}
