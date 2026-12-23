package pl.cuyer.rusthub.ui.feature.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.icerock.moko.resources.ImageResource
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.about_minutes
import pl.cuyer.rusthub.amount
import pl.cuyer.rusthub.chance
import pl.cuyer.rusthub.crafting
import pl.cuyer.rusthub.crates
import pl.cuyer.rusthub.domain.model.ForceWipe
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.eu
import pl.cuyer.rusthub.monthly
import pl.cuyer.rusthub.my_clones
import pl.cuyer.rusthub.onboarding_assault_rifle
import pl.cuyer.rusthub.onboarding_electric_fuse
import pl.cuyer.rusthub.onboarding_gears
import pl.cuyer.rusthub.onboarding_green_keycard
import pl.cuyer.rusthub.onboarding_hemp_clone
import pl.cuyer.rusthub.onboarding_high_quality_metal
import pl.cuyer.rusthub.onboarding_large_monument
import pl.cuyer.rusthub.onboarding_launch_site
import pl.cuyer.rusthub.onboarding_locked_crate
import pl.cuyer.rusthub.onboarding_metal_fragments
import pl.cuyer.rusthub.onboarding_metal_spring
import pl.cuyer.rusthub.onboarding_red_keycard
import pl.cuyer.rusthub.onboarding_rifle_body
import pl.cuyer.rusthub.onboarding_scrap
import pl.cuyer.rusthub.onboarding_what_to_bring
import pl.cuyer.rusthub.onboarding_wood
import pl.cuyer.rusthub.online
import pl.cuyer.rusthub.players
import pl.cuyer.rusthub.presentation.model.DetailUi
import pl.cuyer.rusthub.presentation.model.formatWipeDate
import pl.cuyer.rusthub.radiation
import pl.cuyer.rusthub.ranking
import pl.cuyer.rusthub.recycling
import pl.cuyer.rusthub.result
import pl.cuyer.rusthub.rusthub_logo
import pl.cuyer.rusthub.scientists
import pl.cuyer.rusthub.ui.designsystem.AppLabel
import pl.cuyer.rusthub.ui.designsystem.AppPill
import pl.cuyer.rusthub.ui.designsystem.DetailsRow
import pl.cuyer.rusthub.ui.designsystem.chancePercentText
import pl.cuyer.rusthub.ui.theme.GeneBeneficialContainer
import pl.cuyer.rusthub.ui.theme.GeneHarmfulContainer
import pl.cuyer.rusthub.ui.theme.GeneOnContainer
import pl.cuyer.rusthub.ui.theme.geneLineColor
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.theme.statusOnlineColor
import pl.cuyer.rusthub.ui.util.painterResource
import pl.cuyer.rusthub.util.formatLocalTime
import pl.cuyer.rusthub.weapons
import pl.cuyer.rusthub.wipe
import pl.cuyer.rusthub.wipe_notification_body
import pl.cuyer.rusthub.wipe_notification_title

// The pictures are the app's own cards holding facts the app has. They have to be right: a
// Rust player spots a wrong recipe at once, and it is the first thing they see of RustHub.
// Each has one description on its page, so nothing in here speaks for itself.

/** A server's name is the same in every language, as is the type the server list shows. */
private const val SERVER_NAME = "Rustoria.co - EU Long"
private const val SERVER_TYPE = "VANILLA"

private val CardGap = 2.dp
private val CardSidePadding = 14.dp

/** A followed server and the alert its heart brings. [progress] runs from 0 to 1. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ServersPicture(
    isCompact: Boolean,
    progress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val wipe = remember { ForceWipe.nextAfter() }
    Column(modifier = modifier.fillMaxWidth()) {
        PictureCard {
            Row(
                modifier = Modifier.padding(CardSidePadding),
                horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PictureTile(size = 48.dp) {
                    Image(
                        painter = painterResource(SharedRes.images.eu),
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
                ) {
                    if (!isCompact) {
                        Text(
                            text = stringResource(SharedRes.strings.online),
                            style = MaterialTheme.typography.labelMedium,
                            color = statusOnlineColor(),
                        )
                    }
                    Text(text = SERVER_NAME, style = MaterialTheme.typography.titleMediumEmphasized)
                    if (!isCompact) {
                        FlowRow(
                            modifier = Modifier.padding(vertical = spacing.xxsmall),
                            horizontalArrangement = Arrangement.spacedBy(spacing.small),
                            verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
                        ) {
                            AppLabel(
                                text = stringResource(SharedRes.strings.monthly).uppercase(),
                                isDense = true,
                            )
                            AppLabel(text = SERVER_TYPE, isDense = true)
                        }
                    }
                    DetailsRow(
                        details = persistentListOf(
                            DetailUi(stringResource(SharedRes.strings.players), "375/400"),
                            DetailUi(stringResource(SharedRes.strings.ranking), "12"),
                            DetailUi(
                                stringResource(SharedRes.strings.wipe),
                                remember(wipe) { formatWipeDate(wipe) },
                            ),
                        ),
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = null,
                    modifier = Modifier
                        .size(HeartSize)
                        .graphicsLayer {
                            val scale = heartScale(progress())
                            scaleX = scale
                            scaleY = scale
                        },
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        // From the middle of the heart to the alert: tapping the one brings the other.
        Box(
            modifier = Modifier
                .align(Alignment.End)
                .padding(end = CardSidePadding + HeartSize / 2 - WireWidth / 2)
                .size(width = WireWidth, height = 22.dp)
                .graphicsLayer {
                    scaleY = segment(progress(), WIRE_START, WIRE_END)
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
                .background(MaterialTheme.colorScheme.primary),
        )
        AlertCard(
            time = remember(wipe) {
                formatLocalTime(wipe.toLocalDateTime(TimeZone.currentSystemDefault()))
            },
            modifier = Modifier.graphicsLayer {
                val shown = segment(progress(), ALERT_START, 1f)
                alpha = shown
                translationY = (shown - 1f) * AlertRise.toPx()
            },
        )
    }
}

private val HeartSize = 28.dp
private val WireWidth = 2.dp
private val AlertRise = 14.dp

// When each part of the servers picture moves, as shares of its whole run.
private const val HEART_PEAK = 0.35f
private const val HEART_END = 0.5f
private const val WIRE_START = HEART_PEAK
private const val WIRE_END = 0.6f
private const val ALERT_START = HEART_END

private fun heartScale(progress: Float): Float =
    if (progress < HEART_PEAK) {
        0.6f + 0.58f * segment(progress, 0f, HEART_PEAK)
    } else {
        1.18f - 0.18f * segment(progress, HEART_PEAK, HEART_END)
    }

/** The alert as the phone shows it, in the words [NotificationPresenter] sends. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlertCard(time: String, modifier: Modifier = Modifier) {
    PictureCard(
        modifier = modifier,
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = CardSidePadding, vertical = spacing.xmedium),
            horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(SharedRes.images.rusthub_logo),
                contentDescription = null,
                modifier = Modifier.size(40.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(SharedRes.strings.wipe_notification_title),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
                Text(
                    text = stringResource(
                        SharedRes.strings.wipe_notification_body, SERVER_NAME, time,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Icon(
                imageVector = Icons.Filled.Notifications,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.inversePrimary,
            )
        }
    }
}

/** What people look up: where a gun drops and what it costs, what a component recycles into. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ItemsPicture(isCompact: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(CardGap),
    ) {
        PictureCard {
            Row(
                modifier = Modifier.padding(horizontal = CardSidePadding, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(CardSidePadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PictureTile(size = 62.dp) {
                    GameImage(SharedRes.images.onboarding_assault_rifle, 58.dp)
                }
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
                    Text(
                        text = stringResource(SharedRes.strings.onboarding_assault_rifle),
                        style = MaterialTheme.typography.titleLargeEmphasized.copy(
                            fontSize = 20.sp,
                            lineHeight = 26.sp,
                        ),
                    )
                    AppPill(text = stringResource(SharedRes.strings.weapons))
                }
            }
        }
        if (!isCompact) {
            PictureCard {
                Row(
                    modifier = Modifier.padding(horizontal = CardSidePadding, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(CardSidePadding),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.size(width = 62.dp, height = 40.dp)) {
                        GameImage(
                            image = SharedRes.images.onboarding_locked_crate,
                            size = 40.dp,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(SharedRes.strings.onboarding_locked_crate),
                            style = MaterialTheme.typography.titleSmallEmphasized,
                        )
                        DetailsRow(
                            details = persistentListOf(
                                DetailUi(
                                    stringResource(SharedRes.strings.chance),
                                    CRATE_CHANCE.chancePercentText(),
                                ),
                                DetailUi(stringResource(SharedRes.strings.amount), "1–2"),
                            ),
                        )
                    }
                }
            }
        }
        PictureCard {
            Column(
                modifier = Modifier.padding(
                    horizontal = CardSidePadding,
                    vertical = spacing.xxmedium,
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
            ) {
                Text(
                    text = stringResource(SharedRes.strings.crafting),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ItemAmount(SharedRes.images.onboarding_high_quality_metal, "50")
                    ItemAmount(SharedRes.images.onboarding_wood, "200")
                    ItemAmount(SharedRes.images.onboarding_metal_spring, "4")
                    ItemAmount(SharedRes.images.onboarding_rifle_body, "1")
                }
            }
        }
        PictureCard(modifier = Modifier.padding(top = spacing.xsmall)) {
            Row(
                modifier = Modifier.padding(horizontal = CardSidePadding, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PictureTile(size = 48.dp) {
                    GameImage(SharedRes.images.onboarding_gears, 42.dp)
                }
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.xxmedium)) {
                        Text(
                            text = stringResource(SharedRes.strings.onboarding_gears),
                            modifier = Modifier.alignByBaseline(),
                            style = MaterialTheme.typography.titleSmallEmphasized,
                        )
                        Text(
                            text = stringResource(SharedRes.strings.recycling),
                            modifier = Modifier.alignByBaseline(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(CardSidePadding),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Recycling,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        ItemAmount(SharedRes.images.onboarding_scrap, "10", size = 28.dp)
                        ItemAmount(
                            SharedRes.images.onboarding_metal_fragments, "12–13", size = 28.dp,
                        )
                    }
                }
            }
        }
    }
}

/** The Assault Rifle's share of a Locked Crate, as the app's own item data has it. */
private const val CRATE_CHANCE = 0.284

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ItemAmount(image: ImageResource, amount: String, size: Dp = 34.dp) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GameImage(image, size)
        Text(text = amount, style = MaterialTheme.typography.titleSmallEmphasized)
    }
}

/** A monument as its own page opens: the map, what waits there and what to take along. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MonumentPicture(isCompact: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(CardGap),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isCompact) 64.dp else 104.dp)
                .clip(MaterialTheme.shapes.extraSmall),
        ) {
            Image(
                painter = painterResource(SharedRes.images.onboarding_launch_site),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
            )
            Box(modifier = Modifier.matchParentSize().background(MapShade))
            FlowRow(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = spacing.xmedium, vertical = spacing.small),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                // The low map is dark for one line only, so there the type gives way to the name.
                maxLines = if (isCompact) 1 else Int.MAX_VALUE,
            ) {
                Text(
                    text = stringResource(SharedRes.strings.onboarding_launch_site),
                    modifier = Modifier.alignByBaseline(),
                    style = MaterialTheme.typography.titleLargeEmphasized.copy(
                        fontSize = 20.sp,
                        lineHeight = 26.sp,
                    ),
                    color = Color.White,
                )
                Text(
                    text = stringResource(SharedRes.strings.onboarding_large_monument),
                    modifier = Modifier.alignByBaseline(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnMapShade,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(CardGap)) {
            MonumentFact("52", SharedRes.strings.radiation)
            MonumentFact("8", SharedRes.strings.scientists)
            MonumentFact("85", SharedRes.strings.crates)
        }
        if (!isCompact) {
            Text(
                text = stringResource(SharedRes.strings.onboarding_what_to_bring),
                modifier = Modifier.padding(top = spacing.xxmedium, bottom = spacing.xsmall),
                style = MaterialTheme.typography.titleSmallEmphasized,
            )
        }
        Row(
            modifier = Modifier
                .padding(top = if (isCompact) spacing.small else 0.dp)
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(CardGap),
        ) {
            MonumentNeed(
                SharedRes.images.onboarding_green_keycard, 1,
                SharedRes.strings.onboarding_green_keycard,
            )
            MonumentNeed(
                SharedRes.images.onboarding_electric_fuse, 2,
                SharedRes.strings.onboarding_electric_fuse,
            )
            MonumentNeed(
                SharedRes.images.onboarding_red_keycard, 1,
                SharedRes.strings.onboarding_red_keycard,
            )
        }
    }
}

// The map is dark ground in both themes, so what is written on it is light in both.
private val MapShade = Brush.verticalGradient(
    0.25f to Color(0x0012100D),
    0.88f to Color(0xE012100D),
)
private val OnMapShade = Color(0xFFF1E9DC)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RowScope.MonumentFact(value: String, label: StringResource) {
    PictureCard(
        modifier = Modifier.weight(1f),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Column(modifier = Modifier.padding(9.dp)) {
            Text(text = value, style = MaterialTheme.typography.titleLargeEmphasized)
            // A third of a small phone is narrower than some of these words.
            Text(
                text = stringResource(label),
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 12.sp),
                maxLines = 1,
                // The letter spacing would not shrink with the letters.
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RowScope.MonumentNeed(image: ImageResource, count: Int, name: StringResource) {
    PictureCard(modifier = Modifier.weight(1f).fillMaxHeight()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xsmall, vertical = spacing.xxmedium),
            verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GameImage(image, 48.dp)
            Text(
                text = monumentNeedText(count, stringResource(name)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun monumentNeedText(count: Int, name: String) = buildAnnotatedString {
    withStyle(
        SpanStyle(
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = MaterialTheme.typography.bodySmallEmphasized.fontWeight,
        ),
    ) { append("$count×") }
    append(' ')
    append(name)
}

/** Four mediocre clones and the one they are sure to make: per slot, two good genes beat a bad. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GenesPicture(isCompact: Boolean, modifier: Modifier = Modifier) {
    val gap = if (isCompact) 5.dp else 6.dp
    PictureCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(
                start = CardSidePadding,
                top = if (isCompact) 10.dp else 12.dp,
                end = CardSidePadding,
                bottom = if (isCompact) 12.dp else 14.dp,
            ),
        ) {
            Row(
                modifier = Modifier.padding(bottom = if (isCompact) 4.dp else 6.dp),
                horizontalArrangement = Arrangement.spacedBy(spacing.xxmedium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GameImage(
                    image = SharedRes.images.onboarding_hemp_clone,
                    size = if (isCompact) 22.dp else 26.dp,
                )
                Text(
                    text = stringResource(SharedRes.strings.my_clones),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                CrossParents.forEach { parent ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        parent.forEachIndexed { slot, gene ->
                            GeneCell(
                                gene = gene,
                                isPassedOn = gene == CrossResult[slot],
                                height = if (isCompact) 25.dp else 32.dp,
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = if (isCompact) 6.dp else 12.dp,
                        bottom = if (isCompact) 4.dp else 8.dp,
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(SharedRes.strings.result),
                    modifier = Modifier.alignByBaseline(),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
                Text(
                    text = stringResource(SharedRes.strings.about_minutes, CROSS_MINUTES),
                    modifier = Modifier.alignByBaseline(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                CrossResult.forEach { gene ->
                    GeneCell(
                        gene = gene,
                        isPassedOn = true,
                        height = if (isCompact) 38.dp else 46.dp,
                        isLarge = true,
                    )
                }
            }
        }
    }
}

internal val CrossParents = listOf("GXGYWY", "GGXHYY", "WGYYHX", "XHGXYG").map(::genes)
internal val CrossResult = genes("GGGYYY")
private const val CROSS_MINUTES = 20

private fun genes(symbols: String): List<Gene> = symbols.map { checkNotNull(Gene.fromSymbol(it)) }

/** Filled when the clone made has this gene in this slot, an outline when it loses it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RowScope.GeneCell(
    gene: Gene,
    isPassedOn: Boolean,
    height: Dp,
    isLarge: Boolean = false,
) {
    val line = geneLineColor(gene.isBeneficial)
    val chip = if (gene.isBeneficial) GeneBeneficialContainer else GeneHarmfulContainer
    Surface(
        modifier = Modifier.weight(1f).height(height),
        shape = MaterialTheme.shapes.small,
        color = if (isPassedOn) chip else Color.Transparent,
        contentColor = if (isPassedOn) GeneOnContainer else line,
        border = if (isPassedOn) null else BorderStroke(1.dp, line),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = gene.symbol.toString(),
                style = if (isLarge) {
                    MaterialTheme.typography.titleLargeEmphasized
                } else {
                    MaterialTheme.typography.titleSmallEmphasized
                },
            )
        }
    }
}

@Composable
private fun PictureCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraSmall,
        color = color,
        contentColor = contentColor,
        content = content,
    )
}

@Composable
private fun PictureTile(size: Dp, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(MaterialTheme.shapes.extraSmall)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
internal fun GameImage(image: ImageResource, size: Dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(image),
        contentDescription = null,
        modifier = modifier.size(size),
    )
}
