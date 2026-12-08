/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.devtools

import android.util.Base64
import java.nio.charset.StandardCharsets
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import mozilla.components.concept.engine.EngineSession
import mozilla.components.concept.engine.EngineSession.LoadUrlFlags.Companion.ALLOW_JAVASCRIPT_URL
import org.json.JSONArray
import org.json.JSONObject

/** A single live DOM node extracted from the focused page for the Elements inspector. */
data class FlexDomNode(
    val depth: Int,
    val tag: String,
    val idAttr: String,
    val classes: String,
    val attrsPreview: String,
    val textPreview: String,
    val selector: String,
    val childCount: Int,
    val attributes: List<Pair<String, String>> = emptyList(),
    val parentSelector: String = "",
)

/** Real CSS box model measurements for the selected DOM element. */
data class FlexBoxModel(
    val width: Int = 0,
    val height: Int = 0,
    val marginTop: String = "0",
    val marginRight: String = "0",
    val marginBottom: String = "0",
    val marginLeft: String = "0",
    val borderTop: String = "0",
    val borderRight: String = "0",
    val borderBottom: String = "0",
    val borderLeft: String = "0",
    val paddingTop: String = "0",
    val paddingRight: String = "0",
    val paddingBottom: String = "0",
    val paddingLeft: String = "0",
)

/** A matched stylesheet rule applying to the selected element. */
data class FlexCssRule(
    val selector: String,
    val declarations: List<Pair<String, String>>,
)

/** Live computed styles, matched rules, box model, and editable HTML for a selected DOM element. */
data class FlexElementDetails(
    val selector: String,
    val outerHtml: String,
    val boxSummary: String,
    val computedStyles: Map<String, String>,
    val inlineStyles: List<Pair<String, String>> = emptyList(),
    val matchedRules: List<FlexCssRule> = emptyList(),
    val boxModel: FlexBoxModel = FlexBoxModel(),
    val breadcrumbs: List<Pair<String, String>> = emptyList(),
)

/** Live storage snapshot for the Storage tab. */
data class FlexStorageSnapshot(
    val cookies: List<Pair<String, String>> = emptyList(),
    val localStorage: List<Pair<String, String>> = emptyList(),
    val sessionStorage: List<Pair<String, String>> = emptyList(),
)

/** Metadata for a captured in-page DevTools Save State (DOM + head + scroll + storage). */
data class FlexDevToolsSaveState(
    val id: String,
    val label: String,
    val nodeCount: Int,
)

/**
 * Live GeckoView JavaScript bridge for Canover Flex Web DevTools.
 * Uses `ALLOW_JAVASCRIPT_URL` + an ephemeral Base64 title channel (restoring `document.title`
 * immediately) to return real DOM trees, matched CSS rules, box models, computed styles,
 * storage entries, and Konsole results.
 */
object FlexDevToolsBridge {

    private const val TITLE_PREFIX = "__canover_dt_v2__"
    private const val CHUNK_SIZE = 2_800
    private const val MAX_ENCODED_CHARS = 260_000
    private const val EVAL_TIMEOUT_MS = 12_000L

    suspend fun evaluateJson(session: EngineSession, scriptBody: String): String? {
        val requestId = UUID.randomUUID().toString().replace("-", "").take(16)
        val deferred = CompletableDeferred<String?>()
        val chunks = mutableMapOf<Int, String>()

        val observer = object : EngineSession.Observer {
            override fun onTitleChange(title: String) {
                val prefix = "$TITLE_PREFIX$requestId:"
                if (!title.startsWith(prefix)) return
                val rest = title.substring(prefix.length)
                val colonIdx = rest.indexOf(':')
                if (colonIdx <= 0) return
                val header = rest.substring(0, colonIdx)
                val payload = rest.substring(colonIdx + 1)
                val slashIdx = header.indexOf('/')
                if (slashIdx <= 0) return
                val idx = header.substring(0, slashIdx).toIntOrNull() ?: return
                val total = header.substring(slashIdx + 1).toIntOrNull() ?: return
                if (total <= 0 || idx < 0 || idx >= total) return

                chunks[idx] = payload
                if (chunks.size >= total && !deferred.isCompleted) {
                    val joined = buildString {
                        for (i in 0 until total) {
                            append(chunks[i].orEmpty())
                        }
                    }
                    val decoded = runCatching {
                        String(Base64.decode(joined, Base64.DEFAULT), StandardCharsets.UTF_8)
                    }.getOrNull()
                    deferred.complete(decoded)
                }
            }
        }

        return try {
            withContext(Dispatchers.Main.immediate) {
                session.register(observer)
                val wrapped = """(function(){
                    var __id='$requestId';
                    var __prev=document.title;
                    if (__prev && __prev.indexOf('$TITLE_PREFIX')===0) __prev='';
                    var __out;
                    try { __out=(function(){ $scriptBody })(); }
                    catch(__e) { __out={__error:String(__e)}; }
                    var __json;
                    try { __json=JSON.stringify(__out); } catch(__e2) { __json=JSON.stringify(String(__out)); }
                    if (typeof __json!=='string') __json='null';
                    var __b64=btoa(unescape(encodeURIComponent(__json)));
                    if (__b64.length>$MAX_ENCODED_CHARS) {
                        __b64=btoa(unescape(encodeURIComponent('[]')));
                    }
                    var __cs=$CHUNK_SIZE;
                    var __total=Math.max(1, Math.ceil(__b64.length/__cs));
                    function __send(i){
                        if (i>=__total) {
                            setTimeout(function(){
                                if (document.title.indexOf('$TITLE_PREFIX'+__id+':')===0) document.title=__prev;
                            }, 30);
                            return;
                        }
                        var __part=__b64.slice(i*__cs, (i+1)*__cs);
                        document.title='$TITLE_PREFIX'+__id+':'+i+'/'+__total+':'+__part;
                        setTimeout(function(){ __send(i+1); }, 10);
                    }
                    __send(0);
                })()""".trimIndent()
                val encodedSource = wrapped
                    .replace("%", "%25")
                    .replace("#", "%23")
                    .replace("\r", "%0D")
                    .replace("\n", "%0A")
                session.loadUrl(
                    url = "javascript:$encodedSource",
                    flags = EngineSession.LoadUrlFlags.select(ALLOW_JAVASCRIPT_URL),
                )
            }
            withTimeoutOrNull(EVAL_TIMEOUT_MS) { deferred.await() }
        } finally {
            withContext(Dispatchers.Main.immediate) {
                session.unregister(observer)
            }
        }
    }

    /**
     * Extracts the live DOM tree from the focused page.
     * Blank filter or `"root"` / `"dom"` / `"*"` / `"all"` walks and returns the full DOM tree.
     */
    suspend fun inspectDomTree(session: EngineSession, selectorFilter: String = ""): List<FlexDomNode> {
        val trimmed = selectorFilter.trim()
        val effectiveFilter = if (trimmed.lowercase() in setOf("", "root", "dom", "*", "all")) "" else trimmed
        val filterLiteral = JSONObject.quote(effectiveFilter)
        val script = """
            var filter = $filterLiteral;
            var out = [];
            var maxNodes = 1200;
            function cssPath(el) {
                if (!el || el.nodeType !== 1) return '';
                if (el.id) return '#' + CSS.escape(el.id);
                var parts = [];
                var cur = el;
                while (cur && cur.nodeType === 1 && parts.length < 10) {
                    var tag = cur.tagName.toLowerCase();
                    if (cur.id) { parts.unshift('#' + CSS.escape(cur.id)); break; }
                    var idx = 1, sib = cur.previousElementSibling;
                    while (sib) { if (sib.tagName === cur.tagName) idx++; sib = sib.previousElementSibling; }
                    parts.unshift(tag + ':nth-of-type(' + idx + ')');
                    cur = cur.parentElement;
                }
                return parts.join(' > ');
            }
            function pack(el, depth, parentSel) {
                var attrs = [];
                var attrPairs = [];
                if (el.attributes) {
                    for (var i = 0; i < el.attributes.length && attrPairs.length < 6; i++) {
                        var a = el.attributes[i];
                        var val = String(a.value || '').slice(0, 40);
                        attrPairs.push([a.name, val]);
                        if (a.name !== 'id' && a.name !== 'class' && attrs.length < 3) {
                            attrs.push(a.name + '="' + val.slice(0, 24) + '"');
                        }
                    }
                }
                var txt = '';
                for (var c = 0; c < el.childNodes.length; c++) {
                    if (el.childNodes[c].nodeType === 3) {
                        var t = el.childNodes[c].nodeValue.trim();
                        if (t) { txt = t.slice(0, 64); break; }
                    }
                }
                var sel = cssPath(el);
                return {
                    d: depth,
                    t: el.tagName.toLowerCase(),
                    id: el.id ? String(el.id).slice(0, 32) : '',
                    cl: (typeof el.className === 'string' ? el.className.trim().split(/\s+/).slice(0, 3).join('.') : ''),
                    a: attrs.join(' '),
                    ap: attrPairs,
                    x: txt,
                    s: sel,
                    ps: parentSel || '',
                    cc: el.children ? el.children.length : 0
                };
            }
            var totalJsonChars = 2;
            function pushSafe(item) {
                var len = JSON.stringify(item).length + 1;
                if (totalJsonChars + len > 140000) return false;
                totalJsonChars += len;
                out.push(item);
                return true;
            }
            if (filter) {
                var matched = [];
                try { matched = Array.prototype.slice.call(document.querySelectorAll(filter)); } catch(e) { matched = []; }
                if (matched.length === 0) {
                    var needle = filter.toLowerCase();
                    var all = document.querySelectorAll('*');
                    for (var k = 0; k < all.length && matched.length < maxNodes; k++) {
                        var el = all[k];
                        if (el.id === '__canover_dt_overlay') continue;
                        var hay = (el.tagName + ' ' + (el.id || '') + ' ' + (typeof el.className === 'string' ? el.className : '') + ' ' + (el.textContent || '').slice(0, 80)).toLowerCase();
                        if (hay.indexOf(needle) >= 0) matched.push(el);
                    }
                }
                for (var m = 0; m < matched.length && out.length < maxNodes; m++) {
                    if (matched[m].id === '__canover_dt_overlay') continue;
                    if (!pushSafe(pack(matched[m], 0, ''))) break;
                }
                return out;
            }
            function walk(el, depth, parentSel, maxKids) {
                if (!el || el.nodeType !== 1 || out.length >= maxNodes || depth > 40) return;
                if (el.id === '__canover_dt_overlay') return;
                var packed = pack(el, depth, parentSel);
                if (!pushSafe(packed)) return;
                var kids = el.children || [];
                var limit = maxKids ? Math.min(kids.length, maxKids) : kids.length;
                for (var i = 0; i < limit && out.length < maxNodes; i++) {
                    var child = kids[i];
                    var childTag = child.tagName ? child.tagName.toLowerCase() : '';
                    // Cap <head> so massive script/style tags never starve <body> of the DOM budget
                    if (childTag === 'head') {
                        walk(child, depth + 1, packed.s, 20);
                    } else if (childTag === 'svg') {
                        pushSafe(pack(child, depth + 1, packed.s));
                    } else {
                        walk(child, depth + 1, packed.s, 0);
                    }
                }
            }
            walk(document.documentElement, 0, '', 0);
            return out;
        """.trimIndent()

        val raw = evaluateJson(session, script) ?: return emptyList()
        return parseDomNodes(raw)
    }

    internal fun parseDomNodes(rawJson: String): List<FlexDomNode> = runCatching {
        val arr = JSONArray(rawJson)
        buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val attrPairsArr = o.optJSONArray("ap")
                val attrPairs = if (attrPairsArr != null) {
                    buildList(attrPairsArr.length()) {
                        for (j in 0 until attrPairsArr.length()) {
                            val pair = attrPairsArr.optJSONArray(j) ?: continue
                            val name = pair.optString(0, "")
                            if (name.isNotBlank()) {
                                add(name to pair.optString(1, ""))
                            }
                        }
                    }
                } else {
                    emptyList()
                }
                add(
                    FlexDomNode(
                        depth = o.optInt("d", 0),
                        tag = o.optString("t", "div"),
                        idAttr = o.optString("id", ""),
                        classes = o.optString("cl", ""),
                        attrsPreview = o.optString("a", ""),
                        textPreview = o.optString("x", ""),
                        selector = o.optString("s", ""),
                        childCount = o.optInt("cc", 0),
                        attributes = attrPairs,
                        parentSelector = o.optString("ps", ""),
                    ),
                )
            }
        }
    }.getOrDefault(emptyList())

    /**
     * Extracts live outerHTML, desktop box model, matched stylesheet rules, inline styles,
     * breadcrumbs, and computed styles for [selector], binds `window.$0 = el`, and draws a
     * non-destructive desktop DevTools box-model highlight overlay on the live page.
     */
    suspend fun inspectElementDetails(session: EngineSession, selector: String): FlexElementDetails? {
        val selLit = JSONObject.quote(selector)
        val script = """
            var el = document.querySelector($selLit);
            if (!el) return null;
            window.${'$'}0 = el;
            var cs = getComputedStyle(el);
            var r = el.getBoundingClientRect();

            // Draw non-destructive desktop DevTools highlight overlay
            var ov = document.getElementById('__canover_dt_overlay');
            if (!ov) {
                ov = document.createElement('div');
                ov.id = '__canover_dt_overlay';
                ov.style.cssText = 'position:fixed;pointer-events:none;z-index:2147483647;box-sizing:border-box;border:1.5px solid #3B82F6;background:rgba(59,130,246,0.22);transition:all 80ms ease-out;';
                document.documentElement.appendChild(ov);
            }
            ov.style.left = Math.round(r.left) + 'px';
            ov.style.top = Math.round(r.top) + 'px';
            ov.style.width = Math.max(2, Math.round(r.width)) + 'px';
            ov.style.height = Math.max(2, Math.round(r.height)) + 'px';
            var tagLabel = el.tagName.toLowerCase() + (el.id ? '#' + el.id : '') + (typeof el.className === 'string' && el.className.trim() ? '.' + el.className.trim().split(/\s+/).slice(0,2).join('.') : '');
            while (ov.firstChild) ov.removeChild(ov.firstChild);
            var badge = document.createElement('div');
            badge.style.cssText = 'position:absolute;left:0;top:-22px;background:#0F172A;color:#F8FAFC;font:600 11px/1.3 monospace;padding:2px 6px;border-radius:4px;white-space:nowrap;box-shadow:0 2px 6px rgba(0,0,0,0.35);';
            badge.textContent = tagLabel + '  ' + Math.round(r.width) + '×' + Math.round(r.height);
            ov.appendChild(badge);

            // Inline styles
            var inlineStyles = [];
            for (var si = 0; si < el.style.length; si++) {
                var prop = el.style[si];
                inlineStyles.push([prop, el.style.getPropertyValue(prop)]);
            }

            // Matched CSS rules (same-origin stylesheets)
            var matchedRules = [];
            try {
                for (var sIdx = 0; sIdx < document.styleSheets.length && matchedRules.length < 18; sIdx++) {
                    var sheet = document.styleSheets[sIdx];
                    var rules;
                    try { rules = sheet.cssRules; } catch(e) { continue; }
                    if (!rules) continue;
                    for (var rIdx = 0; rIdx < rules.length && matchedRules.length < 18; rIdx++) {
                        var rule = rules[rIdx];
                        if (!rule || rule.type !== 1 || !rule.selectorText) continue;
                        var matches = false;
                        try { matches = el.matches(rule.selectorText); } catch(e) {}
                        if (matches) {
                            var decls = [];
                            for (var dIdx = 0; dIdx < rule.style.length && decls.length < 12; dIdx++) {
                                var dp = rule.style[dIdx];
                                decls.push([dp, rule.style.getPropertyValue(dp)]);
                            }
                            if (decls.length > 0) {
                                matchedRules.push({ sel: rule.selectorText.slice(0, 80), decls: decls });
                            }
                        }
                    }
                }
            } catch(e) {}

            // Ancestor breadcrumbs
            function cssPath(node) {
                if (!node || node.nodeType !== 1) return '';
                if (node.id) return '#' + CSS.escape(node.id);
                var parts = [];
                var c = node;
                while (c && c.nodeType === 1 && parts.length < 10) {
                    var tg = c.tagName.toLowerCase();
                    if (c.id) { parts.unshift('#' + CSS.escape(c.id)); break; }
                    var idx = 1, sb = c.previousElementSibling;
                    while (sb) { if (sb.tagName === c.tagName) idx++; sb = sb.previousElementSibling; }
                    parts.unshift(tg + ':nth-of-type(' + idx + ')');
                    c = c.parentElement;
                }
                return parts.join(' > ');
            }
            var crumbs = [];
            var anc = el;
            while (anc && anc.nodeType === 1 && crumbs.length < 8) {
                var lbl = anc.tagName.toLowerCase() + (anc.id ? '#' + anc.id : (typeof anc.className === 'string' && anc.className.trim() ? '.' + anc.className.trim().split(/\s+/)[0] : ''));
                crumbs.unshift([lbl, cssPath(anc)]);
                anc = anc.parentElement;
            }

            function pxVal(v) {
                var n = parseFloat(v);
                return (!n || n === 0) ? '0' : String(Math.round(n));
            }

            return {
                selector: $selLit,
                html: String(el.outerHTML || '').slice(0, 4500),
                box: Math.round(r.width) + '×' + Math.round(r.height) + ' @ (' + Math.round(r.left) + ', ' + Math.round(r.top) + ')',
                boxModel: {
                    w: Math.round(r.width),
                    h: Math.round(r.height),
                    mt: pxVal(cs.marginTop), mr: pxVal(cs.marginRight), mb: pxVal(cs.marginBottom), ml: pxVal(cs.marginLeft),
                    bt: pxVal(cs.borderTopWidth), br: pxVal(cs.borderRightWidth), bb: pxVal(cs.borderBottomWidth), bl: pxVal(cs.borderLeftWidth),
                    pt: pxVal(cs.paddingTop), pr: pxVal(cs.paddingRight), pb: pxVal(cs.paddingBottom), pl: pxVal(cs.paddingLeft)
                },
                inlineStyles: inlineStyles,
                matchedRules: matchedRules,
                crumbs: crumbs,
                styles: {
                    display: cs.display,
                    position: cs.position,
                    width: cs.width,
                    height: cs.height,
                    color: cs.color,
                    'background-color': cs.backgroundColor,
                    'font-family': cs.fontFamily.slice(0, 48),
                    'font-size': cs.fontSize,
                    'font-weight': cs.fontWeight,
                    'line-height': cs.lineHeight,
                    margin: cs.margin,
                    padding: cs.padding,
                    border: cs.border,
                    'border-radius': cs.borderRadius,
                    'flex-direction': cs.flexDirection,
                    'justify-content': cs.justifyContent,
                    'align-items': cs.alignItems,
                    overflow: cs.overflow,
                    'z-index': cs.zIndex,
                    opacity: cs.opacity
                }
            };
        """.trimIndent()
        val raw = evaluateJson(session, script) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val stylesObj = obj.optJSONObject("styles")
            val stylesMap = linkedMapOf<String, String>()
            if (stylesObj != null) {
                stylesObj.keys().forEach { k ->
                    stylesMap[k] = stylesObj.optString(k, "")
                }
            }
            val inlineArr = obj.optJSONArray("inlineStyles")
            val inlineStyles = if (inlineArr != null) {
                buildList(inlineArr.length()) {
                    for (i in 0 until inlineArr.length()) {
                        val p = inlineArr.optJSONArray(i) ?: continue
                        add(p.optString(0) to p.optString(1))
                    }
                }
            } else {
                emptyList()
            }
            val rulesArr = obj.optJSONArray("matchedRules")
            val matchedRules = if (rulesArr != null) {
                buildList(rulesArr.length()) {
                    for (i in 0 until rulesArr.length()) {
                        val ro = rulesArr.optJSONObject(i) ?: continue
                        val declsArr = ro.optJSONArray("decls")
                        val decls = if (declsArr != null) {
                            buildList(declsArr.length()) {
                                for (j in 0 until declsArr.length()) {
                                    val dp = declsArr.optJSONArray(j) ?: continue
                                    add(dp.optString(0) to dp.optString(1))
                                }
                            }
                        } else {
                            emptyList()
                        }
                        add(FlexCssRule(selector = ro.optString("sel", ""), declarations = decls))
                    }
                }
            } else {
                emptyList()
            }
            val crumbsArr = obj.optJSONArray("crumbs")
            val crumbs = if (crumbsArr != null) {
                buildList(crumbsArr.length()) {
                    for (i in 0 until crumbsArr.length()) {
                        val cp = crumbsArr.optJSONArray(i) ?: continue
                        add(cp.optString(0) to cp.optString(1))
                    }
                }
            } else {
                emptyList()
            }
            val bmObj = obj.optJSONObject("boxModel")
            val boxModel = if (bmObj != null) {
                FlexBoxModel(
                    width = bmObj.optInt("w", 0),
                    height = bmObj.optInt("h", 0),
                    marginTop = bmObj.optString("mt", "0"),
                    marginRight = bmObj.optString("mr", "0"),
                    marginBottom = bmObj.optString("mb", "0"),
                    marginLeft = bmObj.optString("ml", "0"),
                    borderTop = bmObj.optString("bt", "0"),
                    borderRight = bmObj.optString("br", "0"),
                    borderBottom = bmObj.optString("bb", "0"),
                    borderLeft = bmObj.optString("bl", "0"),
                    paddingTop = bmObj.optString("pt", "0"),
                    paddingRight = bmObj.optString("pr", "0"),
                    paddingBottom = bmObj.optString("pb", "0"),
                    paddingLeft = bmObj.optString("pl", "0"),
                )
            } else {
                FlexBoxModel()
            }
            FlexElementDetails(
                selector = obj.optString("selector", selector),
                outerHtml = obj.optString("html", ""),
                boxSummary = obj.optString("box", ""),
                computedStyles = stylesMap,
                inlineStyles = inlineStyles,
                matchedRules = matchedRules,
                boxModel = boxModel,
                breadcrumbs = crumbs,
            )
        }.getOrNull()
    }

    /** Live-edits or removes an inline CSS property on [selector] (blank [value] removes the property). */
    suspend fun setInlineStyle(
        session: EngineSession,
        selector: String,
        property: String,
        value: String,
    ): Boolean {
        val selLit = JSONObject.quote(selector)
        val propLit = JSONObject.quote(property.trim())
        val valLit = JSONObject.quote(value.trim())
        val script = """
            var el = document.querySelector($selLit);
            if (!el) return { ok: false };
            var p = $propLit;
            var v = $valLit;
            if (!v) { el.style.removeProperty(p); }
            else { el.style.setProperty(p, v); }
            return { ok: true };
        """.trimIndent()
        val raw = evaluateJson(session, script) ?: return false
        return runCatching { JSONObject(raw).optBoolean("ok", false) }.getOrDefault(false)
    }

    /** Scrolls [selector] smoothly into view on the live page. */
    suspend fun scrollElementIntoView(session: EngineSession, selector: String): Boolean {
        val selLit = JSONObject.quote(selector)
        val script = """
            var el = document.querySelector($selLit);
            if (!el) return { ok: false };
            el.scrollIntoView({ behavior: 'smooth', block: 'center', inline: 'nearest' });
            return { ok: true };
        """.trimIndent()
        val raw = evaluateJson(session, script) ?: return false
        return runCatching { JSONObject(raw).optBoolean("ok", false) }.getOrDefault(false)
    }

    /** Removes the floating highlight overlay when DevTools closes. */
    suspend fun clearHighlightOverlay(session: EngineSession) {
        evaluateJson(
            session,
            "var ov = document.getElementById('__canover_dt_overlay'); if (ov && ov.parentNode) ov.parentNode.removeChild(ov); return { ok: true };",
        )
    }

    /** Applies edited outerHTML to [selector] on the live page. */
    suspend fun applyOuterHtml(session: EngineSession, selector: String, newHtml: String): Boolean {
        val selLit = JSONObject.quote(selector)
        val htmlLit = JSONObject.quote(newHtml)
        val script = """
            var el = document.querySelector($selLit);
            if (!el) return { ok: false };
            el.outerHTML = $htmlLit;
            return { ok: true };
        """.trimIndent()
        val raw = evaluateJson(session, script) ?: return false
        return runCatching { JSONObject(raw).optBoolean("ok", false) }.getOrDefault(false)
    }

    /** Removes [selector] from the live DOM. */
    suspend fun deleteElement(session: EngineSession, selector: String): Boolean {
        val selLit = JSONObject.quote(selector)
        val script = """
            var el = document.querySelector($selLit);
            if (!el || !el.parentNode) return { ok: false };
            el.parentNode.removeChild(el);
            var ov = document.getElementById('__canover_dt_overlay');
            if (ov && ov.parentNode) ov.parentNode.removeChild(ov);
            return { ok: true };
        """.trimIndent()
        val raw = evaluateJson(session, script) ?: return false
        return runCatching { JSONObject(raw).optBoolean("ok", false) }.getOrDefault(false)
    }

    /**
     * Evaluates user JavaScript in Konsole without calling `eval()` (works even on CSP-strict sites like YouTube).
     * Uses a synchronous `MutationObserver.takeRecords()` journal so `undo` / `undo()` cleanly reverses
     * only the mutations made by that command — preserving Shadow DOMs (YouTube/Web Components) and event listeners.
     */
    suspend fun evalKonsole(session: EngineSession, code: String): String {
        val trimmed = code.trim()
        if (trimmed.equals("undo", ignoreCase = true) || trimmed.equals("undo()", ignoreCase = true)) {
            return undoLastKonsoleChange(session)
        }
        val labelLit = JSONObject.quote(trimmed.take(60))
        val script = """
            try {
                window.__canoverUndoStack = window.__canoverUndoStack || [];
                var __prevTitle = document.title || '';
                var __prevScrollX = window.scrollX || 0;
                var __prevScrollY = window.scrollY || 0;
                var __obs = new MutationObserver(function(){});
                if (document.documentElement) {
                    __obs.observe(document.documentElement, {
                        attributes: true,
                        attributeOldValue: true,
                        characterData: true,
                        characterDataOldValue: true,
                        childList: true,
                        subtree: true
                    });
                }

                var __res = (function(){ return ($trimmed); })();
                var __records = __obs.takeRecords();
                __obs.disconnect();

                window.__canoverUndoStack.push({
                    cmd: $labelLit,
                    title: __prevTitle,
                    scrollX: __prevScrollX,
                    scrollY: __prevScrollY,
                    records: __records
                });
                if (window.__canoverUndoStack.length > 20) window.__canoverUndoStack.shift();

                if (__res === undefined) return { ok: true, value: 'undefined' };
                if (typeof __res === 'object' && __res !== null) {
                    try { return { ok: true, value: JSON.stringify(__res) }; }
                    catch(e) { return { ok: true, value: String(__res) }; }
                }
                return { ok: true, value: String(__res) };
            } catch (err) {
                try { if (typeof __obs !== 'undefined') __obs.disconnect(); } catch(e2) {}
                return { ok: false, value: String(err) };
            }
        """.trimIndent()
        val raw = evaluateJson(session, script) ?: return "⚠ Timed out or no active page"
        return runCatching {
            val obj = JSONObject(raw)
            val ok = obj.optBoolean("ok", true)
            val v = obj.optString("value", raw)
            if (ok) "← $v" else "✖ $v"
        }.getOrDefault("← $raw")
    }

    /** Reverts the last Konsole change by replaying recorded DOM mutations in reverse order. */
    suspend fun undoLastKonsoleChange(session: EngineSession): String {
        val script = """
            try {
                var stack = window.__canoverUndoStack || [];
                if (stack.length === 0) return { ok: true, value: 'Nothing to undo' };
                var snap = stack.pop();
                var recs = snap.records || [];
                for (var i = recs.length - 1; i >= 0; i--) {
                    var r = recs[i];
                    try {
                        if (r.type === 'attributes' && r.target) {
                            if (r.oldValue === null) r.target.removeAttribute(r.attributeName);
                            else r.target.setAttribute(r.attributeName, r.oldValue);
                        } else if (r.type === 'characterData' && r.target) {
                            r.target.nodeValue = r.oldValue;
                        } else if (r.type === 'childList' && r.target) {
                            for (var a = 0; a < r.addedNodes.length; a++) {
                                var added = r.addedNodes[a];
                                if (added && added.parentNode === r.target) {
                                    r.target.removeChild(added);
                                }
                            }
                            for (var m = r.removedNodes.length - 1; m >= 0; m--) {
                                var removed = r.removedNodes[m];
                                if (removed) {
                                    var ref = (r.nextSibling && r.nextSibling.parentNode === r.target) ? r.nextSibling : null;
                                    r.target.insertBefore(removed, ref);
                                }
                            }
                        }
                    } catch(e) {}
                }
                if (typeof snap.title === 'string') document.title = snap.title;
                window.scrollTo(snap.scrollX || 0, snap.scrollY || 0);
                return { ok: true, value: 'Undid: ' + (snap.cmd || 'last change') };
            } catch (err) {
                return { ok: false, value: String(err) };
            }
        """.trimIndent()
        val raw = evaluateJson(session, script) ?: return "⚠ Timed out or no active page"
        return runCatching {
            val obj = JSONObject(raw)
            val ok = obj.optBoolean("ok", true)
            val v = obj.optString("value", raw)
            if (ok) "↶ $v" else "✖ $v"
        }.getOrDefault("↶ $raw")
    }

    /** Extracts live cookies, localStorage, and sessionStorage from the focused page. */
    suspend fun inspectStorage(session: EngineSession): FlexStorageSnapshot {
        val script = """
            var cookies = (document.cookie || '').split(';').map(function(c){
                var idx = c.indexOf('=');
                if (idx < 0) return null;
                return [c.slice(0, idx).trim(), c.slice(idx + 1).trim().slice(0, 120)];
            }).filter(Boolean).slice(0, 40);
            var ls = [], ss = [];
            try {
                for (var i = 0; i < localStorage.length && i < 40; i++) {
                    var k = localStorage.key(i);
                    ls.push([k, String(localStorage.getItem(k)).slice(0, 120)]);
                }
            } catch(e) {}
            try {
                for (var j = 0; j < sessionStorage.length && j < 40; j++) {
                    var sk = sessionStorage.key(j);
                    ss.push([sk, String(sessionStorage.getItem(sk)).slice(0, 120)]);
                }
            } catch(e) {}
            return { cookies: cookies, ls: ls, ss: ss };
        """.trimIndent()
        val raw = evaluateJson(session, script) ?: return FlexStorageSnapshot()
        return runCatching {
            val obj = JSONObject(raw)
            fun pairs(name: String): List<Pair<String, String>> {
                val arr = obj.optJSONArray(name) ?: return emptyList()
                return buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val pair = arr.optJSONArray(i) ?: continue
                        add(pair.optString(0) to pair.optString(1))
                    }
                }
            }
            FlexStorageSnapshot(
                cookies = pairs("cookies"),
                localStorage = pairs("ls"),
                sessionStorage = pairs("ss"),
            )
        }.getOrDefault(FlexStorageSnapshot())
    }

    /**
     * Captures a full in-page Save State (DOM `head` + `body`, `document.title`, scroll position,
     * `localStorage`, and `sessionStorage`) inside `window.__canoverSaveStates` for instant Revert.
     */
    suspend fun captureSaveState(session: EngineSession, label: String): FlexDevToolsSaveState? {
        val stateId = "st_" + UUID.randomUUID().toString().replace("-", "").take(10)
        val idLit = JSONObject.quote(stateId)
        val labelLit = JSONObject.quote(label)
        val script = """
            window.__canoverSaveStates = window.__canoverSaveStates || {};
            var ls = {}, ss = {};
            try { for (var i = 0; i < localStorage.length; i++) { var k = localStorage.key(i); ls[k] = localStorage.getItem(k); } } catch(e) {}
            try { for (var j = 0; j < sessionStorage.length; j++) { var sk = sessionStorage.key(j); ss[sk] = sessionStorage.getItem(sk); } } catch(e) {}
            window.__canoverSaveStates[$idLit] = {
                id: $idLit,
                label: $labelLit,
                title: document.title || '',
                headHtml: document.head ? document.head.innerHTML : '',
                bodyHtml: document.body ? document.body.innerHTML : '',
                scrollX: window.scrollX || 0,
                scrollY: window.scrollY || 0,
                ls: ls,
                ss: ss
            };
            return {
                ok: true,
                id: $idLit,
                label: $labelLit,
                nodes: document.querySelectorAll('*').length
            };
        """.trimIndent()
        val raw = evaluateJson(session, script) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) return null
            FlexDevToolsSaveState(
                id = obj.optString("id", stateId),
                label = obj.optString("label", label),
                nodeCount = obj.optInt("nodes", 0),
            )
        }.getOrNull()
    }

    /**
     * Reverts the live page to a previously captured Save State (restoring full DOM, title,
     * scroll position, `localStorage`, and `sessionStorage`).
     */
    suspend fun revertToSaveState(session: EngineSession, stateId: String): Boolean {
        val idLit = JSONObject.quote(stateId)
        val script = """
            var store = window.__canoverSaveStates || {};
            var snap = store[$idLit];
            if (!snap) return { ok: false };
            if (document.head) document.head.innerHTML = snap.headHtml;
            if (document.body) document.body.innerHTML = snap.bodyHtml;
            document.title = snap.title || '';
            try {
                localStorage.clear();
                Object.keys(snap.ls || {}).forEach(function(k){ localStorage.setItem(k, snap.ls[k]); });
            } catch(e) {}
            try {
                sessionStorage.clear();
                Object.keys(snap.ss || {}).forEach(function(k){ sessionStorage.setItem(k, snap.ss[k]); });
            } catch(e) {}
            window.scrollTo(snap.scrollX || 0, snap.scrollY || 0);
            return { ok: true };
        """.trimIndent()
        val raw = evaluateJson(session, script) ?: return false
        return runCatching { JSONObject(raw).optBoolean("ok", false) }.getOrDefault(false)
    }
}
