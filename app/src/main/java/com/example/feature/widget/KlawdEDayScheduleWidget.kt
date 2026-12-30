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
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle

/**
 * 4x3 Day Schedule Widget — full-bleed liquid glass backdrop with up to 5 frosted
 * lesson rows, themed active highlight, average grade, and Moskvenok balance footer.
 */
class KlawdEDayScheduleWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetDataLoader.load(context)
        val style = WidgetThemePrefs.getStyle(context)
        provideContent {
            DayScheduleWidgetContent(snapshot, style)
        }
    }
}

@Composable
private fun DayScheduleWidgetContent(
    data: KlawdEWidgetSnapshot,
    style: WidgetStyle,
) {
    WidgetBackdropFrame(style = style, isLiveHighlight = data.state == WidgetLessonState.LIVE) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Text(
                    text = data.dayHeader.uppercase(),
                    style = TextStyle(
                        color = WidgetPalette.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                Text(
                    text = data.lessonCountText,
                    style = TextStyle(
                        color = WidgetPalette.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    modifier = GlanceModifier
                        .background(WidgetPalette.GlassTile)
                        .cornerRadius(7.dp)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = "★ ${data.avgGrade}",
                    style = TextStyle(
                        color = style.accentColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    modifier = GlanceModifier
                        .background(style.softAccentBg)
                        .cornerRadius(7.dp)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }

            Spacer(modifier = GlanceModifier.height(8.dp))

            if (data.rows.isEmpty()) {
                Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight(),
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                    horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                ) {
                    Text(
                        text = data.subject,
                        style = TextStyle(
                            color = WidgetPalette.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Spacer(modifier = GlanceModifier.height(3.dp))
                    Text(
                        text = data.roomAndTime,
                        style = TextStyle(
                            color = WidgetPalette.TextSecondary,
                            fontSize = 11.sp,
                        ),
                        maxLines = 2,
                    )
                }
            } else {
                Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight(),
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                ) {
                    data.rows.forEachIndexed { idx, row ->
                        val rowBg = if (row.isCurrent) style.softAccentBg else WidgetPalette.GlassTile
                        val titleColor = when {
                            row.isCurrent -> style.accentColor
                            row.isDone -> WidgetPalette.TextMuted
                            else -> WidgetPalette.TextPrimary
                        }
                        val metaColor = if (row.isCurrent) WidgetPalette.TextPrimary else WidgetPalette.TextMuted
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .cornerRadius(11.dp)
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.Vertical.CenterVertically,
                        ) {
                            Text(
                                text = row.startTime,
                                style = TextStyle(
                                    color = if (row.isCurrent) style.accentColor else WidgetPalette.TextSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                            )
                            Spacer(modifier = GlanceModifier.width(8.dp))
                            Text(
                                text = row.subject,
                                style = TextStyle(
                                    color = titleColor,
                                    fontSize = 12.sp,
                                    fontWeight = if (row.isCurrent) FontWeight.Bold else FontWeight.Medium,
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight(),
                            )
                            Spacer(modifier = GlanceModifier.width(6.dp))
                            Text(
                                text = row.room,
                                style = TextStyle(
                                    color = metaColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                maxLines = 1,
                            )
                        }
                        if (idx < data.rows.lastIndex) {
                            Spacer(modifier = GlanceModifier.height(4.dp))
                        }
                    }
                }
            }

            Spacer(modifier = GlanceModifier.height(7.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Text(
                    text = if (data.state == WidgetLessonState.LIVE || data.state == WidgetLessonState.BREAK) {
                        "${data.statusPill} • ${data.remainingBig}"
                    } else {
                        data.hwCounterText
                    },
                    style = TextStyle(
                        color = if (data.state == WidgetLessonState.LIVE) style.accentColor else WidgetPalette.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                )
                Text(
                    text = "Москвёнок: ${data.balanceText}",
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

class KlawdEDayScheduleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = KlawdEDayScheduleWidget()
}
