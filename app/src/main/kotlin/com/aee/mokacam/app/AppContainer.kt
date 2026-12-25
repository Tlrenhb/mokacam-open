package com.aee.mokacam.app

import android.content.Context
import com.aee.mokacam.data.camera.CameraClient
import com.aee.mokacam.data.camera.CameraRepository
import com.aee.mokacam.data.download.DownloadManager
import com.aee.mokacam.data.media.LocalMediaRepository
import com.aee.mokacam.data.media.ViewerQueue
import com.aee.mokacam.data.network.CameraNetworkEnvironment
import com.aee.mokacam.data.network.ConnectionDiagnostics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AppContainer(context: Context) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val network = CameraNetworkEnvironment(context, appScope)
    val camera = CameraRepository(
        client = CameraClient(socketFactoryProvider = { network.cameraSocketFactory() }),
        network = network,
        appScope = appScope,
    )
    val localMedia = LocalMediaRepository(context)
    val downloads = DownloadManager(
        context = context,
        scope = appScope,
        localMedia = localMedia,
        socketFactoryProvider = { network.cameraSocketFactory() },
    )
    val viewerQueue = ViewerQueue()
    val diagnostics = ConnectionDiagnostics(network)
}
