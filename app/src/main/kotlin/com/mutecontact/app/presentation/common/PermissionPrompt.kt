package com.mutecontact.app.presentation.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mutecontact.app.R

/** Full-screen rationale shown wherever a feature strictly requires contacts access
 *  (e.g. the contact picker) - the rest of the app degrades gracefully instead of
 *  gating on this (FR-38). */
@Composable
fun ContactsPermissionRationale(onRequestPermission: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(text = stringResource(R.string.contacts_permission_title), style = MaterialTheme.typography.titleMedium)
        Text(text = stringResource(R.string.contacts_permission_body))
        Button(onClick = onRequestPermission) {
            Text(stringResource(R.string.contacts_permission_action))
        }
    }
}

/** Compact banner variant for surfaces (like Home) that only partially depend on contacts. */
@Composable
fun ContactsPermissionBanner(onRequestPermission: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.contacts_permission_body), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onRequestPermission) {
                Text(stringResource(R.string.contacts_permission_action))
            }
        }
    }
}

/** The single most important banner in the app: without this role held, calls are
 *  never actually screened, so nothing the user configures (groups, schedules)
 *  has any real effect. Uses the error color scheme to stand out from the
 *  contacts-access banner, which is comparatively low-stakes. */
@Composable
fun CallScreeningRoleBanner(onRequestRole: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.call_screening_role_title),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = stringResource(R.string.call_screening_role_body),
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = onRequestRole) {
                Text(stringResource(R.string.call_screening_role_action))
            }
        }
    }
}

/** Prompts for whichever piece(s) of [SoundOverrideState] are still missing. Without
 *  Notification Policy Access, allowed calls won't actually make sound while the phone
 *  is on vibrate/silent/DND - they'll only appear to work when the phone's own ringer
 *  is already on. Without READ_PHONE_STATE, the override still applies but can't be
 *  reverted automatically once the call ends. */
@Composable
fun SoundOverrideBanner(state: SoundOverrideState, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.sound_override_title),
                style = MaterialTheme.typography.titleSmall,
            )
            if (!state.isNotificationPolicyAccessGranted) {
                Text(stringResource(R.string.sound_override_dnd_body), style = MaterialTheme.typography.bodyMedium)
                Button(onClick = state.requestNotificationPolicyAccess) {
                    Text(stringResource(R.string.sound_override_dnd_action))
                }
            }
            if (!state.isPhoneStateGranted) {
                Text(stringResource(R.string.sound_override_phone_state_body), style = MaterialTheme.typography.bodyMedium)
                Button(onClick = state.requestPhoneStatePermission) {
                    Text(stringResource(R.string.sound_override_phone_state_action))
                }
            }
        }
    }
}
