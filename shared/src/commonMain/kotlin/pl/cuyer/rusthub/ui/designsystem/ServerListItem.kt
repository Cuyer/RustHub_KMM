package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import pl.cuyer.rusthub.ui.util.painterResource
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.favourites
import pl.cuyer.rusthub.offline
import pl.cuyer.rusthub.online
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.domain.model.Flag
import pl.cuyer.rusthub.domain.model.toImageResource
import pl.cuyer.rusthub.presentation.model.DetailUi

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ServerListItem(
    modifier: Modifier = Modifier,
    serverName: String,
    isOnline: Boolean,
    flag: Flag?,
    labels: ImmutableList<String>,
    details: ImmutableList<DetailUi>,
    /**
     * Shown above the name in place of the online status, in a neutral colour, and the flag
     * tile is left out. For servers whose live status the app does not know.
     */
    overline: String? = null,
    isVerified: Boolean = false,
    isFavourite: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
    /**
     * Makes the heart a control rather than a badge.
     *
     * Null keeps the read-only badge, for the pickers that show servers without
     * offering to follow them.
     */
    onToggleFollow: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
) {
    val statusText = if (isOnline) {
        stringResource(SharedRes.strings.online)
    } else {
        stringResource(SharedRes.strings.offline)
    }
    val overlineText = serverListItemOverline(statusText, overline)
    val favouriteText = stringResource(SharedRes.strings.favourites)
    val semanticsDescription = buildString {
        append(serverName)
        append(", ")
        append(overlineText)
        if (isFavourite) {
            append(", ")
            append(favouriteText)
        }
    }
    AppListItem(
        onClick = onClick,
        enabled = enabled,
        onLongClick = onLongClick,
        onLongClickLabel = onLongClickLabel,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .wrapContentHeight()
            .semantics {
                contentDescription = semanticsDescription
            },
        leadingContent = if (overline == null) {
            {
                Surface(
                    modifier = Modifier.size(48.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = MaterialTheme.shapes.extraSmall,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            modifier = Modifier.size(28.dp),
                            painter = painterResource(flag.toImageResource()),
                            contentDescription = null,
                        )
                    }
                }
            }
        } else {
            null
        },
        overlineContent = {
            Text(
                text = overlineText,
                color = when {
                    overline != null -> MaterialTheme.colorScheme.onSurfaceVariant
                    isOnline -> pl.cuyer.rusthub.ui.theme.statusOnlineColor()
                    else -> pl.cuyer.rusthub.ui.theme.statusOfflineColor()
                },
            )
        },
        // One control, because there is one concept: the heart means followed,
        // and following a server is what arms its wipe alert. The bell that
        // used to sit next to it marked a second opt-in that no longer exists.
        trailingContent = if (onToggleFollow != null) {
            { ServerFollowToggle(isFollowing = isFavourite, onToggleFollow = onToggleFollow) }
        } else if (isFavourite) {
            {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(16.dp)
                        .clearAndSetSemantics { },
                )
            }
        } else {
            null
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
                LabelRow(labels = labels, isVerified = isVerified)
                DetailsRow(details = details)
            }
        },
    ) {
        Text(
            text = serverName,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The row's overline: the caller's [overline] when given, else the online status. */
fun serverListItemOverline(statusText: String, overline: String?): String = overline ?: statusText

@Composable
fun ServerListItemShimmer(modifier: Modifier = Modifier) {
    AppListItem(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .wrapContentHeight()
            .clearAndSetSemantics {},
        colors = AppListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .shimmer()
            )
        },
        overlineContent = {
            Box(
                // Real text carries its own line-height leading; a bare bar does
                // not, so without this the bars butt against the headline below.
                modifier = Modifier
                    .padding(vertical = spacing.xxsmall)
                    .fillMaxWidth(0.2f)
                    .height(10.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .shimmer()
            )
        },
        supportingContent = {
            Column(
                modifier = Modifier.padding(vertical = spacing.xxsmall),
                verticalArrangement = Arrangement.spacedBy(spacing.small),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.small)) {
                    repeat(2) {
                        Box(
                            modifier = Modifier
                                .size(width = 72.dp, height = 24.dp)
                                .clip(MaterialTheme.shapes.extraSmall)
                                .shimmer()
                        )
                    }
                }
                repeat(2) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .shimmer()
                    )
                }
            }
        },
    ) {
        Box(
            modifier = Modifier
                .padding(vertical = spacing.xxsmall)
                .fillMaxWidth(0.78f)
                .height(22.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .shimmer()
        )
    }
}

@Composable
private fun ServerListItemPreview() {
    RustHubTheme() {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            ServerListItem(
                modifier = Modifier
                    .padding(horizontal = spacing.small),
                onClick = {},
                serverName = "Rustoria [EU/UK] WIPE WIPE WIPE WIPE",
                labels = persistentListOf("Monthly", "Weekly"),
                flag = Flag.GB,
                isOnline = true,
                details = persistentListOf(
                    DetailUi("Wipe", "4hrs ago"),
                    DetailUi("Rating", "72%"),
                    DetailUi("Cycle", "6.8 days"),
                    DetailUi("Players", "132/150"),
                    DetailUi("Map", "Custom"),
                    DetailUi("Modded", "Yes")
                )
            )
        }
    }
}
