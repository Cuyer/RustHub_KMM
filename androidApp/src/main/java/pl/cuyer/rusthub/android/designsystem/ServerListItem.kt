package pl.cuyer.rusthub.android.designsystem

import android.content.res.Configuration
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
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.domain.model.Flag
import pl.cuyer.rusthub.domain.model.toDrawable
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
    isFavourite: Boolean = false,
    isSubscribed: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
) {
    val statusText = if (isOnline) {
        stringResource(SharedRes.strings.online.resourceId)
    } else {
        stringResource(SharedRes.strings.offline.resourceId)
    }
    val favouriteText = stringResource(SharedRes.strings.favourites.resourceId)
    val subscribedText = stringResource(SharedRes.strings.subscribed.resourceId)
    val semanticsDescription = buildString {
        append(serverName)
        append(", ")
        append(statusText)
        if (isFavourite) {
            append(", ")
            append(favouriteText)
        }
        if (isSubscribed) {
            append(", ")
            append(subscribedText)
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
        leadingContent = {
            Surface(
                modifier = Modifier.size(48.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = MaterialTheme.shapes.extraSmall,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        modifier = Modifier.size(28.dp),
                        painter = painterResource(flag.toDrawable()),
                        contentDescription = null,
                    )
                }
            }
        },
        overlineContent = {
            Text(
                text = statusText,
                color = if (isOnline) {
                    pl.cuyer.rusthub.android.theme.StatusOnline
                } else {
                    pl.cuyer.rusthub.android.theme.StatusOffline
                },
            )
        },
        trailingContent = if (isFavourite || isSubscribed) {
            {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clearAndSetSemantics { },
                ) {
                    if (isFavourite) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (isSubscribed) {
                        Icon(
                            imageVector = Icons.Filled.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        } else {
            null
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
                LabelRow(labels = labels)
                DetailsRow(details = details)
            }
        },
    ) {
        Text(
            text = serverName,
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}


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

@Preview(
    showSystemUi = false, showBackground = false,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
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
