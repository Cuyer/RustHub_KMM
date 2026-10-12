package pl.cuyer.rusthub.android.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.color.ColorProvider
import pl.cuyer.rusthub.ui.theme.OnSurfaceVariantDark
import pl.cuyer.rusthub.ui.theme.OnSurfaceVariantLight
import pl.cuyer.rusthub.ui.theme.PrimaryDark
import pl.cuyer.rusthub.ui.theme.PrimaryLight
import pl.cuyer.rusthub.ui.theme.SurfaceDark
import pl.cuyer.rusthub.ui.theme.SurfaceLight
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.size
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.days_short
import pl.cuyer.rusthub.force_wipe
import pl.cuyer.rusthub.force_wipe_widget_a11y
import pl.cuyer.rusthub.hours_short
import pl.cuyer.rusthub.domain.model.ForceWipe
import pl.cuyer.rusthub.util.formatLocalDateTime
import kotlin.time.ExperimentalTime

/**
 * Home-screen countdown to the monthly force wipe.
 *
 * Deliberately coarser than the in-app card - days and hours only. Widgets are
 * refreshed by the launcher on a schedule (see `force_wipe_widget_info.xml`,
 * 30 minutes, which is also the platform minimum), so a minute-level countdown
 * would be wrong for most of its life. Days and hours stay correct between
 * refreshes.
 */
class ForceWipeWidget : GlanceAppWidget() {

    /**
     * Without this Glance renders one layout at every size (SizeMode.Single),
     * which leaves a resized widget mostly empty. The compact breakpoint drops
     * the date line so a 2x1 cell is not overfull.
     */
    override val sizeMode = SizeMode.Responsive(
        setOf(
            DpSize(110.dp, 40.dp),
            DpSize(180.dp, 80.dp),
            // Matches maxResizeWidth/Height in force_wipe_widget_info.xml -
            // without it, dragging to the allowed maximum just anchors the
            // 180x80 layout in blank space.
            DpSize(250.dp, 110.dp),
        )
    )

    @OptIn(ExperimentalTime::class)
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val remaining = ForceWipe.timeUntilNext()
            val days = remaining.inWholeDays
            val hours = remaining.inWholeHours % 24
            val target = ForceWipe.nextAfter().toLocalDateTime(TimeZone.currentSystemDefault())

            GlanceTheme {
                WidgetContent(
                    context = context,
                    title = SharedRes.strings.force_wipe.getString(context).uppercase(),
                    showDate = LocalSize.current.height >= COMPACT_HEIGHT_LIMIT,
                    countdown = buildString {
                        if (days > 0) {
                            append(days)
                            append(SharedRes.strings.days_short.getString(context))
                            append(' ')
                        }
                        append(hours)
                        append(SharedRes.strings.hours_short.getString(context))
                    },
                    dateLabel = formatLocalDateTime(target),
                )
            }
        }
    }

    @Composable
    private fun WidgetContent(
        context: Context,
        title: String,
        showDate: Boolean,
        countdown: String,
        dateLabel: String,
    ) {
        val launchIntent = context.packageManager
            .getLaunchIntentForPackage(context.packageName)
            ?.apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(day = SurfaceLight, night = SurfaceDark))
                .padding(12.dp)
                .semantics {
                    contentDescription =
                        SharedRes.strings.force_wipe_widget_a11y.getString(context)
                }
                .let { base ->
                    launchIntent?.let { base.clickable(actionStartActivity(it)) } ?: base
                },
            verticalAlignment = Alignment.Vertical.CenterVertically,
            horizontalAlignment = Alignment.Horizontal.Start,
        ) {
            Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
                // Widgets should be identifiable at a glance; without the mark
                // "FORCE WIPE" gives no clue which app it belongs to.
                Image(
                    provider = ImageProvider(pl.cuyer.rusthub.android.R.mipmap.ic_launcher),
                    contentDescription = null,
                    modifier = GlanceModifier.size(14.dp).padding(end = 6.dp),
                )
                Text(
                    text = title,
                    style = TextStyle(
                        color = ColorProvider(day = OnSurfaceVariantLight, night = OnSurfaceVariantDark),
                        fontSize = 11.sp,
                    ),
                )
            }
            Text(
                text = countdown,
                style = TextStyle(
                    color = ColorProvider(day = PrimaryLight, night = PrimaryDark),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            if (showDate) {
                Text(
                    text = dateLabel,
                    style = TextStyle(
                        color = ColorProvider(day = OnSurfaceVariantLight, night = OnSurfaceVariantDark),
                        fontSize = 12.sp,
                    ),
                )
            }
        }
    }
}

private val COMPACT_HEIGHT_LIMIT = 80.dp

class ForceWipeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ForceWipeWidget()
}
