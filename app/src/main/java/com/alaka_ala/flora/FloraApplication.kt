package com.alaka_ala.flora

import android.app.Application
import androidx.lifecycle.ProcessLifecycleOwner
import com.alaka_ala.flora.data.profile.activity.AppSessionTracker
import com.alaka_ala.flora.data.profile.local.LocalDatabase
import com.alaka_ala.flora.data.profile.local.AndroidProfileLog
import com.alaka_ala.flora.di.ProfileEnvironment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class FloraApplication : Application() {

    lateinit var profileEnvironment: ProfileEnvironment
        private set

    private lateinit var sessionTracker: AppSessionTracker

    override fun onCreate() {
        super.onCreate()
        val database = LocalDatabase.getInstance(applicationContext)
        profileEnvironment = ProfileEnvironment.create(applicationContext, database)
        sessionTracker = AppSessionTracker(
            profileRepository = profileEnvironment.profileRepository,
            settingsRepository = profileEnvironment.settingsRepository,
            activityRepository = profileEnvironment.activityRepository,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            log = AndroidProfileLog,
        )
        ProcessLifecycleOwner.get().lifecycle.addObserver(sessionTracker)
    }
}
