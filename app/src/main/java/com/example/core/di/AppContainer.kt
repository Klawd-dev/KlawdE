package com.example.core.di

import android.content.Context
import com.example.data.local.AppPreferences
import com.example.data.local.KlawdEDatabase
import com.example.data.remote.MeshRemoteDataSource
import com.example.data.remote.MoskvenokWebResolver
import com.example.data.repository.GradesRepository
import com.example.data.repository.HomeworkRepository
import com.example.data.repository.ScheduleRepository
import com.example.feature.widget.KlawdEWidgetUpdater

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: KlawdEDatabase by lazy { KlawdEDatabase.getInstance(appContext) }
    val preferences: AppPreferences by lazy { AppPreferences(appContext) }
    val moskvenokWebResolver: MoskvenokWebResolver by lazy { MoskvenokWebResolver(appContext) }

    val remoteDataSource: MeshRemoteDataSource by lazy {
        MeshRemoteDataSource(
            tokenProvider = { preferences.getDecryptedToken() },
            cookieProvider = { preferences.getDecryptedCookies() },
            webBalanceFallback = { targetIds, profileId, guid, token, cookies ->
                moskvenokWebResolver.resolveBalance(
                    targetIds = targetIds,
                    profileId = profileId,
                    contingentGuid = guid,
                    authToken = token,
                    rawCookies = cookies,
                )
            },
        )
    }

    val scheduleRepository: ScheduleRepository by lazy {
        ScheduleRepository(
            dao = database.meshDao(),
            remote = remoteDataSource,
            prefs = preferences,
            onDataChanged = { KlawdEWidgetUpdater.refreshAllWidgets(appContext) },
        )
    }

    val homeworkRepository: HomeworkRepository by lazy {
        HomeworkRepository(dao = database.meshDao())
    }

    val gradesRepository: GradesRepository by lazy {
        GradesRepository(dao = database.meshDao())
    }
}
