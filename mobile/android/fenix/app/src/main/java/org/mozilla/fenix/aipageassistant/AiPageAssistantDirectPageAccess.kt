/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.aipageassistant

import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import mozilla.components.browser.state.state.TabSessionState
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.concept.engine.EngineSession
import org.json.JSONObject

/** Page access implemented with the selected tab's EngineSession and bounded javascript: evaluation. */
internal class AiPageAssistantDirectPageAccess(
    private val store: BrowserStore,
    private val allowInPrivateMode: () -> Boolean = { false },
) : AssistantPageAccess {
    private val documentIds = mutableMapOf<String, String>()

    override suspend fun inspect(owner: AssistantOwner): AssistantPageSnapshot {
        val tab = requireCurrentTab(owner)
        val session = tab.engineState.engineSession ?: throw AssistantRepositoryException("page_unavailable")
        val documentId = newRequestId()
        val expression = AiPageAssistantDirectScripts.inspect(documentId)
        val response = evaluate(session, expression)
        val payload = parseObject(response)
        val requestId = newRequestId()
        val snapshot = AiPageAssistantProtocol.parseSnapshot(
            AiPageAssistantProtocol.parseEnvelope(
                AiPageAssistantProtocol.envelope(requestId, "snapshot", payload),
            ),
        )
        if (snapshot.documentId != documentId || snapshot.origin != originOf(owner.url)) {
            throw AssistantRepositoryException("stale_page")
        }
        requireCurrentTab(owner)
        documentIds[owner.tabId] = documentId
        return snapshot
    }

    override suspend fun execute(
        owner: AssistantOwner,
        documentId: String,
        action: AssistantAction,
    ): String? {
        val tab = requireCurrentTab(owner)
        if (documentIds[owner.tabId] != documentId) throw AssistantRepositoryException("stale_page")
        val session = tab.engineState.engineSession ?: throw AssistantRepositoryException("page_unavailable")
        val result = parseObject(evaluate(session, AiPageAssistantDirectScripts.execute(documentId, action)))
        if (!result.optBoolean("ok")) throw AssistantRepositoryException(result.optString("error", "action_failed"))
        return result.optString("text").takeIf { action is AssistantAction.ExtractText }
    }

    override suspend fun reset(owner: AssistantOwner, documentId: String) {
        val tab = requireCurrentTab(owner)
        if (documentIds[owner.tabId] != documentId) throw AssistantRepositoryException("stale_page")
        val session = tab.engineState.engineSession ?: throw AssistantRepositoryException("page_unavailable")
        val result = parseObject(evaluate(session, AiPageAssistantDirectScripts.reset(documentId)))
        if (!result.optBoolean("ok")) throw AssistantRepositoryException("action_failed")
    }

    private suspend fun evaluate(session: EngineSession, expression: String): String {
        val requestId = newRequestId()
        val result = CompletableDeferred<String>()
        val bridge = AiPageAssistantDirectSession(session) { id, value ->
            if (id == requestId) result.complete(value)
        }
        try {
            withContext(Dispatchers.Main.immediate) { bridge.evaluate(requestId, expression) }
            return withTimeout(DIRECT_EVALUATION_TIMEOUT_MS) { result.await() }
        } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
            throw AssistantRepositoryException("page_timeout")
        } finally {
            bridge.close()
        }
    }

    private fun requireCurrentTab(owner: AssistantOwner): TabSessionState {
        if (!owner.isSupportedPage || store.state.selectedTabId != owner.tabId) {
            throw AssistantRepositoryException("stale_page")
        }
        if (owner.isPrivate && !allowInPrivateMode()) {
            throw AssistantRepositoryException("stale_page")
        }
        val tab = store.state.tabs.firstOrNull { it.id == owner.tabId }
            ?: throw AssistantRepositoryException("stale_page")
        if (tab.content.private != owner.isPrivate || tab.content.url != owner.url) {
            throw AssistantRepositoryException("stale_page")
        }
        return tab
    }

    private fun parseObject(value: String): JSONObject = try {
        JSONObject(value)
    } catch (_: Exception) {
        throw AssistantRepositoryException("invalid_page_response")
    }

    private fun originOf(value: String): String = runCatching {
        val uri = android.net.Uri.parse(value)
        val scheme = uri.scheme?.lowercase()
        val host = uri.host
        if (scheme !in setOf("http", "https") || host.isNullOrBlank()) {
            throw IllegalArgumentException("unsupported page")
        }
        val port = if (uri.port == -1 || (scheme == "https" && uri.port == 443) || (scheme == "http" && uri.port == 80)) {
            ""
        } else {
            ":${uri.port}"
        }
        "$scheme://${host.lowercase()}$port"
    }.getOrElse { throw AssistantRepositoryException("unsupported_page") }

    private fun newRequestId(): String = UUID.randomUUID().toString().replace('-', '_')

    private companion object {
        const val DIRECT_EVALUATION_TIMEOUT_MS = 8_000L
    }
}

/** JavaScript strings are assembled from trusted templates and JSON-quoted native arguments. */
internal object AiPageAssistantDirectScripts {
    fun inspect(documentId: String): String {
        val documentIdLiteral = JSONObject.quote(documentId)
        return """var d=$documentIdLiteral;
            var mapKey='__canoverAiMap_'+d;
            var map=[];
            var items=[];
            var candidates=document.querySelectorAll('a[href],button,input,textarea,select,[role=button],[role=link],[role=textbox],[role=searchbox]');
            var blocked=/(password|one.time|otp|verification|security code|credit.card|card number|cvv|cvc|payment)/i;
            for(var i=0;i<candidates.length && items.length<$MAX_PAGE_ELEMENTS;i++){
              var e=candidates[i];
              var s=getComputedStyle(e), r=e.getBoundingClientRect();
              if(!e.isConnected || e.disabled || e.inert || e.getAttribute('aria-disabled')==='true' || s.display==='none' || s.visibility==='hidden' || r.width<=0 || r.height<=0) continue;
              var type=(e.getAttribute('type')||'').toLowerCase();
              var label=(e.getAttribute('aria-label')||e.innerText||e.textContent||e.getAttribute('title')||e.getAttribute('placeholder')||'').trim().slice(0,160);
              var hint=(e.getAttribute('autocomplete')||'')+' '+(e.getAttribute('name')||'')+' '+label;
              if(!label || /^(password|file|hidden|image)$/i.test(type) || blocked.test(hint)) continue;
              var role=e.getAttribute('role')||({A:'link',BUTTON:'button',INPUT:((type==='search')?'searchbox':'textbox'),TEXTAREA:'textbox',SELECT:'combobox'})[e.tagName]||'button';
              var id='e'+items.length; map.push(e);
              items.push({id:id,role:role,label:label,type:type||null,placeholder:e.getAttribute('placeholder'),submitLike:type==='submit'||type==='image'||(e.tagName==='BUTTON'&&(e.type||'').toLowerCase()==='submit')});
            }
            window[mapKey]=map;
            return {documentId:d,origin:location.origin,title:(document.title||'').slice(0,256),text:((document.body&&document.body.innerText)||'').slice(0,$MAX_PAGE_TEXT_CHARS),elements:items};""".trimIndent()
    }

    fun execute(documentId: String, action: AssistantAction): String {
        val properties = JSONObject().put("documentId", documentId)
        when (action) {
            is AssistantAction.Click -> properties.put("elementId", action.elementId)
            is AssistantAction.FillInput -> properties.put("elementId", action.elementId).put("value", action.value)
            is AssistantAction.InjectCss -> properties.put("css", action.css)
            is AssistantAction.RemoveElement -> properties.put("elementId", action.elementId)
            is AssistantAction.ExtractText -> properties.put("elementId", action.elementId)
            is AssistantAction.OpenUrl -> throw AssistantRepositoryException("native_action_required")
        }
        val payload = JSONObject.quote(properties.toString())
        val actionType = JSONObject.quote(action.typeName())
        return """var p=JSON.parse($payload), type=$actionType;
            var map=window['__canoverAiMap_'+p.documentId];
            var match=/^e([0-9]{1,3})$/.exec(p.elementId||'');
            var e=match&&map?map[Number(match[1])]:null;
            var visible=function(n){if(!n||!n.isConnected||n.disabled||n.inert||n.getAttribute('aria-disabled')==='true')return false;var s=getComputedStyle(n),r=n.getBoundingClientRect();return s.display!=='none'&&s.visibility!=='hidden'&&r.width>0&&r.height>0;};
            if(type!=='injectCss' && (!e||!visible(e))) return {ok:false,error:'stale_element'};
            if(type==='click'){e.click();return {ok:true};}
            if(type==='fillInput'){
              var inputType=(e.getAttribute('type')||'text').toLowerCase();
              var label=(e.getAttribute('aria-label')||e.getAttribute('name')||e.getAttribute('placeholder')||'')+' '+(e.getAttribute('autocomplete')||'');
              if(!/^(text|search|url|tel|email|number)$/.test(inputType)||e.readOnly||/(password|one.time|otp|verification|security code|credit.card|card number|cvv|cvc|payment)/i.test(label))return {ok:false,error:'unsafe_input'};
              e.value=p.value; e.dispatchEvent(new Event('input',{bubbles:true})); e.dispatchEvent(new Event('change',{bubbles:true})); return {ok:true};
            }
            if(type==='injectCss'){
              var stylesKey='__canoverAiStyles_'+p.documentId, styles=window[stylesKey]||(window[stylesKey]=[]), style=document.createElement('style');
              style.textContent=p.css; (document.head||document.documentElement).appendChild(style); styles.push(style); return {ok:true};
            }
            if(type==='removeElement'){
              var undoKey='__canoverAiUndo_'+p.documentId, undo=window[undoKey]||(window[undoKey]=[]);
              undo.push({node:e,parent:e.parentNode,next:e.nextSibling}); e.remove(); return {ok:true};
            }
            if(type==='extractText')return {ok:true,text:(e.innerText||e.textContent||'').slice(0,$MAX_PAGE_TEXT_CHARS)};
            return {ok:false,error:'unsupported_action'};""".trimIndent()
    }

    fun reset(documentId: String): String {
        val documentIdLiteral = JSONObject.quote(documentId)
        return """var d=$documentIdLiteral, styles=window['__canoverAiStyles_'+d]||[], undo=window['__canoverAiUndo_'+d]||[];
            styles.forEach(function(s){if(s&&s.parentNode)s.parentNode.removeChild(s);});
            for(var i=undo.length-1;i>=0;i--){var x=undo[i];if(x.parent&&x.parent.isConnected)x.parent.insertBefore(x.node,x.next&&x.next.parentNode===x.parent?x.next:null);}
            window['__canoverAiStyles_'+d]=[];window['__canoverAiUndo_'+d]=[];return {ok:true};""".trimIndent()
    }

    private fun AssistantAction.typeName(): String = when (this) {
        is AssistantAction.Click -> "click"
        is AssistantAction.FillInput -> "fillInput"
        is AssistantAction.InjectCss -> "injectCss"
        is AssistantAction.RemoveElement -> "removeElement"
        is AssistantAction.ExtractText -> "extractText"
        is AssistantAction.OpenUrl -> "openUrl"
    }
}
