package com.example.core.di

import android.content.Context
import com.example.data.local.AppPreferences
import com.example.data.local.KlawdEDatabase
import com.example.data.remote.MeshRemoteDataSource
import com.example.data.repository.GradesRepository
import com.example.data.repository.HomeworkRepository
import com.example.data.repository.ScheduleRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: KlawdEDatabase by lazy { KlawdEDatabase.getInstance(appContext) }
    val preferences: AppPreferences by lazy { AppPreferences(appContext) }

    val remoteDataSource: MeshRemoteDataSource by lazy {
        MeshRemoteDataSource(
            tokenProvider = { preferences.getDecryptedToken() },
            cookieProvider = { preferences.getDecryptedCookies() },
        )
    }

    val scheduleRepository: ScheduleRepository by lazy {
        ScheduleRepository(
            dao = database.meshDao(),
            remote = remoteDataSource,
            prefs = preferences,
        )
    }

    val homeworkRepository: HomeworkRepository by lazy {
        HomeworkRepository(dao = database.meshDao())
    }

    val gradesRepository: GradesRepository by lazy {
        GradesRepository(dao = database.meshDao())
    }
}
