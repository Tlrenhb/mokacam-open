package com.aee.mokacam.data.network

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Android 17 (API 37) gates connections to LAN addresses behind ACCESS_LOCAL_NETWORK. The camera
 * lives at 192.168.42.1, so camera apps targeting API 37 must hold this runtime permission.
 */
object LocalNetworkPermission {
    private const val ANDROID_17_API = 37

    val requiredByPlatform: Boolean
        get() = Build.VERSION.SDK_INT >= ANDROID_17_API

    fun isGranted(context: Context): Boolean {
        if (!requiredByPlatform) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_LOCAL_NETWORK,
        ) == PackageManager.PERMISSION_GRANTED
    }
}
