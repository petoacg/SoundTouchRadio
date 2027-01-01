package io.github.soundtouchradio.player

import android.content.ComponentName
import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import io.github.soundtouchradio.App
import io.github.soundtouchradio.data.OutputBus
import io.github.soundtouchradio.discovery.BluetoothAudio
import io.github.soundtouchradio.playlist.ResolveException
import io.github.soundtouchradio.playlist.StreamProbe
import io.github.soundtouchradio.ui.Txt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * «Este móvil» (1.10.0): la radio suena en el teléfono y Android la saca por la salida activa (altavoz del móvil,
 * auriculares o un altavoz Bluetooth). Publica el mismo [SpeakerState] que el SoundTouch, así el panel, los presets y
 * la luz piloto funcionan igual: «Sonando» solo cuando el reproductor confirma que está sonando.
 * Media3 (ExoPlayer) reproduce MP3, AAC, https y HLS; pausa al desconectarse la salida y respeta llamadas y avisos.
 */
@OptIn(UnstableApi::class)
class PhonePlayer(
    private val context: Context,
    private val probe: StreamProbe,
    private val scope: CoroutineScope,
    /** Ajuste de sonido guardado para una salida (1.10.2). */
    private val eqFor: (output: String) -> EqSetting = { EqSetting() },
    private val isForeground: () -> Boolean = { true },
) {
    /** Bandas que ofrece el ecualizador del móvil: centros en Hz y rango en mB. null si el móvil no lo ofrece. */
    data class EqBands(val centersHz: List<Int>, val minMb: Int, val maxMb: Int)
    private val _eqBands = MutableStateFlow<EqBands?>(null)
    val eqBands: StateFlow<EqBands?> = _eqBands
    private var eq: android.media.audiofx.Equalizer? = null
    private var eqSession = C.AUDIO_SESSION_ID_UNSET
    private val app = context.applicationContext
    private val audio = app.getSystemService(AudioManager::class.java)
    private val _state = MutableStateFlow(SpeakerState(pauseAvailable = true))
    val state: StateFlow<SpeakerState> = _state
    private val _sleep = MutableStateFlow<SleepState?>(null)
    val sleep: StateFlow<SleepState?> = _sleep
    private var playJob: Job? = null
    private var sleepJob: Job? = null
    private var controller: com.google.common.util.concurrent.ListenableFuture<MediaController>? = null
    private var bus: OutputBus = OutputBus.PHONE
    private var preferredBtAddress: String? = null
    private var preferredBtName: String? = null
    private var preferredDevice: AudioDeviceInfo? = null
    // Física mecánica (1.23.0): MUTE y Play/Pausa/Stop jamás mueven el tirador del volumen.
    private var mutedLocal: Boolean = false
    private var sleepFadeGain: Float = 1f
    private val busVolume = mutableMapOf<OutputBus, Int>()
    private var lastStreamRaw: Int? = null
    private var routeTransitionUntilMs: Long = 0L

    private fun applyPlayerGain() {
        if (playerInitialized) player.volume = if (mutedLocal) 0f else sleepFadeGain
    }

    private fun markRouteTransition(ms: Long = 1_800L) {
        routeTransitionUntilMs = System.currentTimeMillis() + ms
    }

    private fun syncStreamToBusVolume() {
        val target = busVolume[bus] ?: return
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val raw = Math.round(target.coerceIn(0, 100) * max / 100f)
        runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, raw, 0) }
        lastStreamRaw = raw
    }
    private var playerInitialized = false

    val player: ExoPlayer by lazy {
        playerInitialized = true
        // Sigue redirecciones de http a https (por defecto Media3 no lo hace): emisoras como Radio alHara (1.10.1).
        val http = androidx.media3.datasource.DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setUserAgent(io.github.soundtouchradio.soundtouch.Http.USER_AGENT)
        ExoPlayer.Builder(app)
            .setMediaSourceFactory(androidx.media3.exoplayer.source.DefaultMediaSourceFactory(androidx.media3.datasource.DefaultDataSource.Factory(app, http)))
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            setHandleAudioBecomingNoisy(true)          // se desconectan los Edifier o los auriculares → pausa
            runCatching { setPreferredAudioDevice(preferredDevice) }
            addListener(object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) { sync(); attachEq() }
                override fun onPlayerError(error: PlaybackException) {
                    _state.update { it.copy(phase = Phase.Failed(FailureCause.PHONE_PLAYBACK, it.stationName, reason(error))) }
                }
            })
        }
    }

    init {
        audio.registerAudioDeviceCallback(object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>?) = refreshOutput()
            override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>?) = refreshOutput()
        }, null)
        refreshOutput()
        // También en reposo (1.13.0): el móvil siempre tiene un volumen, y el panel lo muestra aunque no haya emisora.
        refreshVolume()
        // Volumen multimedia del móvil (0–100 para el panel) y datos móviles: solo en primer plano o con audio activo.
        scope.launch {
            while (true) {
                val ph = _state.value.phase
                val active = ph is Phase.Playing || ph is Phase.Buffering || ph is Phase.Paused
                if (isForeground() || active) refreshVolume()
                delay(1_000)
            }
        }
    }

    fun setBus(newBus: OutputBus, btAddress: String? = preferredBtAddress, btName: String? = preferredBtName) {
        if (newBus == OutputBus.WIFI) return
        val busChanged = bus != newBus
        bus = newBus; preferredBtAddress = btAddress; preferredBtName = btName
        if (busChanged) markRouteTransition()
        refreshOutput()
        busVolume[bus]?.let { v -> _state.update { it.copy(volume = v, muted = mutedLocal) } }
    }

    fun play(req: PlayRequest) {
        playJob?.cancel()
        playJob = scope.launch {
            refreshOutput()
            _state.update { it.copy(stationId = req.stationId, stationName = req.name, phase = Phase.Resolving(req.name), resolved = null) }
            // Listas .pls/.m3u y redirecciones se resuelven como para el altavoz; el móvil sí abre https y HLS.
            val resolved = try { probe.resolve(req.url) } catch (e: ResolveException) {
                _state.update { it.copy(phase = Phase.Failed(FailureCause.RESOLVE_FAILED, req.name, e.message)) }; return@launch
            }
            _state.update { it.copy(resolved = resolved, phase = Phase.Buffering(req.name)) }
            ensureService()
            // El móvil abre https sin problema: se usa directamente la dirección final que encontró la comprobación.
            val url = resolved.probe?.takeIf { it.reachable }?.finalUrl ?: resolved.streamUrl
            _state.update { it.copy(phoneUrl = url) }
            val artist = if (bus == OutputBus.BLUETOOTH) (_state.value.btDeviceName ?: Txt.s(io.github.soundtouchradio.R.string.ui_bus_bt)) else (_state.value.phoneOutput ?: Txt.s(io.github.soundtouchradio.R.string.ui_este_movil))
            val artworkPng = withContext(Dispatchers.Default) {
                java.io.ByteArrayOutputStream().also { out ->
                    PanelArt.render(app, onAir = true, volume = _state.value.volume).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                }.toByteArray()
            }
            runCatching { player.setPreferredAudioDevice(preferredDevice) }
            player.setMediaItem(MediaItem.Builder().setUri(url)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(req.name).setArtist(artist)
                    // Carátula del frontal (1.16.0) para el reproductor de la persiana y la pantalla de bloqueo.
                    .setArtworkData(artworkPng, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                    .build()).build())
            markRouteTransition()
            applyPlayerGain()
            player.prepare()
            player.play()
            if (bus == OutputBus.PHONE) {
                delay(220)
                syncStreamToBusVolume()
            }
            refreshVolume()
        }
    }

    fun pause() { markRouteTransition(); if (playerInitialized) player.pause() }
    fun resume() {
        if (!playerInitialized) return
        markRouteTransition()
        runCatching { player.setPreferredAudioDevice(preferredDevice) }
        applyPlayerGain()
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        player.play()
        if (bus == OutputBus.PHONE) scope.launch { delay(220); syncStreamToBusVolume() }
    }
    fun stop() {
        markRouteTransition()
        playJob?.cancel(); if (playerInitialized) { player.stop(); player.clearMediaItems() }
        _state.update { it.copy(phase = Phase.Stopped) }
        cancelSleep(null)
    }

    /** Volumen multimedia del móvil, 0–100 (el móvil tiene sus propios pasos: normalmente 15 o 25). */
    fun setVolume(v: Int) {
        val clamped = v.coerceIn(0, 100)
        busVolume[bus] = clamped
        val playingNow = playerInitialized && player.isPlaying
        val idlePhoneWithBt = bus == OutputBus.PHONE && _state.value.btConnected && !playingNow
        if (!idlePhoneWithBt) {
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val raw = Math.round(clamped * max / 100f)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, raw, 0)
            lastStreamRaw = raw
        }
        _state.update { it.copy(volume = clamped, muted = mutedLocal, volumePending = false) }
    }
    fun stepVolume(delta: Int) {
        val cur = busVolume[bus] ?: _state.value.volume ?: 50
        val step = if (delta > 0) 4 else -4
        setVolume(cur + step)
    }
    fun toggleMute() {
        mutedLocal = !mutedLocal
        applyPlayerGain()
        _state.update { it.copy(muted = mutedLocal) }
    }

    // --- Temporizador en el móvil ------------------------------------------------------------

    fun startSleep(minutes: Int, fade: Boolean) {
        sleepJob?.cancel()
        val s = SleepState(System.currentTimeMillis() + minutes * 60_000L, minutes, fade, "phone", Txt.s(io.github.soundtouchradio.R.string.ui_este_movil))
        _sleep.value = s
        sleepJob = scope.launch {
            delay((s.endsAtMillis - System.currentTimeMillis() - 60_000).coerceAtLeast(0))
            _sleep.update { it?.copy(finishing = true) }
            if (fade && playerInitialized) for (i in 30 downTo 0) { sleepFadeGain = i / 30f; applyPlayerGain(); delay(2_000) } else delay(60_000)
            if (playerInitialized) { player.pause(); sleepFadeGain = 1f; applyPlayerGain() }
            _sleep.value = null
        }
    }
    fun cancelSleep(@Suppress("UNUSED_PARAMETER") message: String?) { sleepJob?.cancel(); sleepFadeGain = 1f; applyPlayerGain(); _sleep.value = null }

    /** Motivo del fallo en palabras, con el código técnico entre paréntesis para «Copiar informe» (1.10.1). */
    private fun reason(e: PlaybackException): String {
        val id = when (e.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> io.github.soundtouchradio.R.string.ui_motivo_sin_internet
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> io.github.soundtouchradio.R.string.ui_motivo_servidor_rechaza
            PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED -> io.github.soundtouchradio.R.string.ui_motivo_redireccion
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED, PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, PlaybackException.ERROR_CODE_DECODER_INIT_FAILED -> io.github.soundtouchradio.R.string.ui_motivo_formato
            else -> io.github.soundtouchradio.R.string.ui_motivo_otro
        }
        val http = (e.cause as? androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)?.responseCode
        return Txt.s(id) + " (" + e.errorCodeName + (http?.let { ", HTTP $it" } ?: "") + ")"
    }

    // --- Estado ----------------------------------------------------------------------------

    private fun sync() {
        val name = _state.value.stationName ?: return
        val p = player
        _state.update {
            it.copy(phase = when {
                it.phase is Phase.Failed && p.playerError != null -> it.phase
                p.isPlaying -> Phase.Playing(name)
                p.playbackState == Player.STATE_BUFFERING -> Phase.Buffering(name)
                p.playbackState == Player.STATE_READY && !p.playWhenReady -> Phase.Paused(name)
                p.playbackState == Player.STATE_IDLE || p.playbackState == Player.STATE_ENDED -> if (it.phase is Phase.Resolving) it.phase else Phase.Stopped
                else -> it.phase
            }, reachable = true, pauseAvailable = true)
        }
    }

    fun refreshVolume() {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val sysMuted = audio.isStreamMute(AudioManager.STREAM_MUSIC)
        val cm = app.getSystemService(ConnectivityManager::class.java)
        val cell = cm?.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val pct = Math.round(cur * 100f / max)
        val playingNow = playerInitialized && player.isPlaying
        val idlePhoneWithBt = bus == OutputBus.PHONE && _state.value.btConnected && !playingNow
        val inTransition = System.currentTimeMillis() < routeTransitionUntilMs

        val resolvedVol = when {
            busVolume[bus] == null -> {
                if (!sysMuted) {
                    busVolume[bus] = pct
                    lastStreamRaw = cur
                    pct
                } else {
                    _state.value.volume ?: 50
                }
            }
            !inTransition && !idlePhoneWithBt && !sysMuted && lastStreamRaw != cur -> {
                busVolume[bus] = pct
                lastStreamRaw = cur
                pct
            }
            else -> busVolume[bus]!!
        }
        _state.update { it.copy(volume = resolvedVol, muted = mutedLocal || sysMuted, volumePending = false, phoneOnCellular = cell) }
    }

    /** Actualiza las salidas disponibles y dirige ExoPlayer al dispositivo del bus elegido (MÓVIL o BT). */
    fun refreshOutput() {
        val outs = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val btDevices = outs.filter { BluetoothAudio.isBtAudioOutputType(it.type) }
        val explicitlyDeselected = preferredBtAddress == ""
        val chosenBt = if (explicitlyDeselected) null else (
            btDevices.firstOrNull { !preferredBtAddress.isNullOrBlank() && BluetoothAudio.deviceAddress(it).equals(preferredBtAddress, ignoreCase = true) }
                ?: btDevices.firstOrNull { !preferredBtName.isNullOrBlank() && it.productName?.toString().equals(preferredBtName, ignoreCase = true) }
                ?: btDevices.firstOrNull()
        )
        val wired = outs.firstOrNull { BluetoothAudio.isWiredOutputType(it.type) }
        val builtin = outs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        val btName = chosenBt?.let { it.productName?.toString()?.takeIf { n -> n.isNotBlank() } ?: Txt.s(io.github.soundtouchradio.R.string.ui_salida_bluetooth) }
        val model = io.github.soundtouchradio.ui.components.phoneModelName(app)
        val phoneName = if (wired != null) "$model · ${Txt.s(io.github.soundtouchradio.R.string.ui_salida_cable_sufijo)}" else model
        val targetDevice = if (bus == OutputBus.BLUETOOTH) chosenBt else (wired ?: builtin)
        val outName = if (bus == OutputBus.BLUETOOTH) btName?.let(EqPlan::prettyName) else EqPlan.prettyName(phoneName)
        val outKey = if (bus == OutputBus.BLUETOOTH) btName else phoneName
        val changed = preferredDevice?.id != targetDevice?.id
        preferredDevice = targetDevice
        if (playerInitialized && changed) {
            runCatching { player.setPreferredAudioDevice(targetDevice) }
            if (player.isPlaying) {
                runCatching {
                    player.pause()
                    player.setPreferredAudioDevice(targetDevice)
                    player.play()
                }
            }
        }
        _state.update { it.copy(phoneOutput = outName, phoneOutputKey = outKey, btConnected = chosenBt != null, btDeviceName = btName?.let(EqPlan::prettyName)) }
        applyEq()
    }

    // --- Ecualizador (1.10.2) ----------------------------------------------------------------

    /** Engancha el ecualizador de Android a la sesión de audio del reproductor (cuando ya existe). */
    private fun attachEq() {
        if (!playerInitialized) return
        val session = player.audioSessionId
        if (session == C.AUDIO_SESSION_ID_UNSET || session == eqSession) return
        runCatching { eq?.release() }
        eq = runCatching { android.media.audiofx.Equalizer(0, session).apply { enabled = true } }.getOrNull()
        eqSession = session
        eq?.let { e ->
            val (min, max) = e.bandLevelRange.let { it[0].toInt() to it[1].toInt() }
            _eqBands.value = EqBands((0 until e.numberOfBands).map { e.getCenterFreq(it.toShort()) / 1000 }, min, max)
        }
        applyEq()
    }

    /** Aplica el ajuste guardado para la salida actual. */
    fun applyEq() {
        val e = eq ?: return
        val bands = _eqBands.value ?: return
        val setting = eqFor(_state.value.phoneOutputKey ?: return)
        EqPlan.levels(setting, bands.centersHz, bands.minMb, bands.maxMb).forEachIndexed { i, mb ->
            runCatching { e.setBandLevel(i.toShort(), mb.toShort()) }
        }
    }

    /** Conecta el servicio multimedia: notificación, pantalla de bloqueo y reproducción en segundo plano. */
    private fun ensureService() {
        if (controller != null) return
        controller = MediaController.Builder(app, SessionToken(app, ComponentName(app, PhonePlaybackService::class.java))).buildAsync()
    }
}

/** Servicio multimedia de «Este móvil»: Media3 gestiona la notificación y el primer plano mientras suena. */
@OptIn(UnstableApi::class)
class PhonePlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    override fun onCreate() {
        super.onCreate()
        val player = (application as App).container.phone.player
        session = MediaSession.Builder(this, player)
            .setSessionActivity(android.app.PendingIntent.getActivity(this, 60,
                android.content.Intent(this, io.github.soundtouchradio.ui.MainActivity::class.java), android.app.PendingIntent.FLAG_IMMUTABLE))
            .build()
    }
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session
    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        // Cerrar la app desde «recientes» con la radio en pausa: se libera todo. Si suena, sigue.
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }
    override fun onDestroy() { session?.run { release() }; session = null; super.onDestroy() }
}
