package com.example.feature.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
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
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.R

enum class WidgetStyle(
    val id: String,
    val label: String,
    val drawableRes: Int?,
    val accentHex: Long,
    val softAccentBgHex: Long,
    val borderLiveHex: Long,
) {
    AURORA(
        id = "aurora",
        label = "Аврора",
        drawableRes = R.drawable.img_widget_aurora_lime_1798625734691,
        accentHex = 0xFFCAFF33,
        softAccentBgHex = 0xCC1E2C00,
        borderLiveHex = 0xFF4F6909,
    ),
    COBALT(
        id = "cobalt",
        label = "Кобальт",
        drawableRes = R.drawable.img_grades_cobalt_wave_1798625733516,
        accentHex = 0xFF56F0C0,
        softAccentBgHex = 0xCC0D2E29,
        borderLiveHex = 0xFF2855B8,
    ),
    PRISM(
        id = "prism",
        label = "Призма",
        drawableRes = R.drawable.img_homework_prism_1798625733551,
        accentHex = 0xFFB8A9FF,
        softAccentBgHex = 0xCC211B48,
        borderLiveHex = 0xFF53459E,
    ),
    AMOLED(
        id = "amoled",
        label = "AMOLED",
        drawableRes = null,
        accentHex = 0xFFCAFF33,
        softAccentBgHex = 0xFF1A2404,
        borderLiveHex = 0xFF3E5209,
    ),
    ;

    val accentColor: ColorProvider get() = ColorProvider(Color(accentHex))
    val softAccentBg: ColorProvider get() = ColorProvider(Color(softAccentBgHex))
    val borderLive: ColorProvider get() = ColorProvider(Color(borderLiveHex))

    companion object {
        fun fromId(id: String?): WidgetStyle = entries.firstOrNull { it.id == id } ?: AURORA
    }
}

object WidgetThemePrefs {
    private const val PREFS_NAME = "klawde_widget_prefs"
    private const val KEY_STYLE = "widget_style"

    fun getStyle(context: Context): WidgetStyle {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_STYLE, WidgetStyle.AURORA.id)
        return WidgetStyle.fromId(raw)
    }

    fun setStyle(context: Context, style: WidgetStyle) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STYLE, style.id)
            .apply()
    }
}

/**
 * Shared Liquid Obsidian × Editorial Glass palette & artwork primitives for Glance widgets.
 */
object WidgetPalette {
    val OuterBorder = ColorProvider(Color(0xFF252B3F))
    val Surface = ColorProvider(Color(0xFF06070C))
    val Scrim = ColorProvider(Color(0xA606070D))
    val GlassTile = ColorProvider(Color(0xCC0D101B))
    val GlassTileSolid = ColorProvider(Color(0xFF121623))
    val LiveRowBg = ColorProvider(Color(0xCC1E2C04))
    val TextPrimary = ColorProvider(Color(0xFFF5F6FC))
    val TextSecondary = ColorProvider(Color(0xFFB3BAD0))
    val TextMuted = ColorProvider(Color(0xFF7B839C))
    val Lime = ColorProvider(Color(0xFFCAFF33))
    val LimeSoftBg = ColorProvider(Color(0xCC1D2B00))
    val Indigo = ColorProvider(Color(0xFF9FB2FF))
    val IndigoSoftBg = ColorProvider(Color(0xCC172048))
    val Amber = ColorProvider(Color(0xFFFFC857))
    val AmberSoftBg = ColorProvider(Color(0xCC2E2107))
    val TrackEmpty = ColorProvider(Color(0x55FFFFFF))
}

@Composable
fun WidgetBackdropFrame(
    style: WidgetStyle,
    isLiveHighlight: Boolean = false,
    content: @Composable () -> Unit,
) {
    val border = if (isLiveHighlight) style.borderLive else WidgetPalette.OuterBorder
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(border)
            .cornerRadius(26.dp)
            .padding(1.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(WidgetPalette.Surface)
                .cornerRadius(25.dp),
            contentAlignment = Alignment.Center,
        ) {
            val resId = style.drawableRes
            if (resId != null) {
                Image(
                    provider = ImageProvider(resId),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .cornerRadius(25.dp),
                )
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(WidgetPalette.Scrim)
                        .cornerRadius(25.dp),
                ) {}
            }
            Box(
                modifier = GlanceModifier.fillMaxSize(),
                content = content,
            )
        }
    }
}

@Composable
fun WidgetSegmentedProgress(
    percent: Int,
    segments: Int = 10,
    activeColor: ColorProvider = WidgetPalette.Lime,
) {
    val filledCount = ((percent.coerceIn(0, 100) / 100f) * segments).toInt()
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
    ) {
        for (i in 0 until segments) {
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .height(5.dp)
                    .cornerRadius(3.dp)
                    .background(if (i < filledCount) activeColor else WidgetPalette.TrackEmpty),
            ) {}
            if (i < segments - 1) {
                Spacer(modifier = GlanceModifier.width(3.dp))
            }
        }
    }
}

@Composable
fun WidgetStatusPill(
    label: String,
    state: WidgetLessonState,
    style: WidgetStyle = WidgetStyle.AURORA,
) {
    val (bg, fg) = when (state) {
        WidgetLessonState.LIVE -> style.softAccentBg to style.accentColor
        WidgetLessonState.BREAK -> WidgetPalette.AmberSoftBg to WidgetPalette.Amber
        WidgetLessonState.UPCOMING -> WidgetPalette.IndigoSoftBg to WidgetPalette.Indigo
        else -> WidgetPalette.GlassTile to WidgetPalette.TextSecondary
    }
    Text(
        text = label,
        style = TextStyle(
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        ),
        maxLines = 1,
        modifier = GlanceModifier
            .background(bg)
            .cornerRadius(8.dp)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

object KlawdEWidgetUpdater {
    suspend fun refreshAllWidgets(context: Context) {
        val widgets: List<GlanceAppWidget> = listOf(
            KlawdENextLessonWidget(),
            KlawdEDayScheduleWidget(),
            KlawdECompactWidget(),
            KlawdEStatsDashboardWidget(),
        )
        widgets.forEach { widget ->
            runCatching { widget.updateAll(context) }
        }
    }
}
