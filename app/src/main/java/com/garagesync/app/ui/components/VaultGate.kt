package com.garagesync.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.garagesync.app.ui.theme.AccentPurple
import com.garagesync.app.ui.theme.AccentRed
import com.garagesync.app.ui.theme.OnSurfaceMutedDark
import com.garagesync.app.util.canUseVaultLock
import com.garagesync.app.util.showVaultUnlockPrompt

/**
 * Gates [content] behind a biometric/device-credential prompt. If the device has no
 * fingerprint, face or screen lock set up, there is nothing to gate with, so content
 * is shown directly.
 */
@Composable
fun VaultGate(content: @Composable () -> Unit) {
    val activity = LocalContext.current as? FragmentActivity
    val lockAvailable = remember { activity?.canUseVaultLock() ?: false }
    var unlocked by remember { mutableStateOf(!lockAvailable) }
    var error by remember { mutableStateOf<String?>(null) }

    fun attemptUnlock() {
        val act = activity ?: return
        error = null
        act.showVaultUnlockPrompt(
            title = "Unlock vault",
            onSuccess = { unlocked = true },
            onFailure = { message -> error = message },
        )
    }

    LaunchedEffect(lockAvailable) {
        if (lockAvailable) attemptUnlock()
    }

    if (unlocked) {
        content()
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(32.dp),
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = AccentPurple, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(16.dp))
                Text("Vault locked", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Unlock with your fingerprint, face or screen lock to view your documents.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OnSurfaceMutedDark,
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = AccentRed)
                }
                Spacer(Modifier.height(20.dp))
                Button(onClick = { attemptUnlock() }, shape = RoundedCornerShape(16.dp)) {
                    Text("Unlock")
                }
            }
        }
    }
}
