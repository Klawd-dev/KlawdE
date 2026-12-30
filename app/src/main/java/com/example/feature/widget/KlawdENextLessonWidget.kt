package com.example.feature.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.core.time.DateUtil
import com.example.data.local.KlawdEDatabase
import com.example.data.repository.ScheduleRepository
import java.util.Locale

data class WidgetLessonSnapshot(
    val statusLabel: String,
    val subject: String,
    val roomAndTime: String,
    val avgGrade: String,
)

class KlawdENextLessonWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = KlawdEDatabase.getInstance(context)
        val dao = db.meshDao()
        val profile = dao.getActiveProfileOnce()
        val profileId = profile?.id ?: ScheduleRepository.PLACEHOLDER_PROFILE_ID
        val todayIso = DateUtil.todayIso()
        val lessons = dao.getLessonsForDateOnce(profileId, todayIso)
            .filter { it.status != "CANCELLED" }
            .sortedBy { it.startMinutes }

        val nowMin = DateUtil.currentSecondsOfDay() / 60
        val current = lessons.firstOrNull { nowMin in it.startMinutes until it.endMinutes }
        val next = lessons.firstOrNull { nowMin < it.startMinutes }
        val target = current ?: next

        val avgText = profile?.averageGrade?.takeIf { it > 0f }
            ?.let { String.format(Locale.US, "%.2f", it) }
            ?: "—"

        val snapshot = if (target != null) {
            WidgetLessonSnapshot(
                statusLabel = if (current != null) "ИДЁТ СЕЙЧАС" else "СЛЕДУЮЩИЙ УРОК",
                subject = target.shortSubject,
                roomAndTime = "Каб. ${target.room} • ${DateUtil.formatMinutes(target.startMinutes)}–${DateUtil.formatMinutes(target.endMinutes)}",
                avgGrade = avgText,
            )
        } else {
            WidgetLessonSnapshot(
                statusLabel = "СЕГОДНЯ",
                subject = if (profile == null) "Требуется вход" else "Уроки завершены",
                roomAndTime = if (profile == null) "Открой KlawdE для входа в МЭШ" else "Открой KlawdE для ДЗ",
                avgGrade = avgText,
            )
        }

        provideContent {
            NextLessonWidgetContent(snapshot)
        }
    }
}

@Composable
private fun NextLessonWidgetContent(data: WidgetLessonSnapshot) {
    val bgColor = ColorProvider(androidx.compose.ui.graphics.Color(0xFF0E1018))
    val primaryText = ColorProvider(androidx.compose.ui.graphics.Color(0xFFECEDF6))
    val secondaryText = ColorProvider(androidx.compose.ui.graphics.Color(0xFFA9AFC2))
    val limeAccent = ColorProvider(androidx.compose.ui.graphics.Color(0xFFC4F135))
    val badgeBg = ColorProvider(androidx.compose.ui.graphics.Color(0xFF1D2B00))

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bgColor)
            .cornerRadius(24.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(16.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Text(
                text = data.statusLabel,
                style = TextStyle(
                    color = limeAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = GlanceModifier.defaultWeight(),
            )
            Text(
                text = "★ ${data.avgGrade}",
                style = TextStyle(
                    color = limeAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = GlanceModifier
                    .background(badgeBg)
                    .cornerRadius(8.dp)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        Spacer(modifier = GlanceModifier.height(6.dp))
        Text(
            text = data.subject,
            style = TextStyle(
                color = primaryText,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
        Spacer(modifier = GlanceModifier.height(3.dp))
        Text(
            text = data.roomAndTime,
            style = TextStyle(
                color = secondaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}

class KlawdENextLessonWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = KlawdENextLessonWidget()
}
