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
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle

/**
 * 4x2 Hero Live Widget — full-bleed themed liquid-glass backdrop, status pill,
 * oversized countdown, 12-segment luminous progress bar, and next lesson ticker.
 */
class KlawdENextLessonWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetDataLoader.load(context)
        val style = WidgetThemePrefs.getStyle(context)
        provideContent {
            NextLessonWidgetContent(snapshot, style)
        }
    }
}

@Composable
private fun NextLessonWidgetContent(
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
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                WidgetStatusPill(label = data.statusPill, state = data.state, style = style)
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = data.hwCounterText,
                    style = TextStyle(
                        color = WidgetPalette.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    modifier = GlanceModifier
                        .background(WidgetPalette.GlassTile)
                        .cornerRadius(8.dp)
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                )
                Spacer(modifier = GlanceModifier.width(5.dp))
                Text(
                    text = "★ ${data.avgGrade}",
                    style = TextStyle(
                        color = style.accentColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    modifier = GlanceModifier
                        .background(style.softAccentBg)
                        .cornerRadius(8.dp)
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = data.subject,
                        style = TextStyle(
                            color = WidgetPalette.TextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = data.roomAndTime,
                        style = TextStyle(
                            color = WidgetPalette.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }
                Spacer(modifier = GlanceModifier.width(10.dp))
                Column(horizontalAlignment = Alignment.Horizontal.End) {
                    Text(
                        text = data.remainingBig,
                        style = TextStyle(
                            color = timerColor,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                    Text(
                        text = data.remainingUnit,
                        style = TextStyle(
                            color = WidgetPalette.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }
            }

            if (isLive || isBreak) {
                Spacer(modifier = GlanceModifier.height(10.dp))
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                ) {
                    Box(modifier = GlanceModifier.defaultWeight()) {
                        WidgetSegmentedProgress(
                            percent = data.progressPercent,
                            segments = 12,
                            activeColor = if (isLive) style.accentColor else WidgetPalette.Amber,
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(8.dp))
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

            Spacer(modifier = GlanceModifier.height(9.dp))

            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(WidgetPalette.GlassTile)
                    .cornerRadius(10.dp)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Text(
                    text = data.nextLessonLine,
                    style = TextStyle(
                        color = WidgetPalette.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                Text(
                    text = "KlawdE",
                    style = TextStyle(
                        color = style.accentColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

class KlawdENextLessonWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = KlawdENextLessonWidget()
}
