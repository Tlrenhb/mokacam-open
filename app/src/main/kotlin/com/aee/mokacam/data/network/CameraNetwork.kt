package com.aee.mokacam.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.Inet4Address
import javax.net.SocketFactory

enum class ActiveTransport { Wifi, Cellular, Vpn, Other, None }

data class WifiState(
    val wifiEnabled: Boolean = false,
    val wifiIp: String? = null,
    val cameraIp: String? = null,
    val cameraSubnet: Boolean = false,
    val cameraNetworkAvailable: Boolean = false,
    val rssi: Int? = null,
    val activeTransport: ActiveTransport = ActiveTransport.None,
)

interface CameraNetworkController {
    val state: StateFlow<WifiState>
    fun refresh()
    fun cameraSocketFactory(): SocketFactory
    fun bindProcessToCameraNetwork(): Boolean
    fun unbindProcess()
    fun hasLocalNetworkAccess(): Boolean = true
}

/**
 * The camera is a Wi-Fi access point without internet access. On modern Android the phone keeps
 * cellular as the default network in that situation, so camera traffic must be bound to the Wi-Fi
 * network that owns the 192.168.42.x address. The original app targeted API 21 and never needed
 * this.
 */
class CameraNetworkEnvironment(
    context: Context,
    scope: CoroutineScope,
) : CameraNetworkController {
    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(ConnectivityManager::class.java)
    private val wifiManager =
        appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private val _state = MutableStateFlow(WifiState())
    override val state: StateFlow<WifiState> = _state.asStateFlow()

    @Volatile
    private var boundNetwork: Network? = null

    init {
        scope.launch {
            while (isActive) {
                refresh()
                delay(1000)
            }
        }
    }

    override fun refresh() {
        _state.value = readState()
    }

    @Suppress("DEPRECATION")
    private fun readState(): WifiState {
        val manager = wifiManager ?: return WifiState()
        val wifiEnabled = runCatching { manager.isWifiEnabled }.getOrDefault(false)
        val info = runCatching { manager.connectionInfo }.getOrNull()
        val infoIp = info?.ipAddress ?: 0
        val infoIpString = if (infoIp != 0) intToIp(infoIp) else null
        val rssi = runCatching { info?.rssi }.getOrNull()?.takeIf { it in -100..0 }
        val network = cameraNetwork()
        val networkIp = network?.let(::ipv4Of)
        val wifiIp = networkIp ?: infoIpString
        val cameraSubnet = networkIp != null || infoIpString?.startsWith(CAMERA_PREFIX) == true
        return WifiState(
            wifiEnabled = wifiEnabled,
            wifiIp = wifiIp,
            cameraIp = if (cameraSubnet) CAMERA_HOST else null,
            cameraSubnet = cameraSubnet,
            cameraNetworkAvailable = network != null,
            rssi = rssi,
            activeTransport = activeTransport(),
        )
    }

    /**
     * Finds the Wi-Fi network holding a 192.168.42.x IPv4 address. Prefers the active network
     * but also scans all known networks because cellular is often active while the camera AP is
     * connected but unvalidated.
     */
    fun cameraNetwork(): Network? {
        val manager = connectivityManager ?: return null
        val candidates = buildList {
            manager.activeNetwork?.let(::add)
            runCatching { addAll(manager.allNetworks) }
        }.distinct()
        return candidates.firstOrNull { network ->
            val capabilities = runCatching { manager.getNetworkCapabilities(network) }.getOrNull()
                ?: return@firstOrNull false
            if (!capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return@firstOrNull false
            val properties = runCatching { manager.getLinkProperties(network) }.getOrNull()
                ?: return@firstOrNull false
            properties.linkAddresses.any { linkAddress ->
                val address = linkAddress.address
                address is Inet4Address && address.hostAddress?.startsWith(CAMERA_PREFIX) == true
            }
        }
    }

    override fun cameraSocketFactory(): SocketFactory =
        cameraNetwork()?.socketFactory ?: SocketFactory.getDefault()

    override fun bindProcessToCameraNetwork(): Boolean {
        val manager = connectivityManager
        val network = cameraNetwork()
        if (manager == null || network == null) {
            boundNetwork = null
            return false
        }
        val bound = runCatching { manager.bindProcessToNetwork(network) }.getOrDefault(false)
        boundNetwork = if (bound) network else null
        return bound
    }

    override fun unbindProcess() {
        runCatching { connectivityManager?.bindProcessToNetwork(null) }
        boundNetwork = null
    }

    override fun hasLocalNetworkAccess(): Boolean = LocalNetworkPermission.isGranted(appContext)

    fun isProcessBoundToCamera(): Boolean = boundNetwork != null

    private fun ipv4Of(network: Network): String? {
        val manager = connectivityManager ?: return null
        return runCatching {
            manager.getLinkProperties(network)?.linkAddresses
                ?.map { it.address }
                ?.filterIsInstance<Inet4Address>()
                ?.firstOrNull { it.hostAddress?.startsWith(CAMERA_PREFIX) == true }
                ?.hostAddress
        }.getOrNull()
    }

    private fun activeTransport(): ActiveTransport {
        val manager = connectivityManager ?: return ActiveTransport.None
        return runCatching {
            val network = manager.activeNetwork ?: return ActiveTransport.None
            val capabilities = manager.getNetworkCapabilities(network)
                ?: return ActiveTransport.None
            when {
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> ActiveTransport.Vpn
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> ActiveTransport.Wifi
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> ActiveTransport.Cellular
                else -> ActiveTransport.Other
            }
        }.getOrDefault(ActiveTransport.None)
    }

    private fun intToIp(ip: Int): String =
        "${ip and 0xff}.${(ip shr 8) and 0xff}.${(ip shr 16) and 0xff}.${(ip shr 24) and 0xff}"

    companion object {
        private const val CAMERA_PREFIX = "192.168.42."
        private const val CAMERA_HOST = "192.168.42.1"
    }
}
