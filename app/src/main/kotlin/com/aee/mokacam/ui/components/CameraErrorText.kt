package com.aee.mokacam.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.aee.mokacam.R
import com.aee.mokacam.data.camera.CameraException
import com.aee.mokacam.data.camera.CameraFailureKind
import java.io.IOException

/**
 * Maps protocol/network failures to user-facing text. The data layer keeps technical messages
 * for diagnostics; every screen uses this mapping for normal UI.
 */
@Composable
fun rememberCameraErrorResolver(): (Throwable) -> String {
    val networkUnavailable = stringResource(R.string.error_network_unavailable)
    val localNetworkPermission = stringResource(R.string.error_local_network_permission)
    val connectTimeout = stringResource(R.string.error_connect_timeout)
    val connectFailed = stringResource(R.string.error_connect_failed)
    val tokenFailed = stringResource(R.string.error_token_failed)
    val connectionClosed = stringResource(R.string.error_connection_closed)
    val requestTimeout = stringResource(R.string.error_request_timeout)
    val sdFull = stringResource(R.string.error_sd_full)
    val noSd = stringResource(R.string.error_no_sd)
    val cameraGeneric = stringResource(R.string.error_camera_generic)
    val protocol = stringResource(R.string.error_protocol)
    val io = stringResource(R.string.error_io)
    val unknown = stringResource(R.string.error_unknown)
    return remember(
        networkUnavailable,
        localNetworkPermission,
        connectTimeout,
        connectFailed,
        tokenFailed,
        connectionClosed,
        requestTimeout,
        sdFull,
        noSd,
        cameraGeneric,
        protocol,
        io,
        unknown,
    ) {
        { error ->
            if (error is CameraException) {
                when (error.kind) {
                    CameraFailureKind.NetworkUnavailable -> networkUnavailable
                    CameraFailureKind.LocalNetworkPermission -> localNetworkPermission
                    CameraFailureKind.ConnectTimeout -> connectTimeout
                    CameraFailureKind.ConnectFailed -> connectFailed
                    CameraFailureKind.TokenFailed -> tokenFailed
                    CameraFailureKind.ConnectionClosed -> connectionClosed
                    CameraFailureKind.RequestTimeout -> requestTimeout
                    CameraFailureKind.RemoteError -> when (error.rval) {
                        -17 -> sdFull
                        -30 -> noSd
                        else -> cameraGeneric
                    }
                    CameraFailureKind.Protocol -> protocol
                    CameraFailureKind.Io -> io
                    CameraFailureKind.Unknown -> unknown
                }
            } else if (error is IOException) {
                io
            } else {
                unknown
            }
        }
    }
}

@Composable
fun cameraErrorText(error: CameraException): String {
    val resolver = rememberCameraErrorResolver()
    return resolver(error)
}
