package io.github.soundtouchradio.discovery

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

/** Dispositivo Bluetooth mostrado en el asistente de la salida BT (1.21.0). */
data class BtDeviceItem(
    val name: String,
    val address: String,
    val bonded: Boolean,
    val connected: Boolean,
    val isAudio: Boolean,
    val bonding: Boolean = false,
)

/**
 * Gestión de audio Bluetooth sin dependencias externas (1.21.0):
 * - Los dispositivos conectados actualmente se leen de [AudioManager] (sin requerir permiso extra).
 * - Listar emparejados, buscar cercanos y emparejar usan [BluetoothAdapter] con permisos en tiempo de ejecución
 *   solo al entrar en la pantalla de Bluetooth (Android 12+: BLUETOOTH_CONNECT y BLUETOOTH_SCAN sin ubicación).
 * - Reconectar el perfil A2DP de un altavoz ya emparejado pero desconectado lo gestiona Android: se ofrece acceso
 *   directo a los ajustes Bluetooth del sistema con total claridad.
 */
object BluetoothAudio {

    fun isBtAudioOutputType(type: Int): Boolean =
        type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || type == 26 /* BLE_HEADSET */ || type == 27 /* BLE_SPEAKER */

    fun isWiredOutputType(type: Int): Boolean =
        type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            type == AudioDeviceInfo.TYPE_USB_HEADSET

    fun hasConnectPermission(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 31 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    fun hasScanPermission(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 31) ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        else ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= 31) arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

    fun adapter(ctx: Context): BluetoothAdapter? =
        ctx.applicationContext.getSystemService(BluetoothManager::class.java)?.adapter

    fun isEnabled(ctx: Context): Boolean = runCatching { adapter(ctx)?.isEnabled == true }.getOrDefault(false)

    /** Salidas de audio Bluetooth conectadas en este momento (no requiere permiso BLUETOOTH_CONNECT). */
    fun connectedAudioOutputs(ctx: Context): List<AudioDeviceInfo> {
        val am = ctx.applicationContext.getSystemService(AudioManager::class.java) ?: return emptyList()
        return am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { isBtAudioOutputType(it.type) }
    }

    fun deviceAddress(dev: AudioDeviceInfo): String =
        if (Build.VERSION.SDK_INT >= 28) runCatching { dev.address }.getOrDefault("") else ""

    @SuppressLint("MissingPermission")
    fun pairedDevices(ctx: Context): List<BtDeviceItem> {
        val connectedOuts = connectedAudioOutputs(ctx)
        val connectedAddrs = connectedOuts.mapNotNull { deviceAddress(it).takeIf { a -> a.isNotBlank() }?.uppercase() }.toSet()
        val connectedNames = connectedOuts.mapNotNull { it.productName?.toString()?.trim()?.takeIf { n -> n.isNotBlank() }?.lowercase() }.toSet()

        if (!hasConnectPermission(ctx)) {
            // Sin permiso BLUETOOTH_CONNECT aún: al menos mostramos lo que ya está conectado por AudioManager.
            return connectedOuts.mapIndexed { idx, d ->
                val name = d.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth"
                val addr = deviceAddress(d).ifBlank { "connected-$idx" }
                BtDeviceItem(name = name, address = addr, bonded = true, connected = true, isAudio = true)
            }
        }
        val ad = adapter(ctx) ?: return emptyList()
        val bonded = runCatching { ad.bondedDevices.orEmpty() }.getOrDefault(emptyList())
        return bonded.mapNotNull { dev ->
            val name = runCatching { dev.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val addr = dev.address ?: return@mapNotNull null
            val major = runCatching { dev.bluetoothClass?.majorDeviceClass }.getOrNull()
            val isAudio = major == BluetoothClass.Device.Major.AUDIO_VIDEO ||
                major == BluetoothClass.Device.Major.UNCATEGORIZED ||
                addr.uppercase() in connectedAddrs ||
                name.lowercase() in connectedNames
            val conn = addr.uppercase() in connectedAddrs || name.lowercase() in connectedNames
            BtDeviceItem(
                name = name,
                address = addr,
                bonded = true,
                connected = conn,
                isAudio = isAudio,
                bonding = runCatching { dev.bondState == BluetoothDevice.BOND_BONDING }.getOrDefault(false),
            )
        }.sortedWith(compareByDescending<BtDeviceItem> { it.connected }.thenByDescending { it.isAudio }.thenBy { it.name.lowercase() })
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery(ctx: Context): Boolean {
        if (!hasScanPermission(ctx)) return false
        val ad = adapter(ctx) ?: return false
        if (!ad.isEnabled) return false
        runCatching { if (ad.isDiscovering) ad.cancelDiscovery() }
        return runCatching { ad.startDiscovery() }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun stopDiscovery(ctx: Context) {
        if (!hasScanPermission(ctx)) return
        val ad = adapter(ctx) ?: return
        runCatching { if (ad.isDiscovering) ad.cancelDiscovery() }
    }

    @SuppressLint("MissingPermission")
    fun pair(ctx: Context, address: String): Boolean {
        if (!hasConnectPermission(ctx)) return false
        val ad = adapter(ctx) ?: return false
        runCatching { if (hasScanPermission(ctx) && ad.isDiscovering) ad.cancelDiscovery() }
        val dev = runCatching { ad.getRemoteDevice(address) }.getOrNull() ?: return false
        return runCatching { dev.createBond() }.getOrDefault(false)
    }

    fun openSystemSettings(ctx: Context) {
        runCatching {
            ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
