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
import id.mybuku.app.rak.RakScreen
import id.mybuku.app.rak.RakViewModel

/** Entry point switching between the plain Rak screen and PDF reader screen. */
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

                    var activeBookId by rememberSaveable { mutableStateOf<Long?>(null) }
                    var activePdfUri by rememberSaveable { mutableStateOf<String?>(null) }

                    val currentBookId = activeBookId
                    val currentPdfUri = activePdfUri
                    if (currentBookId == null || currentPdfUri == null) {
                        RakScreen(
                            viewModel = rakViewModel,
                            onOpenPdf = { book ->
                                activeBookId = book.id
                                activePdfUri = book.uri
                            },
                        )
                    } else {
                        PdfReaderScreen(
                            bookId = currentBookId,
                            bookUri = currentPdfUri,
                            viewModel = pdfReaderViewModel,
                            onBack = {
                                activeBookId = null
                                activePdfUri = null
                            },
                            onOpenFailed = { errorMessage ->
                                activeBookId = null
                                activePdfUri = null
                                rakViewModel.showReaderError(errorMessage)
                            },
                        )
                    }
                }
            }
        }
    }
}
