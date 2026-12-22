package io.github.soundtouchradio.ui.screens

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.saveable.rememberSaveable
import io.github.soundtouchradio.ui.components.ActionKeyWidth
import io.github.soundtouchradio.ui.components.BraunScanBar
import io.github.soundtouchradio.ui.components.BraunSnackbarHost
import io.github.soundtouchradio.ui.components.EngravedTag
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.soundtouchradio.R
import io.github.soundtouchradio.discovery.BluetoothAudio
import io.github.soundtouchradio.discovery.BtDeviceItem
import io.github.soundtouchradio.ui.AppViewModel
import io.github.soundtouchradio.ui.Txt
import io.github.soundtouchradio.ui.components.Button
import io.github.soundtouchradio.ui.components.OutlinedButton
import io.github.soundtouchradio.ui.components.PanelKey
import io.github.soundtouchradio.ui.components.Pilot
import io.github.soundtouchradio.ui.components.PilotLight
import io.github.soundtouchradio.ui.components.SectionTitle
// readoutJoin ya no se usa tras separar estado y MAC en dos líneas limpias.
import io.github.soundtouchradio.ui.theme.Tabular

/**
 * Asistente de salida Bluetooth (1.21.0): muestra altavoces y auriculares emparejados con piloto vivo
 * (verde si está conectado por audio, apagado si no), busca cercanos y permite emparejar desde la app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BluetoothScreen(
    vm: AppViewModel,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val lifecycleOwner = LocalLifecycleOwner.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val currentBus by vm.outputBus.collectAsStateWithLifecycle()
    val spState by vm.speakerState.collectAsStateWithLifecycle()

    var hasConnect by remember { mutableStateOf(BluetoothAudio.hasConnectPermission(ctx)) }
    var hasScan by remember { mutableStateOf(BluetoothAudio.hasScanPermission(ctx)) }
    var btEnabled by remember { mutableStateOf(BluetoothAudio.isEnabled(ctx)) }
    var scanning by remember { mutableStateOf(false) }
    var scannedOnce by remember { mutableStateOf(false) }
    var paired by remember { mutableStateOf(BluetoothAudio.pairedDevices(ctx)) }
    val nearby = remember { mutableStateListOf<BtDeviceItem>() }

    fun refreshAll() {
        hasConnect = BluetoothAudio.hasConnectPermission(ctx)
        hasScan = BluetoothAudio.hasScanPermission(ctx)
        btEnabled = BluetoothAudio.isEnabled(ctx)
        paired = BluetoothAudio.pairedDevices(ctx)
        vm.refreshBluetoothOutput()
    }

    fun startScan() {
        if (!BluetoothAudio.hasScanPermission(ctx) || !BluetoothAudio.isEnabled(ctx)) return
        nearby.clear()
        scannedOnce = true
        scanning = BluetoothAudio.startDiscovery(ctx)
        if (!scanning) vm.notify(Txt.s(R.string.ui_bt_no_se_pudo_buscar))
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refreshAll()
        if (BluetoothAudio.hasScanPermission(ctx) && BluetoothAudio.isEnabled(ctx)) startScan()
    }

    // Al volver de los ajustes Bluetooth del sistema, refrescar pilotos al instante.
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshAll()
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // Receptor de descubrimiento y emparejamiento (se desmonta al salir de esta pantalla).
    DisposableEffect(ctx) {
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
        }
        val receiver = object : BroadcastReceiver() {
            @SuppressLint("MissingPermission")
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val dev = if (Build.VERSION.SDK_INT >= 33) {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        } ?: return
                        if (!BluetoothAudio.hasConnectPermission(context)) return
                        val name = runCatching { dev.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: return
                        val addr = dev.address ?: return
                        if (paired.any { it.address.equals(addr, ignoreCase = true) }) return
                        if (nearby.any { it.address.equals(addr, ignoreCase = true) }) return
                        val major = runCatching { dev.bluetoothClass?.majorDeviceClass }.getOrNull()
                        val isAudio = major == android.bluetooth.BluetoothClass.Device.Major.AUDIO_VIDEO
                        nearby.add(BtDeviceItem(name = name, address = addr, bonded = false, connected = false, isAudio = isAudio))
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        scanning = false
                    }
                    BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                        val state = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE)
                        if (state == BluetoothDevice.BOND_BONDED) {
                            vm.notify(Txt.s(R.string.ui_bt_emparejado))
                            nearby.clear()
                        }
                        refreshAll()
                    }
                    BluetoothAdapter.ACTION_STATE_CHANGED -> refreshAll()
                }
            }
        }
        ContextCompat.registerReceiver(ctx, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        onDispose {
            BluetoothAudio.stopDiscovery(ctx)
            runCatching { ctx.unregisterReceiver(receiver) }
        }
    }

    Scaffold(
        snackbarHost = { BraunSnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(Txt.s(R.string.ui_bluetooth)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = Txt.s(R.string.ui_volver))
                    }
                },
                actions = {
                    PanelKey(
                        Txt.s(R.string.ui_tecla_scan),
                        onClick = { if (scanning) { BluetoothAudio.stopDiscovery(ctx); scanning = false } else startScan() },
                        active = scanning,
                        activeColor = cs.primary,
                        enabled = hasConnect && hasScan && btEnabled,
                        hasPilot = true,
                        fixedWidth = 76.dp,
                        description = Txt.s(R.string.ui_bt_buscar_cercanos),
                    )
                    Spacer(Modifier.width(6.dp))
                    PanelKey(
                        label = "",
                        onClick = { BluetoothAudio.openSystemSettings(ctx) },
                        hasPilot = false,
                        fixedWidth = 44.dp,
                        description = Txt.s(R.string.ui_bt_abrir_ajustes),
                        icon = {
                            Icon(
                                Icons.Filled.Settings,
                                contentDescription = null,
                                tint = cs.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                    Spacer(Modifier.width(8.dp))
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Text(
                Txt.s(R.string.ui_bt_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            // Bluetooth apagado en el teléfono
            if (!btEnabled) {
                Surface(
                    color = cs.surfaceContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(Txt.s(R.string.ui_bt_apagado_titulo), style = MaterialTheme.typography.titleSmall)
                        Text(Txt.s(R.string.ui_bt_apagado_detalle), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                        Button(onClick = { BluetoothAudio.openSystemSettings(ctx) }) {
                            Text(Txt.s(R.string.ui_bt_abrir_ajustes).uppercase())
                        }
                    }
                }
            }

            // Permiso en tiempo de ejecución (solo pedido aquí, nunca al abrir la app)
            if (!hasConnect || !hasScan) {
                Surface(
                    color = cs.surfaceContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(Txt.s(R.string.ui_bt_permiso_titulo), style = MaterialTheme.typography.titleSmall)
                        Text(Txt.s(R.string.ui_bt_permiso_detalle), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { permLauncher.launch(BluetoothAudio.requiredPermissions()) }) {
                                Text(Txt.s(R.string.ui_bt_conceder_permiso).uppercase())
                            }
                            OutlinedButton(onClick = { BluetoothAudio.openSystemSettings(ctx) }) {
                                Text(Txt.s(R.string.ui_bt_ajustes_corto).uppercase())
                            }
                        }
                    }
                }
            }

            // 1. Dispositivos emparejados
            SectionTitle(Txt.s(R.string.ui_bt_emparejados), Modifier.semantics { heading() })
            if (paired.isEmpty()) {
                Text(
                    Txt.s(R.string.ui_bt_ninguno_emparejado),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            } else {
                paired.forEach { dev ->
                    val isPreferred = settings.preferredBtAddress?.equals(dev.address, ignoreCase = true) == true ||
                        settings.preferredBtName?.equals(dev.name, ignoreCase = true) == true
                    val isActiveOnBus = dev.connected && currentBus == io.github.soundtouchradio.data.OutputBus.BLUETOOTH &&
                        (isPreferred || (settings.preferredBtAddress == null && settings.preferredBtName == null &&
                            (spState.btDeviceName == null || spState.btDeviceName.equals(dev.name, ignoreCase = true))))
                    val toggleDevice = {
                        if (dev.connected) {
                            if (isActiveOnBus) vm.deactivateBluetooth()
                            else vm.selectBluetoothDevice(dev.address, dev.name)
                        } else {
                            BluetoothAudio.openSystemSettings(ctx)
                        }
                    }
                    val statusText = if (dev.connected) Txt.s(R.string.ui_bt_conectado) else Txt.s(R.string.ui_bt_desconectado)
                    val macText = dev.address.takeUnless { it.startsWith("connected-") }
                    ListItem(
                        modifier = Modifier.clickable(onClick = toggleDevice),
                        colors = ListItemDefaults.colors(containerColor = cs.surface),
                        leadingContent = {
                            PilotLight(
                                when {
                                    dev.connected -> Pilot.ON
                                    dev.bonding -> Pilot.BUSY
                                    else -> Pilot.OFF
                                }
                            )
                        },
                        headlineContent = { Text(dev.name) },
                        supportingContent = {
                            Column {
                                Text(statusText, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1)
                                if (macText != null) {
                                    Text(
                                        macText,
                                        style = MaterialTheme.typography.labelSmall.merge(Tabular),
                                        color = cs.onSurfaceVariant.copy(alpha = 0.72f),
                                        maxLines = 1,
                                    )
                                }
                            }
                        },
                        trailingContent = {
                            if (dev.connected) {
                                // Rótulo fijo USAR con piloto luminoso (1.23.0): nunca muta a ACTIVO.
                                PanelKey(
                                    label = Txt.s(R.string.ui_bt_usar).uppercase(),
                                    onClick = toggleDevice,
                                    active = isActiveOnBus,
                                    activeColor = cs.primary,
                                    hasPilot = true,
                                    fixedWidth = ActionKeyWidth,
                                )
                            } else {
                                PanelKey(
                                    label = Txt.s(R.string.ui_tecla_enlazar),
                                    onClick = { BluetoothAudio.openSystemSettings(ctx) },
                                    hasPilot = false,
                                    fixedWidth = ActionKeyWidth,
                                )
                            }
                        },
                    )
                }
                Text(
                    Txt.s(R.string.ui_bt_nota_reconexion),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }

            // 2. Dispositivos cercanos (emparejar desde la app; filtro SOLO AUDIO activo por defecto en 1.23.1)
            if (hasConnect && hasScan && btEnabled) {
                var audioOnly by rememberSaveable { mutableStateOf(true) }
                Row(
                    Modifier.fillMaxWidth().padding(end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SectionTitle(Txt.s(R.string.ui_bt_cercanos), Modifier.semantics { heading() })
                    PanelKey(
                        label = Txt.s(R.string.ui_bt_solo_audio),
                        onClick = { audioOnly = !audioOnly },
                        active = audioOnly,
                        activeColor = cs.primary,
                        hasPilot = true,
                    )
                }
                if (scanning) BraunScanBar(Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                val sortedNearby = nearby
                    .filter { !audioOnly || it.isAudio }
                    .sortedWith(compareByDescending<BtDeviceItem> { it.isAudio }.thenBy { it.name.lowercase() })
                if (sortedNearby.isEmpty() && !scanning) {
                    Text(
                        when {
                            !scannedOnce -> Txt.s(R.string.ui_bt_pulsa_scan)
                            audioOnly && nearby.isNotEmpty() -> Txt.s(R.string.ui_bt_sin_cercanos_audio)
                            else -> Txt.s(R.string.ui_bt_sin_cercanos)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                } else {
                    sortedNearby.forEach { dev ->
                        ListItem(
                            modifier = Modifier.clickable {
                                if (BluetoothAudio.pair(ctx, dev.address)) {
                                    vm.notify(Txt.s(R.string.ui_bt_emparejando, dev.name))
                                } else {
                                    BluetoothAudio.openSystemSettings(ctx)
                                }
                            },
                            colors = ListItemDefaults.colors(containerColor = cs.surface),
                            leadingContent = { PilotLight(Pilot.OFF) },
                            headlineContent = {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(dev.name, modifier = Modifier.weight(1f, fill = false))
                                    if (dev.isAudio) EngravedTag(Txt.s(R.string.ui_bt_tag_audio), color = cs.primary)
                                }
                            },
                            supportingContent = { Text(dev.address, style = MaterialTheme.typography.bodySmall.merge(Tabular)) },
                            trailingContent = {
                                PanelKey(
                                    label = Txt.s(R.string.ui_bt_emparejar).uppercase(),
                                    onClick = {
                                        if (BluetoothAudio.pair(ctx, dev.address)) {
                                            vm.notify(Txt.s(R.string.ui_bt_emparejando, dev.name))
                                        } else {
                                            BluetoothAudio.openSystemSettings(ctx)
                                        }
                                    },
                                    hasPilot = false,
                                    fixedWidth = ActionKeyWidth,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}
