package com.mutecontact.app.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.mutecontact.app.presentation.navigation.MuteContactNavGraph
import com.mutecontact.app.presentation.theme.MuteContactTheme
import com.mutecontact.app.system.audio.CallStateMonitor
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var callStateMonitor: CallStateMonitor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MuteContactTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MuteContactNavGraph()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Retries here in case READ_PHONE_STATE was just granted (permission
        // dialogs/Settings return to this activity), so the ringer override in
        // MuteCallScreeningService can start reverting once a call ends.
        callStateMonitor.startIfPermitted()
    }
}
