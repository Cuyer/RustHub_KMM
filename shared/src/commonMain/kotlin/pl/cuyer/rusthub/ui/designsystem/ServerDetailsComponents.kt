package pl.cuyer.rusthub.ui.designsystem

import pl.cuyer.rusthub.domain.model.ServerStatus
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import pl.cuyer.rusthub.ui.designsystem.AppAdaptiveTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import pl.cuyer.rusthub.ui.designsystem.appExitUntilCollapsedScrollBehavior
import pl.cuyer.rusthub.ui.util.painterResource
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import coil3.compose.SubcomposeAsyncImage
import dev.icerock.moko.permissions.PermissionsController
import pl.cuyer.rusthub.ui.util.PermissionsBindEffect
import pl.cuyer.rusthub.ui.util.isAutomatedRun
import androidx.compose.runtime.LaunchedEffect
import kotlinx.collections.immutable.ImmutableList
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.back
import pl.cuyer.rusthub.error_fetching_server_data
import pl.cuyer.rusthub.error_image_emote
import pl.cuyer.rusthub.icon_to_copy_ip_address
import pl.cuyer.rusthub.ip
import pl.cuyer.rusthub.no_connection
import pl.cuyer.rusthub.offline
import pl.cuyer.rusthub.online
import pl.cuyer.rusthub.other_options
import pl.cuyer.rusthub.players
import pl.cuyer.rusthub.refresh
import pl.cuyer.rusthub.rust_map_image
import pl.cuyer.rusthub.server_header_image
import pl.cuyer.rusthub.share
import pl.cuyer.rusthub.ui.designsystem.AppFigure
import pl.cuyer.rusthub.ui.designsystem.figureAutoSize
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.AppMetricCell
import pl.cuyer.rusthub.ui.designsystem.AppMetricGrid
import pl.cuyer.rusthub.ui.designsystem.AppMetricGridDefaults
import pl.cuyer.rusthub.ui.designsystem.AppPullToRefreshBox
import pl.cuyer.rusthub.ui.designsystem.MapDialog
import pl.cuyer.rusthub.ui.designsystem.MonumentSectionCard
import pl.cuyer.rusthub.ui.designsystem.WipeAlertPromptSheet
import pl.cuyer.rusthub.ui.designsystem.ServerDetailsShimmer
import pl.cuyer.rusthub.ui.designsystem.ServerFollowToggle
import pl.cuyer.rusthub.ui.designsystem.ServerWebsite
import pl.cuyer.rusthub.ui.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.ui.designsystem.rememberImageRequest
import pl.cuyer.rusthub.ui.designsystem.riseIn
import pl.cuyer.rusthub.ui.designsystem.shimmer
import androidx.compose.animation.AnimatedContent
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.theme.richTextHighlightColor
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.statusOfflineColor
import pl.cuyer.rusthub.ui.theme.statusOnlineColor
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.prefersReducedMotion
import pl.cuyer.rusthub.ui.util.rememberScreenHeightDp
import pl.cuyer.rusthub.domain.model.toImageResource
import pl.cuyer.rusthub.presentation.features.server.ServerDescriptionSectionUi
import pl.cuyer.rusthub.presentation.features.server.ServerDetailCellUi
import pl.cuyer.rusthub.presentation.features.server.ServerDetailSectionUi
import pl.cuyer.rusthub.presentation.features.server.ServerDetailValueTone
import pl.cuyer.rusthub.presentation.features.server.ServerDetailsAction
import pl.cuyer.rusthub.presentation.features.server.ServerDetailsSectionsUi
import pl.cuyer.rusthub.presentation.features.server.ServerDetailsState
import pl.cuyer.rusthub.presentation.features.server.ServerGeneralInfoSectionUi
import pl.cuyer.rusthub.presentation.features.server.ServerLinkUi
import pl.cuyer.rusthub.presentation.features.server.ServerMapInfoSectionUi
import pl.cuyer.rusthub.presentation.features.server.ServerWipeHeroUi

/*
 * Building blocks of the server details pages, shared by the PC and console screens.
 * Moved verbatim from ServerDetailsScreen; only visibility changed.
 */

/**
 * [availableWidth] is the full pane width. The scroll column insets the sections by
 * `spacing.xmedium` and every grid insets its cells by another `spacing.xmedium`, both edges
 * each, so all four come off before the cells are counted.
 */
@Composable
internal fun serverMetricColumnCount(availableWidth: Dp): Int {
    return AppMetricGridDefaults.columnCount(availableWidth - spacing.xmedium * 4)
}

/**
 * The wipe countdown and the player count, at the top of the page.
 *
 * These were the two facts hardest to reach: next wipe was the seventh of eleven identical grid
 * cells, and the player count lived only in the top bar's subtitle, which collapses away on the
 * first scroll. Both now answer at figure scale before anything else is read, and the cells they
 * duplicate are gone from the grid below.
 *
 * The accent escalates the way the force-wipe banner on the server list does: quiet primary while
 * the wipe is context, the tertiary "wipe amber" inside the last day, when the answer changes
 * whether it is worth building anything else today.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ServerWipeHero(
    hero: ServerWipeHeroUi,
    modifier: Modifier = Modifier,
) {
    val accent = if (hero.isWipeImminent) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.primary
    }
    MonumentSectionCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.xmedium),
            verticalArrangement = Arrangement.spacedBy(spacing.xmedium)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
                verticalAlignment = Alignment.Top
            ) {
                hero.wipeValue?.let { value ->
                    ServerHeroFigure(
                        label = hero.wipeLabel,
                        value = value,
                        caption = hero.wipeDate,
                        valueColor = accent,
                        valueStyle = MaterialTheme.typography.headlineMediumEmphasized,
                        modifier = Modifier.weight(1f)
                    )
                }
                hero.playersValue?.let { value ->
                    ServerHeroFigure(
                        label = hero.playersLabel,
                        value = value,
                        caption = hero.statusLabel,
                        captionColor = hero.statusTone.toColor(),
                        valueStyle = MaterialTheme.typography.headlineSmallEmphasized,
                        modifier = Modifier.weight(1f),
                        // Pushed to the far edge only when it is the second half of a pair; on a
                        // server with no wipe schedule it is the whole hero, and right-aligning a
                        // lone eyebrow, figure and caption of three different widths just makes a
                        // ragged left edge.
                        horizontalAlignment = if (hero.wipeValue != null) {
                            Alignment.End
                        } else {
                            Alignment.Start
                        }
                    )
                }
            }
            hero.cycleProgress?.let { progress ->
                ServerCycleRail(
                    label = hero.cycleLabel,
                    progress = progress,
                    fillColor = accent,
                    imminent = hero.isWipeImminent
                )
            }
        }
    }
}

/** An eyebrow, a figure and a caption - the hero's unit, merged into one screen-reader stop. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ServerHeroFigure(
    label: String,
    value: String,
    valueStyle: TextStyle,
    modifier: Modifier = Modifier,
    caption: String? = null,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    captionColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
) {
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
        horizontalAlignment = horizontalAlignment
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            letterSpacing = ServerHeroEyebrowTracking,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        // One line always: a countdown or a player count split over two lines
        // reads as two figures. It shrinks to fit the tile instead.
        AppFigure(
            text = value,
            style = valueStyle,
            color = valueColor,
            maxLines = 1,
            textAlign = if (horizontalAlignment == Alignment.End) TextAlign.End else null,
            autoSize = figureAutoSize(valueStyle)
        )
        caption?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = captionColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Progress through this server's wipe cycle, as Material's wavy linear indicator.
 *
 * Answers what the countdown cannot: how far into the current wipe we already are. The wave's
 * amplitude is state, not decoration - flat while the wipe is context, a full travelling wave
 * inside the last day, and flat for a reader who asked the OS for less motion. The countdown
 * above already says the number, so announcing the rail again is noise.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ServerCycleRail(
    label: String,
    progress: Float,
    fillColor: Color,
    imminent: Boolean,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = prefersReducedMotion()
    val waveAmplitude by animateFloatAsState(
        targetValue = if (imminent && !reduceMotion) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.slowEffectsSpec(),
        label = "server-cycle-wave",
    )
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.xsmall)
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            letterSpacing = ServerHeroEyebrowTracking,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        LinearWavyProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {},
            color = fillColor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            amplitude = { waveAmplitude },
        )
    }
}

private val ServerHeroEyebrowTracking = 0.08.em

/**
 * The container every section on this page is built from.
 *
 * Was a `Surface` on `shapes.extraSmall` - 2dp, the app's smallest radius, meant for chips and
 * inline bars - with a hairline divider under the title. Four of those stacked read as one flat
 * column with no visible grouping at all, so it now shares [MonumentSectionCard]'s 10dp radius
 * with the monument pages: one shape for "a section" across the app. The divider is replaced by
 * the filled header band the item details cards use, which separates title from body by tone
 * rather than by a 1px line.
 *
 * Children are spaced by `xmedium` rather than the old `xsmall`: at 4dp the header image, the
 * fact grid, the IP row and the website link were nearly touching.
 */
@Composable
internal fun ServerSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    MonumentSectionCard(modifier = modifier) {
        Column {
            ServerSectionHeader(title = title)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    // Only the bottom: the header band supplies the top inset, and children that
                    // need side insets carry their own so the header image can still bleed.
                    .padding(bottom = spacing.xmedium),
                verticalArrangement = Arrangement.spacedBy(spacing.xmedium),
                content = content
            )
        }
    }
}

/** The filled title band: a `secondaryContainer` plate led by a primary accent stripe. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ServerSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(color = MaterialTheme.colorScheme.secondaryContainer)
            .semantics { heading() }
            .padding(horizontal = spacing.xmedium, vertical = spacing.xmedium),
        horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(SectionAccentStripeWidth)
                .height(SectionAccentStripeHeight)
                .background(
                    color = MaterialTheme.colorScheme.primary,
                    shape = MaterialTheme.shapes.small,
                )
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val SectionAccentStripeWidth = 4.dp
private val SectionAccentStripeHeight = 28.dp

/**
 * The page's fact grid.
 *
 * Was hand-rolled: its own row chunking, its own 176dp/12dp sizing, and values rendered as plain
 * `Text` with proportional digits, so a column of numbers never lined up. [AppMetricGrid] already
 * owns all of that, plus the tonal tile and the merged label/value semantics; the two facts that
 * needed more than a `title`/`value` pair - a coloured status and a country flag - are what
 * [AppMetricCell]'s `valueColor` and `leadingContent` are for.
 *
 * [columnCount] comes from the page's single `BoxWithConstraints` rather than being measured per
 * grid, which is why the self-measuring default is not used here.
 */
@Composable
internal fun ServerMetricGrid(
    cells: ImmutableList<ServerDetailCellUi>,
    columnCount: Int,
    modifier: Modifier = Modifier,
) {
    AppMetricGrid(
        items = cells,
        modifier = modifier,
        columnCount = columnCount,
        // Server values wrap - "United Kingdom", a wipe date with its relative time - so without
        // this a row of tinted tiles is three different heights and stops reading as one row.
        equalRowHeights = true
    ) { cell, cellModifier ->
        AppMetricCell(
            label = cell.label,
            value = cell.value,
            modifier = cellModifier,
            valueColor = cell.tone.toColor(),
            // Three lines, not the numeric grids' two: "Last wipe" prints a date plus a relative
            // time in one value, and at two lines it truncated mid-parenthesis.
            valueMaxLines = ServerMetricValueMaxLines,
            leadingContent = cell.flag?.let { flag ->
                {
                    Image(
                        painter = painterResource(flag.toImageResource()),
                        // Silent: the cell's value is the country's name, and the tile is one
                        // merged node, so describing the flag repeats what is about to be read.
                        contentDescription = null,
                        modifier = Modifier.size(ServerFlagSize)
                    )
                }
            }
        )
    }
}

private val ServerFlagSize = 22.dp
private const val ServerMetricValueMaxLines = 3

@Composable
private fun ServerDetailValueTone.toColor(): Color {
    return when (this) {
        ServerDetailValueTone.DEFAULT -> MaterialTheme.colorScheme.onSurface
        ServerDetailValueTone.SUCCESS -> statusOnlineColor()
        ServerDetailValueTone.ERROR -> statusOfflineColor()
    }
}

@Composable
internal fun ServerLink(
    link: ServerLinkUi,
    modifier: Modifier = Modifier,
) {
    AppListItem(
        modifier = modifier,
        colors = AppListItemDefaults.colors(containerColor = Color.Transparent),
        content = {
            ServerWebsite(
                modifier = Modifier.fillMaxWidth(),
                label = link.label,
                website = link.website,
                alias = link.alias,
                urlColor = MaterialTheme.colorScheme.primary,
            )
        },
    )
}
