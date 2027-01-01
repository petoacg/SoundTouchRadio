package io.github.soundtouchradio.ui

import io.github.soundtouchradio.R

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.soundtouchradio.App
import io.github.soundtouchradio.data.OutputBus
import io.github.soundtouchradio.data.Seed
import io.github.soundtouchradio.data.SettingsRepository
import io.github.soundtouchradio.data.SpeakerRecord
import io.github.soundtouchradio.data.Station
import io.github.soundtouchradio.data.StationCodec
import io.github.soundtouchradio.discovery.Candidate
import io.github.soundtouchradio.discovery.FoundVia
import io.github.soundtouchradio.discovery.LinkReport
import io.github.soundtouchradio.player.Phase
import io.github.soundtouchradio.player.PlayRequest
import io.github.soundtouchradio.player.SpeakerController
import io.github.soundtouchradio.player.SpeakerState
import io.github.soundtouchradio.playlist.ProbeResult
import io.github.soundtouchradio.playlist.UrlRules
import io.github.soundtouchradio.soundtouch.Zone
import io.github.soundtouchradio.soundtouch.ZoneMember
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class Snack(val message: String, val actionLabel: String? = null, val action: (() -> Unit)? = null)

data class DiscoveryUi(val scanning: Boolean = false, val candidates: List<Candidate> = emptyList(), val scannedOnce: Boolean = false)

data class BenchRow(val url: String, val result: String, val mime: String?, val seconds: Double, val ok: Boolean)
data class BenchUi(val running: Boolean = false, val current: Int = 0, val total: Int = 0, val rows: List<BenchRow> = emptyList())

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as App).container
    val log = c.log

    val stations = c.stations.stations
    val speakers = c.speakers.speakers
    val settings = c.settings.settings

    val activeSpeaker: StateFlow<SpeakerRecord?> = combine(speakers, settings) { list, s ->
        list.firstOrNull { it.id == s.activeSpeakerId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val activeController: StateFlow<SpeakerController?> = activeSpeaker
        .map { it?.let(c::controllerFor) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Bus de salida activo (1.21.0): MÓVIL, BT o WI-FI. */
    val outputBus: StateFlow<OutputBus> = combine(settings, speakers) { s, spks ->
        c.effectiveBus(s, spks)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, c.effectiveBus())

    /** true cuando la salida elegida usa el reproductor local (MÓVIL o BT). */
    val onPhone: StateFlow<Boolean> = outputBus
        .map { it != OutputBus.WIFI }
        .stateIn(viewModelScope, SharingStarted.Eagerly, c.effectiveBus() != OutputBus.WIFI)

    /** Estado del destino elegido: el altavoz Wi-Fi o el reproductor local (MÓVIL / BT), con la misma forma. */
    val speakerState: StateFlow<SpeakerState> = combine(activeController, outputBus) { ctrl, bus -> ctrl to bus }
        .flatMapLatest { (ctrl, bus) ->
            if (bus != OutputBus.WIFI) {
                val s = settings.value
                c.phone.setBus(bus, s.preferredBtAddress, s.preferredBtName)
                c.phone.state
            } else {
                ctrl?.state ?: flowOf(SpeakerState())
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, SpeakerState())

    /**
     * Estado eléctrico del equipo (1.21.0):
     * - En MÓVIL / BT: arranca apagado en frío; pasa a encendido al pulsar ⏻ o si ya hay audio activo en segundo plano.
     * - En WI-FI: refleja el estado real confirmado del altavoz SoundTouch (speakerOn == true).
     */
    val poweredOn: StateFlow<Boolean> = combine(outputBus, c.localPowerOn, speakerState) { bus, localOn, st ->
        when (bus) {
            OutputBus.WIFI -> st.speakerOn == true
            OutputBus.PHONE, OutputBus.BLUETOOTH -> localOn ||
                st.phase is io.github.soundtouchradio.player.Phase.Playing ||
                st.phase is io.github.soundtouchradio.player.Phase.Buffering ||
                st.phase is io.github.soundtouchradio.player.Phase.Paused ||
                st.phase is io.github.soundtouchradio.player.Phase.Resolving
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Última emisora sintonizada (para marcarla en ámbar en ESPERA y reanudar con ▶❚❚ tras Stop). */
    val tunedStationId: StateFlow<String?> = combine(speakerState, settings, stations) { st, s, list ->
        val candidate = st.stationId ?: s.lastStationId
            ?: SettingsRepository.normalized(s.presets).firstOrNull { it != null }
            ?: list.firstOrNull()?.id
        if (candidate != null && (list.any { it.id == candidate } || st.stationId == candidate)) candidate
        else list.firstOrNull()?.id
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private fun currentBus(): OutputBus = c.effectiveBus()
    private fun phoneMode(): Boolean = currentBus() != OutputBus.WIFI
    fun setDiagnosticsOpen(open: Boolean) = c.setDiagnosticsOpen(open)

    /** Lo que suena ahora en un destino, para pasarlo al otro al cambiar. */
    private fun nowPlayingRequest(st: SpeakerState): PlayRequest? {
        val playing = st.phase is io.github.soundtouchradio.player.Phase.Playing || st.phase is io.github.soundtouchradio.player.Phase.Buffering
        if (!playing) return null
        stations.value.firstOrNull { it.id == st.stationId }?.let { return PlayRequest(it.id, it.name, it.url) }
        val url = st.resolved?.originalUrl ?: return null
        return PlayRequest(st.stationId, st.stationName ?: Txt.s(R.string.ui_radio_3), url)
    }

    /** Cambiar entre las tres salidas (MÓVIL, BT, WI-FI): si algo sonaba, pasa a la nueva salida si está lista. */
    fun selectBus(target: OutputBus, speakerId: String? = null) {
        val prevBus = currentBus()
        val before = speakerState.value
        val wasOn = poweredOn.value
        val req = nowPlayingRequest(before)
        if (prevBus == target && (speakerId == null || speakerId == activeSpeaker.value?.id)) return
        val wasLocal = prevBus != OutputBus.WIFI
        val toLocal = target != OutputBus.WIFI
        // Si salimos de un bus que estaba sonando hacia otro, paramos el anterior (salvo MÓVIL↔BT si BT conectado).
        if (req != null) {
            if (wasLocal && !toLocal) c.phone.stop()
            else if (!wasLocal && toLocal) activeController.value?.stopPlayback()
            else if (wasLocal && toLocal && target == OutputBus.BLUETOOTH) {
                c.phone.refreshOutput()
                // No dejar sonando por el altavoz del móvil cuando el usuario cambió explícitamente a BT sin dispositivo.
                if (!c.phone.state.value.btConnected) c.phone.stop()
            }
        }
        c.settings.update {
            it.copy(
                outputBus = target,
                playOnPhone = toLocal,
                activeSpeakerId = speakerId ?: it.activeSpeakerId,
            )
        }
        if (toLocal) {
            val s = settings.value
            c.phone.setBus(target, s.preferredBtAddress, s.preferredBtName)
            if (wasOn) c.setLocalPower(true)
        }
        c.syncWifiMonitoring()
        if (req != null) {
            when (target) {
                OutputBus.PHONE -> {
                    c.setLocalPower(true)
                    if (!wasLocal) viewModelScope.launch { kotlinx.coroutines.delay(250); c.phone.play(req) }
                }
                OutputBus.BLUETOOTH -> {
                    c.setLocalPower(true)
                    if (c.phone.state.value.btConnected) {
                        if (!wasLocal) viewModelScope.launch { kotlinx.coroutines.delay(250); c.phone.play(req) }
                    } else {
                        snack(Snack(Txt.s(R.string.ui_bt_sin_dispositivo)))
                    }
                }
                OutputBus.WIFI -> {
                    viewModelScope.launch {
                        kotlinx.coroutines.delay(300)
                        activeSpeaker.value?.let { c.controllerFor(it).play(req) }
                    }
                }
            }
        }
    }

    fun selectPhone() = selectBus(OutputBus.PHONE)

    fun selectBluetoothDevice(address: String, name: String) {
        c.settings.update { it.copy(preferredBtAddress = address, preferredBtName = name) }
        c.phone.setBus(OutputBus.BLUETOOTH, address, name)
        selectBus(OutputBus.BLUETOOTH)
    }

    /** Física mecánica (1.23.0): desactivar el dispositivo BT lo suelta sin mover el deslizador superior. */
    fun deactivateBluetooth() {
        c.settings.update { it.copy(preferredBtAddress = "", preferredBtName = "") }
        c.phone.stop()
        c.phone.setBus(currentBus(), "", "")
        snack(Snack(Txt.s(R.string.ui_bt_desactivado)))
    }

    fun refreshBluetoothOutput() {
        val s = settings.value
        val bus = currentBus()
        if (bus != OutputBus.WIFI) c.phone.setBus(bus, s.preferredBtAddress, s.preferredBtName)
        else c.phone.refreshOutput()
    }

    // --- Ecualizador de «Este móvil» (1.10.2) --------------------------------------------------

    val eqBands get() = c.phone.eqBands

    fun setEq(output: String, setting: io.github.soundtouchradio.player.EqSetting) {
        c.settings.update { it.copy(eq = it.eq + (output to setting)) }
        c.phone.applyEq()
    }

    val presets: StateFlow<List<Station?>> = combine(stations, settings) { st, s ->
        SettingsRepository.normalized(s.presets).map { id -> st.firstOrNull { it.id == id } }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, List(Seed.PRESET_COUNT) { null })

    private val _snacks = MutableSharedFlow<Snack>(extraBufferCapacity = 4)
    val snacks = _snacks.asSharedFlow()
    private fun snack(s: Snack) { _snacks.tryEmit(s) }

    // --- Temporizador de apagado ---------------------------------------------------------

    val sleep: StateFlow<io.github.soundtouchradio.player.SleepState?> = onPhone
        .flatMapLatest { if (it) c.phone.sleep else c.sleep.state }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            c.sleep.events.collect { msg ->
                snack(Snack(msg))
                activeController.value?.nudge()
            }
        }
    }

    fun startSleep(minutes: Int, fade: Boolean) {
        if (phoneMode()) return c.phone.startSleep(minutes, fade)
        val s = activeSpeaker.value ?: return snack(Snack(Txt.s(R.string.ui_primero_vincula_un_altavoz)))
        c.sleep.start(s, minutes, fade)
        io.github.soundtouchradio.SleepTimerService.start(getApplication())
    }

    fun cancelSleep() { if (phoneMode()) c.phone.cancelSleep(null) else c.sleep.cancel() }

    // --- Despertador (delegado a AlarmCoordinator en 1.24.0) --------------------------------

    private val alarmCoordinator = AlarmCoordinator(
        app = app,
        c = c,
        presets = { presets.value },
        stations = { stations.value },
        activeSpeaker = { activeSpeaker.value },
        settings = { settings.value },
        snack = ::snack,
    )

    fun saveAlarm(a: io.github.soundtouchradio.data.AlarmSettings, announce: Boolean = false) = alarmCoordinator.saveAlarm(a, announce)
    fun saveOnce(o: io.github.soundtouchradio.data.OnceAlarm, announce: Boolean = false) = alarmCoordinator.saveOnce(o, announce)
    fun testAlarm(once: Boolean = false) = alarmCoordinator.testAlarm(once)
    fun canScheduleExactAlarm(): Boolean = alarmCoordinator.canScheduleExactAlarm()

    // --- Buscar emisoras (delegado a DirectoryCoordinator en 1.24.0) ------------------------

    private val directoryCoordinator = DirectoryCoordinator(
        scope = viewModelScope,
        c = c,
        stations = { stations.value },
        playStation = ::play,
        snack = ::snack,
    )

    val search: StateFlow<SearchUi> get() = directoryCoordinator.search
    fun searchStations(q: io.github.soundtouchradio.directory.RbQuery) = directoryCoordinator.searchStations(q)
    fun directoryTrialId(s: io.github.soundtouchradio.directory.RbStation) = directoryCoordinator.directoryTrialId(s)
    fun tryDirectoryStation(s: io.github.soundtouchradio.directory.RbStation) = directoryCoordinator.tryDirectoryStation(s)
    fun saveDirectoryStation(s: io.github.soundtouchradio.directory.RbStation, presetSlot: Int?, playedUrl: String? = null) =
        directoryCoordinator.saveDirectoryStation(s, presetSlot, playedUrl)

    // --- Reproducción ---------------------------------------------------------------

    fun play(station: Station) {
        // Recordar siempre la última emisora sintonizada (si es una emisora guardada, no una prueba temporal del directorio).
        if (stations.value.any { it.id == station.id }) {
            c.settings.update { it.copy(lastStationId = station.id) }
        }
        when (currentBus()) {
            OutputBus.PHONE -> {
                c.setLocalPower(true)
                c.phone.play(PlayRequest(station.id, station.name, station.url))
            }
            OutputBus.BLUETOOTH -> {
                c.phone.refreshOutput()
                c.setLocalPower(true)
                if (!c.phone.state.value.btConnected) {
                    snack(Snack(Txt.s(R.string.ui_bt_conecta_primero)))
                    return
                }
                c.phone.play(PlayRequest(station.id, station.name, station.url))
            }
            OutputBus.WIFI -> {
                val ctrl = activeController.value ?: return snack(Snack(
                    Txt.s(R.string.ui_primero_vincula_un_altavoz),
                    actionLabel = Txt.s(R.string.ui_bus_movil),
                    action = { selectBus(OutputBus.PHONE); play(station) },
                ))
                ctrl.play(PlayRequest(station.id, station.name, station.url))
            }
        }
    }

    fun playPreset(slot: Int) { presets.value.getOrNull(slot)?.let(::play) }
    fun stop() { if (phoneMode()) c.phone.stop() else activeController.value?.stopPlayback() }
    fun pause() { if (phoneMode()) c.phone.pause() else activeController.value?.pause() }
    fun resume() { if (phoneMode()) c.phone.resume() else activeController.value?.resume() }

    /**
     * Botón fijo ▶❚❚ (1.21.0): nunca cambia de icono.
     * Si está sonando → pausa (o detiene si el altavoz no admite pausa).
     * Si está en pausa → continúa.
     * Si está detenido o en espera (arregla el bloqueo tras Stop) → vuelve a lanzar la emisora sintonizada.
     */
    fun togglePlayPause() {
        if (!poweredOn.value) return
        val st = speakerState.value
        val ph = st.phase
        when {
            ph is io.github.soundtouchradio.player.Phase.Playing -> {
                if (phoneMode() || st.pauseAvailable) pause() else stop()
            }
            ph is io.github.soundtouchradio.player.Phase.Paused -> resume()
            else -> {
                val id = tunedStationId.value
                val station = stations.value.firstOrNull { it.id == id }
                    ?: st.resolved?.originalUrl?.let { url -> Station(id = st.stationId ?: "last", name = st.stationName ?: Txt.s(R.string.ui_radio_3), url = url) }
                    ?: presets.value.firstOrNull { it != null }
                    ?: stations.value.firstOrNull()
                if (station != null) play(station)
            }
        }
    }
    fun setVolume(v: Int) { if (phoneMode()) c.phone.setVolume(v) else activeController.value?.setVolume(v) }
    fun stepVolume(delta: Int) { if (phoneMode()) c.phone.stepVolume(delta) else activeController.value?.stepVolume(delta * settings.value.volumeStep.coerceAtLeast(1)) }
    // --- Puente de redirección a https (1.9.5, experimental) ---------------------------------

    private val _bridgeTest = MutableStateFlow(false)
    val bridgeTestRunning: StateFlow<Boolean> = _bridgeTest

    /**
     * Prueba: ¿sigue el altavoz una redirección a https? Se le da una dirección http del móvil que solo redirige a
     * [httpsUrl]. Si el altavoz confirma que suena, se activa el puente para las emisoras que solo emiten por https.
     */
    fun testHttpsRedirect(httpsUrl: String) {
        val ctrl = activeController.value ?: return snack(Snack(Txt.s(R.string.ui_primero_vincula_un_altavoz)))
        val url = httpsUrl.trim()
        if (!url.startsWith("https://")) return snack(Snack(Txt.s(R.string.ui_bridge_need_https)))
        val bridgeUrl = c.redirect.urlFor(url) ?: return snack(Snack(Txt.s(R.string.ui_bridge_no_ip)))
        _bridgeTest.value = true
        viewModelScope.launch {
            ctrl.play(PlayRequest("bridge-test", Txt.s(R.string.ui_bridge_test_name), bridgeUrl)).join()
            val ok = ctrl.state.value.phase is io.github.soundtouchradio.player.Phase.Playing
            // Si falla, no se desactiva: puede haber fallado la emisora de prueba. Queda como estaba.
            if (ok) c.settings.update { it.copy(httpsBridge = true) }
            _bridgeTest.value = false
            snack(Snack(if (ok) Txt.s(R.string.ui_bridge_ok) else Txt.s(R.string.ui_bridge_fail)))
        }
    }

    fun setHttpsBridge(on: Boolean?) {
        c.settings.update { it.copy(httpsBridge = on) }
        if (on == false) c.redirect.stop()
    }

    fun markMediaNotifAsked() = c.settings.update { it.copy(mediaNotifAsked = true) }
    fun setVolumeStep(step: Int) = c.settings.update { it.copy(volumeStep = step.coerceIn(1, 10)) }

    /**
     * Botones físicos de volumen con la app abierta (1.8.0): mueven un punto el altavoz si está encendido y responde.
     * Devuelve false para que Android haga lo de siempre (volumen del móvil) si no hay altavoz que controlar.
     */
    fun hardwareVolume(delta: Int): Boolean {
        if (phoneMode()) return false   // «Este móvil»: los botones hacen lo de siempre (volumen multimedia)
        val c = activeController.value ?: return false
        val st = c.state.value
        if (!st.reachable || st.volume == null || st.speakerOn != true) return false
        c.stepVolume(delta * settings.value.volumeStep.coerceAtLeast(1))
        return true
    }
    fun toggleMute() { if (phoneMode()) c.phone.toggleMute() else activeController.value?.toggleMute() }
    /** Encender/apagar en las tres salidas (1.21.0): local en MÓVIL/BT, real confirmado en WI-FI. */
    fun setPower(on: Boolean) {
        if (phoneMode()) {
            if (on) {
                c.setLocalPower(true)
                c.phone.refreshOutput()
                c.phone.refreshVolume()
            } else {
                c.phone.stop()
                c.setLocalPower(false)
            }
            return
        }
        val ctrl = activeController.value ?: return snack(Snack(Txt.s(R.string.ui_primero_vincula_un_altavoz)))
        val name = activeSpeaker.value?.name ?: Txt.s(R.string.ui_el_altavoz)
        viewModelScope.launch {
            when (ctrl.setPower(on)) {
                io.github.soundtouchradio.player.PowerResult.DONE, io.github.soundtouchradio.player.PowerResult.ALREADY ->
                    snack(Snack(if (on) "$name encendido." else Txt.s(R.string.ui_en_reposo_2, name)))
                io.github.soundtouchradio.player.PowerResult.NO_CONFIRMATION ->
                    snack(Snack(Txt.s(R.string.ui_no_confirmo_el_cambio_en, name)))
                io.github.soundtouchradio.player.PowerResult.UNREACHABLE ->
                    snack(Snack(Txt.s(R.string.ui_no_se_encuentra_en_la, name)))
            }
        }
    }

    /** «Probar versión http» desde el panel de error: cambia la emisora si la variante responde con audio. */
    fun tryHttpVariant(stationId: String?) {
        val st = stations.value.firstOrNull { it.id == stationId } ?: return
        val http = UrlRules.httpVariant(st.url) ?: return
        viewModelScope.launch {
            val p = c.probe.probe(http)
            if (p.reachable && (p.looksLikeAudio || UrlRules.playlistKind(p.finalUrl, p.contentType) != null)) {
                val updated = st.copy(url = http)
                c.stations.upsert(updated)
                snack(Snack(Txt.s(R.string.ui_guardada_la_version_http_de, st.name)))
                play(updated)
            } else {
                snack(Snack(Txt.s(R.string.ui_version_http_de_no_responde, st.name, p.error ?: p.contentType ?: Txt.s(R.string.ui_sin_audio))))
            }
        }
    }

    fun clearFailure() { if (phoneMode()) c.phone.stop() else activeController.value?.clearFailure() }

    // --- Emisoras y presets -----------------------------------------------------------

    /**
     * Guardar (1.9.6): una dirección https se guarda en la forma que suena. Si su versión http responde, se guarda
     * esa (el altavoz la reproduce, redirija o no a https). Si no, se guarda la https y el puente la arranca al reproducir.
     */
    fun saveStation(s: Station) {
        c.stations.upsert(s)
        val http = UrlRules.httpVariant(s.url) ?: return
        viewModelScope.launch {
            val p = runCatching { c.probe.probe(http) }.getOrNull() ?: return@launch
            if (p.reachable && (p.looksLikeAudio || UrlRules.playlistKind(p.finalUrl, p.contentType) != null)) {
                c.stations.stations.value.firstOrNull { it.id == s.id }?.let { c.stations.upsert(it.copy(url = http)) }
                snack(Snack(Txt.s(R.string.ui_guardada_version_http, s.name)))
            }
        }
    }

    /** Activa el puente y vuelve a intentar la emisora que acaba de fallar. */
    fun enableBridgeAndRetry(stationId: String?) {
        c.settings.update { it.copy(httpsBridge = if (it.httpsBridge == false) null else it.httpsBridge) }
        stations.value.firstOrNull { it.id == stationId }?.let(::play)
    }

    fun deleteStation(id: String) {
        val presetSlots = SettingsRepository.normalized(settings.value.presets).withIndex().filter { it.value == id }.map { it.index }
        val removed = c.stations.delete(id) ?: return
        c.settings.clearPresetsFor(id)
        // Si un despertador usaba esta emisora, pasa a la primera tecla con emisora (1.10.2) y se avisa.
        val fallback = presets.value.firstOrNull { it != null && it.id != id }?.id ?: stations.value.firstOrNull { it.id != id }?.id
        val st = settings.value
        if (st.alarm.stationId == id || st.once.stationId == id) {
            c.settings.update { s -> s.copy(
                alarm = if (s.alarm.stationId == id) s.alarm.copy(stationId = fallback) else s.alarm,
                once = if (s.once.stationId == id) s.once.copy(stationId = fallback) else s.once) }
            val name = stations.value.firstOrNull { it.id == fallback }?.name
            if (name != null) snack(Snack(Txt.s(R.string.ui_despertador_pasa_a, name)))
        }
        snack(Snack(Txt.s(R.string.ui_borrada, removed.second.name), Txt.s(R.string.ui_deshacer)) {
            c.stations.restore(removed.first, removed.second)
            presetSlots.forEach { c.settings.assignPreset(it, id) }
        })
    }

    fun moveStation(id: String, delta: Int) = c.stations.move(id, delta)
    fun assignPreset(slot: Int, stationId: String?) = c.settings.assignPreset(slot, stationId)

    fun restoreSeedStations() {
        val n = c.stations.importAll(Seed.stations)
        snack(Snack(if (n == 0) Txt.s(R.string.ui_las_emisoras_precargadas_ya_estan) else Txt.s(R.string.ui_restauradas_emisoras_precargadas, n)))
    }

    suspend fun probe(url: String): ProbeResult = c.probe.probe(url)

    fun importText(text: String) {
        when (val r = StationCodec.import(text)) {
            is StationCodec.ImportResult.Error -> snack(Snack(r.message))
            is StationCodec.ImportResult.Ok -> {
                val added = c.stations.importAll(r.stations)
                val dup = r.stations.size - added
                snack(Snack(buildString {
                    append(Txt.s(R.string.ui_importadas_emisoras, added))
                    if (dup > 0) append(Txt.s(R.string.ui_ya_existian, dup))
                    if (r.skipped > 0) append(Txt.s(R.string.ui_url_no_validas, r.skipped))
                    append('.')
                }))
            }
        }
    }

    fun exportJson(): String = StationCodec.toJson(stations.value)
    fun exportM3u(): String = StationCodec.toM3u(stations.value)
    fun notify(message: String) = snack(Snack(message))

    // --- Altavoces: descubrir y vincular -------------------------------------------

    private val _discovery = MutableStateFlow(DiscoveryUi())
    val discovery: StateFlow<DiscoveryUi> = _discovery
    private var scanJob: Job? = null

    fun scan() {
        scanJob?.cancel()
        _discovery.value = DiscoveryUi(scanning = true)
        scanJob = viewModelScope.launch {
            try {
                c.discovery.discover().collect { cand ->
                    _discovery.update { d ->
                        if (d.candidates.any { it.host == cand.host }) d else d.copy(candidates = d.candidates + cand)
                    }
                }
            } finally {
                _discovery.update { it.copy(scanning = false, scannedOnce = true) }
            }
        }
    }

    private val _link = MutableStateFlow<LinkReport?>(null)
    val link: StateFlow<LinkReport?> = _link
    private var linkJob: Job? = null

    fun checkCandidate(cand: Candidate) {
        linkJob?.cancel()
        linkJob = viewModelScope.launch { c.linker.check(cand) { _link.value = it } }
    }

    fun checkManualIp(input: String): String? {
        val ip = input.trim()
        val ok = Regex("""^(\d{1,3})(\.\d{1,3}){3}$""").matches(ip) && ip.split('.').all { it.toInt() in 0..255 }
        if (!ok) return Txt.s(R.string.ui_escribe_una_ip_como_192)
        checkCandidate(Candidate(ip, FoundVia.MANUAL))
        return null
    }

    fun useLinked(manual: Boolean) {
        val r = _link.value ?: return
        val rec = r.toRecord(manual, System.currentTimeMillis()) ?: return
        if (phoneMode()) c.phone.stop()
        c.speakers.remember(rec)
        c.settings.update { it.copy(activeSpeakerId = rec.id, outputBus = OutputBus.WIFI, playOnPhone = false) }
        c.syncWifiMonitoring()
        snack(Snack(Txt.s(R.string.ui_vinculado, rec.name)))
        _link.value = null
    }

    fun resetLink() { linkJob?.cancel(); _link.value = null }
    /** Renombra el altavoz en el propio dispositivo (API oficial /name) y en la app. Devuelve error o null. */
    fun renameSpeaker(id: String, newName: String, onDone: (String?) -> Unit) {
        io.github.soundtouchradio.soundtouch.SoundTouchXml.validateName(newName)?.let { return onDone(it) }
        val sp = speakers.value.firstOrNull { it.id == id } ?: return onDone(Txt.s(R.string.ui_altavoz_no_encontrado))
        viewModelScope.launch {
            val r = runCatching { io.github.soundtouchradio.soundtouch.SoundTouchApi.forHost(sp.host, c.lan, c.log).setName(newName.trim()) }
            if (r.isFailure) return@launch onDone(Txt.s(R.string.ui_el_altavoz_no_acepto_el, r.exceptionOrNull()?.message))
            val info = c.controllerFor(sp).reloadInfo()
            c.speakers.remember(sp.copy(name = info?.name ?: newName.trim()))
            snack(Snack(Txt.s(R.string.ui_ahora_se_llama, info?.name ?: newName.trim())))
            onDone(null)
        }
    }

    fun selectSpeaker(id: String) = selectBus(OutputBus.WIFI, speakerId = id)

    fun forgetSpeaker(id: String) {
        c.speakers.forget(id)
        if (settings.value.activeSpeakerId == id) c.settings.update { it.copy(activeSpeakerId = null) }
    }

    // --- Configurar la Wi-Fi del altavoz (delegado a WifiSetupCoordinator en 1.24.0) --------

    private val wifiCoordinator = WifiSetupCoordinator(
        scope = viewModelScope,
        c = c,
        onLinkReport = { _link.value = it },
        useLinked = ::useLinked,
        renameSpeaker = ::renameSpeaker,
        snack = ::snack,
    )

    val wifi: StateFlow<WifiSetupUi> get() = wifiCoordinator.wifi
    val wifiInAppConnect: Boolean get() = wifiCoordinator.inAppConnect
    fun wifiPermissionDenied() = wifiCoordinator.permissionDenied()
    fun wifiReset() = wifiCoordinator.reset()
    fun wifiConnect() = wifiCoordinator.connect()
    fun wifiWatch() = wifiCoordinator.watch()
    fun wifiAutoDetect() = wifiCoordinator.autoDetect()
    fun wifiMergePhoneNetworks() = wifiCoordinator.mergePhoneNetworks()
    fun wifiRefreshNetworks() = wifiCoordinator.refreshNetworks()
    fun wifiBackToChoose() = wifiCoordinator.backToChoose()
    fun wifiSend(ssid: String, password: String) = wifiCoordinator.send(ssid, password)
    fun wifiUseSpeaker(name: String?) = wifiCoordinator.useSpeaker(name)

    // --- Ajustes -------------------------------------------------------------------

    fun setDynamicColor(v: Boolean) = c.settings.update { it.copy(dynamicColor = v) }
    fun setMultiroom(v: Boolean) = c.settings.update { it.copy(multiroomExperimental = v) }

    // --- Multiroom (experimental) -------------------------------------------------------

    private val _zone = MutableStateFlow<Zone?>(null)
    val zone: StateFlow<Zone?> = _zone

    fun refreshZone() {
        val s = activeSpeaker.value ?: return
        viewModelScope.launch {
            _zone.value = runCatching { io.github.soundtouchradio.soundtouch.SoundTouchApi.forHost(s.host, c.lan, c.log).zone() }.getOrNull()
        }
    }

    fun createZone(memberIds: List<String>) {
        val master = activeSpeaker.value ?: return
        val masterMac = master.mac ?: return snack(Snack(Txt.s(R.string.ui_falta_la_mac_del_altavoz)))
        val members = speakers.value.filter { it.id in memberIds && it.mac != null }
        if (members.isEmpty()) return
        viewModelScope.launch {
            val api = io.github.soundtouchradio.soundtouch.SoundTouchApi.forHost(master.host, c.lan, c.log)
            runCatching {
                api.setZone(masterMac, master.host, listOf(ZoneMember(master.host, masterMac)) + members.map { ZoneMember(it.host, it.mac!!) })
            }.onSuccess { snack(Snack(Txt.s(R.string.ui_grupo_creado_comprueba_que_los))) }
                .onFailure { snack(Snack(Txt.s(R.string.ui_no_se_pudo_crear_el, it.message))) }
            refreshZone()
        }
    }

    fun dissolveZone() {
        val master = activeSpeaker.value ?: return
        val z = _zone.value ?: return
        val masterMac = z.masterMac ?: return
        viewModelScope.launch {
            val slaves = z.members.filter { it.macAddress != masterMac }
            runCatching { io.github.soundtouchradio.soundtouch.SoundTouchApi.forHost(master.host, c.lan, c.log).removeZoneSlaves(masterMac, slaves) }
                .onSuccess { snack(Snack(Txt.s(R.string.ui_grupo_deshecho))) }
                .onFailure { snack(Snack(Txt.s(R.string.ui_no_se_pudo_deshacer_el, it.message))) }
            refreshZone()
        }
    }

    // --- Banco de pruebas de formatos ---------------------------------------------------

    private val _bench = MutableStateFlow(BenchUi())
    val bench: StateFlow<BenchUi> = _bench
    private var benchJob: Job? = null

    fun runBench(text: String) {
        val ctrl = activeController.value ?: return snack(Snack(Txt.s(R.string.ui_primero_vincula_un_altavoz)))
        val urls = text.lines().map { it.trim() }.filter { UrlRules.validate(it) is UrlRules.Validation.Ok }
        if (urls.isEmpty()) return snack(Snack(Txt.s(R.string.ui_pega_una_url_http_s)))
        benchJob?.cancel()
        benchJob = viewModelScope.launch {
            _bench.value = BenchUi(running = true, total = urls.size)
            for ((i, url) in urls.withIndex()) {
                _bench.update { it.copy(current = i + 1) }
                val t0 = System.currentTimeMillis()
                ctrl.play(PlayRequest(null, "Prueba ${i + 1}", url)).join()
                val st = ctrl.state.value
                val ok = st.phase is Phase.Playing
                val result = if (ok) Txt.s(R.string.ui_suena) else (st.phase as? Phase.Failed)?.let { Copy.cause(it.cause).title } ?: Copy.phaseLine(st.phase)
                _bench.update { it.copy(rows = it.rows + BenchRow(url, result, st.resolved?.mime, (System.currentTimeMillis() - t0) / 1000.0, ok)) }
                if (ok) kotlinx.coroutines.delay(4_000) // escuchar unos segundos
            }
            ctrl.stopPlayback()
            _bench.update { it.copy(running = false) }
        }
    }

    fun cancelBench() { benchJob?.cancel(); _bench.update { it.copy(running = false) } }

    fun benchMarkdown(): String = buildString {
        val sp = activeSpeaker.value
        append(Txt.s(R.string.ui_url_resultado_mime_tiempo_s))
        for (r in _bench.value.rows) append("| ${r.url} | ${r.result} | ${r.mime ?: "?"} | ${"%.1f".format(r.seconds)} |\n")
        append("\nAltavoz: ${sp?.type ?: "?"} · firmware ${sp?.firmware ?: "?"}\n")
    }
}
