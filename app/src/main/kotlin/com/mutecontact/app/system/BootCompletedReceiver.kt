package com.mutecontact.app.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mutecontact.app.domain.repository.GroupRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Restores group/schedule state after reboot (NFR-8). Room and DataStore data survive
 *  reboot on their own; this only needs to guarantee the default group exists. */
@AndroidEntryPoint
class BootCompletedReceiver : BroadcastReceiver() {

    @Inject
    lateinit var groupRepository: GroupRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                groupRepository.ensureUngroupedExists()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
