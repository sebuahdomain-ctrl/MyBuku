package id.mybuku.app.statistik

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import id.mybuku.app.data.MyBukuDatabase
import kotlinx.coroutines.delay

private const val SAVE_INTERVAL_MILLIS = 30_000L

/**
 * Put once inside a reader screen. Counts reading time while this screen is shown and the app is
 * in front (resumed). Saves when the screen closes, when the app goes to the background or the
 * phone screen turns off, and every ~30 seconds while reading. Draws nothing.
 */
@Composable
fun ReadingTimeTracker() {
    val context = LocalContext.current.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val recorder = remember {
        ReadingTimeRecorder(
            repository = ReadingTimeRepository(
                readingTimeDao = MyBukuDatabase.getInstance(context).readingTimeDao(),
            ),
        )
    }

    DisposableEffect(lifecycleOwner, recorder) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> recorder.start()
                Lifecycle.Event.ON_PAUSE -> recorder.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            recorder.stop()
        }
    }

    LaunchedEffect(recorder) {
        while (true) {
            delay(SAVE_INTERVAL_MILLIS)
            recorder.flush()
        }
    }
}
