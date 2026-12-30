package com.example.feature.grades

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.time.DateUtil
import com.example.data.local.AppPreferences
import com.example.data.local.GradeEntity
import com.example.data.repository.GradesRepository
import com.example.data.repository.ScheduleRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class GradesViewModel(
    private val gradesRepository: GradesRepository,
    private val scheduleRepository: ScheduleRepository,
    private val preferences: AppPreferences,
) : ViewModel() {

    private val selectedPeriod = MutableStateFlow(GradesPeriod.T2)
    private val selectedSubjectName = MutableStateFlow<String?>(null)
    private val selectedWeight = MutableStateFlow(2)
    private val simulatedGrades = MutableStateFlow<List<SimulatedGrade>>(emptyList())
    private var nextSimId = 1

    private val allGradesFlow = scheduleRepository.observeActiveProfile().flatMapLatest { profile ->
        val pid = profile?.id ?: ScheduleRepository.PLACEHOLDER_PROFILE_ID
        gradesRepository.observeAllGrades(pid)
    }

    private val simControlsFlow = combine(
        selectedPeriod,
        selectedSubjectName,
        selectedWeight,
        simulatedGrades,
    ) { period, subj, weight, sims ->
        SimControls(period, subj, weight, sims)
    }

    val uiState: StateFlow<GradesUiState> = combine(
        allGradesFlow,
        preferences.preferences,
        simControlsFlow,
    ) { grades, prefs, ctrl ->
        buildState(grades, prefs.roundingThreshold, ctrl)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = GradesUiState(),
        )

    init {
        viewModelScope.launch {
            scheduleRepository.ensureSeededForColdStart()
        }
    }

    fun onIntent(intent: GradesUiIntent) {
        when (intent) {
            is GradesUiIntent.SelectPeriod -> {
                selectedPeriod.value = intent.period
                selectedSubjectName.value = null
                simulatedGrades.value = emptyList()
            }
            is GradesUiIntent.SelectThreshold -> {
                viewModelScope.launch {
                    preferences.setRoundingThreshold(intent.threshold)
                }
            }
            is GradesUiIntent.OpenSubject -> {
                selectedSubjectName.value = intent.subject.subject
                simulatedGrades.value = emptyList()
            }
            GradesUiIntent.DismissSubject -> {
                selectedSubjectName.value = null
                simulatedGrades.value = emptyList()
            }
            is GradesUiIntent.SelectSimWeight -> {
                selectedWeight.value = intent.weight.coerceIn(1, 3)
            }
            is GradesUiIntent.AddSimGrade -> {
                val id = nextSimId++
                simulatedGrades.update { it + SimulatedGrade(id, intent.value.coerceIn(2, 5), selectedWeight.value) }
            }
            is GradesUiIntent.RemoveSimGrade -> {
                simulatedGrades.update { list -> list.filterNot { it.id == intent.simId } }
            }
            GradesUiIntent.ResetSim -> {
                simulatedGrades.value = emptyList()
            }
        }
    }

    private fun buildState(
        allGrades: List<GradeEntity>,
        threshold: Float,
        ctrl: SimControls,
    ): GradesUiState {
        val periodGrades = when (ctrl.period) {
            GradesPeriod.YEAR -> allGrades
            else -> allGrades.filter { it.periodId == ctrl.period.id }
        }.sortedBy { it.dateIso }

        val overallPairs = periodGrades.map { it.value to it.weight }
        val overallWeighted = GradesCalculator.weightedAverage(overallPairs)
        val overallArithmetic = GradesCalculator.arithmeticAverage(periodGrades.map { it.value })

        val dist = GradesDistributionUi(
            count5 = periodGrades.count { it.value == 5 },
            count4 = periodGrades.count { it.value == 4 },
            count3 = periodGrades.count { it.value == 3 },
            count2 = periodGrades.count { it.value == 2 },
            total = periodGrades.size,
        )

        // Rolling weighted average trend (sampled cleanly to ~10 points max)
        val trendPoints = buildTrendPoints(periodGrades)

        val subjects = periodGrades
            .groupBy { it.subject }
            .entries
            .map { (subjectName, items) ->
                val pairs = items.map { it.value to it.weight }
                val weighted = GradesCalculator.weightedAverage(pairs)
                val arith = GradesCalculator.arithmeticAverage(items.map { it.value })
                val predicted = GradesCalculator.predictFinal(weighted, threshold)
                val targetPair = GradesCalculator.nextTargetThreshold(weighted, threshold)

                SubjectSummaryUi(
                    subject = subjectName,
                    arithmeticAverage = arith,
                    weightedAverage = weighted,
                    weightedFormatted = GradesCalculator.formatAvg(weighted),
                    arithmeticFormatted = GradesCalculator.formatAvg(arith),
                    predictedFinal = predicted,
                    fivesNeededW1ForNext = targetPair?.let {
                        GradesCalculator.countFivesNeeded(pairs, it.second, weight = 1)
                    },
                    fivesNeededW2ForNext = targetPair?.let {
                        GradesCalculator.countFivesNeeded(pairs, it.second, weight = 2)
                    },
                    nextTargetGrade = targetPair?.first,
                    grades = items.sortedByDescending { it.dateIso }.map { g ->
                        GradeDetailUi(
                            id = g.id,
                            value = g.value,
                            weight = g.weight,
                            dateIso = g.dateIso,
                            dateFormatted = DateUtil.shortDateHeader(g.dateIso),
                            workType = g.workType,
                            teacherComment = g.teacherComment,
                        )
                    },
                )
            }
            .sortedByDescending { it.weightedAverage }

        val selectedSubject = ctrl.subjectName?.let { name -> subjects.firstOrNull { it.subject == name } }

        val (simWeightedFormatted, simFinal, simGoalHint) = if (selectedSubject != null) {
            val combinedPairs = selectedSubject.grades.map { it.value to it.weight } +
                ctrl.sims.map { it.value to it.weight }
            val avg = GradesCalculator.weightedAverage(combinedPairs)
            val pred = GradesCalculator.predictFinal(avg, threshold)
            val nextTarget = GradesCalculator.nextTargetThreshold(avg, threshold)
            val hint = when {
                pred >= 5 -> "Отлично! Уверенный балл на «5»."
                nextTarget != null -> {
                    val w1 = GradesCalculator.countFivesNeeded(combinedPairs, nextTarget.second, 1)
                    val w2 = GradesCalculator.countFivesNeeded(combinedPairs, nextTarget.second, 2)
                    val targetStr = GradesCalculator.formatAvg(nextTarget.second)
                    buildString {
                        append("До «${nextTarget.first}» ($targetStr): ")
                        when {
                            w1 != null && w2 != null -> append("$w1×5 (вес 1) или $w2×5 (вес 2)")
                            w2 != null -> append("$w2×5 (вес 2)")
                            w1 != null -> append("$w1×5 (вес 1)")
                            else -> append("нужно больше работ высокого веса")
                        }
                    }
                }
                else -> null
            }
            Triple(GradesCalculator.formatAvg(avg), pred, hint)
        } else {
            Triple("—", 0, null)
        }

        return GradesUiState(
            selectedPeriod = ctrl.period,
            roundingThreshold = threshold,
            overallWeightedFormatted = GradesCalculator.formatAvg(overallWeighted),
            overallArithmeticFormatted = GradesCalculator.formatAvg(overallArithmetic),
            distribution = dist,
            trendPoints = trendPoints,
            subjects = subjects,
            selectedSubject = selectedSubject,
            selectedWeight = ctrl.weight,
            simulatedGrades = ctrl.sims,
            simulatedWeightedFormatted = simWeightedFormatted,
            simulatedFinal = simFinal,
            simulatedGoalHint = simGoalHint,
        )
    }

    private fun buildTrendPoints(grades: List<GradeEntity>): List<TrendPointUi> {
        if (grades.size < 2) return emptyList()
        val running = ArrayList<Pair<Int, Int>>(grades.size)
        val rawPoints = grades.mapIndexed { idx, g ->
            running += (g.value to g.weight)
            idx to TrendPointUi(
                label = DateUtil.shortDateHeader(g.dateIso).substringBefore(" "),
                average = GradesCalculator.weightedAverage(running),
            )
        }
        val maxSamples = 10
        if (rawPoints.size <= maxSamples) return rawPoints.map { it.second }
        val step = (rawPoints.size - 1).toFloat() / (maxSamples - 1)
        return List(maxSamples) { i ->
            val idx = (i * step).toInt().coerceIn(0, rawPoints.lastIndex)
            rawPoints[idx].second
        }
    }

    private data class SimControls(
        val period: GradesPeriod,
        val subjectName: String?,
        val weight: Int,
        val sims: List<SimulatedGrade>,
    )

    companion object {
        fun factory(
            gradesRepository: GradesRepository,
            scheduleRepository: ScheduleRepository,
            preferences: AppPreferences,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return GradesViewModel(gradesRepository, scheduleRepository, preferences) as T
            }
        }
    }
}
