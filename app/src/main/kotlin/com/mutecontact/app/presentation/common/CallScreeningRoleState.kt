package com.mutecontact.app.presentation.common

import android.app.role.RoleManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.content.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

data class CallScreeningRoleState(
    val isAvailable: Boolean,
    val isHeld: Boolean,
    val request: () -> Unit,
)

/**
 * Tracks whether this app holds RoleManager.ROLE_CALL_SCREENING. Without this role,
 * MuteCallScreeningService is never invoked by the system and the entire "mute
 * everyone except allowed groups" feature is inert - this is the single most
 * important thing the user needs to grant for the app to do anything.
 *
 * Re-checks on resume since the role can also be revoked from system Settings outside
 * the app (NFR: detect and prompt re-enable rather than fail silently).
 */
@Composable
fun rememberCallScreeningRoleState(): CallScreeningRoleState {
    val context = LocalContext.current
    val roleManager = remember { context.getSystemService<RoleManager>() }
    val isAvailable = roleManager?.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) == true

    var isHeld by remember {
        mutableStateOf(roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true)
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        isHeld = roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isHeld = roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    return CallScreeningRoleState(isAvailable, isHeld) {
        val intent = roleManager?.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
        if (intent != null) launcher.launch(intent)
    }
}
