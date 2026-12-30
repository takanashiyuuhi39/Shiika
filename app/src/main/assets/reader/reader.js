(function () {
  "use strict";

  var viewport = document.getElementById("reader-viewport");
  var root = document.getElementById("reader-root");
  var currentWritingMode = "horizontal-tb";
  var currentParagraphs = [];
  var currentChenziByPara = {};
  var currentVariantsByPara = {};
  var currentIsTrad = false;
  var currentHighlights = { excerpts: [], annotations: [] };
  var currentProsody = { showPingZe: false, showRhyme: false, marksByPara: {} };
  var currentCustomFontUrl = "";
  var customFontSeq = 0;
  var DEFAULT_READER_FONT = '"LXGW WenKai", "Noto Serif CJK SC", "Source Han Serif SC", "Songti SC", serif';
  var selectionTimer = null;
  var lastSelectionKey = "";

  function bridge() {
    return window.ShiikaBridge || null;
  }

  function clearNode(node) {
    while (node.firstChild) {
      node.removeChild(node.firstChild);
    }
  }

  function markNonContent(el) {
    el.setAttribute("data-non-content", "true");
    return el;
  }

  function applyCustomFont(rawUrl) {
    var nextUrl = typeof rawUrl === "string" ? rawUrl.trim() : "";
    var isValidPrefix = nextUrl.indexOf("https://appassets.androidplatform.net/custom-fonts/") === 0;
    var isSafeChars = /^[A-Za-z0-9._~:\/?#\[\]@!$&'()*+,;=%-]+$/.test(nextUrl) &&
      nextUrl.indexOf("'") === -1 &&
      nextUrl.indexOf("(") === -1 &&
      nextUrl.indexOf(")") === -1 &&
      nextUrl.indexOf("..") === -1;
    var effectiveUrl = (nextUrl && isValidPrefix && isSafeChars) ? nextUrl : "";
    if (effectiveUrl === currentCustomFontUrl) return;
    currentCustomFontUrl = effectiveUrl;

    var existingStyle = document.getElementById("shiika-custom-font");
    if (!effectiveUrl) {
      if (existingStyle && existingStyle.parentNode) {
        existingStyle.parentNode.removeChild(existingStyle);
      }
      document.documentElement.style.setProperty("--reader-font", DEFAULT_READER_FONT);
      return;
    }

    customFontSeq += 1;
    var familyName = "ShiikaCustomFont_" + customFontSeq;
    var styleEl = existingStyle;
    if (!styleEl) {
      styleEl = document.createElement("style");
      styleEl.id = "shiika-custom-font";
      document.head.appendChild(styleEl);
    }
    var lowerUrl = effectiveUrl.toLowerCase();
    var formatHint = "";
    if (lowerUrl.indexOf(".otf") === lowerUrl.length - 4) {
      formatHint = ' format("opentype")';
    } else if (lowerUrl.indexOf(".ttf") === lowerUrl.length - 4) {
      formatHint = ' format("truetype")';
    }
    styleEl.textContent =
      '@font-face { font-family: "' + familyName + '"; src: url("' + effectiveUrl + '")' +
      formatHint + '; font-weight: 400 700; font-style: normal; font-display: swap; }';
    document.documentElement.style.setProperty("--reader-font", '"' + familyName + '", ' + DEFAULT_READER_FONT);
  }

  function applyStyle(style) {
    if (!style) return;
    var html = document.documentElement;
    if (style.theme) {
      html.setAttribute("data-theme", style.theme);
    }
    if (Object.prototype.hasOwnProperty.call(style, "customFontUrl")) {
      applyCustomFont(style.customFontUrl);
    }
    var prevMode = currentWritingMode;
    if (style.writingMode) {
      currentWritingMode = style.writingMode === "vertical-rl" ? "vertical-rl" : "horizontal-tb";
      html.setAttribute("data-writing-mode", currentWritingMode);
      viewport.classList.toggle("writing-vertical", currentWritingMode === "vertical-rl");
      viewport.classList.toggle("writing-horizontal", currentWritingMode !== "vertical-rl");
    }
    if (typeof style.fontSizeSp === "number") {
      html.style.setProperty("--font-size", style.fontSizeSp + "px");
    }
    if (typeof style.lineHeightMultiplier === "number") {
      html.style.setProperty("--line-height", String(style.lineHeightMultiplier));
    }
    if (typeof style.letterSpacingEm === "number") {
      html.style.setProperty("--letter-spacing", style.letterSpacingEm + "em");
    }
    if (typeof style.pagePaddingDp === "number") {
      html.style.setProperty("--page-padding", style.pagePaddingDp + "px");
    }
    if (prevMode !== currentWritingMode) {
      clearSelectionInternal(true);
      resetScrollOrigin();
    } else if (hasActiveSelection()) {
      scheduleSelectionReport(0);
    }
  }

  function resetScrollOrigin() {
    if (currentWritingMode === "vertical-rl") {
      // Chromium vertical-rl starts at the right edge with scrollLeft = 0; scrolling left goes negative.
      viewport.scrollLeft = 0;
      viewport.scrollTop = 0;
    } else {
      viewport.scrollTop = 0;
      viewport.scrollLeft = 0;
    }
  }

  function filterHighlightsForParagraph(paraIndex, text) {
    var excerpts = [];
    var annotations = [];
    var h = currentHighlights || {};
    var i, item;

    if (Array.isArray(h.excerpts)) {
      for (i = 0; i < h.excerpts.length; i++) {
        item = h.excerpts[i];
        if (!item) continue;
        if (item.paragraphIndex !== paraIndex) continue;
        if (Boolean(item.isTrad) !== Boolean(currentIsTrad)) continue;
        if (typeof item.startOffset !== "number" || typeof item.endOffset !== "number") continue;
        if (item.startOffset < 0 || item.endOffset <= item.startOffset || item.endOffset > text.length) continue;
        if (text.slice(item.startOffset, item.endOffset) !== item.quotedText) continue;
        excerpts.push(item);
      }
    }

    if (Array.isArray(h.annotations)) {
      for (i = 0; i < h.annotations.length; i++) {
        item = h.annotations[i];
        if (!item) continue;
        if (item.paragraphIndex !== paraIndex) continue;
        if (typeof item.startOffset !== "number" || typeof item.endOffset !== "number") continue;
        if (item.startOffset < 0 || item.endOffset <= item.startOffset || item.endOffset > text.length) continue;
        if (text.slice(item.startOffset, item.endOffset) !== item.quotedText) continue;
        annotations.push(item);
      }
    }

    return { excerpts: excerpts, annotations: annotations };
  }

  function applyProsodyFlags() {
    var html = document.documentElement;
    html.setAttribute("data-show-pingze", currentProsody && currentProsody.showPingZe ? "true" : "false");
    html.setAttribute("data-show-rhyme", currentProsody && currentProsody.showRhyme ? "true" : "false");
  }

  function normalizeProsodyInput(prosodyInput) {
    var parsed = prosodyInput;
    if (typeof prosodyInput === "string") {
      try {
        parsed = JSON.parse(prosodyInput);
      } catch (_err) {
        return { showPingZe: false, showRhyme: false, marksByPara: {} };
      }
    }
    if (!parsed || typeof parsed !== "object") {
      return { showPingZe: false, showRhyme: false, marksByPara: {} };
    }
    var hasShowPingZe = Object.prototype.hasOwnProperty.call(parsed, "showPingZe");
    var hasShowRhyme = Object.prototype.hasOwnProperty.call(parsed, "showRhyme");
    var showPingZe = hasShowPingZe ? !!parsed.showPingZe : !!parsed.enabled;
    var showRhyme = hasShowRhyme ? !!parsed.showRhyme : !!parsed.enabled;
    if (!showPingZe && !showRhyme) {
      return { showPingZe: false, showRhyme: false, marksByPara: {} };
    }
    var byPara = {};
    var marks = Array.isArray(parsed.marks) ? parsed.marks : [];
    for (var i = 0; i < marks.length; i++) {
      var m = marks[i];
      if (!m) continue;
      if (typeof m.paragraphIndex !== "number" ||
          typeof m.startOffset !== "number" ||
          typeof m.endOffset !== "number") continue;
      if (m.endOffset <= m.startOffset) continue;
      if (!byPara[m.paragraphIndex]) byPara[m.paragraphIndex] = [];
      byPara[m.paragraphIndex].push(m);
    }
    return { showPingZe: showPingZe, showRhyme: showRhyme, marksByPara: byPara };
  }

  function filterProsodyForParagraph(paraIndex, text) {
    if (!currentProsody || (!currentProsody.showPingZe && !currentProsody.showRhyme)) return [];
    var list = currentProsody.marksByPara[paraIndex];
    if (!Array.isArray(list) || list.length === 0) return [];
    var valid = [];
    for (var i = 0; i < list.length; i++) {
      var m = list[i];
      if (m.startOffset < 0 || m.endOffset <= m.startOffset || m.endOffset > text.length) continue;
      valid.push(m);
    }
    return valid;
  }

  function buildParagraphContent(pEl, text, chenziSpans, inlineVariants, paraExcerpts, paraAnnotations, paraProsody) {
    var len = text.length;
    var points = [0, len];
    var excerpts = paraExcerpts || [];
    var annotations = paraAnnotations || [];
    var prosody = paraProsody || [];
    var i, s;

    for (i = 0; i < chenziSpans.length; i++) {
      s = chenziSpans[i];
      var cs = Math.max(0, Math.min(len, s.startOffset));
      var ce = Math.max(cs, Math.min(len, s.endOffset));
      points.push(cs, ce);
    }
    for (i = 0; i < inlineVariants.length; i++) {
      s = inlineVariants[i];
      var vs = Math.max(0, Math.min(len, s.startOffset));
      var ve = Math.max(vs, Math.min(len, s.endOffset));
      points.push(vs, ve);
    }
    for (i = 0; i < excerpts.length; i++) {
      s = excerpts[i];
      var es = Math.max(0, Math.min(len, s.startOffset));
      var ee = Math.max(es, Math.min(len, s.endOffset));
      points.push(es, ee);
    }
    for (i = 0; i < annotations.length; i++) {
      s = annotations[i];
      var as = Math.max(0, Math.min(len, s.startOffset));
      var ae = Math.max(as, Math.min(len, s.endOffset));
      points.push(as, ae);
    }
    for (i = 0; i < prosody.length; i++) {
      s = prosody[i];
      var ps = Math.max(0, Math.min(len, s.startOffset));
      var pe = Math.max(ps, Math.min(len, s.endOffset));
      points.push(ps, pe);
    }

    points.sort(function (a, b) { return a - b; });
    var uniquePoints = [];
    for (i = 0; i < points.length; i++) {
      if (i === 0 || points[i] !== points[i - 1]) {
        uniquePoints.push(points[i]);
      }
    }

    for (i = 0; i < uniquePoints.length - 1; i++) {
      var start = uniquePoints[i];
      var end = uniquePoints[i + 1];
      if (end <= start) continue;

      var segmentText = text.slice(start, end);
      var isChenzi = false;
      var isExcerpt = false;
      var matchedVariant = null;
      var matchedAnnotation = null;
      var matchedProsody = null;
      var j;

      for (j = 0; j < chenziSpans.length; j++) {
        if (chenziSpans[j].startOffset <= start && chenziSpans[j].endOffset >= end) {
          isChenzi = true;
          break;
        }
      }
      for (j = 0; j < inlineVariants.length; j++) {
        if (inlineVariants[j].startOffset <= start && inlineVariants[j].endOffset >= end) {
          matchedVariant = inlineVariants[j];
          break;
        }
      }
      for (j = 0; j < excerpts.length; j++) {
        if (excerpts[j].startOffset <= start && excerpts[j].endOffset >= end) {
          isExcerpt = true;
          break;
        }
      }
      for (j = 0; j < annotations.length; j++) {
        if (annotations[j].startOffset <= start && annotations[j].endOffset >= end) {
          matchedAnnotation = annotations[j];
          break;
        }
      }
      for (j = 0; j < prosody.length; j++) {
        if (prosody[j].startOffset <= start && prosody[j].endOffset >= end) {
          matchedProsody = prosody[j];
          break;
        }
      }

      if (!isChenzi && !matchedVariant && !isExcerpt && !matchedAnnotation && !matchedProsody) {
        pEl.appendChild(document.createTextNode(segmentText));
      } else {
        var span = document.createElement("span");
        var classes = [];
        if (isChenzi) classes.push("chenzi");
        if (isExcerpt) classes.push("user-excerpt");
        if (matchedVariant) {
          classes.push("variant-inline");
          span.setAttribute("data-variant-id", matchedVariant.id);
        }
        if (matchedAnnotation) {
          classes.push("user-annotation");
          span.setAttribute("data-note-id", matchedAnnotation.id);
        }
        if (matchedProsody) {
          if (matchedProsody.tone) {
            span.setAttribute("data-prosody-tone", matchedProsody.tone);
          }
          if (matchedProsody.rhyme) {
            span.setAttribute("data-prosody-rhyme", "true");
          }
        }
        if (matchedAnnotation || matchedVariant) {
          span.addEventListener("click", (function (noteId, vid) {
            return function (ev) {
              var sel = window.getSelection();
              if (sel && !sel.isCollapsed) return;
              ev.stopPropagation();
              var b = bridge();
              if (noteId && b && b.onAnnotationClick) {
                b.onAnnotationClick(noteId);
              } else if (vid && b && b.onVariantClick) {
                b.onVariantClick(vid);
              }
            };
          })(matchedAnnotation ? matchedAnnotation.id : null, matchedVariant ? matchedVariant.id : null));
        }
        if (classes.length > 0) {
          span.className = classes.join(" ");
        }
        // Do NOT set data-non-content on chenzi, inline variant, excerpt, annotation, or prosody spans;
        // their text node is poem content, and prosody dots are pure CSS ::before/::after pseudo-elements.
        span.appendChild(document.createTextNode(segmentText));
        pEl.appendChild(span);
      }
    }
  }

  function appendMetaSep(parent, sepText) {
    var sep = markNonContent(document.createElement("span"));
    sep.className = "meta-sep";
    sep.appendChild(document.createTextNode(sepText || " · "));
    parent.appendChild(sep);
  }

  function render(payload) {
    if (!payload) return;
    clearSelectionInternal(true);
    if (payload.style) {
      applyStyle(payload.style);
    }

    clearNode(root);

    var header = markNonContent(document.createElement("header"));
    header.className = "poem-header";

    var h1 = markNonContent(document.createElement("h1"));
    h1.className = "poem-title";
    h1.appendChild(document.createTextNode(payload.title || ""));
    header.appendChild(h1);

    var meta = markNonContent(document.createElement("div"));
    meta.className = "poem-meta";
    var hasMeta = false;

    if (payload.dynastyName) {
      var dynSpan = markNonContent(document.createElement("span"));
      dynSpan.appendChild(document.createTextNode(payload.dynastyName));
      meta.appendChild(dynSpan);
      hasMeta = true;
    }

    if (payload.authorName) {
      if (hasMeta) appendMetaSep(meta, " · ");
      var authorLink = markNonContent(document.createElement("span"));
      authorLink.className = "entity-link";
      authorLink.setAttribute("role", "button");
      authorLink.setAttribute("data-entity-type", "author");
      authorLink.setAttribute("data-entity-id", payload.authorId || "");
      authorLink.appendChild(document.createTextNode(payload.authorName));
      if (payload.authorId) {
        authorLink.addEventListener("click", (function (id) {
          return function (ev) {
            ev.stopPropagation();
            var b = bridge();
            if (b && b.onEntityClick) b.onEntityClick("author", id);
          };
        })(payload.authorId));
      }
      meta.appendChild(authorLink);
      hasMeta = true;
    }

    if (payload.cipaiName) {
      if (hasMeta) appendMetaSep(meta, " · ");
      var cipaiLink = markNonContent(document.createElement("span"));
      cipaiLink.className = "entity-link";
      cipaiLink.setAttribute("role", "button");
      cipaiLink.setAttribute("data-entity-type", "cipai");
      cipaiLink.setAttribute("data-entity-id", payload.cipaiId || "");
      cipaiLink.appendChild(document.createTextNode(payload.cipaiName));
      if (payload.cipaiId) {
        cipaiLink.addEventListener("click", (function (id) {
          return function (ev) {
            ev.stopPropagation();
            var b = bridge();
            if (b && b.onEntityClick) b.onEntityClick("cipai", id);
          };
        })(payload.cipaiId));
      }
      meta.appendChild(cipaiLink);
      hasMeta = true;
    }

    if (payload.gongdiao || payload.qupaiName) {
      if (hasMeta) appendMetaSep(meta, " · ");
      var quSpan = markNonContent(document.createElement("span"));
      var quLabel = [payload.gongdiao, payload.qupaiName].filter(Boolean).join(" ");
      quSpan.appendChild(document.createTextNode(quLabel));
      meta.appendChild(quSpan);
      hasMeta = true;
    }

    if (payload.yearHint) {
      if (hasMeta) appendMetaSep(meta, " · ");
      var yearSpan = markNonContent(document.createElement("span"));
      yearSpan.appendChild(document.createTextNode(payload.yearHint));
      meta.appendChild(yearSpan);
    }

    header.appendChild(meta);

    if (payload.attributionNote) {
      var attr = markNonContent(document.createElement("div"));
      attr.className = "poem-attribution";
      attr.appendChild(document.createTextNode(payload.attributionNote));
      header.appendChild(attr);
    }

    root.appendChild(header);

    if (payload.preface) {
      var pref = markNonContent(document.createElement("aside"));
      pref.className = "poem-preface";
      pref.appendChild(document.createTextNode(payload.preface));
      root.appendChild(pref);
    }

    var body = document.createElement("section");
    body.className = "poem-body";

    var paragraphs = Array.isArray(payload.paragraphs) ? payload.paragraphs : [];
    var chenziByPara = {};
    var variantsByPara = {};
    var noteVariants = [];
    var i, item, pIdx;

    if (Array.isArray(payload.chenziSpans)) {
      for (i = 0; i < payload.chenziSpans.length; i++) {
        item = payload.chenziSpans[i];
        pIdx = item.paragraphIndex;
        if (!chenziByPara[pIdx]) chenziByPara[pIdx] = [];
        chenziByPara[pIdx].push(item);
      }
    }

    if (Array.isArray(payload.variants)) {
      for (i = 0; i < payload.variants.length; i++) {
        item = payload.variants[i];
        if (item.granularity === "INLINE" && typeof item.paragraphIndex === "number" &&
            typeof item.startOffset === "number" && typeof item.endOffset === "number") {
          pIdx = item.paragraphIndex;
          if (!variantsByPara[pIdx]) variantsByPara[pIdx] = [];
          variantsByPara[pIdx].push(item);
        } else {
          noteVariants.push(item);
        }
      }
    }

    currentParagraphs = paragraphs.map(function (p) { return String(p || ""); });
    currentChenziByPara = chenziByPara;
    currentVariantsByPara = variantsByPara;
    currentIsTrad = !!payload.isTrad;
    currentHighlights = payload.highlights || { excerpts: [], annotations: [] };
    currentProsody = normalizeProsodyInput(payload.prosody);
    applyProsodyFlags();

    for (i = 0; i < currentParagraphs.length; i++) {
      var pEl = document.createElement("p");
      pEl.className = "poem-paragraph";
      pEl.setAttribute("data-paragraph-index", String(i));
      var filtered = filterHighlightsForParagraph(i, currentParagraphs[i]);
      var paraProsody = filterProsodyForParagraph(i, currentParagraphs[i]);
      buildParagraphContent(
        pEl,
        currentParagraphs[i],
        chenziByPara[i] || [],
        variantsByPara[i] || [],
        filtered.excerpts,
        filtered.annotations,
        paraProsody
      );
      body.appendChild(pEl);
    }

    root.appendChild(body);

    if (noteVariants.length > 0) {
      var divider = markNonContent(document.createElement("hr"));
      divider.className = "poem-divider";
      root.appendChild(divider);

      var footer = markNonContent(document.createElement("footer"));
      footer.className = "poem-variants-footer";

      var heading = markNonContent(document.createElement("div"));
      heading.className = "variants-heading";
      heading.appendChild(document.createTextNode(payload.variantsHeading || "校记"));
      footer.appendChild(heading);

      for (i = 0; i < noteVariants.length; i++) {
        var v = noteVariants[i];
        var vRow = markNonContent(document.createElement("div"));
        vRow.className = "variant-note-item";
        var line = v.baseText + " → " + v.variantText;
        if (v.sourceNote) line += "（" + v.sourceNote + "）";
        vRow.appendChild(document.createTextNode(line));
        vRow.addEventListener("click", (function (vid) {
          return function (ev) {
            ev.stopPropagation();
            var b = bridge();
            if (b && b.onVariantClick) b.onVariantClick(vid);
          };
        })(v.id));
        footer.appendChild(vRow);
      }

      root.appendChild(footer);
    }

    // DESIGN.md §5.3: End-of-poem colophon (collections · form), strictly non-content.
    var collections = Array.isArray(payload.collections) ? payload.collections : [];
    var formLabel = payload.formLabel ? String(payload.formLabel) : "";
    if (collections.length > 0 || formLabel) {
      var colophon = markNonContent(document.createElement("footer"));
      colophon.className = "poem-colophon";
      var hasColophonItem = false;

      for (i = 0; i < collections.length; i++) {
        var col = collections[i];
        if (!col || !col.name) continue;
        if (hasColophonItem) appendMetaSep(colophon, " · ");
        var colLink = markNonContent(document.createElement("span"));
        colLink.className = "colophon-link";
        colLink.setAttribute("role", "button");
        colLink.setAttribute("data-entity-type", "collection");
        colLink.setAttribute("data-entity-id", col.id || "");
        var colText = String(col.name);
        if (col.note) colText += "（" + col.note + "）";
        colLink.appendChild(document.createTextNode(colText));
        if (col.id) {
          colLink.addEventListener("click", (function (cid) {
            return function (ev) {
              var sel = window.getSelection();
              if (sel && !sel.isCollapsed) return;
              ev.stopPropagation();
              var b = bridge();
              if (b && b.onEntityClick) b.onEntityClick("collection", cid);
            };
          })(col.id));
        }
        colophon.appendChild(colLink);
        hasColophonItem = true;
      }

      if (formLabel) {
        if (hasColophonItem) appendMetaSep(colophon, " · ");
        var formSpan = markNonContent(document.createElement("span"));
        formSpan.appendChild(document.createTextNode(formLabel));
        colophon.appendChild(formSpan);
      }

      root.appendChild(colophon);
    }

    resetScrollOrigin();
  }

  function hasNonContentAncestor(node, stopAt) {
    var cur = node.nodeType === Node.TEXT_NODE ? node.parentElement : node;
    while (cur && cur !== stopAt) {
      if (cur.getAttribute && cur.getAttribute("data-non-content") === "true") {
        return true;
      }
      cur = cur.parentElement;
    }
    return false;
  }

  function makePointRange(container, offset) {
    var r = document.createRange();
    r.setStart(container, offset);
    r.collapse(true);
    return r;
  }

  function getIntersectingParagraphs(range) {
    var paragraphs = root.querySelectorAll("[data-paragraph-index]");
    var startPt = makePointRange(range.startContainer, range.startOffset);
    var endPt = makePointRange(range.endContainer, range.endOffset);
    var hit = [];

    for (var i = 0; i < paragraphs.length; i++) {
      var p = paragraphs[i];
      var endsAfterStart = startPt.comparePoint(p, p.childNodes.length) > 0;
      var startsBeforeEnd = endPt.comparePoint(p, 0) < 0;
      if (endsAfterStart && startsBeforeEnd) {
        hit.push(p);
      }
    }
    return hit;
  }

  function collectClientRectsPayload(range, extra) {
    var rectList = range.getClientRects();
    var rects = [];
    var minL = Infinity, minT = Infinity, maxR = -Infinity, maxB = -Infinity;

    for (var i = 0; i < rectList.length; i++) {
      var r = rectList[i];
      if (!isFinite(r.left) || !isFinite(r.top) || !isFinite(r.right) || !isFinite(r.bottom)) {
        continue;
      }
      if (r.width <= 0 && r.height <= 0) continue;
      rects.push({
        left: r.left,
        top: r.top,
        right: r.right,
        bottom: r.bottom,
        width: r.width,
        height: r.height
      });
      if (r.left < minL) minL = r.left;
      if (r.top < minT) minT = r.top;
      if (r.right > maxR) maxR = r.right;
      if (r.bottom > maxB) maxB = r.bottom;
    }

    var hasRect = rects.length > 0 && isFinite(minL) && isFinite(minT) && isFinite(maxR) && isFinite(maxB);
    var payload = {
      left: hasRect ? minL : 0,
      top: hasRect ? minT : 0,
      right: hasRect ? maxR : 0,
      bottom: hasRect ? maxB : 0,
      width: hasRect ? (maxR - minL) : 0,
      height: hasRect ? (maxB - minT) : 0,
      firstRect: hasRect ? rects[0] : null,
      rectCount: rects.length,
      dpr: window.devicePixelRatio || 1,
      scrollLeft: viewport.scrollLeft,
      scrollTop: viewport.scrollTop,
      viewportWidth: viewport.clientWidth || window.innerWidth || 0,
      viewportHeight: viewport.clientHeight || window.innerHeight || 0,
      writingMode: currentWritingMode,
      isCrossParagraph: !!(extra && extra.isCrossParagraph),
      isNonContent: !!(extra && extra.isNonContent),
      cleared: !!(extra && extra.cleared)
    };
    return JSON.stringify(payload);
  }

  function computeSingleParagraphSelection(paragraphEl, range) {
    var startPt = makePointRange(range.startContainer, range.startOffset);
    var endPt = makePointRange(range.endContainer, range.endOffset);

    var walker = document.createTreeWalker(
      paragraphEl,
      NodeFilter.SHOW_TEXT,
      {
        acceptNode: function (node) {
          if (hasNonContentAncestor(node, paragraphEl)) {
            return NodeFilter.FILTER_REJECT;
          }
          return NodeFilter.FILTER_ACCEPT;
        }
      }
    );

    var plainText = "";
    var offset = 0;
    var selStart = -1;
    var selEnd = -1;
    var node;

    while ((node = walker.nextNode()) !== null) {
      var data = node.data || "";
      var len = data.length;
      if (len > 0) {
        var beforeRange = startPt.comparePoint(node, len) <= 0;
        var afterRange = endPt.comparePoint(node, 0) >= 0;
        if (!beforeRange && !afterRange) {
          var localStart = startPt.comparePoint(node, 0) >= 0
            ? 0
            : (range.startContainer === node ? range.startOffset : 0);
          var localEnd = endPt.comparePoint(node, len) <= 0
            ? len
            : (range.endContainer === node ? range.endOffset : len);

          localStart = Math.max(0, Math.min(len, localStart));
          localEnd = Math.max(0, Math.min(len, localEnd));
          if (localEnd > localStart) {
            if (selStart === -1) selStart = offset + localStart;
            selEnd = offset + localEnd;
          }
        }
      }
      plainText += data;
      offset += len;
    }

    if (selStart === -1 || selEnd <= selStart) {
      return null;
    }

    var quoted = plainText.slice(selStart, selEnd);
    // Match Kotlin TextAnchor.from(): offsets are UTF-16 code units; prefix/suffix are max 8 Unicode code points.
    var prefix = Array.from(plainText.slice(0, selStart)).slice(-8).join("");
    var suffix = Array.from(plainText.slice(selEnd)).slice(0, 8).join("");

    return {
      paragraphIndex: parseInt(paragraphEl.getAttribute("data-paragraph-index"), 10),
      utf16Start: selStart,
      utf16End: selEnd,
      quoted: quoted,
      prefix: prefix,
      suffix: suffix
    };
  }

  function hasActiveSelection() {
    var sel = window.getSelection();
    return !!(sel && sel.rangeCount > 0 && !sel.isCollapsed);
  }

  function reportSelection() {
    var b = bridge();
    if (!b || !b.onSelectionChanged) return;

    var sel = window.getSelection();
    if (!sel || sel.rangeCount === 0 || sel.isCollapsed) {
      var clearedKey = "cleared";
      if (lastSelectionKey !== clearedKey) {
        lastSelectionKey = clearedKey;
        b.onSelectionChanged(-1, 0, 0, "", "", "", JSON.stringify({
          cleared: true,
          isCrossParagraph: false,
          isNonContent: false,
          writingMode: currentWritingMode
        }));
      }
      return;
    }

    var range = sel.getRangeAt(0);
    var paragraphs = getIntersectingParagraphs(range);

    if (paragraphs.length === 0) {
      var nonContentRect = collectClientRectsPayload(range, { isNonContent: true, isCrossParagraph: false });
      lastSelectionKey = "noncontent:" + nonContentRect;
      b.onSelectionChanged(-1, -1, -1, "", "", "", nonContentRect);
      return;
    }

    if (paragraphs.length > 1) {
      var crossText = sel.toString();
      var crossRect = collectClientRectsPayload(range, { isCrossParagraph: true, isNonContent: false });
      lastSelectionKey = "cross:" + crossText + ":" + crossRect;
      b.onSelectionChanged(-1, -1, -1, crossText, "", "", crossRect);
      return;
    }

    var result = computeSingleParagraphSelection(paragraphs[0], range);
    if (!result) {
      var emptyContentRect = collectClientRectsPayload(range, { isNonContent: true, isCrossParagraph: false });
      lastSelectionKey = "noncontent2:" + emptyContentRect;
      b.onSelectionChanged(-1, -1, -1, "", "", "", emptyContentRect);
      return;
    }

    var rectJson = collectClientRectsPayload(range, { isCrossParagraph: false, isNonContent: false });
    var key = result.paragraphIndex + ":" + result.utf16Start + ":" + result.utf16End + ":" + rectJson;
    if (lastSelectionKey !== key) {
      lastSelectionKey = key;
      b.onSelectionChanged(
        result.paragraphIndex,
        result.utf16Start,
        result.utf16End,
        result.quoted,
        result.prefix,
        result.suffix,
        rectJson
      );
    }
  }

  function scheduleSelectionReport(delayMs) {
    if (selectionTimer !== null) {
      clearTimeout(selectionTimer);
      selectionTimer = null;
    }
    if (delayMs <= 0) {
      reportSelection();
    } else {
      selectionTimer = setTimeout(function () {
        selectionTimer = null;
        reportSelection();
      }, delayMs);
    }
  }

  function clearSelectionInternal(notify) {
    var sel = window.getSelection();
    if (sel) {
      sel.removeAllRanges();
    }
    if (notify) {
      lastSelectionKey = "";
      reportSelection();
    }
  }

  document.addEventListener("selectionchange", function () {
    scheduleSelectionReport(40);
  });

  viewport.addEventListener("scroll", function () {
    if (hasActiveSelection()) {
      scheduleSelectionReport(16);
    }
  }, { passive: true });

  function rebuildAllParagraphs() {
    var savedLeft = viewport.scrollLeft;
    var savedTop = viewport.scrollTop;
    var nodes = root.querySelectorAll("[data-paragraph-index]");
    for (var i = 0; i < nodes.length; i++) {
      var pEl = nodes[i];
      var pIdx = parseInt(pEl.getAttribute("data-paragraph-index"), 10);
      if (isNaN(pIdx) || pIdx < 0 || pIdx >= currentParagraphs.length) continue;
      clearNode(pEl);
      var text = currentParagraphs[pIdx];
      var filtered = filterHighlightsForParagraph(pIdx, text);
      var paraProsody = filterProsodyForParagraph(pIdx, text);
      buildParagraphContent(
        pEl,
        text,
        currentChenziByPara[pIdx] || [],
        currentVariantsByPara[pIdx] || [],
        filtered.excerpts,
        filtered.annotations,
        paraProsody
      );
    }
    viewport.scrollLeft = savedLeft;
    viewport.scrollTop = savedTop;
  }

  function updateHighlights(highlightsInput) {
    var parsed = highlightsInput;
    if (typeof highlightsInput === "string") {
      try {
        parsed = JSON.parse(highlightsInput);
      } catch (_err) {
        return;
      }
    }
    if (!parsed || typeof parsed !== "object") return;
    currentHighlights = {
      excerpts: Array.isArray(parsed.excerpts) ? parsed.excerpts : [],
      annotations: Array.isArray(parsed.annotations) ? parsed.annotations : []
    };
    if (typeof parsed.isTrad === "boolean") {
      currentIsTrad = parsed.isTrad;
    }
    rebuildAllParagraphs();
  }

  function updateProsody(prosodyInput) {
    currentProsody = normalizeProsodyInput(prosodyInput);
    applyProsodyFlags();
    rebuildAllParagraphs();
  }

  window.ShiikaReader = {
    render: render,
    updateStyle: applyStyle,
    updateHighlights: updateHighlights,
    updateProsody: updateProsody,
    clearSelection: function () {
      clearSelectionInternal(true);
    },
    forceReportSelection: function () {
      lastSelectionKey = "";
      reportSelection();
    }
  };
})();
