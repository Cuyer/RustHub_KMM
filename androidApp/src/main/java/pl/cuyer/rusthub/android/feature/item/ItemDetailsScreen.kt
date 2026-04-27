package pl.cuyer.rusthub.android.feature.item

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSliderState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.ads.NativeAdCard
import pl.cuyer.rusthub.android.designsystem.ItemTooltipImage
import pl.cuyer.rusthub.android.designsystem.LootContentListItem
import pl.cuyer.rusthub.android.designsystem.LootingListItem
import pl.cuyer.rusthub.android.designsystem.DetailsRow
import pl.cuyer.rusthub.android.designsystem.ItemDetailsShimmer
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.designsystem.WhereToFindListItem
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import pl.cuyer.rusthub.android.theme.spacing
import androidx.compose.ui.res.stringResource
import pl.cuyer.rusthub.domain.model.CraftingRecipe
import pl.cuyer.rusthub.domain.model.RaidItem
import pl.cuyer.rusthub.domain.model.RaidResource
import pl.cuyer.rusthub.domain.model.Recycler
import pl.cuyer.rusthub.domain.model.RecyclerOutput
import pl.cuyer.rusthub.domain.model.ResearchTableCost
import pl.cuyer.rusthub.domain.model.TechTreeCost
import pl.cuyer.rusthub.domain.model.TableRecipeIngredient
import pl.cuyer.rusthub.domain.model.TableRecipe as TableRecipeModel
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState
import pl.cuyer.rusthub.presentation.features.ads.AdAction
import pl.cuyer.rusthub.presentation.features.ads.NativeAdState
import pl.cuyer.rusthub.presentation.features.item.ItemDetailsPageUi
import pl.cuyer.rusthub.presentation.features.item.ItemDetailsState
import pl.cuyer.rusthub.presentation.model.DetailUi
import kotlin.math.roundToInt
import pl.cuyer.rusthub.domain.model.Crafting as CraftingModel
import pl.cuyer.rusthub.domain.model.Raiding as RaidingModel
import pl.cuyer.rusthub.domain.model.Recycling as RecyclingModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun ItemDetailsScreen(
    state: State<ItemDetailsState>,
    onNavigateUp: () -> Unit,
    onRefresh: () -> Unit,
    adState: State<NativeAdState>,
    onAdAction: (AdAction) -> Unit,
) {
    val availablePages = state.value.pages
    val pagerState = rememberPagerState { availablePages.size }
    val scope = rememberCoroutineScope()
    val pullToRefreshState = rememberPullToRefreshState()
    val adSlotState = adState.value.adSlotState

    LaunchedEffect(Unit) {
        onAdAction(AdAction.WarmUp(AdPlacement.ITEM_DETAILS))
        onAdAction(AdAction.Acquire(AdPlacement.ITEM_DETAILS))
    }

    DisposableEffect(adSlotState?.activeAdId) {
        onDispose {
            adSlotState?.activeAdId?.let { adId ->
                onAdAction(
                    AdAction.Release(
                        placement = AdPlacement.ITEM_DETAILS,
                        adInstanceId = adId,
                        destroy = true,
                    )
                )
            }
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val title = state.value.item?.name ?: state.value.name
                    if (title == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.5f)
                                .height(20.dp)
                                .clip(MaterialTheme.shapes.extraSmall)
                                .shimmer()
                        )
                    } else {
                        Text(
                            text = title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(SharedRes.strings.back.resourceId),
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .fillMaxSize()
        ) {
            when {
                state.value.isLoading -> {
                    ItemDetailsShimmer()
                }

                state.value.item == null -> {
                    PullToRefreshBox(
                        isRefreshing = false,
                        onRefresh = onRefresh,
                        state = pullToRefreshState
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "(×_×)",
                                    style = MaterialTheme.typography.headlineLarge,
                                    textAlign = TextAlign.Center,
                                    fontSize = 96.sp
                                )
                                Text(
                                    text = stringResource(SharedRes.strings.error_oops.resourceId),
                                    style = MaterialTheme.typography.bodyLarge,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                availablePages.isNotEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        PrimaryScrollableTabRow(
                            selectedTabIndex = pagerState.currentPage
                        ) {
                            availablePages.forEachIndexed { index, data ->
                                key(data.title) {
                                    Tab(
                                        selected = pagerState.currentPage == index,
                                        onClick = {
                                            scope.launch {
                                                pagerState.animateScrollToPage(index)
                                            }
                                        },
                                        text = { Text(stringResource(data.title.resourceId)) }
                                    )
                                }
                            }
                        }

                        HorizontalPager(
                            modifier = Modifier.fillMaxSize(),
                            state = pagerState
                        ) { page ->
                            PullToRefreshBox(
                                isRefreshing = false,
                                onRefresh = onRefresh,
                                state = pullToRefreshState
                            ) {
                                DetailsContent(
                                    data = availablePages[page],
                                    adSlotState = adSlotState.takeIf { page == 0 },
                                )
                            }
                        }
                    }
                }

                else -> {
                    PullToRefreshBox(
                        isRefreshing = false,
                        onRefresh = onRefresh,
                        state = pullToRefreshState
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "( •_•)?",
                                    style = MaterialTheme.typography.headlineLarge,
                                    textAlign = TextAlign.Center,
                                    fontSize = 96.sp
                                )
                                Text(
                                    text = stringResource(SharedRes.strings.error_item_unavailable.resourceId),
                                    style = MaterialTheme.typography.bodyLarge,
                                    textAlign = TextAlign.Center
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
private fun DetailsContent(
    data: ItemDetailsPageUi,
    adSlotState: NativeAdSlotState? = null,
) {
    when (data) {
        is ItemDetailsPageUi.Looting -> {
            val looting = data.looting
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
                verticalArrangement = Arrangement.spacedBy(spacing.medium),
            ) {
                itemsIndexed(
                    looting,
                    key = { index, item ->
                        item.from?.let { "$index-$it" } ?: "$index-${item.hashCode()}"
                    },
                    contentType = { _, _ -> "looting" }
                ) { index, item ->
                    LootingListItem(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .padding(horizontal = spacing.xmedium),
                        looting = item
                    )
                    if (index == 0) {
                        ItemDetailsInlineAd(adSlotState = adSlotState)
                    }
                }
                if (looting.isEmpty()) {
                    item(key = "item-details-ad", contentType = "native_ad") {
                        ItemDetailsInlineAd(adSlotState = adSlotState)
                    }
                }
            }
        }

        is ItemDetailsPageUi.WhereToFind -> {
            val places = data.places
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
                verticalArrangement = Arrangement.spacedBy(spacing.medium)
            ) {
                itemsIndexed(
                    places,
                    key = { index, item ->
                        item.place?.let { "$index-$it" } ?: "$index-${item.hashCode()}"
                    },
                    contentType = { _, _ -> "where_to_find" }
                ) { index, item ->
                    WhereToFindListItem(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .padding(horizontal = spacing.xmedium),
                        item = item
                    )
                    if (index == 0) {
                        ItemDetailsInlineAd(adSlotState = adSlotState)
                    }
                }
                if (places.isEmpty()) {
                    item(key = "item-details-ad", contentType = "native_ad") {
                        ItemDetailsInlineAd(adSlotState = adSlotState)
                    }
                }
            }
        }

        is ItemDetailsPageUi.Contents -> {
            val contents = data.contents
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
                verticalArrangement = Arrangement.spacedBy(spacing.medium)
            ) {
                itemsIndexed(
                    contents,
                    key = { index, item ->
                        item.spawn?.let { "$index-$it" } ?: "$index-${item.hashCode()}"
                    },
                    contentType = { _, _ -> "contents" }
                ) { index, item ->
                    LootContentListItem(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .padding(horizontal = spacing.xmedium),
                        content = item
                    )
                    if (index == 0) {
                        ItemDetailsInlineAd(adSlotState = adSlotState)
                    }
                }
                if (contents.isEmpty()) {
                    item(key = "item-details-ad", contentType = "native_ad") {
                        ItemDetailsInlineAd(adSlotState = adSlotState)
                    }
                }
            }
        }

        is ItemDetailsPageUi.Crafting -> CraftingContent(data.crafting, adSlotState)

        is ItemDetailsPageUi.TableRecipe -> TableRecipeContent(data.tableRecipe, data.details)

        is ItemDetailsPageUi.Recycling -> RecyclingContent(data.recycling)

        is ItemDetailsPageUi.Raiding -> {
            RaidingContent(
                iconUrl = data.iconUrl,
                health = data.health,
                raiding = data.raiding
            )
        }
    }
}

@Composable
private fun ItemDetailsInlineAd(adSlotState: NativeAdSlotState?) {
    val active = adSlotState?.activeAd ?: return
    NativeAdCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = spacing.xmedium,
                end = spacing.xmedium,
                top = spacing.medium,
                bottom = spacing.xsmall,
            ),
        ad = active,
        isLoading = false,
    )
}

@Composable
private fun CraftingContent(
    crafting: CraftingModel,
    adSlotState: NativeAdSlotState? = null,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        crafting.craftingRecipe?.let { recipe ->
            item(key = "recipe", contentType = "recipe") {
                CraftingRecipeItemList(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .padding(horizontal = spacing.xmedium),
                    recipe = recipe
                )
            }
            if (adSlotState?.activeAd != null) {
                item(key = "item-details-ad", contentType = "native_ad") {
                    ItemDetailsInlineAd(adSlotState = adSlotState)
                }
            }
        }

        crafting.researchTableCost?.let { cost ->
            item(key = "research_table_cost", contentType = "research_table_cost") {
                ResearchTableCostItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .padding(horizontal = spacing.xmedium),
                    cost = cost
                )
            }
        }
        crafting.techTreeCost?.let { cost ->
            item(key = "tech_tree_cost", contentType = "tech_tree_cost") {
                TechTreeCostItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .padding(horizontal = spacing.xmedium),
                    cost = cost
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CraftingRecipeItemList(
    modifier: Modifier = Modifier,
    recipe: CraftingRecipe
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.xxsmall)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xxsmall, Alignment.Start),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = MaterialTheme.shapes.extraSmall
                        )
                        .padding(vertical = spacing.medium),
                    textAlign = TextAlign.Center,
                    text = stringResource(SharedRes.strings.crafting_recipe.resourceId),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    fontWeight = FontWeight.SemiBold
                )
            }

            CraftingRecipeRow(
                modifier = Modifier
                    .padding(vertical = spacing.medium)
                    .fillMaxWidth(),
                recipe = recipe
            )
        }
    }
}

@Composable
private fun CraftingRecipeRow(
    modifier: Modifier = Modifier,
    recipe: CraftingRecipe
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.medium, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(spacing.small),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        recipe.ingredients?.let { ingredients ->
            ingredients.forEachIndexed { index, ingredient ->
                ingredient.image?.let {
                    ItemTooltipImage(
                        imageUrl = it,
                        text = "x${ingredient.amount}",
                        tooltipText = ingredient.name
                    )
                }

                if (index != ingredients.lastIndex) {
                    Icon(
                        modifier = Modifier.size(24.dp),
                        imageVector = Icons.Default.Add,
                        contentDescription = null
                    )
                }
            }
        }

        Icon(
            modifier = Modifier.size(24.dp),
            imageVector = Icons.AutoMirrored.Filled.ArrowRight,
            contentDescription = null
        )

        recipe.outputImage?.let {
            ItemTooltipImage(
                imageUrl = it,
                text = "x${recipe.outputAmount}",
                tooltipText = recipe.outputName
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ResearchTableCostItem(
    modifier: Modifier = Modifier,
    cost: ResearchTableCost
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.xxsmall)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xxsmall, Alignment.Start),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = MaterialTheme.shapes.extraSmall
                        )
                        .padding(vertical = spacing.medium),
                    textAlign = TextAlign.Center,
                    text = stringResource(SharedRes.strings.research_table_cost.resourceId),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    fontWeight = FontWeight.SemiBold
                )
            }

            ResearchTableCostRow(
                modifier = Modifier
                    .padding(vertical = spacing.medium)
                    .fillMaxWidth(),
                cost = cost
            )
        }
    }
}

@Composable
private fun ResearchTableCostRow(
    modifier: Modifier = Modifier,
    cost: ResearchTableCost
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.medium, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(spacing.small),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        cost.itemImage?.let {
            ItemTooltipImage(
                imageUrl = it,
                text = "x${cost.itemAmount}",
                tooltipText = cost.itemName
            )
        }

        Icon(
            modifier = Modifier.size(24.dp),
            imageVector = Icons.Default.Add,
            contentDescription = null
        )

        cost.scrapImage?.let {
            ItemTooltipImage(
                imageUrl = it,
                text = "x${cost.scrapAmount}",
                tooltipText = cost.scrapName
            )
        }

        Icon(
            modifier = Modifier.size(24.dp),
            imageVector = Icons.AutoMirrored.Filled.ArrowRight,
            contentDescription = null
        )

        cost.outputImage?.let {
            ItemTooltipImage(
                imageUrl = it,
                tooltipText = cost.outputName,
                addBlueprint = true
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TechTreeCostItem(
    modifier: Modifier = Modifier,
    cost: TechTreeCost
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.xxsmall)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xxsmall, Alignment.Start),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = MaterialTheme.shapes.extraSmall
                        )
                        .padding(vertical = spacing.medium),
                    textAlign = TextAlign.Center,
                    text = stringResource(SharedRes.strings.tech_tree_cost.resourceId),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    fontWeight = FontWeight.SemiBold
                )
            }

            TechTreeCostRow(
                modifier = Modifier
                    .padding(vertical = spacing.medium)
                    .fillMaxWidth(),
                cost = cost
            )
        }
    }
}

@Composable
private fun TechTreeCostRow(
    modifier: Modifier = Modifier,
    cost: TechTreeCost
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.medium, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(spacing.small),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        cost.workbenchImage?.let {
            ItemTooltipImage(
                imageUrl = it,
                tooltipText = cost.workbenchName
            )
        }

        Icon(
            modifier = Modifier.size(24.dp),
            imageVector = Icons.Default.Add,
            contentDescription = null
        )

        cost.scrapImage?.let {
            ItemTooltipImage(
                imageUrl = it,
                text = "x${cost.scrapAmount}",
                tooltipText = cost.scrapName
            )
        }
    }
}
@Composable
private fun TableRecipeContent(
    tableRecipe: TableRecipeModel,
    details: ImmutableList<DetailUi>
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        if (details.isNotEmpty()) {
            item(key = "attributes", contentType = "attributes") {
                TableRecipeAttributesItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .padding(horizontal = spacing.xmedium),
                    details = details
                )
            }
        }
        tableRecipe.ingredients?.let { ingredients ->
            item(key = "recipe", contentType = "recipe") {
                TableRecipeItemList(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .padding(horizontal = spacing.xmedium),
                    title = stringResource(SharedRes.strings.recipe.resourceId),
                    ingredients = ingredients.toImmutableList(),
                    outputImage = tableRecipe.outputImage,
                    outputName = tableRecipe.outputName,
                    outputAmount = tableRecipe.outputAmount,
                    tableImage = tableRecipe.tableImage,
                    tableName = tableRecipe.tableName
                )
            }
        }
        tableRecipe.totalCost?.let { totalCost ->
            if (totalCost.isNotEmpty()) {
                item(key = "total_cost", contentType = "total_cost") {
                    TableRecipeItemList(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .padding(horizontal = spacing.xmedium),
                        title = stringResource(SharedRes.strings.total_cost.resourceId),
                        ingredients = totalCost.toImmutableList(),
                        outputImage = tableRecipe.outputImage,
                        outputName = tableRecipe.outputName,
                        outputAmount = tableRecipe.outputAmount,
                        tableImage = null,
                        tableName = null
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TableRecipeAttributesItem(
    modifier: Modifier = Modifier,
    details: ImmutableList<DetailUi>,
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = spacing.xmedium,
                vertical = spacing.xxmedium
            )
        ) {
            DetailsRow(
                details = details
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TableRecipeItemList(
    modifier: Modifier = Modifier,
    title: String,
    ingredients: ImmutableList<TableRecipeIngredient>,
    outputImage: String?,
    outputName: String?,
    outputAmount: Int?,
    tableImage: String?,
    tableName: String?
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxsmall)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xxsmall, Alignment.Start),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = MaterialTheme.shapes.extraSmall
                        )
                        .padding(vertical = spacing.medium),
                    textAlign = TextAlign.Center,
                    text = title,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    fontWeight = FontWeight.SemiBold
                )
            }

            TableRecipeRow(
                modifier = Modifier
                    .padding(vertical = spacing.medium)
                    .fillMaxWidth(),
                ingredients = ingredients,
                outputImage = outputImage,
                outputName = outputName,
                outputAmount = outputAmount,
                tableImage = tableImage,
                tableName = tableName
            )
        }
    }
}

@Composable
private fun TableRecipeRow(
    modifier: Modifier = Modifier,
    ingredients: ImmutableList<TableRecipeIngredient>,
    outputImage: String?,
    outputName: String?,
    outputAmount: Int?,
    tableImage: String?,
    tableName: String?
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.medium, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(spacing.small),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        tableImage?.let {
            ItemTooltipImage(
                imageUrl = it,
                tooltipText = tableName
            )
            if (ingredients.isNotEmpty()) {
                Icon(
                    modifier = Modifier.size(24.dp),
                    imageVector = Icons.Default.Add,
                    contentDescription = null
                )
            }
        }
        ingredients.forEachIndexed { index, ingredient ->
            ingredient.image?.let {
                ItemTooltipImage(
                    imageUrl = it,
                    text = "x${ingredient.amount}",
                    tooltipText = ingredient.name
                )
            }
            if (index != ingredients.lastIndex) {
                Icon(
                    modifier = Modifier.size(24.dp),
                    imageVector = Icons.Default.Add,
                    contentDescription = null
                )
            }
        }

        Icon(
            modifier = Modifier.size(24.dp),
            imageVector = Icons.AutoMirrored.Filled.ArrowRight,
            contentDescription = null
        )

        outputImage?.let {
            ItemTooltipImage(
                imageUrl = it,
                text = "x${outputAmount}",
                tooltipText = outputName
            )
        }
    }
}

@Composable
private fun RecyclingContent(recycling: RecyclingModel) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        recycling.safezoneRecycler?.let { recycler ->
            item(key = "safezone_recycler", contentType = "recycler") {
                RecyclerItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .padding(horizontal = spacing.xmedium),
                    recycler = recycler,
                    title = stringResource(SharedRes.strings.safezone_recycler.resourceId)
                )
            }
        }

        recycling.radtownRecycler?.let { recycler ->
            item(key = "radtown_recycler", contentType = "recycler") {
                RecyclerItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .padding(horizontal = spacing.xmedium),
                    recycler = recycler,
                    title = stringResource(SharedRes.strings.radtown_recycler.resourceId)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RecyclerItem(
    modifier: Modifier = Modifier,
    recycler: Recycler,
    title: String
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = MaterialTheme.shapes.extraSmall
                    )
                    .padding(vertical = spacing.xmedium),
                horizontalArrangement = Arrangement.spacedBy(
                    spacing.small,
                    Alignment.CenterHorizontally
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                recycler.image?.let { imageUrl ->
                    ItemTooltipImage(
                        imageUrl = imageUrl
                    )
                }

                Text(
                    textAlign = TextAlign.Center,
                    text = title,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    fontWeight = FontWeight.SemiBold
                )
            }

            recycler.guarantedOutput?.let {
                RecyclerOutputRow(
                    modifier = Modifier
                        .padding(vertical = spacing.medium)
                        .fillMaxWidth(),
                    outputs = it.toImmutableList(),
                    label = stringResource(SharedRes.strings.guaranteed_output.resourceId)
                )
            }

            recycler.extraChanceOutput?.let {
                if (it.isNotEmpty()) {
                    RecyclerOutputRow(
                        modifier = Modifier
                            .padding(vertical = spacing.medium)
                            .fillMaxWidth(),
                        outputs = it.toImmutableList(),
                        label = stringResource(SharedRes.strings.extra_chance_output.resourceId),
                        extraChance = true
                    )
                }
            }
        }
    }
}

@Composable
private fun RecyclerOutputRow(
    modifier: Modifier = Modifier,
    outputs: ImmutableList<RecyclerOutput>,
    label: String,
    extraChance: Boolean = false
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.small)) {
        Text(
            modifier = Modifier.fillMaxWidth(),
            text = label,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                spacing.medium,
                Alignment.CenterHorizontally
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            outputs.forEach { output ->
                output.image?.let { image ->
                    val outputString = if (extraChance) {
                        stringResource(
                            SharedRes.strings.percentage_format.resourceId,
                            output.amount?.times(100)?.roundToInt() ?: 0
                        )
                    } else {
                        stringResource(
                            SharedRes.strings.multiplier_format.resourceId,
                            output.amount?.toInt() ?: 0
                        )
                    }

                    ItemTooltipImage(
                        imageUrl = image,
                        text = outputString,
                        tooltipText = output.name
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RaidingContent(
    iconUrl: String?,
    health: Int?,
    raiding: ImmutableList<RaidingModel>
) {
    val maxHealth = health?.toFloat() ?: 0f
    val sliderState =
        rememberSliderState(value = health?.toFloat() ?: 0f, valueRange = 0f..maxHealth)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        item(key = "slider", contentType = "slider") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.small)
            ) {
                iconUrl?.let { ItemTooltipImage(imageUrl = it, size = 128) }
                Slider(
                    state = sliderState
                )
                Text(
                    text = "${sliderState.value.roundToInt()} / ${maxHealth.roundToInt()} " +
                            stringResource(SharedRes.strings.hp.resourceId),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        items(
            raiding,
            key = { it.hashCode() },
            contentType = { "raiding" }
        ) { raid ->
            RaidingItem(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium),
                raiding = raid,
                fraction = {
                    if (maxHealth > 0f) sliderState.value / maxHealth else 1f
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RaidingItem(
    modifier: Modifier = Modifier,
    raiding: RaidingModel,
    fraction: () -> Float
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            raiding.startingItem?.let { start ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = MaterialTheme.shapes.extraSmall
                        )
                        .padding(vertical = spacing.xmedium),
                    horizontalArrangement = Arrangement.spacedBy(
                        spacing.small,
                        Alignment.CenterHorizontally
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    start.icon?.let { ItemTooltipImage(imageUrl = it) }
                    Text(
                        textAlign = TextAlign.Center,
                        text = start.name.orEmpty(),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            raiding.timeToRaid?.let {
                Text(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = spacing.medium),
                    textAlign = TextAlign.Center,
                    text = stringResource(
                        SharedRes.strings.time_to_raid.resourceId,
                        formatRaidDuration((it * fraction()).toInt())
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            raiding.amount?.let {
                RaidingOutputRow(
                    modifier = Modifier
                        .padding(vertical = spacing.medium)
                        .fillMaxWidth(),
                    items = it.toImmutableList(),
                    label = stringResource(SharedRes.strings.amount.resourceId),
                    fraction = fraction
                )
            }

            raiding.rawMaterialCost?.let {
                if (it.isNotEmpty()) {
                    RaidingResourceRow(
                        modifier = Modifier
                            .padding(vertical = spacing.medium)
                            .fillMaxWidth(),
                        resources = it.toImmutableList(),
                        label = stringResource(SharedRes.strings.raw_material_cost.resourceId),
                        fraction = fraction
                    )
                }
            }
        }
    }
}

@Composable
private fun RaidingOutputRow(
    modifier: Modifier = Modifier,
    items: ImmutableList<RaidItem>,
    label: String,
    fraction: () -> Float
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.small)) {
        Text(
            modifier = Modifier.fillMaxWidth(),
            text = label,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                spacing.medium,
                Alignment.CenterHorizontally
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { output ->
                output.icon?.let { image ->
                    ItemTooltipImage(
                        imageUrl = image,
                        text = output.amount?.let { (it * fraction()).roundToInt() }
                            ?.let { "x$it" },
                        tooltipText = output.name
                    )
                }
            }
        }
    }
}

@Composable
private fun RaidingResourceRow(
    modifier: Modifier = Modifier,
    resources: ImmutableList<RaidResource>,
    label: String,
    fraction: () -> Float
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.small)) {
        Text(
            modifier = Modifier.fillMaxWidth(),
            text = label,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                spacing.medium,
                Alignment.CenterHorizontally
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            resources.forEach { res ->
                res.icon?.let { image ->
                    val tooltip = res.mixingTableAmount?.let {
                        res.name?.let { name ->
                            "$name\n" + stringResource(
                                SharedRes.strings.using_mixing_table.resourceId,
                                it
                            )
                        }
                    } ?: res.name
                    ItemTooltipImage(
                        imageUrl = image,
                        text = res.amount?.let { (it * fraction()).roundToInt() }?.let { "x$it" },
                        tooltipText = tooltip
                    )
                }
            }
        }
    }
}

private fun formatRaidDuration(seconds: Int): String {
    val totalMinutes = seconds / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    val remainingSeconds = seconds % 60

    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        totalMinutes > 0 -> "${minutes}m ${remainingSeconds}s"
        else -> "${seconds}s"
    }
}
