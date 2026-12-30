package com.example.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.local.CampusSnapshot
import com.example.data.remote.MeshApiConfig
import com.example.data.repository.ScheduleRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

@Serializable
private data class KlawdEBackupPayload(
    val app: String = "KlawdE",
    val version: Int = 1,
    val profileId: String,
    val amoledDark: Boolean,
    val dynamicColor: Boolean,
    val palette: String,
    val roundingThreshold: Float,
    val homeworkOverrides: List<HomeworkBackupItem>,
)

@Serializable
private data class HomeworkBackupItem(
    val id: String,
    val completed: Boolean,
    val personalNote: String,
)

class ProfileViewModel(
    private val scheduleRepository: ScheduleRepository,
    private val preferences: AppPreferences,
) : ViewModel() {

    private val activeSheet = MutableStateFlow(CampusSheetType.NONE)
    private var returnToSheetAfterBrowser = CampusSheetType.MOSKVENOK
    private val tokenDraft = MutableStateFlow("")
    private val isCampusLoading = MutableStateFlow(false)

    private val _effects = Channel<ProfileEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val prettyJson = Json { prettyPrint = true }

    private val sheetFlow = combine(activeSheet, tokenDraft) { sheet, draft -> sheet to draft }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeProfileCampus = scheduleRepository.observeActiveProfile()
        .map { it?.id }
        .distinctUntilChanged()
        .flatMapLatest { pid ->
            if (pid.isNullOrBlank()) flowOf(CampusSnapshot()) else scheduleRepository.observeCampusSnapshot(pid)
        }

    private val campusFlow = combine(activeProfileCampus, isCampusLoading) { snap, loading -> snap to loading }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeProfileBillingSynced = scheduleRepository.observeActiveProfile()
        .map { it?.id }
        .distinctUntilChanged()
        .flatMapLatest { pid ->
            if (pid.isNullOrBlank()) flowOf(false) else scheduleRepository.observeBillingSynced(pid)
        }

    val uiState: StateFlow<ProfileUiState> = combine(
        scheduleRepository.observeProfiles(),
        preferences.preferences,
        sheetFlow,
        campusFlow,
        activeProfileBillingSynced,
    ) { profiles, prefs, (sheet, draft), (campus, loading), billingSynced ->
        val mapped = profiles.map { p ->
            ProfileCardUi(
                id = p.id,
                fullName = p.fullName,
                shortName = p.shortName,
                className = p.className,
                schoolName = p.schoolName,
                roleLabel = if (p.role == "PARENT") "Родитель" else "Ученик",
                isActive = p.isActive,
                moskvenokBalanceRub = campus.balanceRub ?: p.moskvenokBalanceRub,
                averageGradeFormatted = if (p.averageGrade > 0f) {
                    String.format(Locale.US, "%.2f", p.averageGrade)
                } else {
                    "—"
                },
            )
        }
        val active = mapped.firstOrNull { it.isActive } ?: mapped.firstOrNull()

        ProfileUiState(
            profiles = mapped,
            activeProfile = active,
            hasStoredToken = prefs.hasAuthToken,
            amoledDark = prefs.amoledDark,
            dynamicColor = prefs.dynamicColor,
            palette = prefs.palette,
            roundingThreshold = prefs.roundingThreshold,
            unreadEventsCount = campus.events.count { it.isUnread },
            attendance = campus.attendance,
            transactions = campus.transactions,
            canteenMenu = campus.canteenMenu,
            events = campus.events,
            isCampusLoading = loading,
            campusStatusNote = campus.statusNote,
            balanceLoadedFromServer = campus.balanceRub != null || billingSynced || (active?.moskvenokBalanceRub ?: 0) != 0,
            activeSheet = sheet,
            tokenInputDraft = draft,
            isRemoteConfigured = MeshApiConfig.isRemoteConfigured,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ProfileUiState(),
    )

    init {
        viewModelScope.launch {
            scheduleRepository.observeActiveProfile()
                .map { it?.id }
                .distinctUntilChanged()
                .collect { pid ->
                    if (!pid.isNullOrBlank() && pid != ScheduleRepository.PLACEHOLDER_PROFILE_ID) {
                        loadCampusData(pid, showToast = false)
                    }
                }
        }
    }

    private fun loadCampusData(profileId: String, showToast: Boolean) {
        viewModelScope.launch {
            isCampusLoading.value = true
            try {
                val snap = scheduleRepository.fetchCampusData(profileId)
                if (showToast) {
                    val msg = when {
                        snap.statusNote != null &&
                            snap.attendance.isEmpty() &&
                            snap.transactions.isEmpty() &&
                            snap.canteenMenu.isEmpty() &&
                            snap.events.isEmpty() &&
                            snap.balanceRub == null -> snap.statusNote
                        else -> "Данные кампуса обновлены"
                    }
                    _effects.send(ProfileEffect.ShowMessage(msg))
                }
            } finally {
                isCampusLoading.value = false
            }
        }
    }

    suspend fun getAuthCredentials(): Pair<String?, String?> = scheduleRepository.getAuthCredentials()

    fun onIntent(intent: ProfileUiIntent) {
        when (intent) {
            is ProfileUiIntent.SwitchProfile -> {
                viewModelScope.launch {
                    scheduleRepository.switchProfile(intent.profileId)
                    loadCampusData(intent.profileId, showToast = false)
                    _effects.send(ProfileEffect.ShowMessage("Профиль переключён"))
                }
            }
            is ProfileUiIntent.SetAmoled -> viewModelScope.launch {
                preferences.setAmoledDark(intent.enabled)
            }
            is ProfileUiIntent.SetDynamicColor -> viewModelScope.launch {
                preferences.setDynamicColor(intent.enabled)
            }
            is ProfileUiIntent.SetPalette -> viewModelScope.launch {
                preferences.setPalette(intent.palette)
            }
            is ProfileUiIntent.OpenSheet -> {
                activeSheet.value = intent.sheet
                if (intent.sheet == CampusSheetType.ATTENDANCE ||
                    intent.sheet == CampusSheetType.MOSKVENOK ||
                    intent.sheet == CampusSheetType.CANTEEN ||
                    intent.sheet == CampusSheetType.EVENTS
                ) {
                    val pid = uiState.value.activeProfile?.id
                    if (!pid.isNullOrBlank() && pid != ScheduleRepository.PLACEHOLDER_PROFILE_ID && !isCampusLoading.value) {
                        loadCampusData(pid, showToast = false)
                    }
                }
            }
            ProfileUiIntent.DismissSheet -> {
                activeSheet.value = CampusSheetType.NONE
            }
            ProfileUiIntent.RefreshCampus -> {
                val pid = uiState.value.activeProfile?.id
                if (!pid.isNullOrBlank() && pid != ScheduleRepository.PLACEHOLDER_PROFILE_ID) {
                    loadCampusData(pid, showToast = true)
                } else {
                    viewModelScope.launch {
                        scheduleRepository.syncRealAccountBootstrap()
                    }
                }
            }
            is ProfileUiIntent.OpenLiveBrowser -> {
                returnToSheetAfterBrowser = intent.returnToSheet
                activeSheet.value = CampusSheetType.LIVE_SYNC_BROWSER
            }
            is ProfileUiIntent.OnLiveBrowserCaptured -> {
                viewModelScope.launch {
                    val pid = uiState.value.activeProfile?.id
                    if (!pid.isNullOrBlank() && pid != ScheduleRepository.PLACEHOLDER_PROFILE_ID) {
                        scheduleRepository.applyLiveWebCapture(
                            profileId = pid,
                            balanceRub = intent.balanceRub,
                            transactions = intent.transactions,
                            canteenMenu = intent.canteenMenu,
                        )
                    }
                    activeSheet.value = returnToSheetAfterBrowser
                    _effects.send(ProfileEffect.ShowMessage("Данные питания синхронизированы"))
                }
            }
            is ProfileUiIntent.UpdateTokenDraft -> {
                tokenDraft.value = intent.value
            }
            ProfileUiIntent.SaveManualToken -> {
                val cleaned = tokenDraft.value.trim()
                if (cleaned.length < 10) {
                    viewModelScope.launch {
                        _effects.send(ProfileEffect.ShowMessage("Токен слишком короткий"))
                    }
                    return
                }
                viewModelScope.launch {
                    preferences.saveEncryptedToken(cleaned)
                    scheduleRepository.prepareRealAccountSession()
                    tokenDraft.value = ""
                    activeSheet.value = CampusSheetType.NONE
                    _effects.send(ProfileEffect.ShowMessage("Токен зашифрован в Android Keystore"))
                }
            }
            is ProfileUiIntent.OnWebViewTokenCaptured -> {
                viewModelScope.launch {
                    preferences.saveEncryptedToken(intent.token, intent.rawCookies)
                    scheduleRepository.prepareRealAccountSession()
                    activeSheet.value = CampusSheetType.NONE
                    _effects.send(ProfileEffect.ShowMessage("Сессия сохранена — загружаем ваш профиль…"))
                }
            }
            ProfileUiIntent.ExportBackup -> {
                viewModelScope.launch {
                    val active = uiState.value.activeProfile
                    val pid = active?.id ?: return@launch
                    val prefs = preferences.preferences.first()
                    val overrides = scheduleRepository.getLocalHomeworkOverrides(pid).map {
                        HomeworkBackupItem(
                            id = it.id,
                            completed = it.isCompletedLocal,
                            personalNote = it.personalNote,
                        )
                    }
                    val payload = prettyJson.encodeToString(
                        KlawdEBackupPayload(
                            profileId = pid,
                            amoledDark = prefs.amoledDark,
                            dynamicColor = prefs.dynamicColor,
                            palette = prefs.palette.name,
                            roundingThreshold = prefs.roundingThreshold,
                            homeworkOverrides = overrides,
                        ),
                    )
                    _effects.send(ProfileEffect.ShareText("Бэкап KlawdE", payload))
                }
            }
            ProfileUiIntent.SignOut -> {
                viewModelScope.launch {
                    preferences.clearSession()
                    scheduleRepository.clearAllLocalData()
                    activeSheet.value = CampusSheetType.NONE
                }
            }
        }
    }

    companion object {
        fun factory(
            scheduleRepository: ScheduleRepository,
            preferences: AppPreferences,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ProfileViewModel(scheduleRepository, preferences) as T
            }
        }
    }
}
