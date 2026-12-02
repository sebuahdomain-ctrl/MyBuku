package id.mybuku.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import id.mybuku.app.baca.PdfReaderScreen
import id.mybuku.app.baca.PdfReaderViewModel
import id.mybuku.app.data.BookType
import id.mybuku.app.epub.EpubReaderScreen
import id.mybuku.app.epub.EpubReaderViewModel
import id.mybuku.app.rak.RakScreen
import id.mybuku.app.rak.RakViewModel

/** Entry point switching between the plain Rak, PDF reader, and EPUB reader screens. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val rakViewModel: RakViewModel = viewModel(
                        factory = RakViewModel.provideFactory(applicationContext),
                    )
                    val pdfReaderViewModel: PdfReaderViewModel = viewModel(
                        factory = PdfReaderViewModel.provideFactory(applicationContext),
                    )
                    val epubReaderViewModel: EpubReaderViewModel = viewModel(
                        factory = EpubReaderViewModel.provideFactory(applicationContext),
                    )

                    var activeBookId by rememberSaveable { mutableStateOf<Long?>(null) }
                    var activeBookUri by rememberSaveable { mutableStateOf<String?>(null) }
                    var activeBookTitle by rememberSaveable { mutableStateOf<String?>(null) }
                    var activeBookType by rememberSaveable { mutableStateOf<BookType?>(null) }

                    val currentBookId = activeBookId
                    val currentBookUri = activeBookUri
                    val currentBookType = activeBookType

                    val clearActiveBook = {
                        activeBookId = null
                        activeBookUri = null
                        activeBookTitle = null
                        activeBookType = null
                    }

                    when {
                        currentBookId == null || currentBookUri == null || currentBookType == null -> {
                            RakScreen(
                                viewModel = rakViewModel,
                                onOpenPdf = { book ->
                                    activeBookId = book.id
                                    activeBookUri = book.uri
                                    activeBookTitle = book.displayName
                                    activeBookType = BookType.PDF
                                },
                                onOpenEpub = { book ->
                                    activeBookId = book.id
                                    activeBookUri = book.uri
                                    activeBookTitle = book.displayName
                                    activeBookType = BookType.EPUB
                                },
                            )
                        }

                        currentBookType == BookType.PDF -> {
                            PdfReaderScreen(
                                bookId = currentBookId,
                                bookUri = currentBookUri,
                                viewModel = pdfReaderViewModel,
                                onBack = clearActiveBook,
                                onOpenFailed = { errorMessage ->
                                    clearActiveBook()
                                    rakViewModel.showReaderError(errorMessage)
                                },
                            )
                        }

                        currentBookType == BookType.EPUB -> {
                            EpubReaderScreen(
                                bookId = currentBookId,
                                bookUri = currentBookUri,
                                bookTitle = activeBookTitle.orEmpty(),
                                viewModel = epubReaderViewModel,
                                onBack = clearActiveBook,
                                onOpenFailed = { errorMessage ->
                                    clearActiveBook()
                                    rakViewModel.showReaderError(errorMessage)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
