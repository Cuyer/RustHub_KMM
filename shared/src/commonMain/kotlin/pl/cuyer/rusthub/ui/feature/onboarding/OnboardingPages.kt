package pl.cuyer.rusthub.ui.feature.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.base_segment_electricity
import pl.cuyer.rusthub.items
import pl.cuyer.rusthub.monuments
import pl.cuyer.rusthub.onboarding_electric_fuse
import pl.cuyer.rusthub.onboarding_electricity_picture
import pl.cuyer.rusthub.onboarding_electricity_text
import pl.cuyer.rusthub.onboarding_electricity_title
import pl.cuyer.rusthub.onboarding_genetics
import pl.cuyer.rusthub.onboarding_genetics_picture
import pl.cuyer.rusthub.onboarding_genetics_text
import pl.cuyer.rusthub.onboarding_genetics_title
import pl.cuyer.rusthub.onboarding_green_keycard
import pl.cuyer.rusthub.onboarding_items_picture
import pl.cuyer.rusthub.onboarding_items_text
import pl.cuyer.rusthub.onboarding_items_title
import pl.cuyer.rusthub.onboarding_monuments_picture
import pl.cuyer.rusthub.onboarding_monuments_text
import pl.cuyer.rusthub.onboarding_monuments_title
import pl.cuyer.rusthub.onboarding_pages_label
import pl.cuyer.rusthub.onboarding_red_keycard
import pl.cuyer.rusthub.onboarding_servers_picture
import pl.cuyer.rusthub.onboarding_servers_text
import pl.cuyer.rusthub.onboarding_servers_title
import pl.cuyer.rusthub.servers
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.prefersReducedMotion

/** One thing the app does: a sentence about it and a picture of the screen that does it. */
internal enum class OnboardingPage(
    /** The section's name in the app, where it has one. */
    val section: StringResource,
    val title: StringResource,
    val text: StringResource,
    val picture: StringResource,
    val icon: ImageVector,
    /** What the picture needs in full, and without the rows it can do without. */
    val fullHeight: Dp,
    val compactHeight: Dp,
) {
    SERVERS(
        section = SharedRes.strings.servers,
        title = SharedRes.strings.onboarding_servers_title,
        text = SharedRes.strings.onboarding_servers_text,
        picture = SharedRes.strings.onboarding_servers_picture,
        icon = Icons.AutoMirrored.Filled.List,
        fullHeight = 260.dp,
        compactHeight = 203.dp,
    ),
    ITEMS(
        section = SharedRes.strings.items,
        title = SharedRes.strings.onboarding_items_title,
        text = SharedRes.strings.onboarding_items_text,
        picture = SharedRes.strings.onboarding_items_picture,
        icon = Icons.Filled.Inventory,
        fullHeight = 293.dp,
        compactHeight = 237.dp,
    ),
    MONUMENTS(
        section = SharedRes.strings.monuments,
        title = SharedRes.strings.onboarding_monuments_title,
        text = SharedRes.strings.onboarding_monuments_text,
        picture = SharedRes.strings.onboarding_monuments_picture,
        icon = Icons.Filled.AccountBalance,
        fullHeight = 298.dp,
        compactHeight = 228.dp,
    ),
    ELECTRICITY(
        section = SharedRes.strings.base_segment_electricity,
        title = SharedRes.strings.onboarding_electricity_title,
        text = SharedRes.strings.onboarding_electricity_text,
        picture = SharedRes.strings.onboarding_electricity_picture,
        icon = Icons.Filled.Bolt,
        fullHeight = 242.dp,
        compactHeight = 224.dp,
    ),
    GENETICS(
        section = SharedRes.strings.onboarding_genetics,
        title = SharedRes.strings.onboarding_genetics_title,
        text = SharedRes.strings.onboarding_genetics_text,
        picture = SharedRes.strings.onboarding_genetics_picture,
        icon = GeneticsIcon,
        fullHeight = 293.dp,
        compactHeight = 233.dp,
    ),
}

/** The board takes what room there is, up to this. */
private val BoardMaxHeight = 300.dp

/** Text and pictures keep to this width on a window wider than a phone. */
internal val OnboardingContentMaxWidth = 480.dp

@Composable
internal fun OnboardingPager(pagerState: PagerState, modifier: Modifier = Modifier) {
    val isStill = prefersReducedMotion()
    var hasPlayed by rememberSaveable { mutableStateOf(false) }
    val intro = remember { Animatable(if (hasPlayed || isStill) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (intro.value == 1f) return@LaunchedEffect
        intro.animateTo(1f, tween(INTRO_MS, delayMillis = INTRO_DELAY_MS, easing = LinearEasing))
        hasPlayed = true
    }
    BoxWithConstraints(modifier = modifier) {
        val area = maxHeight
        val fit = rememberPageFit(
            width = minOf(maxWidth, OnboardingContentMaxWidth) - spacing.medium * 2,
            area = area,
        )
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { index ->
            PageContent(
                page = OnboardingPage.entries[index],
                fit = fit,
                area = area,
                isInFront = pagerState.settledPage == index,
                intro = { intro.value },
            )
        }
    }
}

private const val INTRO_MS = 1_300
private const val INTRO_DELAY_MS = 300
private val IntroEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** How far a part that moves between [start] and [end] of the run has got, 0 to 1. */
internal fun segment(progress: Float, start: Float, end: Float): Float =
    IntroEasing.transform(((progress - start) / (end - start)).coerceIn(0f, 1f))

/**
 * How the pages are set in the room they have. All five share one title size, so that a swipe
 * never resizes it; a picture leaves rows out only on the page that is short of room.
 */
@Immutable
private data class PageFit(
    val titleStyle: TextStyle,
    val hasText: Boolean,
    val compactPages: Set<OnboardingPage>,
    val boardHeight: Dp,
)

private val TitleSizes = listOf(32.sp to 38.sp, 28.sp to 33.sp, 24.sp to 29.sp)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun rememberPageFit(width: Dp, area: Dp): PageFit {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    val pages = OnboardingPage.entries
    val titles = pages.map { stringResource(it.title) }
    val texts = pages.map { stringResource(it.text) }
    val needs = listOf(
        stringResource(SharedRes.strings.onboarding_green_keycard),
        stringResource(SharedRes.strings.onboarding_electric_fuse),
        stringResource(SharedRes.strings.onboarding_red_keycard),
    )
    val titleStyle = MaterialTheme.typography.headlineLargeEmphasized
    val textStyle = MaterialTheme.typography.bodyLarge
    val needStyle = MaterialTheme.typography.bodySmall
    return remember(width, area, density, titles, texts, needs, titleStyle, textStyle) {
        with(density) {
            fun lines(text: String, style: TextStyle, within: Dp) =
                measurer.measure(
                    text = text,
                    style = style,
                    constraints = Constraints(maxWidth = within.roundToPx()),
                )

            val pictureScale = fontScale.coerceIn(1f, PICTURE_MAX_FONT_SCALE)
            // The names under a monument's three items take a second line in some languages.
            val needRows = needs.maxOf {
                lines("2× $it", needStyle, (width - 4.dp) / 3 - 8.dp).lineCount
            }
            fun OnboardingPage.picture(isCompact: Boolean): Dp {
                val height = if (isCompact) compactHeight else fullHeight
                val wrapped = if (this == OnboardingPage.MONUMENTS) 16.dp * (needRows - 1) else 0.dp
                return (height + wrapped) * pictureScale + picturePadding(isCompact) * 2
            }

            // A title breaks where its translator broke it, so a size that wraps is too big.
            val styles = TitleSizes.map { (size, line) -> titleStyle.sized(size, line) }
            val fitting = styles.filter { style ->
                titles.all { lines(it, style, width).lineCount <= it.count('\n'::equals) + 1 }
            }.ifEmpty { styles.takeLast(1) }
            // Larger type is for reading, so it scrolls before it costs the sentence.
            val keepsText = fontScale > 1.1f && area >= 340.dp
            val looks = fitting.map { it to true } +
                if (keepsText) emptyList() else fitting.map { it to false }

            fun words(index: Int, style: TextStyle, hasText: Boolean): Dp {
                val title = lines(titles[index], style, width).size.height.toDp()
                val text = lines(texts[index], textStyle, width).size.height.toDp()
                return if (hasText) title + 8.dp + text else title
            }

            fun fits(index: Int, look: Pair<TextStyle, Boolean>, isCompact: Boolean) =
                words(index, look.first, look.second) + pages[index].picture(isCompact) <= area

            val look = looks.firstOrNull { look ->
                pages.indices.all { fits(it, look, isCompact = true) }
            } ?: if (keepsText) fitting.last() to true else looks.last()
            val compact = pages.filterNot { fits(it.ordinal, look, isCompact = false) }.toSet()
            val board = OnboardingPage.ELECTRICITY
            // Less a little: each part rounds to whole pixels, and one too many would scroll.
            val boardRoom = area - words(board.ordinal, look.first, look.second) -
                picturePadding(board in compact) * 2 - 2.dp
            PageFit(
                titleStyle = look.first,
                hasText = look.second,
                compactPages = compact,
                boardHeight = boardRoom.coerceIn(board.compactHeight, BoardMaxHeight),
            )
        }
    }
}

private fun TextStyle.sized(size: TextUnit, line: TextUnit) =
    copy(fontSize = size, lineHeight = line, letterSpacing = (-0.3).sp)

private fun picturePadding(isCompact: Boolean): Dp = if (isCompact) 6.dp else 12.dp

/** Past this the cards of a picture stop looking like the app's; its description says the rest. */
private const val PICTURE_MAX_FONT_SCALE = 1.3f

@Immutable
private data class PageLook(
    val titleStyle: TextStyle,
    val hasText: Boolean,
    val isCompact: Boolean,
)

@Composable
private fun PageContent(
    page: OnboardingPage,
    fit: PageFit,
    area: Dp,
    isInFront: Boolean,
    intro: () -> Float,
) {
    Crossfade(
        targetState = PageLook(fit.titleStyle, fit.hasText, page in fit.compactPages),
        animationSpec = if (prefersReducedMotion()) {
            snap()
        } else {
            MaterialTheme.motionScheme.defaultEffectsSpec()
        },
        label = "onboarding-page",
    ) { look ->
        val scroll = rememberScrollState()
        Box(modifier = Modifier.fillMaxSize()) {
            // Between the words and nothing, so the picture stands in the middle of the rest.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .heightIn(min = area),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PageWords(page = page, look = look)
                PagePicture(
                    page = page,
                    isCompact = look.isCompact,
                    boardHeight = fit.boardHeight,
                    isInFront = isInFront,
                    intro = intro,
                )
                Spacer(modifier = Modifier)
            }
            if (scroll.canScrollForward) {
                HorizontalDivider(modifier = Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

@Composable
private fun PageWords(page: OnboardingPage, look: PageLook) {
    Column(
        modifier = Modifier
            .widthIn(max = OnboardingContentMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = spacing.medium),
        verticalArrangement = Arrangement.spacedBy(spacing.xxmedium),
    ) {
        Text(
            text = stringResource(page.title),
            modifier = Modifier.semantics { heading() },
            style = look.titleStyle,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (look.hasText) {
            Text(
                text = stringResource(page.text),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PagePicture(
    page: OnboardingPage,
    isCompact: Boolean,
    boardHeight: Dp,
    isInFront: Boolean,
    intro: () -> Float,
) {
    val description = stringResource(page.picture)
    val density = LocalDensity.current
    val pictureDensity = remember(density) {
        Density(density.density, density.fontScale.coerceAtMost(PICTURE_MAX_FONT_SCALE))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Image
            }
            .padding(vertical = picturePadding(isCompact)),
        contentAlignment = Alignment.TopCenter,
    ) {
        CompositionLocalProvider(
            LocalDensity provides if (density.fontScale > PICTURE_MAX_FONT_SCALE) {
                pictureDensity
            } else {
                density
            },
        ) {
            val inset = Modifier
                .widthIn(max = OnboardingContentMaxWidth)
                .padding(horizontal = spacing.medium)
            when (page) {
                OnboardingPage.SERVERS -> ServersPicture(isCompact, intro, inset)
                OnboardingPage.ITEMS -> ItemsPicture(isCompact, inset)
                OnboardingPage.MONUMENTS -> MonumentPicture(isCompact, inset)
                OnboardingPage.ELECTRICITY -> ElectricityPicture(
                    height = boardHeight,
                    contentWidth = OnboardingContentMaxWidth,
                    isRunning = isInFront,
                )
                OnboardingPage.GENETICS -> GenesPicture(isCompact, inset)
            }
        }
    }
}

/** The five sections as icons, the open one with its name: page dots that say what they are. */
@Composable
internal fun PageStrip(pagerState: PagerState, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val isStill = prefersReducedMotion()
    val label = stringResource(SharedRes.strings.onboarding_pages_label)
    Row(
        modifier = modifier
            .semantics { contentDescription = label }
            .selectableGroup(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OnboardingPage.entries.forEach { page ->
            val isSelected = pagerState.targetPage == page.ordinal
            PageTab(
                page = page,
                isSelected = isSelected,
                isStill = isStill,
                // The four icons are measured first, and the name has what they leave.
                modifier = if (isSelected) Modifier.weight(1f, fill = false) else Modifier,
                onClick = {
                    scope.launch {
                        if (isStill) {
                            pagerState.scrollToPage(page.ordinal)
                        } else {
                            pagerState.animateScrollToPage(page.ordinal)
                        }
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PageTab(
    page: OnboardingPage,
    isSelected: Boolean,
    isStill: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = stringResource(page.section)
    val container = MaterialTheme.colorScheme.secondaryContainer
    val pill by animateColorAsState(if (isSelected) container else container.copy(alpha = 0f))
    val ink by animateColorAsState(
        if (isSelected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
    // The touch target is taller than the pill, so the press is drawn on the pill alone.
    val interactions = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .height(TabHeight)
            .widthIn(min = TabMinWidth)
            .selectable(
                selected = isSelected,
                interactionSource = interactions,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .height(36.dp)
                .clip(CircleShape)
                .background(pill)
                .indication(interactions, LocalIndication.current)
                .padding(horizontal = 11.dp)
                .clearAndSetSemantics { },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = page.icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = ink,
            )
            AnimatedVisibility(
                visible = isSelected,
                enter = if (isStill) fadeIn(snap()) else fadeIn() + expandHorizontally(),
                exit = if (isStill) fadeOut(snap()) else fadeOut() + shrinkHorizontally(),
            ) {
                Text(
                    text = name,
                    modifier = Modifier.padding(start = spacing.small, end = spacing.xsmall),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = ink,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                )
            }
        }
    }
}

private val TabHeight = 48.dp
private val TabMinWidth = 44.dp

/** Two strands and their rungs. Material has no DNA in the icons the app ships. */
private val GeneticsIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Genetics",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes(
            "M7 2.5c0 5 10 5 10 9.5s-10 4.5-10 9.5M17 2.5c0 5-10 5-10 9.5s10 4.5 10 9.5" +
                "M8.5 12h7M9 4.8h6M9 19.2h6",
        ),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2.2f,
        strokeLineCap = StrokeCap.Round,
    ).build()
}
