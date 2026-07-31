package pl.cuyer.rusthub.android.designsystem


import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExpandedDockedSearchBarWithGap
import androidx.compose.material3.ExpandedFullScreenSearchBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.SettingsIconButton
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.presentation.model.SearchQueryUi


@OptIn(
    ExperimentalMaterial3Api::class, ExperimentalAnimationApi::class,
    ExperimentalMaterial3WindowSizeClassApi::class, ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun RustSearchBarTopAppBar(
    textFieldState: TextFieldState,
    onSearchTriggered: () -> Unit,
    onOpenFilters: () -> Unit,
    searchQueryUi: ImmutableList<SearchQueryUi>,
    onDelete: (String) -> Unit,
    onClearSearchQuery: () -> Unit,
    showFiltersIcon: Boolean = true,
    activeFiltersCount: Int = 0,
    resourceId: Int = SharedRes.strings.search_servers.resourceId,
) {
    val activity = LocalActivity.current as Activity
    val windowSizeClass = calculateWindowSizeClass(activity)
    val isTabletMode = windowSizeClass.widthSizeClass >= WindowWidthSizeClass.Medium
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val searchBarState = rememberSearchBarState(
        initialValue = SearchBarValue.Collapsed
    )
    var isCollapsedBarAttached by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        focusManager.clearFocus(force = true)
        coroutineScope.launch { searchBarState.animateToCollapsed() }
    }

    val inputField = @Composable {
        SearchBarDefaults.InputField(
            searchBarState = searchBarState,
            textFieldState = textFieldState,
            shape = MaterialTheme.shapes.large,
            onSearch = {
                onSearchTriggered()
                coroutineScope.launch { searchBarState.animateToCollapsed() }
            },
            placeholder = { Text(stringResource(resourceId)) },
            leadingIcon = {
                if (searchBarState.currentValue == SearchBarValue.Expanded) {
                    IconButton(
                        onClick = {
                            focusManager.clearFocus(force = true)
                            coroutineScope.launch {
                                searchBarState.animateToCollapsed()
                            }
                        },
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(SharedRes.strings.back.resourceId)
                        )
                    }
                } else {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = stringResource(SharedRes.strings.search.resourceId)
                    )
                }
            },
            trailingIcon = {
                Row {
                    if (textFieldState.text.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                onClearSearchQuery()
                                textFieldState.setTextAndPlaceCursorAtEnd("")
                            },
                            shapes = IconButtonDefaults.shapes(),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = stringResource(SharedRes.strings.clear.resourceId)
                            )
                        }
                    }
                    AnimatedVisibility(
                        enter = slideInHorizontally(
                            initialOffsetX = { it },
                            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        ) + scaleIn(
                            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        ),
                        exit = slideOutHorizontally(
                            targetOffsetX = { it },
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                        ),
                        visible = showFiltersIcon &&
                                searchBarState.currentValue == SearchBarValue.Collapsed &&
                                textFieldState.text.isEmpty()
                    ) {
                        IconButton(
                            onClick = onOpenFilters,
                            shapes = IconButtonDefaults.shapes(),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag(pl.cuyer.rusthub.android.testing.TestTags.SERVER_FILTER_FAB)
                        ) {
                            BadgedBox(
                                badge = {
                                    Crossfade(
                                        targetState = activeFiltersCount,
                                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                        label = "active-filter-count",
                                    ) { count ->
                                        if (count > 0) {
                                            Badge(modifier = Modifier.offset(y = (-3).dp)) {
                                                Text(text = count.toString())
                                            }
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    tint = contentColorFor(SearchBarDefaults.colors().containerColor),
                                    imageVector = Icons.Default.FilterList,
                                    contentDescription = stringResource(
                                        SharedRes.strings.open_filters.resourceId
                                    )
                                )
                            }
                        }
                    }
                    AnimatedVisibility(
                        enter = slideInHorizontally(
                            initialOffsetX = { it },
                            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        ) + scaleIn(
                            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        ),
                        exit = slideOutHorizontally(
                            targetOffsetX = { it },
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                        ),
                        visible = searchBarState.currentValue == SearchBarValue.Collapsed &&
                                textFieldState.text.isEmpty()
                    ) {
                        SettingsIconButton(
                            tint = contentColorFor(SearchBarDefaults.colors().containerColor),
                        )
                    }
                }
            }
        )
    }

    AppBarWithSearch(
        modifier = Modifier.onGloballyPositioned { coordinates ->
            isCollapsedBarAttached = coordinates.isAttached
        },
        state = searchBarState,
        inputField = inputField,
        shape = MaterialTheme.shapes.large,
        scrollBehavior = null
    )

    if (isCollapsedBarAttached || searchBarState.currentValue == SearchBarValue.Expanded) {
        val searchContent: @Composable ColumnScope.() -> Unit = {
            SearchHistorySuggestions(
                searchQueryUi = searchQueryUi,
                textFieldState = textFieldState,
                onDelete = {
                    onDelete(it)
                    onClearSearchQuery()
                },
                onSearchTriggered = onSearchTriggered,
                onCollapse = {
                    focusManager.clearFocus(force = true)
                    coroutineScope.launch {
                        searchBarState.animateToCollapsed()
                    }
                }
            )
        }
        if (isTabletMode) {
            ExpandedDockedSearchBarWithGap(
                state = searchBarState,
                inputField = inputField,
                shape = MaterialTheme.shapes.large,
                dropdownShape = MaterialTheme.shapes.extraLarge,
                content = searchContent
            )
        } else {
            ExpandedFullScreenSearchBar(
                state = searchBarState,
                inputField = inputField,
                collapsedShape = MaterialTheme.shapes.large,
                content = searchContent
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchHistorySuggestions(
    searchQueryUi: ImmutableList<SearchQueryUi>,
    textFieldState: TextFieldState,
    onDelete: (String) -> Unit,
    onSearchTriggered: () -> Unit,
    onCollapse: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(spacing.xxmedium)
    ) {
        if (searchQueryUi.isNotEmpty()) {
            item(key = "label", contentType = "label") {
                Row {
                    Text(
                        modifier = Modifier
                            .animateItem()
                            .padding(spacing.medium),
                        text = stringResource(SharedRes.strings.recent_searches.resourceId)
                    )
                }
            }
        }
        items(
            searchQueryUi,
            key = { it.query },
            contentType = { "history" }
        ) { item ->
            val haptics = LocalHapticFeedback.current
            val swipeState = rememberSwipeToDismissBoxState()
            val deleteLabel = stringResource(SharedRes.strings.delete.resourceId)
            val isDeleteRevealed =
                swipeState.dismissDirection == SwipeToDismissBoxValue.EndToStart
            SwipeToDismissBox(
                state = swipeState,
                backgroundContent = {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                if (isDeleteRevealed) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    SearchBarDefaults.colors().containerColor
                                }
                            )
                            .padding(end = spacing.medium),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        if (isDeleteRevealed) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onError
                            )
                        }
                    }
                },
                onDismiss = {
                    if (it == SwipeToDismissBoxValue.EndToStart) {
                        haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
                        onDelete(item.query)
                    }
                },
                enableDismissFromStartToEnd = false
            ) {
                AppListItem(
                    onClick = {
                        textFieldState.setTextAndPlaceCursorAtEnd(item.query)
                        onSearchTriggered()
                        onCollapse()
                    },
                    modifier = Modifier
                        .animateItem()
                        .fillMaxWidth()
                        .semantics {
                            customActions = listOf(
                                CustomAccessibilityAction(deleteLabel) {
                                    onDelete(item.query)
                                    true
                                }
                            )
                        },
                    leadingContent = null,
                    trailingContent = null,
                    overlineContent = null,
                    supportingContent = null,
                    colors = AppListItemDefaults.colors(
                        containerColor = SearchBarDefaults.colors().containerColor
                    ),
                    content = { Text(item.query) },
                )
            }
        }
        if (searchQueryUi.isNotEmpty()) {
            item(key = "clear", contentType = "clear") {
                Row(
                    modifier = Modifier
                        .animateItem()
                        .fillMaxWidth()
                        .padding(spacing.medium),
                    horizontalArrangement = Arrangement.Center
                ) {
                    AppButton(
                        onClick = {
                            onDelete("")
                            textFieldState.setTextAndPlaceCursorAtEnd("")
                            onCollapse()
                        },
                        colors = ButtonDefaults.elevatedButtonColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            contentColor = MaterialTheme.colorScheme.onBackground
                        ),
                    ) {
                        Text(stringResource(SharedRes.strings.clear_search_history.resourceId))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(device = "spec:parent=pixel_5,orientation=portrait")
@Composable
private fun AppSearchTopBarPreview() {
    RustHubTheme {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            topBar = {
                RustSearchBarTopAppBar(
                    textFieldState = TextFieldState(""),
                    onSearchTriggered = {},
                    onOpenFilters = {},
                    searchQueryUi = persistentListOf(),
                    onDelete = {},
                    onClearSearchQuery = {},
                    resourceId = SharedRes.strings.search_servers.resourceId
                )
            }
        ) {
            Box(
                Modifier
                    .padding(it)
                    .fillMaxSize()
            )
        }
    }
}
