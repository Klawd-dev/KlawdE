package com.example.data.repository

import com.example.data.local.GradeEntity
import com.example.data.local.MeshDao
import kotlinx.coroutines.flow.Flow

class GradesRepository(
    private val dao: MeshDao,
) {
    fun observeAllGrades(profileId: String): Flow<List<GradeEntity>> =
        dao.observeAllGrades(profileId)

    fun observeGradesForPeriod(profileId: String, periodId: String): Flow<List<GradeEntity>> =
        dao.observeGradesForPeriod(profileId, periodId)
}
