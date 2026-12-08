/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.bookmarks.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mozilla.components.compose.base.button.IconButton
import mozilla.components.compose.base.button.OutlinedButton
import mozilla.components.compose.base.button.TextButton
import mozilla.components.compose.base.menu.DropdownMenu
import mozilla.components.compose.base.menu.MenuItem
import mozilla.components.compose.base.text.Text as MenuText
import mozilla.components.support.ktx.util.URLStringUtils
import mozilla.components.ui.icons.R as iconsR
import org.mozilla.fenix.R
import org.mozilla.fenix.bookmarks.BookmarkClicked
import org.mozilla.fenix.bookmarks.BookmarkItem
import org.mozilla.fenix.bookmarks.BookmarksAction
import org.mozilla.fenix.bookmarks.BookmarksListMenuAction
import org.mozilla.fenix.bookmarks.BookmarksState
import org.mozilla.fenix.bookmarks.BookmarksTestTag.BOOKMARK_SEARCH_ITEM
import org.mozilla.fenix.bookmarks.CollectionAction
import org.mozilla.fenix.bookmarks.CollectionPickerState
import org.mozilla.fenix.bookmarks.CollectionRenameState
import org.mozilla.fenix.bookmarks.SavedCollectionItem
import org.mozilla.fenix.bookmarks.SavedPagesAction
import org.mozilla.fenix.bookmarks.SavedPagesSection
import org.mozilla.fenix.bookmarks.TagSummary
import org.mozilla.fenix.compose.Favicon
import org.mozilla.fenix.compose.list.SelectableFaviconListItem
import org.mozilla.fenix.theme.FirefoxTheme

private val SectionTrayShape = RoundedCornerShape(14.dp)
private val TagChipShape = RoundedCornerShape(10.dp)

/** Horizontal segmented strip unifying Folders, Tags, and Collections inside Bookmarks. */
@Composable
internal fun SavedPagesSectionBar(
    activeSection: SavedPagesSection,
    tagsCount: Int,
    collectionsCount: Int,
    onSectionSelected: (SavedPagesSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = SectionTrayShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SectionTabButton(
                label = stringResource(R.string.bookmark_section_folders),
                selected = activeSection == SavedPagesSection.FOLDERS,
                onClick = { onSectionSelected(SavedPagesSection.FOLDERS) },
                modifier = Modifier.weight(1f),
            )
            SectionTabButton(
                label =
                    if (tagsCount > 0) {
                        "${stringResource(R.string.bookmark_section_tags)} ($tagsCount)"
                    } else {
                        stringResource(R.string.bookmark_section_tags)
                    },
                selected = activeSection == SavedPagesSection.TAGS,
                onClick = { onSectionSelected(SavedPagesSection.TAGS) },
                modifier = Modifier.weight(1f),
            )
            SectionTabButton(
                label =
                    if (collectionsCount > 0) {
                        "${stringResource(R.string.bookmark_section_collections)} ($collectionsCount)"
                    } else {
                        stringResource(R.string.bookmark_section_collections)
                    },
                selected = activeSection == SavedPagesSection.COLLECTIONS,
                onClick = { onSectionSelected(SavedPagesSection.COLLECTIONS) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SectionTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = TagChipShape,
        color =
            if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
        border =
            if (selected) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            } else {
                null
            },
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = FirefoxTheme.typography.caption,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color =
                    if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Compact inline row of clickable tag badges displayed under a bookmarked URL. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BookmarkTagsInlineRow(
    tags: List<String>,
    onTagClicked: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tags.isEmpty()) return

    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 72.dp, end = 16.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        tags.forEach { tag ->
            Surface(
                shape = TagChipShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                onClick = { onTagClicked(tag) },
            ) {
                Text(
                    text = "#$tag",
                    style = FirefoxTheme.typography.caption,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/** Tag editor and suggestions displayed on the Edit Bookmark screen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BookmarkTagsEditor(
    tags: List<String>,
    availableTags: List<String>,
    tagInput: String,
    onTagInputChanged: (String) -> Unit,
    onTagAdded: (String) -> Unit,
    onTagRemoved: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.bookmark_tags_label),
            style = FirefoxTheme.typography.body2,
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (tags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tags.forEach { tag ->
                    Surface(
                        shape = TagChipShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        ) {
                            Text(
                                text = "#$tag",
                                style = FirefoxTheme.typography.caption,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            IconButton(
                                onClick = { onTagRemoved(tag) },
                                contentDescription =
                                    stringResource(R.string.bookmark_remove_tag_content_desc, tag),
                                modifier = Modifier.size(24.dp),
                            ) {
                                Icon(
                                    painter = painterResource(iconsR.drawable.mozac_ic_cross_20),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = tagInput,
                onValueChange = onTagInputChanged,
                placeholder = { Text(text = stringResource(R.string.bookmark_add_tag_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions =
                    KeyboardActions(
                        onDone = {
                            if (tagInput.isNotBlank()) {
                                onTagAdded(tagInput)
                            }
                        },
                    ),
                modifier = Modifier.weight(1f),
            )

            OutlinedButton(
                text = stringResource(R.string.bookmark_add_tag_button),
                enabled = tagInput.isNotBlank(),
                onClick = { onTagAdded(tagInput) },
            )
        }

        val suggestions = availableTags.filter { candidate ->
            tags.none { it.equals(candidate, ignoreCase = true) }
        }
        if (suggestions.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.bookmark_suggested_tags_label),
                    style = FirefoxTheme.typography.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    suggestions.forEach { suggested ->
                        Surface(
                            shape = TagChipShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            onClick = { onTagAdded(suggested) },
                        ) {
                            Text(
                                text = "+ #$suggested",
                                style = FirefoxTheme.typography.caption,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Add-to-collection row rendered in Edit Bookmark alongside folder selection. */
@Composable
internal fun SaveBookmarkToCollectionRow(
    onClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .height(40.dp)
                .fillMaxWidth()
                .clickable(onClick = onClicked),
    ) {
        Icon(
            painter = painterResource(iconsR.drawable.mozac_ic_collection_24),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.bookmark_save_to_collection_action),
            style = FirefoxTheme.typography.body2,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Integrated Tags browser view across all bookmark folders. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BookmarksTagsContent(
    state: BookmarksState,
    paddingValues: PaddingValues,
    fabHeight: Int,
    dispatcher: (BookmarksAction) -> Unit,
    bookmarkItemMenu: @Composable (
        showMenu: Boolean,
        onDismissRequest: () -> Unit,
        bookmark: BookmarkItem.Bookmark,
    ) -> Unit,
) {
    if (state.allTags.isEmpty()) {
        Box(
            modifier =
                Modifier
                    .padding(paddingValues)
                    .fillMaxSize()
                    .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            EmptyOrganizationCard(
                title = stringResource(R.string.bookmark_tags_empty_title),
                body = stringResource(R.string.bookmark_tags_empty_body),
            )
        }
        return
    }

    val filteredBookmarks =
        remember(state.taggedBookmarks, state.selectedTag, state.sortOrder) {
            val matching =
                if (state.selectedTag == null) {
                    state.taggedBookmarks
                } else {
                    state.taggedBookmarks.filter { bookmark ->
                        bookmark.tags.any { it.equals(state.selectedTag, ignoreCase = true) }
                    }
                }
            matching.sortedWith(state.sortOrder.comparator)
        }

    LazyColumn(
        modifier =
            Modifier
                .padding(paddingValues)
                .fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(vertical = 12.dp),
    ) {
        item {
            FlowRow(
                modifier =
                    Modifier
                        .width(FirefoxTheme.layout.size.containerMaxWidth)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TagFilterChip(
                    label = stringResource(R.string.bookmark_tags_all_filter),
                    selected = state.selectedTag == null,
                    onClick = { dispatcher(SavedPagesAction.TagSelected(null)) },
                )
                state.allTags.forEach { summary ->
                    TagFilterChip(
                        label = "#${summary.name} (${summary.count})",
                        selected = state.selectedTag.equals(summary.name, ignoreCase = true),
                        onClick = {
                            val next =
                                if (state.selectedTag.equals(summary.name, ignoreCase = true)) {
                                    null
                                } else {
                                    summary.name
                                }
                            dispatcher(SavedPagesAction.TagSelected(next))
                        },
                    )
                }
            }
        }

        items(
            items = filteredBookmarks,
            key = { it.guid },
        ) { item ->
            var showMenu by remember { mutableStateOf(false) }

            Column(modifier = Modifier.width(FirefoxTheme.layout.size.containerMaxWidth)) {
                SelectableFaviconListItem(
                    label = item.title,
                    url = item.previewImageUrl,
                    isSelected = false,
                    description = URLStringUtils.toLosslessDisplayUrl(item.url),
                    onClick = {
                        dispatcher(BookmarkClicked(item))
                    },
                    onLongClick = {
                        dispatcher(BookmarksListMenuAction.Bookmark.EditClicked(item))
                    },
                    modifier = Modifier.semantics { testTag = BOOKMARK_SEARCH_ITEM },
                ) {
                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            contentDescription =
                                stringResource(
                                    R.string.bookmark_item_menu_button_content_description,
                                    item.title,
                                ),
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                painter = painterResource(iconsR.drawable.mozac_ic_more_vertical_round_24),
                                contentDescription = null,
                            )
                        }
                        bookmarkItemMenu(showMenu, { showMenu = false }, item)
                    }
                }
                BookmarkTagsInlineRow(
                    tags = item.tags,
                    onTagClicked = { clickedTag ->
                        dispatcher(SavedPagesAction.TagSelected(clickedTag))
                    },
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height((fabHeight / 2).coerceAtLeast(32).dp))
        }
    }
}

@Composable
private fun TagFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = TagChipShape,
        color =
            if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
        border =
            BorderStroke(
                width = 1.dp,
                color =
                    if (selected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
            ),
        onClick = onClick,
    ) {
        Text(
            text = label,
            style = FirefoxTheme.typography.caption,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color =
                if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

/** Integrated Collections manager inside Bookmarks & Saved Pages. */
@Composable
internal fun BookmarksCollectionsContent(
    state: BookmarksState,
    paddingValues: PaddingValues,
    dispatcher: (BookmarksAction) -> Unit,
) {
    LazyColumn(
        modifier =
            Modifier
                .padding(paddingValues)
                .fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.width(FirefoxTheme.layout.size.containerMaxWidth),
                horizontalArrangement = Arrangement.End,
            ) {
                OutlinedButton(
                    text = stringResource(R.string.bookmark_new_collection_button),
                    icon = painterResource(iconsR.drawable.mozac_ic_plus_24),
                    onClick = { dispatcher(CollectionAction.CreateRequested) },
                )
            }
        }

        if (state.collections.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .width(FirefoxTheme.layout.size.containerMaxWidth)
                        .padding(top = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyOrganizationCard(
                        title = stringResource(R.string.bookmark_collections_empty_title),
                        body = stringResource(R.string.bookmark_collections_empty_body),
                    )
                }
            }
        } else {
            items(
                items = state.collections,
                key = { it.id },
            ) { collection ->
                val expanded = collection.id in state.expandedCollectionIds
                SavedCollectionCard(
                    collection = collection,
                    expanded = expanded,
                    dispatcher = dispatcher,
                    modifier = Modifier.width(FirefoxTheme.layout.size.containerMaxWidth),
                )
            }
        }
    }
}

@Composable
private fun SavedCollectionCard(
    collection: SavedCollectionItem,
    expanded: Boolean,
    dispatcher: (BookmarksAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showMenu by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = SectionTrayShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { dispatcher(CollectionAction.ToggleExpanded(collection.id)) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = TagChipShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(iconsR.drawable.mozac_ic_collection_24),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = collection.title,
                        style = FirefoxTheme.typography.subtitle1,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.bookmark_collection_tab_count, collection.tabs.size),
                        style = FirefoxTheme.typography.caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Icon(
                    painter =
                        painterResource(
                            if (expanded) {
                                iconsR.drawable.mozac_ic_chevron_up_24
                            } else {
                                iconsR.drawable.mozac_ic_chevron_down_24
                            }
                        ),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        contentDescription =
                            stringResource(
                                R.string.bookmark_item_menu_button_content_description,
                                collection.title,
                            ),
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            painter = painterResource(iconsR.drawable.mozac_ic_more_vertical_round_24),
                            contentDescription = null,
                        )
                    }

                    val menuItems =
                        buildList {
                            if (collection.tabs.isNotEmpty()) {
                                add(
                                    MenuItem.TextItem(
                                        text = MenuText.Resource(R.string.collection_open_tabs),
                                        onClick = {
                                            dispatcher(
                                                CollectionAction.OpenAllClicked(
                                                    collection = collection,
                                                    isPrivate = false,
                                                )
                                            )
                                        },
                                    )
                                )
                                add(
                                    MenuItem.TextItem(
                                        text = MenuText.Resource(R.string.bookmark_collection_open_all_private),
                                        onClick = {
                                            dispatcher(
                                                CollectionAction.OpenAllClicked(
                                                    collection = collection,
                                                    isPrivate = true,
                                                )
                                            )
                                        },
                                    )
                                )
                            }
                            add(
                                MenuItem.TextItem(
                                    text = MenuText.Resource(R.string.collection_rename),
                                    onClick = {
                                        dispatcher(CollectionAction.RenameRequested(collection))
                                    },
                                )
                            )
                            add(
                                MenuItem.TextItem(
                                    text = MenuText.Resource(R.string.collection_delete),
                                    level = MenuItem.FixedItem.Level.Critical,
                                    onClick = {
                                        dispatcher(CollectionAction.DeleteCollectionClicked(collection))
                                    },
                                )
                            )
                        }

                    DropdownMenu(
                        menuItems = menuItems,
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                    )
                }
            }

            if (expanded) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                if (collection.tabs.isEmpty()) {
                    Text(
                        text = stringResource(R.string.bookmark_collections_empty_body),
                        style = FirefoxTheme.typography.caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                } else {
                    collection.tabs.forEach { tab ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { dispatcher(CollectionAction.OpenTabClicked(tab)) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Favicon(url = tab.url, size = 24.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tab.title,
                                    style = FirefoxTheme.typography.body2,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = URLStringUtils.toLosslessDisplayUrl(tab.url),
                                    style = FirefoxTheme.typography.caption,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = {
                                    dispatcher(
                                        CollectionAction.RemoveTabClicked(
                                            collectionId = collection.id,
                                            tab = tab,
                                        )
                                    )
                                },
                                contentDescription =
                                    stringResource(
                                        R.string.bookmark_remove_from_collection_content_desc,
                                        tab.title,
                                    ),
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    painter = painterResource(iconsR.drawable.mozac_ic_cross_20),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyOrganizationCard(
    title: String,
    body: String,
) {
    Surface(
        shape = SectionTrayShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = FirefoxTheme.typography.headline6,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = body,
                style = FirefoxTheme.typography.body2,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Renders active dialogs for saving a bookmark to a collection, creating a collection, or renaming. */
@Composable
internal fun SavedCollectionDialogs(
    state: BookmarksState,
    dispatcher: (BookmarksAction) -> Unit,
) {
    state.collectionPickerState?.let { pickerState ->
        CollectionPickerDialog(
            pickerState = pickerState,
            collections = state.collections,
            dispatcher = dispatcher,
        )
    }

    if (state.createCollectionDialogOpen) {
        CollectionTitleDialog(
            dialogTitle = stringResource(R.string.bookmark_new_collection_button),
            inputValue = state.createCollectionTitle,
            confirmLabel = stringResource(R.string.bookmark_add_tag_button),
            onValueChange = { dispatcher(CollectionAction.CreateTitleChanged(it)) },
            onConfirm = { dispatcher(CollectionAction.CreateConfirmed) },
            onDismiss = { dispatcher(CollectionAction.DialogDismissed) },
        )
    }

    state.collectionRenameState?.let { renameState ->
        CollectionTitleDialog(
            dialogTitle = stringResource(R.string.collection_rename),
            inputValue = renameState.title,
            confirmLabel = stringResource(R.string.collection_rename),
            onValueChange = { dispatcher(CollectionAction.RenameTitleChanged(it)) },
            onConfirm = { dispatcher(CollectionAction.RenameConfirmed) },
            onDismiss = { dispatcher(CollectionAction.DialogDismissed) },
        )
    }
}

@Composable
private fun CollectionPickerDialog(
    pickerState: CollectionPickerState,
    collections: List<SavedCollectionItem>,
    dispatcher: (BookmarksAction) -> Unit,
) {
    AlertDialog(
        onDismissRequest = { dispatcher(CollectionAction.DialogDismissed) },
        title = { Text(text = stringResource(R.string.bookmark_save_to_collection_action)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = pickerState.bookmark.title.ifBlank { pickerState.bookmark.url },
                    style = FirefoxTheme.typography.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (collections.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.bookmark_collection_save_existing_label),
                        style = FirefoxTheme.typography.caption,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    collections.forEach { collection ->
                        Surface(
                            shape = TagChipShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            onClick = {
                                dispatcher(
                                    CollectionAction.SaveBookmarkToExistingCollection(
                                        bookmark = pickerState.bookmark,
                                        collection = collection,
                                    )
                                )
                            },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = collection.title,
                                    style = FirefoxTheme.typography.body2,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${collection.tabs.size}",
                                    style = FirefoxTheme.typography.caption,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = pickerState.newCollectionTitle,
                    onValueChange = { dispatcher(CollectionAction.PickerNewTitleChanged(it)) },
                    placeholder = { Text(text = stringResource(R.string.bookmark_collection_new_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                text = stringResource(R.string.bookmark_collection_create_and_save),
                enabled = pickerState.newCollectionTitle.isNotBlank(),
                onClick = {
                    dispatcher(
                        CollectionAction.SaveBookmarkToNewCollection(
                            bookmark = pickerState.bookmark,
                            title = pickerState.newCollectionTitle,
                        )
                    )
                },
            )
        },
        dismissButton = {
            TextButton(
                text = stringResource(R.string.bookmark_delete_negative),
                onClick = { dispatcher(CollectionAction.DialogDismissed) },
            )
        },
    )
}

@Composable
private fun CollectionTitleDialog(
    dialogTitle: String,
    inputValue: String,
    confirmLabel: String,
    onValueChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = dialogTitle) },
        text = {
            OutlinedTextField(
                value = inputValue,
                onValueChange = onValueChange,
                placeholder = { Text(text = stringResource(R.string.bookmark_collection_new_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                text = confirmLabel,
                enabled = inputValue.isNotBlank(),
                onClick = onConfirm,
            )
        },
        dismissButton = {
            TextButton(
                text = stringResource(R.string.bookmark_delete_negative),
                onClick = onDismiss,
            )
        },
    )
}
