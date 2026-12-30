package com.example.feature.profile

import androidx.compose.runtime.Immutable
import com.example.data.local.AttendanceEventUi
import com.example.data.local.MealItemUi
import com.example.data.local.MoskvenokTxUi
import com.example.data.local.SchoolEventUi
import com.example.ui.theme.ThemePalette

@Immutable
data class ProfileCardUi(
    val id: String,
    val fullName: String,
    val shortName: String,
    val className: String,
    val schoolName: String,
    val roleLabel: String,
    val isActive: Boolean,
    val moskvenokBalanceRub: Int,
    val averageGradeFormatted: String,
)

enum class CampusSheetType {
    NONE,
    ATTENDANCE,
    MOSKVENOK,
    CANTEEN,
    EVENTS,
    MANUAL_TOKEN,
    WEBVIEW_AUTH,
    LIVE_SYNC_BROWSER,
}

@Immutable
data class ProfileUiState(
    val profiles: List<ProfileCardUi> = emptyList(),
    val activeProfile: ProfileCardUi? = null,
    val hasStoredToken: Boolean = false,
    val amoledDark: Boolean = true,
    val dynamicColor: Boolean = false,
    val palette: ThemePalette = ThemePalette.VOLT_INDIGO,
    val roundingThreshold: Float = 4.6f,
    val unreadEventsCount: Int = 0,
    val attendance: List<AttendanceEventUi> = emptyList(),
    val transactions: List<MoskvenokTxUi> = emptyList(),
    val canteenMenu: List<MealItemUi> = emptyList(),
    val events: List<SchoolEventUi> = emptyList(),
    val isCampusLoading: Boolean = false,
    val campusStatusNote: String? = null,
    val balanceLoadedFromServer: Boolean = false,
    val activeSheet: CampusSheetType = CampusSheetType.NONE,
    val tokenInputDraft: String = "",
    val isRemoteConfigured: Boolean = true,
)

sealed interface ProfileUiIntent {
    data class SwitchProfile(val profileId: String) : ProfileUiIntent
    data class SetAmoled(val enabled: Boolean) : ProfileUiIntent
    data class SetDynamicColor(val enabled: Boolean) : ProfileUiIntent
    data class SetPalette(val palette: ThemePalette) : ProfileUiIntent
    data class OpenSheet(val sheet: CampusSheetType) : ProfileUiIntent
    data object DismissSheet : ProfileUiIntent
    data object RefreshCampus : ProfileUiIntent
    data class OpenLiveBrowser(val returnToSheet: CampusSheetType = CampusSheetType.CANTEEN) : ProfileUiIntent
    data class OnLiveBrowserCaptured(
        val balanceRub: Int?,
        val transactions: List<MoskvenokTxUi>,
        val canteenMenu: List<MealItemUi>,
    ) : ProfileUiIntent
    data class UpdateTokenDraft(val value: String) : ProfileUiIntent
    data object SaveManualToken : ProfileUiIntent
    data class OnWebViewTokenCaptured(val token: String, val rawCookies: String? = null) : ProfileUiIntent
    data object ExportBackup : ProfileUiIntent
    data object SignOut : ProfileUiIntent
}

sealed interface ProfileEffect {
    data class ShowMessage(val message: String) : ProfileEffect
    data class ShareText(val title: String, val payload: String) : ProfileEffect
}
