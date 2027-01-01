package com.mutecontact.app

import android.app.Application
import com.mutecontact.app.domain.repository.GroupRepository
import com.mutecontact.app.system.audio.CallStateMonitor
import com.mutecontact.app.system.audio.RingerOverrideController
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class MuteContactApp : Application() {

    @Inject
    lateinit var groupRepository: GroupRepository

    @Inject
    lateinit var callStateMonitor: CallStateMonitor

    @Inject
    lateinit var ringerOverrideController: RingerOverrideController

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch { groupRepository.ensureUngroupedExists() }
        // No-op if READ_PHONE_STATE isn't granted yet; MainActivity retries on resume
        // once the user grants it, so the ringer override can revert cleanly (§21).
        callStateMonitor.startIfPermitted()
        ringerOverrideController.removeLegacyDndMode()
    }
}
