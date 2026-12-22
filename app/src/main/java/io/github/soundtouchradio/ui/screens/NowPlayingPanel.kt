package io.github.soundtouchradio.ui.screens

import io.github.soundtouchradio.ui.Txt
import io.github.soundtouchradio.R

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.ui.semantics.customActions
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Stop
import io.github.soundtouchradio.ui.components.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import io.github.soundtouchradio.ui.components.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import io.github.soundtouchradio.player.SleepPlan
import io.github.soundtouchradio.player.SleepState
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.drawText
import androidx.compose.ui.draw.alpha
import io.github.soundtouchradio.data.OutputBus
import io.github.soundtouchradio.data.SpeakerRecord
import io.github.soundtouchradio.ui.components.PlayPauseGlyph
import io.github.soundtouchradio.player.Phase
import io.github.soundtouchradio.player.SpeakerState
import io.github.soundtouchradio.playlist.StreamWarning
import io.github.soundtouchradio.ui.Copy
import io.github.soundtouchradio.ui.FixAction
import io.github.soundtouchradio.ui.components.GrilleMode
import io.github.soundtouchradio.ui.components.SpeakerGrille
import io.github.soundtouchradio.ui.components.Annunciator
import io.github.soundtouchradio.ui.components.ReadoutLine
import io.github.soundtouchradio.ui.components.readoutJoin
import io.github.soundtouchradio.ui.components.standbyColor
import io.github.soundtouchradio.ui.components.drawFaderCap
import io.github.soundtouchradio.ui.components.drawFaderRail
import io.github.soundtouchradio.ui.components.drawPilotScale
import io.github.soundtouchradio.ui.components.EmilEaseOut
import io.github.soundtouchradio.ui.components.PanelKey
import io.github.soundtouchradio.ui.components.backlitKeySurface
import io.github.soundtouchradio.ui.components.rememberLedAlpha
import io.github.soundtouchradio.ui.components.rememberReduceMotion
import io.github.soundtouchradio.ui.components.tactilePressScale
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape

@Composable
fun NowPlayingPanel(
    speaker: SpeakerRecord?,
    state: SpeakerState,
    onStop: () -> Unit,
    onPlayPause: () -> Unit,
    onVolume: (Int) -> Unit,
    onMute: () -> Unit,
    onFix: (FixAction) -> Unit,
    onLink: () -> Unit,
    onBluetooth: () -> Unit = {},
    outputBus: OutputBus = OutputBus.PHONE,
    poweredOn: Boolean = true,
    tunedStationName: String? = null,
    canPlay: Boolean = true,
    onVolumeStep: (Int) -> Unit = {},
    onEq: () -> Unit = {},
    eqActive: Boolean = false,
    sleep: SleepState? = null,
    onSleep: () -> Unit = {},
    docked: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(sleep?.endsAtMillis) { while (sleep != null) { now = System.currentTimeMillis(); delay(15_000) } }
    val sleepLeft = sleep?.let { SleepPlan.remainingMinutes(it.endsAtMillis, now) }
    val phase = state.phase
    val isLocal = outputBus != OutputBus.WIFI
    val missingWifi = outputBus == OutputBus.WIFI && speaker == null
    val missingBt = outputBus == OutputBus.BLUETOOTH && !state.btConnected

    Column(modifier.fillMaxWidth()) {
    // Geometría fija (1.22.0): sin tira saltarina por falta de BT/Wi-Fi (ya lo indica el visor fijo OutputDeck).
    val hasBanner = poweredOn && (
        (phase is Phase.Playing && StreamWarning.HTTPS in state.resolved?.warnings.orEmpty()) || phase is Phase.Failed || phase is Phase.Unreachable
    )
    if (hasBanner) Column(Modifier.fillMaxWidth().background(cs.surface).padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 8.dp)) {
        if (poweredOn) {
            val warn = state.resolved?.warnings.orEmpty()
            val reduceBanner = rememberReduceMotion()
            AnimatedVisibility(
                visible = phase is Phase.Playing && (StreamWarning.HTTPS in warn),
                enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(if (reduceBanner) 0 else 180, easing = EmilEaseOut)) +
                    androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(if (reduceBanner) 0 else 190, easing = EmilEaseOut)),
                exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(if (reduceBanner) 0 else 120, easing = EmilEaseOut)) +
                    androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(if (reduceBanner) 0 else 130, easing = EmilEaseOut)),
            ) {
                Text(androidx.compose.ui.res.stringResource(io.github.soundtouchradio.R.string.ui_suena_con_https_si_se), style = MaterialTheme.typography.bodySmall,
                    color = cs.tertiary, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(cs.surfaceContainerHigh).padding(12.dp))
            }
            if (phase is Phase.Failed) {
                val copy = Copy.cause(phase.cause)
                Surface(color = cs.errorContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        var expanded by remember(phase) { mutableStateOf(false) }
                        var overflows by remember(phase) { mutableStateOf(false) }
                        Text(
                            copy.detail + if (phase.cause == io.github.soundtouchradio.player.FailureCause.PHONE_PLAYBACK && phase.detail != null) "\n" + phase.detail else "",
                            style = MaterialTheme.typography.bodyMedium, color = cs.onErrorContainer,
                            maxLines = if (expanded) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis,
                            onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow },
                            modifier = Modifier.clickable(enabled = overflows || expanded, onClickLabel = if (expanded) Txt.s(R.string.ui_ver_menos) else Txt.s(R.string.ui_ver_mas)) { expanded = !expanded },
                        )
                        if (copy.action != null) Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                            OutlinedButton(onClick = { onFix(copy.action) },
                                colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = cs.onErrorContainer),
                                border = androidx.compose.foundation.BorderStroke(1.dp, cs.onErrorContainer.copy(alpha = 0.6f)),
                            ) { Text((copy.actionLabel!!).uppercase()) }
                        }
                    }
                }
            } else if (phase is Phase.Unreachable) {
                NoticeStrip(Txt.s(R.string.ui_no_responde_corto), Txt.s(R.string.ui_tecla_buscar)) { onFix(FixAction.LINK) }
            }
        }
    }
    Surface(
        color = cs.surfaceContainer,
        shape = if (docked) RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp) else RoundedCornerShape(16.dp),
        tonalElevation = 0.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        val playing = poweredOn && phase is Phase.Playing
        val failed = poweredOn && (phase is Phase.Failed || phase is Phase.Unreachable)
        val busy = poweredOn && (state.powerTarget != null || phase.isBusy || phase is Phase.Buffering)
        val standingBy = poweredOn && !playing && !failed && !busy
        val standby = standbyColor()
        val mode = when {
            !poweredOn -> GrilleMode.OFF
            busy -> GrilleMode.LOADING
            playing -> GrilleMode.PLAYING
            failed -> GrilleMode.ERROR
            else -> GrilleMode.STANDBY
        }
        val busFallbackName = when (outputBus) {
            OutputBus.PHONE -> state.phoneOutput ?: Txt.s(R.string.ui_este_movil)
            OutputBus.BLUETOOTH -> state.btDeviceName ?: Txt.s(R.string.ui_bluetooth)
            OutputBus.WIFI -> speaker?.name ?: Txt.s(R.string.ui_sin_altavoz)
        }
        val title = when {
            !poweredOn -> tunedStationName ?: busFallbackName
            phase is Phase.OtherSource -> phase.title ?: Copy.sourceName(phase.source)
            phase is Phase.Unreachable -> busFallbackName
            else -> tunedStationName ?: state.stationName ?: busFallbackName
        }
        // Línea técnica siempre neutra (1.23.1): solo el piloto AIRE brilla en verde; errores en rojo.
        val statusColor = if (poweredOn && failed) cs.error else cs.onSurfaceVariant
        val tech = state.resolved?.let { r -> listOfNotNull(io.github.soundtouchradio.playlist.UrlRules.codecLabel(r.mime), r.probe?.icyBitrate?.let { "$it\u00A0kbps" }) }.orEmpty()
        val statusParts = if (!poweredOn) listOf(state.powerTarget?.let(Copy::powerLine) ?: Txt.s(R.string.ui_apagado)) else buildList {
            add(state.powerTarget?.let(Copy::powerLine) ?: when {
                missingWifi -> Txt.s(R.string.ui_sin_altavoz)
                missingBt -> Txt.s(R.string.ui_bt_sin_dispositivo_corto)
                phase is Phase.Idle -> Txt.s(R.string.ui_en_espera)
                else -> Copy.phaseLine(phase)
            })
            if (phase is Phase.Playing || phase is Phase.Paused) addAll(tech)
            when {
                sleep?.finishing == true -> add(Txt.s(R.string.ui_apagando).trimStart(' ', '·'))
                sleepLeft != null -> add(Txt.s(R.string.ui_se_apaga_en_min, sleepLeft).trimStart(' ', '·'))
            }
        }
        Column((if (docked) Modifier.navigationBarsPadding() else Modifier).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp).alpha(if (poweredOn) 1f else 0.45f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SpeakerGrille(
                    if (poweredOn) state.volume else null,
                    mode,
                    Txt.s(
                        R.string.ui_volumen_talkback,
                        state.volume?.toString() ?: Txt.s(R.string.ui_desconocido),
                        if (poweredOn) Copy.phaseLine(phase).lowercase() else Txt.s(R.string.ui_apagado).lowercase(),
                    ),
                    size = 56.dp,
                )
                Spacer(Modifier.width(10.dp))
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(cs.surfaceContainerLowest)
                        .border(1.dp, cs.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 7.dp),
                ) {
                    // Nombre de emisora siempre sin pintar (1.22.0): solo los pilotos expresan estado.
                    ReadoutLine(androidx.compose.ui.text.AnnotatedString(title), MaterialTheme.typography.titleMedium,
                        cs.onSurface, animate = poweredOn)
                    ReadoutLine(readoutJoin(statusParts), MaterialTheme.typography.labelMedium.merge(io.github.soundtouchradio.ui.theme.Readout), statusColor,
                        Modifier.padding(top = 1.dp).semantics { stateDescription = statusParts.firstOrNull().orEmpty() }, animate = poweredOn)
                    Row(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Annunciator(Txt.s(R.string.ui_piloto_aire), playing, cs.primary)
                        Annunciator(Txt.s(R.string.ui_piloto_espera), standingBy, standby)
                        Annunciator(Txt.s(R.string.ui_piloto_datos), poweredOn && isLocal && state.phoneOnCellular, cs.tertiary)
                    }
                }
                Spacer(Modifier.width(8.dp))
                val activeAudio = poweredOn && (phase is Phase.Playing || phase is Phase.Buffering || phase.isBusy)
                val canPlayPause = poweredOn && !busy && !missingWifi && (playing || phase is Phase.Paused || canPlay)
                val playPauseDesc = if (playing) Txt.s(R.string.ui_pausa) else Txt.s(R.string.ui_reproducir)
                val playInteraction = androidx.compose.runtime.remember { MutableInteractionSource() }
                val playLedAlpha = rememberLedAlpha(playing)
                // Tecla circular retroiluminada estilo años 80 (1.23.0; micro-tacto e inercia LED en 1.24.0).
                Box(
                    Modifier
                        .size(48.dp)
                        .tactilePressScale(playInteraction, enabled = canPlayPause, pressedScale = 0.96f)
                        .clip(CircleShape)
                        .backlitKeySurface(
                            active = playing,
                            activeAlpha = playLedAlpha,
                            enabled = canPlayPause,
                            accentColor = cs.primary,
                            surfaceColor = cs.surfaceContainerLow,
                            borderIdle = if (canPlayPause) cs.onSurface.copy(alpha = 0.72f) else cs.outlineVariant,
                            borderDisabled = cs.outlineVariant.copy(alpha = 0.55f),
                            pilotOriginXFraction = 0.5f,
                            shape = CircleShape,
                        )
                        .clickable(
                            interactionSource = playInteraction,
                            indication = LocalIndication.current,
                            enabled = canPlayPause,
                            role = androidx.compose.ui.semantics.Role.Button,
                            onClick = onPlayPause,
                        )
                        .semantics { contentDescription = playPauseDesc },
                    contentAlignment = Alignment.Center,
                ) {
                    PlayPauseGlyph(if (canPlayPause) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.45f))
                }
                Spacer(Modifier.width(6.dp))
                val canStop = poweredOn && (activeAudio || phase is Phase.Paused)
                val stopInteraction = androidx.compose.runtime.remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .size(48.dp)
                        .tactilePressScale(stopInteraction, enabled = canStop, pressedScale = 0.96f)
                        .clip(CircleShape)
                        .backlitKeySurface(
                            active = false,
                            enabled = canStop,
                            accentColor = cs.onSurface,
                            surfaceColor = cs.surfaceContainerLow,
                            borderIdle = if (canStop) cs.onSurface.copy(alpha = 0.72f) else cs.outlineVariant,
                            borderDisabled = cs.outlineVariant.copy(alpha = 0.55f),
                            pilotOriginXFraction = 0.5f,
                            shape = CircleShape,
                        )
                        .clickable(
                            interactionSource = stopInteraction,
                            indication = LocalIndication.current,
                            enabled = canStop,
                            role = androidx.compose.ui.semantics.Role.Button,
                            onClick = onStop,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = Txt.s(R.string.ui_detener), tint = if (canStop) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.45f))
                }
            }
            // Física mecánica (1.23.0): recordar el último volumen conocido para que el fader nunca baje solo al apagar.
            var lastKnownVolume by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(state.volume ?: 50) }
            if (state.volume != null) lastKnownVolume = state.volume
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
                val volEnabled = poweredOn && state.volume != null && state.reachable && !missingWifi
                val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                VolumeBar(
                    volume = state.volume ?: lastKnownVolume, pending = state.volumePending, enabled = volEnabled, onAir = playing, muted = !poweredOn || state.muted,
                    onVolume = { v -> if (v != state.volume) { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove); onVolume(v) } },
                    onStep = onVolumeStep, modifier = Modifier.weight(1f),
                )
                Text(
                    if (poweredOn) state.volume?.let { "$it" } ?: "—" else "—",
                    style = MaterialTheme.typography.titleSmall.merge(io.github.soundtouchradio.ui.theme.Readout),
                    color = if (!poweredOn || state.muted || state.volumePending) cs.onSurfaceVariant.copy(alpha = 0.45f) else cs.onSurface,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.widthIn(min = 36.dp).padding(start = 12.dp),
                )
            }
            val canMute = poweredOn && state.volume != null && state.reachable && !missingWifi
            val canSleep = poweredOn && (sleep != null || phase is Phase.Playing || phase is Phase.Buffering || phase is Phase.Paused)
            val canEq = poweredOn && isLocal && !missingBt
            val sleepDesc = sleepLeft?.let { Txt.s(R.string.ui_temporizador_se_apaga_en_minutos, it) } ?: Txt.s(R.string.ui_temporizador_de_apagado)
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PanelKey(Txt.s(R.string.ui_tecla_mute), onMute, active = poweredOn && state.muted, activeColor = cs.tertiary, enabled = canMute,
                    description = if (state.muted) Txt.s(R.string.ui_quitar_silencio) else Txt.s(R.string.ui_silenciar))
                PanelKey(Txt.s(R.string.ui_tecla_sleep), onSleep, active = poweredOn && sleep != null, activeColor = cs.primary, enabled = canSleep, description = sleepDesc)
                PanelKey(Txt.s(R.string.ui_tecla_eq), onEq, active = canEq && eqActive, activeColor = cs.primary, enabled = canEq, description = Txt.s(R.string.ui_ecualizador))
            }
        }
    }
    }
}

@Composable
private fun NoticeStrip(text: String, actionLabel: String, onAction: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(cs.surfaceContainerHigh)
            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = onAction, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            modifier = Modifier.heightIn(min = 48.dp)) { Text(actionLabel) }
    }
}

/**
 * Barra de volumen segura de noche (1.8.2). Se mueve solo arrastrando el tirador, y en relativo: el volumen avanza lo
 * que avanza el dedo desde donde estaba. Un toque en la pista vacía no hace nada, así que un mal toque al ir a pulsar «+»
 * no puede subir el volumen de golpe. Dibujo como el Slider de Material 3 (pista activa, tirador vertical, punto final).
 * TalkBack: acciones «subir/bajar un punto»; no hay acción para fijar un valor arbitrario.
 */
@Composable
private fun VolumeBar(volume: Int, pending: Boolean, enabled: Boolean, onAir: Boolean, onVolume: (Int) -> Unit, onStep: (Int) -> Unit, modifier: Modifier = Modifier, muted: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    val density = androidx.compose.ui.platform.LocalDensity.current
    val slopPx = with(density) { 24.dp.toPx() }
    val latest by androidx.compose.runtime.rememberUpdatedState(volume)
    val on by androidx.compose.runtime.rememberUpdatedState(enabled)
    val send by androidx.compose.runtime.rememberUpdatedState(onVolume)
    var dragging by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    // Posición continua del dedo durante el arrastre (1.9.1): el tirador ya no salta de punto en punto; solo la cifra
    // va por puntos. Fuera del arrastre, el tirador se desliza suavemente al volumen confirmado.
    var dragPos by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    // Un único valor animado: durante el arrastre sigue al dedo al instante; al soltar (o al confirmar el altavoz)
    // se desliza desde donde está hasta su punto, sin salto (1.9.2).
    val reduce = rememberReduceMotion()
    val anim = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(io.github.soundtouchradio.player.VolumeCurve.toPosition(volume)) }
    androidx.compose.runtime.LaunchedEffect(volume, dragging, reduce) {
        if (!dragging) {
            val target = io.github.soundtouchradio.player.VolumeCurve.toPosition(volume)
            if (reduce) anim.snapTo(target)
            else anim.animateTo(target, androidx.compose.animation.core.spring(dampingRatio = 0.88f, stiffness = 600f))
        }
    }
    androidx.compose.runtime.LaunchedEffect(dragging) {
        if (dragging) androidx.compose.runtime.snapshotFlow { dragPos }.collect { anim.snapTo(it) }
    }
    val position = anim.value
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val scaleStyle = MaterialTheme.typography.labelSmall.merge(io.github.soundtouchradio.ui.theme.Readout).copy(color = cs.onSurfaceVariant, fontSize = 9.sp)
    // En verde solo al sonar (1.22.0); detenida o en pausa, carril y pilotos en gris suave neutro.
    val litGreen = enabled && onAir && !muted
    val active = when {
        litGreen -> cs.primary
        enabled -> cs.onSurfaceVariant.copy(alpha = 0.45f)
        else -> cs.onSurface.copy(alpha = 0.30f)
    }
    androidx.compose.foundation.Canvas(
        modifier.height(56.dp)
            .semantics {
                contentDescription = Txt.s(R.string.ui_volumen)
                stateDescription = Txt.s(R.string.ui_de_100, volume) + if (pending) Txt.s(R.string.ui_pendiente_de_confirmar) else ""
                if (!enabled) disabled()
                customActions = listOf(
                    androidx.compose.ui.semantics.CustomAccessibilityAction(Txt.s(R.string.ui_subir_un_punto)) { if (on) onStep(1); on },
                    androidx.compose.ui.semantics.CustomAccessibilityAction(Txt.s(R.string.ui_bajar_un_punto)) { if (on) onStep(-1); on },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val w = size.width.toFloat()
                    val start = io.github.soundtouchradio.player.VolumeCurve.toPosition(latest)
                    // Fuera del tirador: se ignora el toque entero (no salta, no arrastra).
                    if (!on || !io.github.soundtouchradio.player.VolumeCurve.grabsThumb(down.position.x, start * w, slopPx)) return@awaitEachGesture
                    down.consume()
                    dragPos = start
                    dragging = true
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            c.consume()
                            val p = io.github.soundtouchradio.player.VolumeCurve.dragTo(start, c.position.x - down.position.x, w)
                            dragPos = p
                            send(io.github.soundtouchradio.player.VolumeCurve.fromPosition(p))
                        }
                    } finally { dragging = false }
                }
            },
    ) {
        // Fader esquemático (1.14.0): arriba la escala de pilotos (20 cuadraditos, verde y ámbar desde 80), en medio el
        // carril de 2 dp con el tramo recorrido en verde y el capuchón plano, y debajo la regla con 0, 50 y 100.
        // Con MUTE, los pilotos se apagan: el nivel sigue marcado por el capuchón, pero no suena.
        val cy = 22.dp.toPx()
        val ticks = (0..100 step 10).map { io.github.soundtouchradio.player.VolumeCurve.toPosition(it) }
        drawPilotScale(if (muted) 0f else position, 2.dp.toPx(), active, if (litGreen) cs.tertiary else active, cs.outlineVariant.copy(alpha = 0.4f),
            warnFrom = io.github.soundtouchradio.player.VolumeCurve.toPosition(80))
        drawFaderRail(position, cy, cs.outlineVariant, if (enabled && !muted) active else null, cs.outline, ticks, majors = setOf(0, 5, 10))
        val tickTop = cy + 14.dp.toPx()
        for (v in listOf(0, 50, 100)) {
            val tx = io.github.soundtouchradio.player.VolumeCurve.toPosition(v) * size.width
            val layout = measurer.measure("$v", scaleStyle)
            val lx = (tx - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
            drawText(layout, topLeft = androidx.compose.ui.geometry.Offset(lx, tickTop + 8.dp.toPx()))
        }
        val x = (position * size.width).coerceIn(4.dp.toPx(), size.width - 4.dp.toPx())
        drawFaderCap(x, cy, if (enabled) cs.onSurface else cs.outline, if (litGreen) cs.primary else null, pressed = dragging)
    }
}
