package com.mutecontact.app.presentation.common

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

data class ContactsPermissionState(
    val isGranted: Boolean,
    val request: () -> Unit,
)

/** Tracks READ_CONTACTS + WRITE_CONTACTS grant state and exposes a way to trigger the
 *  system prompt. WRITE_CONTACTS is needed alongside read access so the app can set
 *  each contact's CUSTOM_RINGTONE to match its group/override (§6, Option C) - without
 *  it, groups/overrides still decide whether a call rings, but the system plays
 *  whatever ringtone it would have anyway instead of the one configured in-app.
 *  Contact-dependent features (group membership, contact picker) gate on
 *  [ContactsPermissionState.isGranted]; the rest of the app (group creation, settings)
 *  works without it (graceful degradation, FR-38). */
@Composable
fun rememberContactsPermissionState(): ContactsPermissionState {
    val context = LocalContext.current
    var isGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        isGranted = results.values.all { it }
    }
    return ContactsPermissionState(isGranted) {
        launcher.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS))
    }
}
