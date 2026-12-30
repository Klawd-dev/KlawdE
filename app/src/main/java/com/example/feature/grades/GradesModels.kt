package com.example.feature.grades

import androidx.compose.runtime.Immutable

enum class GradesPeriod(val id: String, val label: String) {
    T1("T1", "I триместр"),
    T2("T2", "II триместр"),
    T3("T3", "III триместр"),
    YEAR("YEAR", "Год"),
}

@Immutable
data class GradeDetailUi(
    val id: String,
    val value: Int,
    val weight: Int,
    val dateIso: String,
    val dateFormatted: String,
    val workType: String,
    val teacherComment: String?,
)

@Immutable
data class SubjectSummaryUi(
    val subject: String,
    val arithmeticAverage: Float,
    val weightedAverage: Float,
    val weightedFormatted: String,
    val arithmeticFormatted: String,
    val predictedFinal: Int,
    val fivesNeededW1ForNext: Int?,
    val fivesNeededW2ForNext: Int?,
    val nextTargetGrade: Int?,
    val grades: List<GradeDetailUi>,
)

@Immutable
data class TrendPointUi(
    val label: String,
    val average: Float,
)

@Immutable
data class SimulatedGrade(
    val id: Int,
    val value: Int,
    val weight: Int,
)

@Immutable
data class GradesDistributionUi(
    val count5: Int = 0,
    val count4: Int = 0,
    val count3: Int = 0,
    val count2: Int = 0,
    val total: Int = 0,
)

@Immutable
data class GradesUiState(
    val selectedPeriod: GradesPeriod = GradesPeriod.T2,
    val roundingThreshold: Float = 4.6f,
    val overallWeightedFormatted: String = "—",
    val overallArithmeticFormatted: String = "—",
    val distribution: GradesDistributionUi = GradesDistributionUi(),
    val trendPoints: List<TrendPointUi> = emptyList(),
    val subjects: List<SubjectSummaryUi> = emptyList(),
    val selectedSubject: SubjectSummaryUi? = null,
    val selectedWeight: Int = 2,
    val simulatedGrades: List<SimulatedGrade> = emptyList(),
    val simulatedWeightedFormatted: String = "—",
    val simulatedFinal: Int = 0,
    val simulatedGoalHint: String? = null,
)

sealed interface GradesUiIntent {
    data class SelectPeriod(val period: GradesPeriod) : GradesUiIntent
    data class SelectThreshold(val threshold: Float) : GradesUiIntent
    data class OpenSubject(val subject: SubjectSummaryUi) : GradesUiIntent
    data object DismissSubject : GradesUiIntent
    data class SelectSimWeight(val weight: Int) : GradesUiIntent
    data class AddSimGrade(val value: Int) : GradesUiIntent
    data class RemoveSimGrade(val simId: Int) : GradesUiIntent
    data object ResetSim : GradesUiIntent
}
