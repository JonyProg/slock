package com.jonyprog.slock

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jonyprog.slock.domain.LockSessionState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SLockPlaceholderScreen()
                }
            }
        }
    }
}

@Composable
private fun SLockPlaceholderScreen() {
    var sessionState by remember { mutableStateOf(LockSessionState()) }

    val statusText = if (sessionState.isLocked) "Gesperrt (Vorschau)" else "Bereit"
    val buttonText = if (sessionState.isLocked) "Entsperren" else "Sperrmodus testen"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "sLock",
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier
                .testTag("app_title")
                .semantics { contentDescription = "sLock" }
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .testTag("lock_status")
                .semantics { contentDescription = "Status: $statusText" }
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = {
                sessionState = if (sessionState.isLocked) {
                    sessionState.unlock()
                } else {
                    sessionState.lock(System.currentTimeMillis())
                }
            },
            modifier = Modifier
                .testTag("toggle_lock_button")
                .semantics { contentDescription = buttonText }
        ) {
            Text(text = buttonText)
        }
    }
}
