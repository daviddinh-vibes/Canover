/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.devtools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Tabs available in Canover Flex Website DevTools. */
enum class FlexDevToolsTab { ELEMENTS, KONSOLE, STORAGE }

private enum class FlexElementsSubTab { STYLES, COMPUTED, HTML }

// Crisp desktop DevTools palette (Chrome / Firefox DevTools dark inspector style)
private val DtBg = Color(0xFF1E1F22)
private val DtSurface = Color(0xFF26282E)
private val DtHeaderBg = Color(0xFF2B2D30)
private val DtBorder = Color(0xFF393B40)
private val DtSelectionBg = Color(0xFF214283)
private val DtTextPrimary = Color(0xFFDFE1E5)
private val DtTextMuted = Color(0xFF8C93A0)
private val DtTagColor = Color(0xFF7DD3FC)
private val DtAttrNameColor = Color(0xFFFDBA74)
private val DtAttrValColor = Color(0xFF86EFAC)
private val DtPunctColor = Color(0xFF94A3B8)
private val DtCssPropColor = Color(0xFF93C5FD)
private val DtCssValColor = Color(0xFFFDE68A)
private val DtAccent = Color(0xFF60A5FA)

/**
 * Desktop-grade docked bottom Website DevTools for Canover Flex:
 * - **Elements**: collapsible, syntax-highlighted DOM tree (`▼`/`▶`, closing tags, `== $0`),
 *   ancestor breadcrumb trail, side-by-side **Styles** (live `element.style` editor, matched CSS
 *   rules, interactive visual CSS Box Model), **Computed** styles table with color swatches,
 *   and **HTML** (`outerHTML` editor, Scroll into view, Delete node).
 * - **Konsole**: live JavaScript evaluator supporting `$0` for the selected element.
 * - **Storage**: live `localStorage`, `sessionStorage`, and `document.cookie` inspector + clear.
 */
@Suppress("LongParameterList")
@Composable
fun FlexDevToolsDialog(
    pageTitle: String,
    pageUrl: String,
    isDesktopMode: Boolean,
    consoleHistory: List<String>,
    domNodes: List<FlexDomNode> = emptyList(),
    selectedElement: FlexElementDetails? = null,
    isLoadingDom: Boolean = false,
    storageSnapshot: FlexStorageSnapshot = FlexStorageSnapshot(),
    onRefreshDom: (selectorFilter: String) -> Unit = {},
    onSelectDomNode: (selector: String) -> Unit = {},
    onApplyOuterHtml: (selector: String, newHtml: String) -> Unit = { _, _ -> },
    onDeleteDomNode: (selector: String) -> Unit = {},
    onSetInlineStyle: (selector: String, property: String, value: String) -> Unit = { _, _, _ -> },
    onScrollIntoView: (selector: String) -> Unit = {},
    onRefreshStorage: () -> Unit = {},
    onClearStorage: () -> Unit = {},
    saveStates: List<FlexDevToolsSaveState> = emptyList(),
    saveStateStatus: String = "",
    onSaveState: () -> Unit = {},
    onRevertState: (stateId: String) -> Unit = {},
    onRunJavascript: (code: String) -> Unit,
    onClearConsole: () -> Unit,
    onDismiss: () -> Unit,
) {
    var activeTab by remember { mutableStateOf(FlexDevToolsTab.ELEMENTS) }
    var activeSubTab by remember { mutableStateOf(FlexElementsSubTab.STYLES) }
    var jsInput by remember { mutableStateOf("") }
    var domFilter by remember { mutableStateOf("") }
    var computedFilter by remember { mutableStateOf("") }
    var newCssProp by remember { mutableStateOf("") }
    var newCssVal by remember { mutableStateOf("") }
    var selectedSaveStateId by remember(saveStates) { mutableStateOf(saveStates.lastOrNull()?.id) }
    var editableHtml by remember(selectedElement?.selector, selectedElement?.outerHtml) {
        mutableStateOf(selectedElement?.outerHtml.orEmpty())
    }

    // Track expanded/collapsed DOM nodes (expand everything in <body> by default; only collapse <head>/<svg>/<script>/<style>)
    val collapsedMap = remember { mutableStateMapOf<String, Boolean>() }
    LaunchedEffect(domNodes) {
        domNodes.forEach { node ->
            if (node.selector.isNotBlank() && !collapsedMap.containsKey(node.selector)) {
                collapsedMap[node.selector] = node.tag in setOf("head", "script", "style", "svg")
            }
        }
    }

    LaunchedEffect(activeTab) {
        when (activeTab) {
            FlexDevToolsTab.ELEMENTS -> onRefreshDom(domFilter)
            FlexDevToolsTab.STORAGE -> onRefreshStorage()
            FlexDevToolsTab.KONSOLE -> Unit
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = true,
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                color = DtBg,
                contentColor = DtTextPrimary,
                shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
                border = BorderStroke(1.dp, DtBorder),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.65f)
                    .heightIn(min = 360.dp)
                    .testTag("flex_devtools_dialog"),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Desktop DevTools top tab bar
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DtHeaderBg)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        DevToolsTabChip(
                            label = "Elements",
                            selected = activeTab == FlexDevToolsTab.ELEMENTS,
                            tag = "flex_devtools_tab_elements",
                            onClick = { activeTab = FlexDevToolsTab.ELEMENTS },
                        )
                        DevToolsTabChip(
                            label = "Konsole",
                            selected = activeTab == FlexDevToolsTab.KONSOLE,
                            tag = "flex_devtools_tab_konsole",
                            onClick = { activeTab = FlexDevToolsTab.KONSOLE },
                        )
                        DevToolsTabChip(
                            label = "Storage",
                            selected = activeTab == FlexDevToolsTab.STORAGE,
                            tag = "flex_devtools_tab_storage",
                            onClick = { activeTab = FlexDevToolsTab.STORAGE },
                        )
                        Spacer(modifier = Modifier.weight(1f))

                        // Save state / Revert compact controls
                        DevToolsActionChip(
                            label = "Save",
                            tag = "flex_devtools_save_state",
                            onClick = onSaveState,
                        )
                        if (saveStates.isNotEmpty()) {
                            DevToolsActionChip(
                                label = "Revert (${saveStates.size})",
                                tag = "flex_devtools_revert_state",
                                onClick = { selectedSaveStateId?.let(onRevertState) },
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(role = Role.Button, onClick = onDismiss)
                                .testTag("flex_devtools_close"),
                        ) {
                            Text("✕", color = DtTextMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    HorizontalDivider(color = DtBorder)

                    if (saveStateStatus.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(DtSurface)
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = saveStateStatus,
                                color = DtAccent,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.testTag("flex_devtools_save_state_status"),
                            )
                            saveStates.forEach { st ->
                                val isChosen = st.id == selectedSaveStateId
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isChosen) DtSelectionBg else DtHeaderBg)
                                        .clickable(role = Role.Button) { selectedSaveStateId = st.id }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                        .testTag("flex_devtools_state_chip_${st.id}"),
                                ) {
                                    Text(
                                        text = "${st.label} (${st.nodeCount})",
                                        color = DtTextPrimary,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = DtBorder)
                    }

                    when (activeTab) {
                        FlexDevToolsTab.ELEMENTS -> {
                            ElementsDesktopView(
                                pageTitle = pageTitle,
                                pageUrl = pageUrl,
                                isDesktopMode = isDesktopMode,
                                domNodes = domNodes,
                                collapsedMap = collapsedMap,
                                domFilter = domFilter,
                                onDomFilterChange = { domFilter = it },
                                isLoadingDom = isLoadingDom,
                                selectedElement = selectedElement,
                                activeSubTab = activeSubTab,
                                onSelectSubTab = { activeSubTab = it },
                                computedFilter = computedFilter,
                                onComputedFilterChange = { computedFilter = it },
                                newCssProp = newCssProp,
                                onNewCssPropChange = { newCssProp = it },
                                newCssVal = newCssVal,
                                onNewCssValChange = { newCssVal = it },
                                editableHtml = editableHtml,
                                onEditableHtmlChange = { editableHtml = it },
                                onRefreshDom = onRefreshDom,
                                onSelectDomNode = onSelectDomNode,
                                onSetInlineStyle = onSetInlineStyle,
                                onApplyOuterHtml = onApplyOuterHtml,
                                onScrollIntoView = onScrollIntoView,
                                onDeleteDomNode = onDeleteDomNode,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        FlexDevToolsTab.KONSOLE -> {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(10.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = DtSurface,
                                    border = BorderStroke(1.dp, DtBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .padding(10.dp)
                                            .verticalScroll(rememberScrollState()),
                                    ) {
                                        if (consoleHistory.isEmpty()) {
                                            Text(
                                                text = "// Konsole ready for ${pageUrl.ifBlank { "active page" }} (tip: use \$0 for the selected element)",
                                                fontSize = 12.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = DtTextMuted,
                                            )
                                        } else {
                                            consoleHistory.forEach { entry ->
                                                Text(
                                                    text = entry,
                                                    fontSize = 12.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = when {
                                                        entry.startsWith("✖") -> Color(0xFFF87171)
                                                        entry.startsWith(">") -> DtTagColor
                                                        else -> DtTextPrimary
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    OutlinedTextField(
                                        value = jsInput,
                                        onValueChange = { jsInput = it },
                                        placeholder = { Text("Run JS or type 'undo'…", color = DtTextMuted, fontSize = 12.sp) },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("flex_konsole_input"),
                                    )
                                    Button(
                                        enabled = jsInput.isNotBlank(),
                                        onClick = {
                                            onRunJavascript(jsInput.trim())
                                            jsInput = ""
                                        },
                                        modifier = Modifier.testTag("flex_konsole_run"),
                                    ) { Text("Run") }
                                    OutlinedButton(
                                        onClick = { onRunJavascript("undo") },
                                        modifier = Modifier.testTag("flex_konsole_undo"),
                                    ) { Text("Undo", color = DtTextPrimary) }
                                    TextButton(onClick = onClearConsole) { Text("Clear", color = DtTextMuted) }
                                }
                            }
                        }

                        FlexDevToolsTab.STORAGE -> {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(10.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = DtSurface,
                                    border = BorderStroke(1.dp, DtBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .testTag("flex_devtools_storage_list"),
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .padding(10.dp)
                                            .verticalScroll(rememberScrollState()),
                                    ) {
                                        Text("localStorage (${storageSnapshot.localStorage.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = DtAccent)
                                        if (storageSnapshot.localStorage.isEmpty()) {
                                            Text("(empty)", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = DtTextMuted)
                                        } else {
                                            storageSnapshot.localStorage.forEach { (k, v) ->
                                                Text("$k = $v", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = DtTextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        HorizontalDivider(color = DtBorder)
                                        Text("sessionStorage (${storageSnapshot.sessionStorage.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = DtAccent)
                                        if (storageSnapshot.sessionStorage.isEmpty()) {
                                            Text("(empty)", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = DtTextMuted)
                                        } else {
                                            storageSnapshot.sessionStorage.forEach { (k, v) ->
                                                Text("$k = $v", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = DtTextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        HorizontalDivider(color = DtBorder)
                                        Text("Cookies (${storageSnapshot.cookies.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = DtAccent)
                                        if (storageSnapshot.cookies.isEmpty()) {
                                            Text("(none)", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = DtTextMuted)
                                        } else {
                                            storageSnapshot.cookies.forEach { (k, v) ->
                                                Text("$k = $v", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = DtTextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = onRefreshStorage) { Text("Refresh", color = DtTextPrimary) }
                                    OutlinedButton(onClick = onClearStorage) {
                                        Text("Clear storage", color = Color(0xFFF87171))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class VisibleTreeRow(
    val node: FlexDomNode?,
    val closingTag: String? = null,
    val depth: Int,
    val originalIndex: Int,
)

/** Builds the visible desktop DOM tree rows honoring collapsed ancestors and inserting closing tags. */
private fun buildVisibleDomRows(
    nodes: List<FlexDomNode>,
    collapsedMap: Map<String, Boolean>,
    isFiltered: Boolean,
): List<VisibleTreeRow> {
    if (isFiltered) {
        return nodes.mapIndexed { idx, n -> VisibleTreeRow(node = n, depth = 0, originalIndex = idx) }
    }
    val rows = mutableListOf<VisibleTreeRow>()
    // Stack of (depth, tag) for open expanded elements so we emit matching </tag> lines
    val openStack = ArrayDeque<Pair<Int, String>>()
    var skipDepthAbove: Int? = null

    nodes.forEachIndexed { idx, node ->
        val skipDepth = skipDepthAbove
        if (skipDepth != null) {
            if (node.depth > skipDepth) {
                return@forEachIndexed
            } else {
                skipDepthAbove = null
            }
        }

        // Close any previously expanded tags at depth >= node.depth
        while (openStack.isNotEmpty() && openStack.last().first >= node.depth) {
            val (d, t) = openStack.removeLast()
            rows.add(VisibleTreeRow(node = null, closingTag = t, depth = d, originalIndex = -1))
        }

        rows.add(VisibleTreeRow(node = node, depth = node.depth, originalIndex = idx))

        val isCollapsed = collapsedMap[node.selector] == true
        if (node.childCount > 0) {
            if (isCollapsed) {
                skipDepthAbove = node.depth
            } else {
                openStack.addLast(node.depth to node.tag)
            }
        }
    }

    while (openStack.isNotEmpty()) {
        val (d, t) = openStack.removeLast()
        rows.add(VisibleTreeRow(node = null, closingTag = t, depth = d, originalIndex = -1))
    }
    return rows
}

@Suppress("LongParameterList")
@Composable
private fun ElementsDesktopView(
    pageTitle: String,
    pageUrl: String,
    isDesktopMode: Boolean,
    domNodes: List<FlexDomNode>,
    collapsedMap: MutableMap<String, Boolean>,
    domFilter: String,
    onDomFilterChange: (String) -> Unit,
    isLoadingDom: Boolean,
    selectedElement: FlexElementDetails?,
    activeSubTab: FlexElementsSubTab,
    onSelectSubTab: (FlexElementsSubTab) -> Unit,
    computedFilter: String,
    onComputedFilterChange: (String) -> Unit,
    newCssProp: String,
    onNewCssPropChange: (String) -> Unit,
    newCssVal: String,
    onNewCssValChange: (String) -> Unit,
    editableHtml: String,
    onEditableHtmlChange: (String) -> Unit,
    onRefreshDom: (String) -> Unit,
    onSelectDomNode: (String) -> Unit,
    onSetInlineStyle: (String, String, String) -> Unit,
    onApplyOuterHtml: (String, String) -> Unit,
    onScrollIntoView: (String) -> Unit,
    onDeleteDomNode: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isFullTreeFilter = domFilter.trim().lowercase() in setOf("", "root", "dom", "*", "all")
    val visibleRows = remember(domNodes, collapsedMap.toMap(), isFullTreeFilter) {
        buildVisibleDomRows(domNodes, collapsedMap, isFiltered = !isFullTreeFilter)
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val sideBySide = maxWidth >= 580.dp

        val treePane: @Composable (Modifier) -> Unit = { paneMod ->
            Column(modifier = paneMod) {
                // Compact desktop DevTools filter / search bar (30dp tall)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DtSurface)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(DtBg)
                            .border(1.dp, DtBorder, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp),
                    ) {
                        if (domFilter.isEmpty()) {
                            Text(
                                text = "Filter (empty / root / dom = all)…",
                                color = DtTextMuted,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                            )
                        }
                        BasicTextField(
                            value = domFilter,
                            onValueChange = onDomFilterChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                color = DtTextPrimary,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                            ),
                            cursorBrush = SolidColor(DtAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("flex_devtools_dom_filter"),
                        )
                    }
                    DevToolsActionChip(
                        label = "↻ Inspect",
                        tag = "flex_devtools_dom_refresh",
                        onClick = { onRefreshDom(domFilter) },
                    )
                }
                HorizontalDivider(color = DtBorder)

                // Collapsible, syntax-highlighted DOM tree
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("flex_devtools_dom_tree"),
                ) {
                    when {
                        isLoadingDom -> {
                            Text(
                                text = "Inspecting live DOM…",
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                color = DtTextMuted,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                        visibleRows.isEmpty() -> {
                            Text(
                                text = if (pageUrl.isBlank() || pageUrl == "about:blank") {
                                    "Open a webpage to inspect its live DOM tree."
                                } else {
                                    "No matching DOM elements. Tap Inspect to reload."
                                },
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                color = DtTextMuted,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                        else -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .horizontalScroll(rememberScrollState())
                                    .padding(vertical = 4.dp),
                            ) {
                                visibleRows.forEachIndexed { rowIdx, row ->
                                    val indentDp = (row.depth.coerceAtMost(12) * 14).dp
                                    if (row.closingTag != null) {
                                        Row(
                                            modifier = Modifier
                                                .padding(start = indentDp + 22.dp, top = 1.dp, bottom = 1.dp, end = 8.dp),
                                        ) {
                                            Text(
                                                text = buildAnnotatedString {
                                                    withStyle(SpanStyle(color = DtPunctColor)) { append("</") }
                                                    withStyle(SpanStyle(color = DtTagColor)) { append(row.closingTag) }
                                                    withStyle(SpanStyle(color = DtPunctColor)) { append(">") }
                                                },
                                                fontSize = 11.5.sp,
                                                fontFamily = FontFamily.Monospace,
                                                maxLines = 1,
                                            )
                                        }
                                    } else if (row.node != null) {
                                        val node = row.node
                                        val isSelected = selectedElement?.selector == node.selector && node.selector.isNotBlank()
                                        val isCollapsed = collapsedMap[node.selector] == true
                                        val hasKids = node.childCount > 0 && isFullTreeFilter

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .background(if (isSelected) DtSelectionBg else Color.Transparent)
                                                .padding(start = indentDp + 4.dp, top = 2.dp, bottom = 2.dp, end = 8.dp),
                                        ) {
                                            // Disclosure triangle (▼ / ▶)
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .then(
                                                        if (hasKids) {
                                                            Modifier.clickable(role = Role.Button) {
                                                                collapsedMap[node.selector] = !isCollapsed
                                                            }
                                                        } else {
                                                            Modifier
                                                        },
                                                    ),
                                            ) {
                                                if (hasKids) {
                                                    Text(
                                                        text = if (isCollapsed) "▶" else "▼",
                                                        fontSize = 9.sp,
                                                        color = DtTextMuted,
                                                    )
                                                }
                                            }

                                            // Syntax-highlighted HTML opening tag (clickable to select)
                                            val htmlLine = buildAnnotatedString {
                                                withStyle(SpanStyle(color = DtPunctColor)) { append("<") }
                                                withStyle(SpanStyle(color = DtTagColor, fontWeight = FontWeight.Medium)) { append(node.tag) }
                                                if (node.attributes.isNotEmpty()) {
                                                    node.attributes.forEach { (k, v) ->
                                                        append(" ")
                                                        withStyle(SpanStyle(color = DtAttrNameColor)) { append(k) }
                                                        withStyle(SpanStyle(color = DtPunctColor)) { append("=\"") }
                                                        withStyle(SpanStyle(color = DtAttrValColor)) { append(v) }
                                                        withStyle(SpanStyle(color = DtPunctColor)) { append("\"") }
                                                    }
                                                } else {
                                                    if (node.idAttr.isNotBlank()) {
                                                        append(" ")
                                                        withStyle(SpanStyle(color = DtAttrNameColor)) { append("id") }
                                                        withStyle(SpanStyle(color = DtPunctColor)) { append("=\"") }
                                                        withStyle(SpanStyle(color = DtAttrValColor)) { append(node.idAttr) }
                                                        withStyle(SpanStyle(color = DtPunctColor)) { append("\"") }
                                                    }
                                                    if (node.classes.isNotBlank()) {
                                                        append(" ")
                                                        withStyle(SpanStyle(color = DtAttrNameColor)) { append("class") }
                                                        withStyle(SpanStyle(color = DtPunctColor)) { append("=\"") }
                                                        withStyle(SpanStyle(color = DtAttrValColor)) { append(node.classes.replace('.', ' ')) }
                                                        withStyle(SpanStyle(color = DtPunctColor)) { append("\"") }
                                                    }
                                                }
                                                withStyle(SpanStyle(color = DtPunctColor)) { append(">") }

                                                if (node.childCount == 0 || isCollapsed) {
                                                    if (node.textPreview.isNotBlank()) {
                                                        withStyle(SpanStyle(color = DtTextPrimary)) { append(node.textPreview) }
                                                    } else if (isCollapsed && node.childCount > 0) {
                                                        withStyle(SpanStyle(color = DtTextMuted)) { append("…") }
                                                    }
                                                    withStyle(SpanStyle(color = DtPunctColor)) { append("</") }
                                                    withStyle(SpanStyle(color = DtTagColor)) { append(node.tag) }
                                                    withStyle(SpanStyle(color = DtPunctColor)) { append(">") }
                                                }

                                                if (isSelected) {
                                                    withStyle(SpanStyle(color = DtTextMuted, fontWeight = FontWeight.Normal)) {
                                                        append("  == \$0")
                                                    }
                                                }
                                            }
                                            Text(
                                                text = htmlLine,
                                                fontSize = 11.5.sp,
                                                fontFamily = FontFamily.Monospace,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .testTag("flex_dom_node_${if (row.originalIndex >= 0) row.originalIndex else rowIdx}")
                                                    .clickable(role = Role.Button) {
                                                        if (node.selector.isNotBlank()) {
                                                            onSelectDomNode(node.selector)
                                                        }
                                                    }
                                                    .padding(vertical = 2.dp, horizontal = 2.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Desktop DOM breadcrumb bar (html › body › main › h1)
                HorizontalDivider(color = DtBorder)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DtHeaderBg)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    val crumbs = selectedElement?.breadcrumbs.orEmpty()
                    if (crumbs.isEmpty()) {
                        Text(
                            text = "${pageTitle.ifBlank { pageUrl.ifBlank { "about:blank" } }} • Desktop UA: ${if (isDesktopMode) "ON" else "OFF"}",
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = DtTextMuted,
                            maxLines = 1,
                        )
                    } else {
                        crumbs.forEachIndexed { idx, (label, sel) ->
                            val isLast = idx == crumbs.lastIndex
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (isLast) FontWeight.Bold else FontWeight.Normal,
                                color = if (isLast) DtAccent else DtTextPrimary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable(role = Role.Button) { onSelectDomNode(sel) }
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                            if (!isLast) {
                                Text("›", fontSize = 11.sp, color = DtTextMuted)
                            }
                        }
                    }
                }
            }
        }

        val inspectorPane: @Composable (Modifier) -> Unit = { paneMod ->
            Column(
                modifier = paneMod
                    .background(DtBg)
                    .testTag("flex_devtools_element_details"),
            ) {
                // Styles | Computed | HTML sub-tabs
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DtHeaderBg)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    DevToolsTabChip(
                        label = "Styles",
                        selected = activeSubTab == FlexElementsSubTab.STYLES,
                        tag = "flex_devtools_subtab_styles",
                        onClick = { onSelectSubTab(FlexElementsSubTab.STYLES) },
                    )
                    DevToolsTabChip(
                        label = "Computed",
                        selected = activeSubTab == FlexElementsSubTab.COMPUTED,
                        tag = "flex_devtools_subtab_computed",
                        onClick = { onSelectSubTab(FlexElementsSubTab.COMPUTED) },
                    )
                    DevToolsTabChip(
                        label = "HTML",
                        selected = activeSubTab == FlexElementsSubTab.HTML,
                        tag = "flex_devtools_subtab_html",
                        onClick = { onSelectSubTab(FlexElementsSubTab.HTML) },
                    )
                }
                HorizontalDivider(color = DtBorder)

                val details = selectedElement
                if (details == null) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                    ) {
                        Text(
                            text = "Select an element in the DOM tree to inspect Styles, Box Model, Computed CSS, and HTML.",
                            fontSize = 11.5.sp,
                            color = DtTextMuted,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(8.dp),
                    ) {
                        when (activeSubTab) {
                            FlexElementsSubTab.STYLES -> {
                                // element.style { ... } live editor
                                Surface(
                                    color = DtSurface,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, DtBorder),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(8.dp),
                                    ) {
                                        Text(
                                            text = "element.style {",
                                            fontSize = 11.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = DtTextMuted,
                                        )
                                        details.inlineStyles.forEach { (prop, value) ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 12.dp),
                                            ) {
                                                Text(
                                                    text = buildAnnotatedString {
                                                        withStyle(SpanStyle(color = DtCssPropColor)) { append(prop) }
                                                        withStyle(SpanStyle(color = DtPunctColor)) { append(": ") }
                                                        withStyle(SpanStyle(color = DtCssValColor)) { append(value) }
                                                        withStyle(SpanStyle(color = DtPunctColor)) { append(";") }
                                                    },
                                                    fontSize = 11.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Text(
                                                    text = "×",
                                                    color = Color(0xFFF87171),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .clickable(role = Role.Button) {
                                                            onSetInlineStyle(details.selector, prop, "")
                                                        }
                                                        .padding(horizontal = 4.dp),
                                                )
                                            }
                                        }
                                        // Quick-add live CSS declaration
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 2.dp),
                                        ) {
                                            OutlinedTextField(
                                                value = newCssProp,
                                                onValueChange = onNewCssPropChange,
                                                placeholder = { Text("property", fontSize = 10.sp, color = DtTextMuted) },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f),
                                            )
                                            OutlinedTextField(
                                                value = newCssVal,
                                                onValueChange = onNewCssValChange,
                                                placeholder = { Text("value", fontSize = 10.sp, color = DtTextMuted) },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f),
                                            )
                                            DevToolsActionChip(
                                                label = "+ Set",
                                                tag = "flex_devtools_add_css",
                                                onClick = {
                                                    if (newCssProp.isNotBlank() && newCssVal.isNotBlank()) {
                                                        onSetInlineStyle(details.selector, newCssProp, newCssVal)
                                                        newCssProp.let { onNewCssPropChange("") }
                                                        newCssVal.let { onNewCssValChange("") }
                                                    }
                                                },
                                            )
                                        }
                                        Text(
                                            text = "}",
                                            fontSize = 11.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = DtTextMuted,
                                        )
                                    }
                                }

                                // Visual Desktop CSS Box Model Diagram
                                DesktopBoxModelDiagram(box = details.boxModel)

                                // Matched stylesheet rules
                                details.matchedRules.forEach { rule ->
                                    Surface(
                                        color = DtSurface,
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(1.dp, DtBorder),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                            modifier = Modifier.padding(8.dp),
                                        ) {
                                            Text(
                                                text = "${rule.selector} {",
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = DtAttrNameColor,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            rule.declarations.forEach { (p, v) ->
                                                Text(
                                                    text = buildAnnotatedString {
                                                        append("  ")
                                                        withStyle(SpanStyle(color = DtCssPropColor)) { append(p) }
                                                        withStyle(SpanStyle(color = DtPunctColor)) { append(": ") }
                                                        withStyle(SpanStyle(color = DtCssValColor)) { append(v) }
                                                        withStyle(SpanStyle(color = DtPunctColor)) { append(";") }
                                                    },
                                                    fontSize = 10.5.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Text("}", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = DtTextMuted)
                                        }
                                    }
                                }
                            }

                            FlexElementsSubTab.COMPUTED -> {
                                DesktopBoxModelDiagram(box = details.boxModel)
                                OutlinedTextField(
                                    value = computedFilter,
                                    onValueChange = onComputedFilterChange,
                                    placeholder = { Text("Filter computed styles…", fontSize = 11.sp, color = DtTextMuted) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                val filtered = details.computedStyles.entries.filter { (k, v) ->
                                    v.isNotBlank() && (
                                        computedFilter.isBlank() ||
                                            k.contains(computedFilter, ignoreCase = true) ||
                                            v.contains(computedFilter, ignoreCase = true)
                                        )
                                }
                                filtered.forEach { (k, v) ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = k,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = DtCssPropColor,
                                            modifier = Modifier.weight(0.45f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val swatch = parseCssRgbColor(v)
                                        if (swatch != null) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .background(swatch)
                                                    .border(0.75.dp, DtBorder),
                                            )
                                        }
                                        Text(
                                            text = v,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = DtCssValColor,
                                            modifier = Modifier.weight(0.55f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    HorizontalDivider(color = DtBorder.copy(alpha = 0.4f))
                                }
                            }

                            FlexElementsSubTab.HTML -> {
                                Text(
                                    text = "${details.selector}  •  ${details.boxSummary}",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = DtAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                OutlinedTextField(
                                    value = editableHtml,
                                    onValueChange = onEditableHtmlChange,
                                    label = { Text("Edit as HTML (outerHTML)", fontSize = 11.sp) },
                                    maxLines = 6,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("flex_devtools_html_editor"),
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    DevToolsActionChip(
                                        label = "Apply HTML",
                                        tag = "flex_devtools_apply_html",
                                        onClick = {
                                            if (editableHtml.isNotBlank()) {
                                                onApplyOuterHtml(details.selector, editableHtml)
                                            }
                                        },
                                    )
                                    DevToolsActionChip(
                                        label = "Scroll",
                                        tag = "flex_devtools_scroll_node",
                                        onClick = { onScrollIntoView(details.selector) },
                                    )
                                    DevToolsActionChip(
                                        label = "Delete",
                                        tag = "flex_devtools_delete_node",
                                        onClick = { onDeleteDomNode(details.selector) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (sideBySide) {
            Row(modifier = Modifier.fillMaxSize()) {
                treePane(Modifier.weight(0.58f).fillMaxHeight())
                VerticalDivider(color = DtBorder)
                inspectorPane(Modifier.weight(0.42f).fillMaxHeight())
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                treePane(Modifier.weight(0.54f).fillMaxWidth())
                HorizontalDivider(color = DtBorder)
                inspectorPane(Modifier.weight(0.46f).fillMaxWidth())
            }
        }
    }
}

/** Visual nested CSS Box Model diagram matching desktop Chrome/Firefox DevTools. */
@Composable
private fun DesktopBoxModelDiagram(box: FlexBoxModel) {
    val marginColor = Color(0xFF92400E).copy(alpha = 0.72f)
    val borderColor = Color(0xFF854D0E).copy(alpha = 0.78f)
    val paddingColor = Color(0xFF166534).copy(alpha = 0.78f)
    val contentColor = Color(0xFF1D4ED8).copy(alpha = 0.85f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(marginColor)
            .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(4.dp),
    ) {
        Text("margin", fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, color = Color(0xFFFDE68A), modifier = Modifier.align(Alignment.TopStart))
        Text(box.marginTop, fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = Color.White, modifier = Modifier.align(Alignment.TopCenter))
        Text(box.marginBottom, fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = Color.White, modifier = Modifier.align(Alignment.BottomCenter))
        Text(box.marginLeft, fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = Color.White, modifier = Modifier.align(Alignment.CenterStart))
        Text(box.marginRight, fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = Color.White, modifier = Modifier.align(Alignment.CenterEnd))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(borderColor)
                .border(1.dp, Color(0xFFEAB308).copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                .padding(4.dp),
        ) {
            Text("border", fontSize = 8.sp, fontFamily = FontFamily.Monospace, color = Color(0xFFFEF08A), modifier = Modifier.align(Alignment.TopStart))
            Text(box.borderTop, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, color = Color.White, modifier = Modifier.align(Alignment.TopCenter))
            Text(box.borderBottom, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, color = Color.White, modifier = Modifier.align(Alignment.BottomCenter))
            Text(box.borderLeft, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, color = Color.White, modifier = Modifier.align(Alignment.CenterStart))
            Text(box.borderRight, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, color = Color.White, modifier = Modifier.align(Alignment.CenterEnd))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(paddingColor)
                    .border(1.dp, Color(0xFF22C55E).copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                    .padding(4.dp),
            ) {
                Text("padding", fontSize = 8.sp, fontFamily = FontFamily.Monospace, color = Color(0xFFBBF7D0), modifier = Modifier.align(Alignment.TopStart))
                Text(box.paddingTop, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, color = Color.White, modifier = Modifier.align(Alignment.TopCenter))
                Text(box.paddingBottom, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, color = Color.White, modifier = Modifier.align(Alignment.BottomCenter))
                Text(box.paddingLeft, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, color = Color.White, modifier = Modifier.align(Alignment.CenterStart))
                Text(box.paddingRight, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, color = Color.White, modifier = Modifier.align(Alignment.CenterEnd))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .height(24.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(contentColor)
                        .border(1.dp, Color(0xFF60A5FA), RoundedCornerShape(3.dp)),
                ) {
                    Text(
                        text = "${box.width} × ${box.height}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

private fun parseCssRgbColor(css: String): Color? {
    val match = Regex("""rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)(?:\s*,\s*([0-9.]+))?\s*\)""").find(css) ?: return null
    val r = match.groupValues[1].toIntOrNull()?.coerceIn(0, 255) ?: return null
    val g = match.groupValues[2].toIntOrNull()?.coerceIn(0, 255) ?: return null
    val b = match.groupValues[3].toIntOrNull()?.coerceIn(0, 255) ?: return null
    val a = match.groupValues[4].toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f
    return Color(red = r / 255f, green = g / 255f, blue = b / 255f, alpha = a)
}

@Composable
private fun DevToolsTabChip(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) DtSelectionBg else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .testTag(tag),
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) Color.White else DtTextMuted,
        )
    }
}

@Composable
private fun DevToolsActionChip(
    label: String,
    tag: String,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(DtSurface)
            .border(1.dp, DtBorder, RoundedCornerShape(6.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag(tag),
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = DtTextPrimary,
        )
    }
}
