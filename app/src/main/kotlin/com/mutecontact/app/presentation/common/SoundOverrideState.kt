package com.mutecontact.app.presentation.common

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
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
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/**
 * The two special/runtime accesses [com.mutecontact.app.system.audio.RingerOverrideController]
 * needs to force an allowed call's ringer audible even when the phone is on
 * vibrate/silent/DND, and to revert cleanly afterward:
 *  - Notification Policy Access (Do Not Disturb access) - lets the app change ringer
 *    mode/volume while Zen mode would otherwise block it. Granted via Settings, not a
 *    runtime permission dialog.
 *  - READ_PHONE_STATE - lets the app detect when a call ends, so the override can be
 *    reverted instead of permanently changing the phone's ringer.
 */
data class SoundOverrideState(
    val isNotificationPolicyAccessGranted: Boolean,
    val isPhoneStateGranted: Boolean,
    val requestNotificationPolicyAccess: () -> Unit,
    val requestPhoneStatePermission: () -> Unit,
) {
    val isFullyGranted: Boolean get() = isNotificationPolicyAccessGranted && isPhoneStateGranted
}

@Composable
fun rememberSoundOverrideState(): SoundOverrideState {
    val context = LocalContext.current
    val notificationManager = remember { context.getSystemService<NotificationManager>() }

    var isPolicyAccessGranted by remember {
        mutableStateOf(notificationManager?.isNotificationPolicyAccessGranted == true)
    }
    var isPhoneStateGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val policyAccessLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        isPolicyAccessGranted = notificationManager?.isNotificationPolicyAccessGranted == true
    }
    val phoneStateLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        isPhoneStateGranted = granted
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isPolicyAccessGranted = notificationManager?.isNotificationPolicyAccessGranted == true
                isPhoneStateGranted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_PHONE_STATE,
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    return SoundOverrideState(
        isNotificationPolicyAccessGranted = isPolicyAccessGranted,
        isPhoneStateGranted = isPhoneStateGranted,
        requestNotificationPolicyAccess = {
            policyAccessLauncher.launch(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        },
        requestPhoneStatePermission = {
            phoneStateLauncher.launch(Manifest.permission.READ_PHONE_STATE)
        },
    )
}
