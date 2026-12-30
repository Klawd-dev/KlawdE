package com.example.feature.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle

/**
 * 4x2 Asymmetric Bento Dashboard Widget — Pinterest-signature split layout:
 * Left hero tile (active lesson + timer + progress) | Right stacked stats (avg grade + Moskvenok & HW).
 */
class KlawdEStatsDashboardWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetDataLoader.load(context)
        val style = WidgetThemePrefs.getStyle(context)
        provideContent {
            BentoDashboardWidgetContent(snapshot, style)
        }
    }
}

@Composable
private fun BentoDashboardWidgetContent(
    data: KlawdEWidgetSnapshot,
    style: WidgetStyle,
) {
    val isLive = data.state == WidgetLessonState.LIVE
    val isBreak = data.state == WidgetLessonState.BREAK

    WidgetBackdropFrame(style = style, isLiveHighlight = isLive) {
        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(10.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            // Left primary glass tile: lesson + countdown + progress
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .background(WidgetPalette.GlassTile)
                    .cornerRadius(18.dp)
                    .padding(12.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                ) {
                    WidgetStatusPill(
                        label = when (data.state) {
                            WidgetLessonState.LIVE -> "● LIVE"
                            WidgetLessonState.BREAK -> "ПЕРЕМЕНА"
                            WidgetLessonState.UPCOMING -> "СКОРО"
                            WidgetLessonState.DONE -> "ИТОГ"
                            WidgetLessonState.NO_ACCOUNT -> "МЭШ"
                        },
                        state = data.state,
                        style = style,
                    )
                    if (isLive || isBreak) {
                        Spacer(modifier = GlanceModifier.defaultWeight())
                        Text(
                            text = "${data.progressPercent}%",
                            style = TextStyle(
                                color = if (isLive) style.accentColor else WidgetPalette.Amber,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                Text(
                    text = data.remainingBig,
                    style = TextStyle(
                        color = if (isLive) style.accentColor else WidgetPalette.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                Text(
                    text = data.shortSubject,
                    style = TextStyle(
                        color = WidgetPalette.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                Text(
                    text = if (data.room.isNotBlank()) data.room else data.remainingUnit,
                    style = TextStyle(
                        color = WidgetPalette.TextSecondary,
                        fontSize = 10.sp,
                    ),
                    maxLines = 1,
                )

                if (isLive || isBreak) {
                    Spacer(modifier = GlanceModifier.height(7.dp))
                    WidgetSegmentedProgress(
                        percent = data.progressPercent,
                        segments = 8,
                        activeColor = if (isLive) style.accentColor else WidgetPalette.Amber,
                    )
                }
            }

            Spacer(modifier = GlanceModifier.width(7.dp))

            // Right stacked Bento mini-tiles: Avg Grade + Moskvenok & HW
            Column(
                modifier = GlanceModifier
                    .width(106.dp)
                    .fillMaxHeight(),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .background(style.softAccentBg)
                        .cornerRadius(16.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                ) {
                    Text(
                        text = "СРЕДНИЙ",
                        style = TextStyle(
                            color = WidgetPalette.TextSecondary,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                    Text(
                        text = "★ ${data.avgGrade}",
                        style = TextStyle(
                            color = style.accentColor,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                }

                Spacer(modifier = GlanceModifier.height(7.dp))

                Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .background(WidgetPalette.GlassTile)
                        .cornerRadius(16.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                ) {
                    Text(
                        text = data.balanceText,
                        style = TextStyle(
                            color = WidgetPalette.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                    Text(
                        text = data.hwCounterText,
                        style = TextStyle(
                            color = WidgetPalette.TextSecondary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

class KlawdEStatsDashboardWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = KlawdEStatsDashboardWidget()
}
