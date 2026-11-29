package com.joaquimcolacilli.atril.feature.connect

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.joaquimcolacilli.atril.core.designsystem.AtrilGlyph
import com.joaquimcolacilli.atril.core.designsystem.AtrilPrimaryButton
import com.joaquimcolacilli.atril.core.designsystem.MessageScreen
import com.joaquimcolacilli.atril.core.designsystem.StatusDot
import com.joaquimcolacilli.atril.core.designsystem.Tone

object LocalNetworkAccess {
    const val PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"
    private const val FIRST_API = 37

    fun isMissing(context: Context): Boolean =
        Build.VERSION.SDK_INT >= FIRST_API &&
            ContextCompat.checkSelfPermission(context, PERMISSION) != PackageManager.PERMISSION_GRANTED
}

@Composable
fun LocalNetworkPermissionScreen(onGranted: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val onGrantedLatest by rememberUpdatedState(onGranted)
    var done by remember { mutableStateOf(false) }
    val granted = {
        if (!done) {
            done = true
            onGrantedLatest()
        }
    }
    var denied by rememberSaveable { mutableStateOf(false) }
    var permanently by rememberSaveable { mutableStateOf(false) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            if (ok) {
                granted()
            } else {
                denied = true
                permanently =
                    activity != null &&
                    !ActivityCompat.shouldShowRequestPermissionRationale(activity, LocalNetworkAccess.PERMISSION)
            }
        }
    LifecycleResumeEffect(context) {
        if (!LocalNetworkAccess.isMissing(context)) granted()
        onPauseOrDispose {}
    }
    if (!denied) {
        MessageScreen(title = stringResource(R.string.permission_explain), top = { AtrilGlyph(size = 64.dp) }) {
            AtrilPrimaryButton(stringResource(R.string.action_continue), {
                launcher.launch(LocalNetworkAccess.PERMISSION)
            }, Modifier.fillMaxWidth())
        }
    } else {
        MessageScreen(
            title = stringResource(R.string.permission_denied),
            top = { StatusDot(Tone.Danger, size = 16.dp) },
        ) {
            if (permanently) {
                AtrilPrimaryButton(
                    stringResource(R.string.action_open_android_settings),
                    {
                        val intent =
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null),
                            )
                        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    },
                    Modifier.fillMaxWidth(),
                )
            } else {
                AtrilPrimaryButton(stringResource(R.string.action_try_again), {
                    launcher.launch(LocalNetworkAccess.PERMISSION)
                }, Modifier.fillMaxWidth())
            }
        }
    }
}
