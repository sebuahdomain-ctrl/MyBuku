package id.mybuku.app.rak

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import id.mybuku.app.data.BookEntity

/**
 * The cover picture and author of [book]. Returns what is already known right away,
 * and updates once the book file has been read. Null while nothing is known.
 */
@Composable
fun rememberBookMeta(book: BookEntity): BookMeta? {
    val context = LocalContext.current.applicationContext
    val state = produceState<BookMeta?>(
        BookMetaStore.peek(book),
        book.id,
        book.uri,
        book.isMissing,
    ) {
        val loaded = BookMetaStore.load(context, book)
        if (loaded != null) {
            value = loaded
        }
    }
    return state.value
}

/** The author line under a book title (12sp, muted, one line). */
@Composable
fun AuthorLine(author: String, modifier: Modifier = Modifier) {
    val c = LocalRakColors.current
    Text(
        text = author,
        color = c.muted,
        fontSize = 12.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}
