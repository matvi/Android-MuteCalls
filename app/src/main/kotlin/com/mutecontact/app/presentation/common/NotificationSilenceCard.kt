package com.mutecontact.app.presentation.common

import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.mutecontact.app.R

/**
 * The on/off switch for silencing all notifications
 * ([com.mutecontact.app.system.notification.NotificationSilencer]). When the switch is
 * on but Notification Listener access is missing, it asks for that access, because
 * nothing is silenced without it.
 */
@Composable
fun NotificationSilenceCard(
    isEnabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    hasListenerAccess: () -> Boolean,
    listenerComponent: ComponentName,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var isAccessGranted by remember { mutableStateOf(hasListenerAccess()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) isAccessGranted = hasListenerAccess()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            headlineContent = { Text(stringResource(R.string.silence_notifications_title)) },
            supportingContent = {
                Text(
                    stringResource(
                        if (isEnabled) R.string.silence_notifications_on
                        else R.string.silence_notifications_off,
                    ),
                )
            },
            leadingContent = {
                Icon(
                    imageVector = if (isEnabled) Icons.Filled.NotificationsOff else Icons.Filled.NotificationsActive,
                    contentDescription = null,
                )
            },
            trailingContent = {
                Switch(checked = isEnabled, onCheckedChange = onEnabledChange)
            },
        )
        if (isEnabled && !isAccessGranted) {
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.silence_notifications_access_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                                .putExtra(
                                    Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                                    listenerComponent.flattenToString(),
                                )
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    },
                ) {
                    Text(stringResource(R.string.silence_notifications_access_action))
                }
            }
        }
    }
}
