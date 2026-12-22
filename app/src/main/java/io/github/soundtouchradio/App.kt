package io.github.soundtouchradio

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import io.github.soundtouchradio.data.OutputBus
import io.github.soundtouchradio.data.Settings
import io.github.soundtouchradio.data.SettingsRepository
import io.github.soundtouchradio.data.SpeakerRecord
import io.github.soundtouchradio.data.SpeakerRepository
import io.github.soundtouchradio.data.StationRepository
import io.github.soundtouchradio.discovery.Discovery
import io.github.soundtouchradio.discovery.Linker
import io.github.soundtouchradio.player.RequestLog
import io.github.soundtouchradio.player.SpeakerController
import io.github.soundtouchradio.playlist.StreamProbe
import io.github.soundtouchradio.soundtouch.Http
import io.github.soundtouchradio.soundtouch.SoundTouchApi
import io.github.soundtouchradio.soundtouch.SoundTouchSocket
import io.github.soundtouchradio.upnp.AvTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class App : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        io.github.soundtouchradio.ui.Txt.init(this)
        container = AppContainer(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = container.setForeground(true)
            override fun onStop(owner: LifecycleOwner) = container.setForeground(false)
        })
    }
}

/** Dependencias de la app, sin framework de inyección. */
class AppContainer(app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val log = RequestLog()
    val lan = Http.lan()
    val internet = Http.internet()
    val probe = StreamProbe(internet)
    /** Puente de redirección a https (1.9.5, experimental): solo se usa si la prueba de Diagnóstico salió bien. */
    /** Estado eléctrico del receptor local (MÓVIL y BT): arranca apagado en frío salvo audio ya activo. */
    private val _localPowerOn = MutableStateFlow(false)
    val localPowerOn: StateFlow<Boolean> = _localPowerOn
    fun setLocalPower(on: Boolean) { _localPowerOn.value = on }
    /** Reproductor local para MÓVIL y BT (1.10.0; buses separados en 1.21.0). */
    val phone by lazy {
        io.github.soundtouchradio.player.PhonePlayer(
            app, probe, scope,
            eqFor = { output -> settings.settings.value.eq[output] ?: io.github.soundtouchradio.player.EqSetting() },
            isForeground = { foreground },
        ).also { ph ->
            val s = settings.settings.value
            val bus = effectiveBus(s, speakers.speakers.value)
            if (bus != OutputBus.WIFI) ph.setBus(bus, s.preferredBtAddress, s.preferredBtName)
        }
    }
    val redirect = io.github.soundtouchradio.player.RedirectBridge({ io.github.soundtouchradio.player.RedirectBridge.wifiIpv4(app) },
        onRequest = { path, status, started -> log.add("PUENTE", "altavoz → $path", if (status == 302) "302 → https" else "HTTP $status", status == 302, started) })
    /** Directorio de emisoras (1.7.0): solo se usa al buscar. */
    val directory = io.github.soundtouchradio.directory.RadioBrowser(internet)
    val stations = StationRepository(app.filesDir)
    val speakers = SpeakerRepository(app.filesDir)
    val settings = SettingsRepository(app.filesDir)
    val discovery = Discovery(app)
    val linker = Linker(lan, log, discovery)

    /** Temporizador de apagado: usa clientes propios para no interferir con el controlador. */
    val sleep = io.github.soundtouchradio.player.SleepTimer(scope, clients = { s ->
        SoundTouchApi.forHost(s.host, lan, log) to AvTransport(SpeakerController.controlUrlFor(s), lan, log)
    })

    val ringer = io.github.soundtouchradio.player.AlarmRinger()
    val apConnector = io.github.soundtouchradio.discovery.SpeakerApConnector(app)

    /** Altavoz activo según ajustes (para servicios en segundo plano). */
    fun activeSpeakerRecord(): SpeakerRecord? {
        val list = speakers.speakers.value
        return list.firstOrNull { it.id == settings.settings.value.activeSpeakerId } ?: list.firstOrNull()
    }

    private val controllers = mutableMapOf<String, Pair<SpeakerController, SoundTouchSocket>>()

    /** Botones físicos de volumen con la pantalla bloqueada (1.8.0): sigue al altavoz activo mientras suena. */
    val media = io.github.soundtouchradio.player.MediaPresence(app) { settings.settings.value.volumeStep }
    private var foreground = false
    private var diagnosticsOpen = false
    private var reconnectJob: Job? = null

    /** Bus de salida efectivo (1.21.0): migra automáticamente desde el antiguo playOnPhone. */
    fun effectiveBus(s: Settings = settings.settings.value, spks: List<SpeakerRecord> = speakers.speakers.value): OutputBus =
        s.outputBus ?: if (s.playOnPhone || spks.isEmpty()) OutputBus.PHONE else OutputBus.WIFI

    private fun shouldMonitorWifi(): Boolean =
        foreground && (effectiveBus() == OutputBus.WIFI || diagnosticsOpen)

    fun setDiagnosticsOpen(open: Boolean) {
        if (diagnosticsOpen != open) {
            diagnosticsOpen = open
            syncWifiMonitoring()
        }
    }

    fun syncWifiMonitoring() {
        val activeId = activeSpeakerRecord()?.id
        val want = shouldMonitorWifi()
        controllers.forEach { (id, pair) ->
            val (c, sock) = pair
            if (want && id == activeId) start(c, sock)
            else { c.stopMonitoring(); sock.close(); c.onSocket(false) }
        }
        if (!want) reconnectJob?.cancel()
    }

    fun controllerFor(s: SpeakerRecord): SpeakerController {
        val existing = controllers[s.id]
        val wantedControl = SpeakerController.controlUrlFor(s)
        if (existing != null && existing.first.speaker.host == s.host && existing.first.controlUrl == wantedControl) return existing.first
        existing?.let { (c, sock) -> c.stopMonitoring(); sock.close() }

        val api = SoundTouchApi.forHost(s.host, lan, log)
        val controller = SpeakerController(s, api, AvTransport(wantedControl, lan, log), probe, scope,
            onTechInfo = { id, codec, br -> stations.updateTech(id, codec, br) },
            onHttpUpgrade = { id, url -> stations.stations.value.firstOrNull { it.id == id }?.let { stations.upsert(it.copy(url = url)) } },
            bridge = { https -> if (settings.settings.value.httpsBridge != false) redirect.urlFor(https) else null },
        )
        lateinit var socket: SoundTouchSocket
        socket = SoundTouchSocket(s.host, lan,
            onEvent = { text -> if (SoundTouchSocket.isRelevant(text)) scope.launch { controller.nudge() } },
            onClosed = { scope.launch { controller.onSocket(false); scheduleReconnect() } },
            onOpen = { scope.launch { controller.onSocket(true) } },
        )
        controllers[s.id] = controller to socket
        if (shouldMonitorWifi() && activeSpeakerRecord()?.id == s.id) start(controller, socket)
        return controller
    }

    private fun start(c: SpeakerController, sock: SoundTouchSocket) {
        c.startMonitoring()
        sock.open()
    }

    /** Solo se vigila el altavoz Wi-Fi cuando la app está visible y la salida activa es WI-FI (o Diagnóstico abierto). */
    fun setForeground(value: Boolean) {
        foreground = value
        syncWifiMonitoring()
    }

    private fun scheduleReconnect() {
        if (!shouldMonitorWifi() || reconnectJob?.isActive == true) return
        reconnectJob = scope.launch {
            delay(10_000)
            if (shouldMonitorWifi()) {
                val activeId = activeSpeakerRecord()?.id
                controllers[activeId]?.second?.open()
            }
        }
    }

    // Al final de la clase: usa campos ya inicializados (controllers, foreground).
    init {
        @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
        scope.launch {
            combine(settings.settings, speakers.speakers) { s, spks ->
                effectiveBus(s, spks) to activeSpeakerRecord()
            }
                .distinctUntilChanged()
                .flatMapLatest { (bus, rec) ->
                    if (bus != OutputBus.WIFI || rec == null) flowOf<Pair<SpeakerController?, io.github.soundtouchradio.player.SpeakerState?>>(null to null)
                    else controllerFor(rec).let { c -> c.state.map<io.github.soundtouchradio.player.SpeakerState, Pair<SpeakerController?, io.github.soundtouchradio.player.SpeakerState?>> { c to it } }
                }
                .collect { (c, st) -> media.update(c, activeSpeakerRecord()?.name, st) }
        }
    }
}
