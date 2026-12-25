package com.aee.mokacam.ui.permission

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.aee.mokacam.data.network.LocalNetworkPermission

data class LocalNetworkPermissionAccess(
    val required: Boolean,
    val granted: Boolean,
    val request: () -> Unit,
    val openSettings: () -> Unit,
)

val LocalLocalNetworkPermission = staticCompositionLocalOf {
    LocalNetworkPermissionAccess(
        required = false,
        granted = true,
        request = {},
        openSettings = {},
    )
}

@Composable
fun rememberLocalNetworkPermissionAccess(): LocalNetworkPermissionAccess {
    val context = LocalContext.current
    val required = LocalNetworkPermission.requiredByPlatform
    var granted by remember { mutableStateOf(LocalNetworkPermission.isGranted(context)) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        granted = LocalNetworkPermission.isGranted(context)
    }
    LifecycleResumeEffect(Unit) {
        granted = LocalNetworkPermission.isGranted(context)
        onPauseOrDispose { }
    }
    val request: () -> Unit = remember(required, granted, launcher) {
        {
            if (required && !granted) {
                launcher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
            }
        }
    }
    val openSettings: () -> Unit = remember(context) {
        {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ),
                )
            }
        }
    }
    return LocalNetworkPermissionAccess(
        required = required,
        granted = granted,
        request = request,
        openSettings = openSettings,
    )
}
