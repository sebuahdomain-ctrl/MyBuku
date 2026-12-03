package id.mybuku.app.epub

import id.mybuku.app.highlight.EpubHighlightItem
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local-only JavaScript bridge script for EPUB text selection, persistent highlights,
 * and temporary search-hit marking inside the sandboxed WebView.
 */
internal object EpubWebBridgeScript {

    const val JS_INTERFACE_NAME = "AndroidMyBuku"

    val INSTALL_SCRIPT: String = """
        (function() {
          if (window.__mybuku) return;

          function isIgnoredElement(el) {
            if (!el) return false;
            var tag = el.tagName;
            return tag === 'STYLE' || tag === 'SCRIPT' || tag === 'NOSCRIPT';
          }

          function getTextNodes() {
            var root = document.body;
            if (!root) return [];
            var walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT, {
              acceptNode: function(node) {
                var p = node.parentElement;
                while (p && p !== root) {
                  if (isIgnoredElement(p)) return NodeFilter.FILTER_REJECT;
                  p = p.parentElement;
                }
                return NodeFilter.FILTER_ACCEPT;
              }
            });
            var nodes = [];
            var n;
            while ((n = walker.nextNode())) {
              nodes.push(n);
            }
            return nodes;
          }

          function buildTextMap() {
            var nodes = getTextNodes();
            var starts = [];
            var ends = [];
            var parts = [];
            var acc = 0;
            for (var i = 0; i < nodes.length; i++) {
              var val = nodes[i].nodeValue || '';
              starts.push(acc);
              acc += val.length;
              ends.push(acc);
              parts.push(val);
            }
            return {
              nodes: nodes,
              starts: starts,
              ends: ends,
              fullText: parts.join('')
            };
          }

          function getPointGlobalOffset(nodes, container, offset) {
            var range = document.createRange();
            range.setStart(container, offset);
            range.collapse(true);
            var acc = 0;
            for (var i = 0; i < nodes.length; i++) {
              var n = nodes[i];
              var len = (n.nodeValue || '').length;
              if (n === container) {
                return acc + offset;
              }
              var nodeRange = document.createRange();
              nodeRange.selectNodeContents(n);
              if (range.compareBoundaryPoints(Range.START_TO_START, nodeRange) <= 0) {
                return acc;
              }
              if (range.compareBoundaryPoints(Range.START_TO_END, nodeRange) <= 0) {
                return acc + len;
              }
              acc += len;
            }
            return acc;
          }

          function isWhitespaceChar(ch) {
            return ch === ' ' || ch === '\n' || ch === '\r' || ch === '\t' || ch.charCodeAt(0) === 160 || /\s/.test(ch);
          }

          function findSpan(fullText, hintOffset, targetText, caseInsensitive) {
            var needle = (targetText || '').replace(/\s+/g, '');
            if (!needle) return null;
            if (caseInsensitive) needle = needle.toLowerCase();

            function matchAt(startIdx) {
              var p = Math.max(0, startIdx);
              var len = fullText.length;
              while (p < len && isWhitespaceChar(fullText.charAt(p))) {
                p++;
              }
              if (p >= len) return null;
              var firstPos = p;
              var ni = 0;
              while (ni < needle.length && p < len) {
                var ch = fullText.charAt(p);
                if (isWhitespaceChar(ch)) {
                  p++;
                  continue;
                }
                if (caseInsensitive) ch = ch.toLowerCase();
                if (ch !== needle.charAt(ni)) {
                  return null;
                }
                ni++;
                p++;
              }
              if (ni === needle.length) {
                return { start: firstPos, end: p };
              }
              return null;
            }

            var safeHint = Math.max(0, Math.min(hintOffset || 0, fullText.length));
            var direct = matchAt(safeHint);
            if (direct) return direct;

            var firstChar = needle.charAt(0);
            var bestMatch = null;
            var bestDist = Infinity;
            for (var i = 0; i < fullText.length; i++) {
              var c = fullText.charAt(i);
              if (isWhitespaceChar(c)) continue;
              if (caseInsensitive) c = c.toLowerCase();
              if (c === firstChar) {
                var candidate = matchAt(i);
                if (candidate) {
                  var dist = Math.abs(candidate.start - safeHint);
                  if (dist < bestDist) {
                    bestDist = dist;
                    bestMatch = candidate;
                    if (dist === 0) break;
                  }
                }
              }
            }
            return bestMatch;
          }

          function unwrapMarks(className) {
            var marks = document.querySelectorAll('mark.' + className);
            for (var i = 0; i < marks.length; i++) {
              var mark = marks[i];
              var parent = mark.parentNode;
              if (!parent) continue;
              while (mark.firstChild) {
                parent.insertBefore(mark.firstChild, mark);
              }
              parent.removeChild(mark);
              parent.normalize();
            }
          }

          function wrapSpan(startGlobal, endGlobal, className, highlightId) {
            if (endGlobal <= startGlobal) return;
            var map = buildTextMap();
            var targets = [];
            for (var i = 0; i < map.nodes.length; i++) {
              var nStart = map.starts[i];
              var nEnd = map.ends[i];
              if (nEnd <= startGlobal || nStart >= endGlobal) continue;
              var localStart = Math.max(0, startGlobal - nStart);
              var localEnd = Math.min(map.nodes[i].nodeValue.length, endGlobal - nStart);
              if (localStart < localEnd) {
                var slice = map.nodes[i].nodeValue.slice(localStart, localEnd);
                if (slice.trim().length > 0) {
                  targets.push({ node: map.nodes[i], start: localStart, end: localEnd });
                }
              }
            }
            for (var j = 0; j < targets.length; j++) {
              var item = targets[j];
              var target = item.node;
              if (!target.parentNode) continue;
              if (item.end < target.nodeValue.length) {
                target.splitText(item.end);
              }
              if (item.start > 0) {
                target = target.splitText(item.start);
              }
              var mark = document.createElement('mark');
              mark.className = className;
              if (highlightId !== null && highlightId !== undefined) {
                mark.setAttribute('data-highlight-id', String(highlightId));
              }
              target.parentNode.insertBefore(mark, target);
              mark.appendChild(target);
            }
          }

          var lastHasSel = false;
          var lastSelPreview = '';

          function notifySelection() {
            var sel = window.getSelection();
            var text = sel ? sel.toString().trim() : '';
            var hasSel = text.length > 0;
            var preview = hasSel ? text.slice(0, 80) : '';
            if (hasSel !== lastHasSel || preview !== lastSelPreview) {
              lastHasSel = hasSel;
              lastSelPreview = preview;
              if (window.$JS_INTERFACE_NAME) {
                window.$JS_INTERFACE_NAME.onSelectionChanged(hasSel, preview);
              }
            }
          }

          document.addEventListener('selectionchange', notifySelection);
          document.addEventListener('click', function(ev) {
            var sel = window.getSelection();
            if (sel && sel.toString().trim().length > 0) return;
            var target = ev.target;
            var mark = target && target.closest ? target.closest('mark.mybuku-highlight') : null;
            if (!mark) return;
            var idAttr = mark.getAttribute('data-highlight-id');
            if (idAttr && window.$JS_INTERFACE_NAME) {
              window.$JS_INTERFACE_NAME.onHighlightClicked(idAttr);
            }
          });

          window.__mybuku = {
            captureSelection: function() {
              var sel = window.getSelection();
              if (!sel || sel.rangeCount === 0) return null;
              var text = sel.toString().trim();
              if (!text) return null;
              var range = sel.getRangeAt(0);
              var map = buildTextMap();
              var startOffset = getPointGlobalOffset(map.nodes, range.startContainer, range.startOffset);
              var endOffset = getPointGlobalOffset(map.nodes, range.endContainer, range.endOffset);
              while (startOffset < endOffset && isWhitespaceChar(map.fullText.charAt(startOffset))) {
                startOffset++;
              }
              sel.removeAllRanges();
              lastHasSel = false;
              lastSelPreview = '';
              if (window.$JS_INTERFACE_NAME) {
                window.$JS_INTERFACE_NAME.onSelectionChanged(false, '');
              }
              return { startOffset: startOffset, selectedText: text };
            },
            renderHighlights: function(items) {
              unwrapMarks('mybuku-highlight');
              if (!Array.isArray(items)) return;
              for (var i = 0; i < items.length; i++) {
                var h = items[i];
                var map = buildTextMap();
                var span = findSpan(map.fullText, h.startOffset, h.selectedText, false);
                if (span) {
                  wrapSpan(span.start, span.end, 'mybuku-highlight', h.id);
                }
              }
            },
            scrollToHighlight: function(highlightId) {
              var el = document.querySelector('mark.mybuku-highlight[data-highlight-id="' + highlightId + '"]');
              if (!el) return false;
              el.scrollIntoView({ block: 'center', behavior: 'auto' });
              return true;
            },
            markSearchHit: function(occurrenceIndex, queryText) {
              unwrapMarks('mybuku-search-hit');
              if (!queryText) return false;
              var map = buildTextMap();
              var needle = (queryText || '').replace(/\s+/g, '').toLowerCase();
              if (!needle) return false;
              var fullText = map.fullText;
              var firstChar = needle.charAt(0);
              var count = 0;
              var chosen = null;
              var idx = 0;
              while (idx < fullText.length) {
                var ch = fullText.charAt(idx);
                if (!isWhitespaceChar(ch) && ch.toLowerCase() === firstChar) {
                  var p = idx;
                  var ni = 0;
                  while (ni < needle.length && p < fullText.length) {
                    var c = fullText.charAt(p);
                    if (isWhitespaceChar(c)) {
                      p++;
                      continue;
                    }
                    if (c.toLowerCase() !== needle.charAt(ni)) {
                      break;
                    }
                    ni++;
                    p++;
                  }
                  if (ni === needle.length) {
                    chosen = { start: idx, end: p };
                    if (count === occurrenceIndex) break;
                    count++;
                    idx = p;
                    continue;
                  }
                }
                idx++;
              }
              if (!chosen) return false;
              wrapSpan(chosen.start, chosen.end, 'mybuku-search-hit', null);
              var el = document.querySelector('mark.mybuku-search-hit');
              if (el) {
                el.scrollIntoView({ block: 'center', behavior: 'auto' });
              }
              return true;
            },
            clearSearchHit: function() {
              unwrapMarks('mybuku-search-hit');
            }
          };
        })();
    """.trimIndent()

    fun buildRenderHighlightsScript(highlights: List<EpubHighlightItem>): String {
        val array = JSONArray()
        for (item in highlights) {
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("startOffset", item.startOffset)
                    put("selectedText", item.selectedText)
                },
            )
        }
        return "window.__mybuku && window.__mybuku.renderHighlights(${array});"
    }

    fun buildScrollToHighlightScript(highlightId: Long): String {
        return "window.__mybuku && window.__mybuku.scrollToHighlight($highlightId);"
    }

    fun buildMarkSearchHitScript(occurrenceIndex: Int, queryText: String): String {
        val quoted = JSONObject.quote(queryText)
        return "window.__mybuku && window.__mybuku.markSearchHit($occurrenceIndex, $quoted);"
    }
}
