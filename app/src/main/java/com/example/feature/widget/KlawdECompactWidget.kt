package com.example.feature.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle

/**
 * 2x2 Compact Bento Widget — themed liquid glass square tile with oversized countdown,
 * short subject, segmented progress bar, average grade, and Moskvenok balance.
 */
class KlawdECompactWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetDataLoader.load(context)
        val style = WidgetThemePrefs.getStyle(context)
        provideContent {
            CompactWidgetContent(snapshot, style)
        }
    }
}

@Composable
private fun CompactWidgetContent(
    data: KlawdEWidgetSnapshot,
    style: WidgetStyle,
) {
    val isLive = data.state == WidgetLessonState.LIVE
    val isBreak = data.state == WidgetLessonState.BREAK
    val timerColor = when (data.state) {
        WidgetLessonState.LIVE -> style.accentColor
        WidgetLessonState.BREAK -> WidgetPalette.Amber
        else -> WidgetPalette.TextPrimary
    }

    WidgetBackdropFrame(style = style, isLiveHighlight = isLive) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(13.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            WidgetStatusPill(
                label = when (data.state) {
                    WidgetLessonState.LIVE -> "LIVE"
                    WidgetLessonState.BREAK -> "ПЕРЕМЕНА"
                    WidgetLessonState.UPCOMING -> "ДАЛЕЕ"
                    WidgetLessonState.DONE -> "ИТОГ"
                    WidgetLessonState.NO_ACCOUNT -> "МЭШ"
                },
                state = data.state,
                style = style,
            )

            Spacer(modifier = GlanceModifier.defaultWeight())

            Text(
                text = data.remainingCompact,
                style = TextStyle(
                    color = timerColor,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Text(
                text = data.shortSubject,
                style = TextStyle(
                    color = WidgetPalette.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            if (data.room.isNotBlank()) {
                Text(
                    text = data.room,
                    style = TextStyle(
                        color = WidgetPalette.TextSecondary,
                        fontSize = 10.sp,
                    ),
                    maxLines = 1,
                )
            }

            if (isLive || isBreak) {
                Spacer(modifier = GlanceModifier.height(7.dp))
                WidgetSegmentedProgress(
                    percent = data.progressPercent,
                    segments = 7,
                    activeColor = if (isLive) style.accentColor else WidgetPalette.Amber,
                )
            }

            Spacer(modifier = GlanceModifier.defaultWeight())

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Text(
                    text = "★ ${data.avgGrade}",
                    style = TextStyle(
                        color = style.accentColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                )
                Text(
                    text = data.balanceText.replace(" ", ""),
                    style = TextStyle(
                        color = WidgetPalette.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

class KlawdECompactWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = KlawdECompactWidget()
}
