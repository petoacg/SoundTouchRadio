package io.github.soundtouchradio.ui

import android.net.Network
import io.github.soundtouchradio.AppContainer
import io.github.soundtouchradio.R
import io.github.soundtouchradio.discovery.Candidate
import io.github.soundtouchradio.discovery.FoundVia
import io.github.soundtouchradio.discovery.LinkReport
import io.github.soundtouchradio.discovery.LinkStep
import io.github.soundtouchradio.discovery.StepState
import io.github.soundtouchradio.discovery.pollUntil
import io.github.soundtouchradio.soundtouch.DeviceInfo
import io.github.soundtouchradio.soundtouch.SendOutcome
import io.github.soundtouchradio.soundtouch.SoundTouchApi
import io.github.soundtouchradio.soundtouch.SoundTouchException
import io.github.soundtouchradio.soundtouch.SpeakerSetupApi
import io.github.soundtouchradio.soundtouch.WifiNetwork
import io.github.soundtouchradio.soundtouch.WifiSetupXml
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** WATCHING: el usuario está en el panel de Wi-Fi de Android y la app espera, comprobando cada 2 s, a que el móvil entre en la red del altavoz. */
enum class WifiStage { INTRO, WATCHING, CONNECTING, CHOOSE, SENDING, WAITING, FINDING, DONE, FAILED }

data class WifiSetupUi(
    val stage: WifiStage = WifiStage.INTRO,
    val steps: List<LinkStep> = WifiSetupSteps.initial(),
    val deviceInfo: DeviceInfo? = null,
    val networks: List<WifiNetwork> = emptyList(),
    val surveyFailed: Boolean = false,
    /** El altavoz devolvió su propia lista de redes: lo que no está en ella, no lo ve (1.9.3). */
    val speakerSurveyOk: Boolean = false,
    val chosenSsid: String? = null,
    val secondsLeft: Int = 0,
    val report: LinkReport? = null,
    /** Fallo por permiso «Dispositivos cercanos» denegado: la UI ofrece abrir los ajustes de la app. */
    val permissionDenied: Boolean = false,
    /** Segundos que lleva esperando a la red del altavoz (etapa WATCHING). */
    val watchedSeconds: Int = 0,
    /** Escaneando redes (altavoz + móvil) tras «Actualizar». */
    val refreshing: Boolean = false,
    /** Paso 5 falló y el altavoz sigue en su propia red: se puede corregir y volver a enviar. */
    val stillInSetup: Boolean = false,
)

object WifiSetupSteps {
    fun initial() = listOf(
        LinkStep(Txt.s(R.string.ui_modo_configuracion)),
        LinkStep(Txt.s(R.string.ui_conectar_con_el_altavoz)),
        LinkStep(Txt.s(R.string.ui_tu_red_wi_fi)),
        LinkStep(Txt.s(R.string.ui_enviar_y_esperar)),
        LinkStep(Txt.s(R.string.ui_encontrar_y_vincular)),
    )
}

/**
 * Coordinador interno del asistente Wi-Fi en modo AP (escindido de AppViewModel en 1.24.0).
 * Encapsula las 9 etapas de conexión, escaneo, envío de credenciales y verificación en LAN.
 */
internal class WifiSetupCoordinator(
    private val scope: CoroutineScope,
    private val c: AppContainer,
    private val onLinkReport: (LinkReport) -> Unit,
    private val useLinked: (Boolean) -> Unit,
    private val renameSpeaker: (String, String, (String?) -> Unit) -> Unit,
    private val snack: (Snack) -> Unit,
) {
    private val _wifi = MutableStateFlow(WifiSetupUi())
    val wifi: StateFlow<WifiSetupUi> = _wifi
    private var wifiJob: Job? = null
    private val watchMs = 180_000L
    private var setupApi: SpeakerSetupApi? = null
    private var speakerNets: List<WifiNetwork> = emptyList()
    val inAppConnect: Boolean get() = c.apConnector.supportsInAppConnect

    private fun step(i: Int, state: StepState, detail: String? = null) =
        _wifi.update { w -> w.copy(steps = w.steps.mapIndexed { idx, s -> if (idx == i) s.copy(state = state, detail = detail) else s }) }

    private fun wifiFail(i: Int, why: String) {
        step(i, StepState.FAILED, why)
        _wifi.update { it.copy(stage = WifiStage.FAILED) }
        c.apConnector.release()
    }

    fun permissionDenied() {
        _wifi.value = WifiSetupUi()
        step(0, StepState.OK, Txt.s(R.string.ui_indicador_wi_fi_ambar_fijo))
        step(1, StepState.FAILED, Txt.s(R.string.ui_sin_permiso_de_dispositivos_cercanos))
        _wifi.update { it.copy(stage = WifiStage.FAILED, permissionDenied = true) }
    }

    fun reset() {
        wifiJob?.cancel()
        c.apConnector.release()
        setupApi = null
        speakerNets = emptyList()
        _wifi.value = WifiSetupUi()
    }

    private suspend fun probeAp(n: Network): Boolean = withContext(Dispatchers.IO) {
        val client = c.lan.newBuilder().socketFactory(n.socketFactory)
            .callTimeout(2, TimeUnit.SECONDS).build()
        runCatching {
            client.newCall(Request.Builder().url("http://${WifiSetupXml.AP_HOST}:8090/info").build())
                .execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    fun connect() {
        wifiJob?.cancel()
        _wifi.value = WifiSetupUi(stage = WifiStage.CONNECTING)
        step(0, StepState.OK, Txt.s(R.string.ui_indicador_wi_fi_ambar_fijo))
        step(1, StepState.RUNNING, Txt.s(R.string.ui_buscando_la_red_del_altavoz))
        wifiJob = scope.launch {
            val joined = c.apConnector.findJoinedSpeakerNetwork { probeAp(it) }
            val network = joined ?: run {
                step(1, StepState.RUNNING, Txt.s(R.string.ui_acepta_el_aviso_de_android))
                try {
                    c.apConnector.connect()
                } catch (e: Exception) {
                    return@launch wifiFail(1, e.message ?: Txt.s(R.string.ui_no_se_pudo_conectar_con))
                }
            }
            continueOnSpeakerNetwork(network, viaSettings = joined != null)
        }
    }

    private fun atConnectStep(): Boolean {
        val w = _wifi.value
        return w.stage == WifiStage.INTRO || w.stage == WifiStage.WATCHING ||
            (w.stage == WifiStage.FAILED && w.steps.getOrNull(1)?.state == StepState.FAILED)
    }

    fun watch() {
        if (!atConnectStep()) return
        wifiJob?.cancel()
        c.apConnector.release()
        _wifi.value = WifiSetupUi(stage = WifiStage.WATCHING)
        step(0, StepState.OK, Txt.s(R.string.ui_indicador_wi_fi_ambar_fijo))
        step(1, StepState.RUNNING, Txt.s(R.string.ui_esperando_a_que_el_movil_2))
        wifiJob = scope.launch {
            val started = System.currentTimeMillis()
            val joined = pollUntil(watchMs, 2_000) {
                _wifi.update { it.copy(watchedSeconds = ((System.currentTimeMillis() - started) / 1000).toInt()) }
                c.apConnector.findJoinedSpeakerNetwork { probeAp(it) }
            } ?: return@launch wifiFail(
                1,
                Txt.s(R.string.ui_el_movil_no_llego_a) + Txt.s(R.string.ui_toca_el_aviso_y_elige),
            )
            _wifi.update { it.copy(stage = WifiStage.CONNECTING) }
            continueOnSpeakerNetwork(joined, viaSettings = true)
        }
    }

    fun autoDetect() {
        if (!atConnectStep() || wifiJob?.isActive == true) return
        wifiJob = scope.launch {
            val joined = pollUntil(watchMs, 2_000) {
                c.apConnector.findJoinedSpeakerNetwork { probeAp(it) }
            } ?: return@launch
            _wifi.value = WifiSetupUi(stage = WifiStage.CONNECTING)
            step(0, StepState.OK, Txt.s(R.string.ui_indicador_wi_fi_ambar_fijo))
            step(1, StepState.RUNNING, Txt.s(R.string.ui_red_del_altavoz_encontrada))
            continueOnSpeakerNetwork(joined, viaSettings = true)
        }
    }

    private suspend fun continueOnSpeakerNetwork(network: Network, viaSettings: Boolean) {
        val client = c.lan.newBuilder().socketFactory(network.socketFactory).build()
        val api = SpeakerSetupApi(client, c.log).also { setupApi = it }
        var info: DeviceInfo? = null
        for (i in 1..3) {
            info = runCatching { api.info() }.getOrNull()
            if (info != null) break
            delay(2_000)
        }
        if (info == null) return wifiFail(1, Txt.s(R.string.ui_conectado_a_la_red_pero))
        step(
            1,
            StepState.OK,
            listOf(info.type, info.name).distinct().joinToString(" · ") +
                if (viaSettings) Txt.s(R.string.ui_desde_el_panel_de_wi) else Txt.s(R.string.ui_conexion_automatica),
        )
        step(2, StepState.RUNNING, Txt.s(R.string.ui_el_altavoz_esta_buscando_redes))
        _wifi.update { it.copy(deviceInfo = info) }
        loadNetworks(api)
    }

    private suspend fun loadNetworks(api: SpeakerSetupApi) {
        _wifi.update { it.copy(refreshing = true) }
        step(2, StepState.RUNNING, Txt.s(R.string.ui_el_altavoz_esta_buscando_redes))
        val fromSpeaker = runCatching { api.survey() }.getOrNull()
        if (fromSpeaker != null) speakerNets = fromSpeaker
        mergeWithPhone()
        _wifi.update { it.copy(stage = WifiStage.CHOOSE, refreshing = false) }
        step(
            2,
            StepState.RUNNING,
            when {
                _wifi.value.surveyFailed -> Txt.s(R.string.ui_no_llego_ninguna_lista_escribe)
                fromSpeaker == null -> Txt.s(R.string.ui_redes_que_ve_el_movil)
                else -> Txt.s(R.string.ui_elige_tu_red_y_escribe)
            },
        )
    }

    fun mergePhoneNetworks() {
        if (_wifi.value.stage == WifiStage.CHOOSE) mergeWithPhone()
    }

    private fun mergeWithPhone() {
        val merged = WifiSetupXml.mergeNetworks(speakerNets, c.apConnector.phoneScan())
        val surveyOk = speakerNets.isNotEmpty()
        _wifi.update { it.copy(networks = merged, speakerSurveyOk = surveyOk, surveyFailed = merged.none { n -> !(n.only5GHz && surveyOk) }) }
    }

    fun refreshNetworks() {
        val api = setupApi ?: return
        if (_wifi.value.stage != WifiStage.CHOOSE || _wifi.value.refreshing) return
        wifiJob?.cancel()
        wifiJob = scope.launch { loadNetworks(api) }
    }

    fun backToChoose() {
        if (setupApi == null) return reset()
        wifiJob?.cancel()
        _wifi.update { it.copy(stage = WifiStage.CHOOSE, stillInSetup = false, report = null) }
        for (i in 3..4) step(i, StepState.PENDING)
        step(2, StepState.RUNNING, Txt.s(R.string.ui_revisa_la_red_y_escribe))
    }

    fun send(ssid: String, password: String) {
        val api = setupApi ?: return
        val apInfo = _wifi.value.deviceInfo ?: return
        val net = _wifi.value.networks.firstOrNull { it.ssid == ssid }
        val security = WifiSetupXml.chooseSecurity(
            net ?: if (password.isEmpty()) WifiNetwork(ssid, null, false, emptyList()) else null
        )
        wifiJob?.cancel()
        _wifi.update { it.copy(stage = WifiStage.SENDING, chosenSsid = ssid) }
        step(2, StepState.OK, "«$ssid»")
        step(3, StepState.RUNNING, Txt.s(R.string.ui_enviando_a, apInfo.name))
        wifiJob = scope.launch {
            val outcome = try {
                api.sendProfile(ssid, password, security)
            } catch (e: Exception) {
                val rejected = e is SoundTouchException && e.cause == null
                return@launch wifiFail(
                    3,
                    if (rejected) Txt.s(R.string.ui_el_altavoz_rechazo_los_datos)
                    else Txt.s(R.string.ui_el_movil_ya_no_llega) + Txt.s(R.string.ui_si_sigue_igual_empezar_de),
                )
            }
            api.leaveSetup()
            c.apConnector.release()
            _wifi.update { it.copy(stage = WifiStage.WAITING) }
            val joining = if (outcome == SendOutcome.NO_ANSWER)
                Txt.s(R.string.ui_probando_el_altavoz_corta_su, ssid) else Txt.s(R.string.ui_uniendose_a, ssid)
            for (s in 30 downTo 1) {
                _wifi.update { it.copy(secondsLeft = s) }
                if (s == 30) step(3, StepState.RUNNING, joining)
                delay(1_000)
            }
            step(3, StepState.OK, Txt.s(R.string.ui_datos_enviados_a, apInfo.name))
            _wifi.update { it.copy(stage = WifiStage.FINDING, secondsLeft = 0) }
            step(4, StepState.RUNNING, Txt.s(R.string.ui_buscando_a_en_tu_red, apInfo.name))
            val found = findSpeaker(apInfo, timeoutMs = 120_000) ?: run {
                val ap = c.apConnector.findJoinedSpeakerNetwork { probeAp(it) }
                if (ap != null) {
                    setupApi = SpeakerSetupApi(c.lan.newBuilder().socketFactory(ap.socketFactory).build(), c.log)
                    _wifi.update { it.copy(stillInSetup = true) }
                    return@launch wifiFail(
                        4,
                        Txt.s(R.string.ui_sigue_en_su_propia_red, apInfo.name, ssid) +
                            Txt.s(R.string.ui_lo_habitual_contrasena_incorrecta_o),
                    )
                }
                return@launch wifiFail(
                    4,
                    Txt.s(R.string.ui_no_aparece_en_tu_red) + Txt.s(R.string.ui_si_esta_blanco_prueba_vincular),
                )
            }
            val report = c.linker.check(found) { r -> _wifi.update { it.copy(report = r) } }
            if (report.usable) {
                step(4, StepState.OK, Txt.s(R.string.ui_listo_para_usar, found.host))
                _wifi.update { it.copy(stage = WifiStage.DONE, report = report) }
            } else wifiFail(4, Txt.s(R.string.ui_esta_en_tu_red_pero, found.host))
        }
    }

    private suspend fun findSpeaker(ap: DeviceInfo, timeoutMs: Long): Candidate? {
        val deadline = System.currentTimeMillis() + timeoutMs
        val tried = mutableSetOf<String>()
        while (System.currentTimeMillis() < deadline) {
            val cands = mutableListOf<Candidate>()
            runCatching { c.discovery.discover(5_000).collect { cands += it } }
            for (cand in cands.distinctBy { it.host }) {
                if (cand.host in tried && cand.via != FoundVia.MDNS) continue
                tried += cand.host
                val info = runCatching { SoundTouchApi.forHost(cand.host, c.lan, c.log).info() }.getOrNull() ?: continue
                if (WifiSetupXml.sameSpeaker(ap, info)) return cand
            }
            delay(3_000)
        }
        return null
    }

    fun useSpeaker(name: String?) {
        val r = _wifi.value.report ?: return
        val rec = r.toRecord(manual = false, now = System.currentTimeMillis()) ?: return
        onLinkReport(r)
        useLinked(false)
        val wanted = name?.trim().orEmpty()
        if (wanted.isNotEmpty() && wanted != rec.name) renameSpeaker(rec.id, wanted) { err -> if (err != null) snack(Snack(err)) }
        reset()
    }
}
