package ch.privat.chartcraft.alert

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

/** Ob Benachrichtigungen erscheinen dürfen. [ask] fragt nach, [openSettings] hilft nach einer Ablehnung weiter. */
class NotificationAccess(val isAllowed: Boolean, val ask: () -> Unit, val openSettings: () -> Unit)

@Composable
fun rememberNotificationAccess(): NotificationAccess {
    val context = LocalContext.current
    var isAllowed by remember { mutableStateOf(context.allowsNotifications()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        isAllowed = context.allowsNotifications()
    }
    // Die Erlaubnis lässt sich auch in den Einstellungen des Handys ändern.
    LifecycleResumeEffect(context) {
        isAllowed = context.allowsNotifications()
        onPauseOrDispose { }
    }
    return NotificationAccess(
        isAllowed = isAllowed,
        ask = {
            createAlertChannel(context)
            if (!isAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        openSettings = {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
            )
        },
    )
}

private fun Context.allowsNotifications() =
    getSystemService(NotificationManager::class.java).areNotificationsEnabled()
