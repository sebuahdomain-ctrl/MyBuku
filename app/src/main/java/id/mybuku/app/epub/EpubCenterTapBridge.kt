package id.mybuku.app.epub

import android.webkit.JavascriptInterface
import id.mybuku.app.baca.ReaderCenterTap

/**
 * Local-only script that reports a plain tap on the middle of the EPUB page.
 * Ignores long presses, scrolls, multi-touch, text selection (including the tap that closes it),
 * links, and tapped highlights, so those keep their own behavior.
 */
internal object EpubCenterTapScript {

    const val JS_INTERFACE_NAME = "AndroidMyBukuTap"

    val INSTALL_SCRIPT: String = """
        (function() {
          if (window.__mybukuTap) return;
          window.__mybukuTap = true;

          var LONG_PRESS_MS = 450;
          var MOVE_SLOP_PX = 12;
          var startTime = 0;
          var startX = 0;
          var startY = 0;
          var selectionAtStart = false;
          var moved = false;
          var multiTouch = false;

          function hasSelection() {
            var sel = window.getSelection();
            return !!(sel && sel.toString().trim().length > 0);
          }

          document.addEventListener('touchstart', function(ev) {
            if (ev.touches.length > 1) {
              multiTouch = true;
              return;
            }
            var t = ev.touches[0];
            startTime = Date.now();
            startX = t.clientX;
            startY = t.clientY;
            selectionAtStart = hasSelection();
            moved = false;
            multiTouch = false;
          }, { capture: true, passive: true });

          document.addEventListener('touchmove', function(ev) {
            var t = ev.touches[0];
            if (!t) return;
            if (Math.abs(t.clientX - startX) > MOVE_SLOP_PX || Math.abs(t.clientY - startY) > MOVE_SLOP_PX) {
              moved = true;
            }
          }, { capture: true, passive: true });

          document.addEventListener('click', function(ev) {
            if (multiTouch || moved || selectionAtStart) return;
            if (hasSelection()) return;
            if (Date.now() - startTime > LONG_PRESS_MS) return;
            var target = ev.target;
            if (target && target.closest &&
                target.closest('a[href], mark.mybuku-highlight, button, input, select, textarea, label, summary')) {
              return;
            }
            var width = window.innerWidth || document.documentElement.clientWidth;
            if (!width) return;
            if (window.$JS_INTERFACE_NAME) {
              window.$JS_INTERFACE_NAME.onTap(String(ev.clientX / width));
            }
          });
        })();
    """.trimIndent()
}

internal class EpubCenterTapReceiver(
    private val runOnMain: (Runnable) -> Unit,
    private val onCenterTap: () -> Unit,
) {
    @JavascriptInterface
    fun onTap(xFractionText: String) {
        val xFraction = xFractionText.toFloatOrNull() ?: return
        if (!ReaderCenterTap.isCenterFraction(xFraction)) return
        runOnMain(Runnable { onCenterTap() })
    }
}
