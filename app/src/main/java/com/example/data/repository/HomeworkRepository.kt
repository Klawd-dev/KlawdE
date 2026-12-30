package com.example.data.repository

import com.example.data.local.HomeworkEntity
import com.example.data.local.MeshDao
import kotlinx.coroutines.flow.Flow

class HomeworkRepository(
    private val dao: MeshDao,
) {
    fun observeAllHomeworks(profileId: String): Flow<List<HomeworkEntity>> =
        dao.observeAllHomeworks(profileId)

    suspend fun setCompleted(homeworkId: String, done: Boolean) {
        dao.setHomeworkCompleted(homeworkId, done)
    }

    suspend fun updatePersonalNote(homeworkId: String, note: String) {
        dao.updateHomeworkNote(homeworkId, note.trim())
    }
}
