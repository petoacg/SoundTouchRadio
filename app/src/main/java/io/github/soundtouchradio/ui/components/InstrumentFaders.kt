package io.github.soundtouchradio.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import io.github.soundtouchradio.R
import io.github.soundtouchradio.data.OutputBus
import io.github.soundtouchradio.ui.Txt
import io.github.soundtouchradio.ui.theme.Readout
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * Controles mecánicos deslizantes del instrumento (escindido de Instrument.kt en 1.24.0):
 * conmutador de bus de 3 paradas (OutputDeck) y faders con carril y escala de pilotos.
 */

/**
 * Módulo unificado de salida de audio (1.22.0; física de resorte, gesto de 52 dp con velocidad de barrido,
 * piloto con cavidad y visor RDS con bordes atenuados en 1.24.0):
 *  - Izquierda (47 %): selector deslizante horizontal compacto de 3 paradas (MÓV · BT · WI-FI) con clic háptico.
 *  - Derecha (53 %): visor empotrado de tamaño 100 % fijo estilo equipo de los 80.
 */
@Composable
fun OutputDeck(
    selected: OutputBus,
    poweredOn: Boolean,
    playing: Boolean,
    deviceReady: Boolean,
    deviceLabel: String,
    onSelect: (OutputBus) -> Unit,
    onOpenDevice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val buses = remember { listOf(OutputBus.PHONE, OutputBus.BLUETOOTH, OutputBus.WIFI) }
    val labels = listOf(Txt.s(R.string.ui_bus_movil), Txt.s(R.string.ui_bus_bt), Txt.s(R.string.ui_bus_wifi))
    val modeTag = when (selected) {
        OutputBus.PHONE -> Txt.s(R.string.ui_bus_tag_movil)
        OutputBus.BLUETOOTH -> Txt.s(R.string.ui_bus_bt)
        OutputBus.WIFI -> Txt.s(R.string.ui_bus_wifi)
    }
    val selIdx = buses.indexOf(selected).coerceAtLeast(0)
    val targetFrac = selIdx / 2f
    val latestIdx by rememberUpdatedState(selIdx)
    val latestSelect by rememberUpdatedState(onSelect)
    val reduce = rememberReduceMotion()
    var dragging by remember { mutableStateOf(false) }
    var dragPos by remember { mutableFloatStateOf(targetFrac) }
    val anim = remember { Animatable(targetFrac) }
    LaunchedEffect(targetFrac, dragging, reduce) {
        if (!dragging) {
            if (reduce) anim.snapTo(targetFrac)
            else anim.animateTo(targetFrac, spring(dampingRatio = 0.88f, stiffness = 600f))
        }
    }
    LaunchedEffect(dragging) {
        if (dragging) snapshotFlow { dragPos }.collect { anim.snapTo(it) }
    }
    val pos = anim.value
    val visualIdx = (pos * 2f).roundToInt().coerceIn(0, 2)
    val density = LocalDensity.current
    val railPadDp = 16.dp
    val sidePadDp = 8.dp
    val grabSlopPx = with(density) { 24.dp.toPx() }
    val flickMinDxPx = with(density) { 12.dp.toPx() }
    val deckShape = KeyShape
    val pilotLit = poweredOn && deviceReady
    val displayInteraction = remember { MutableInteractionSource() }

    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).height(52.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Superficie táctil completa de 52 dp (supera 48 dp): permite tocar etiquetas o carril y hacer flick rápido.
        Column(
            Modifier
                .weight(0.47f)
                .height(52.dp)
                .clip(deckShape)
                .background(cs.surfaceContainerLow)
                .border(1.dp, cs.outlineVariant.copy(alpha = 0.65f), deckShape)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val outerPad = (railPadDp + sidePadDp).toPx()
                        val travel = (size.width - 2f * outerPad).coerceAtLeast(1f)
                        val startFrac = latestIdx / 2f
                        val capX = outerPad + startFrac * travel
                        if (abs(down.position.x - capX) > grabSlopPx) {
                            val tapFrac = ((down.position.x - outerPad) / travel).coerceIn(0f, 1f)
                            val detent = (tapFrac * 2f).roundToInt().coerceIn(0, 2)
                            if (detent != latestIdx) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latestSelect(buses[detent])
                            }
                            return@awaitEachGesture
                        }
                        down.consume()
                        dragPos = startFrac
                        dragging = true
                        var lastDetent = latestIdx
                        var lastX = down.position.x
                        val tracker = VelocityTracker()
                        tracker.addPosition(down.uptimeMillis, down.position)
                        try {
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) break
                                ch.consume()
                                tracker.addPosition(ch.uptimeMillis, ch.position)
                                lastX = ch.position.x
                                val nextFrac = ((ch.position.x - outerPad) / travel).coerceIn(0f, 1f)
                                dragPos = nextFrac
                                val detent = (nextFrac * 2f).roundToInt().coerceIn(0, 2)
                                if (detent != lastDetent) {
                                    lastDetent = detent
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            val vx = tracker.calculateVelocity().x
                            val totalDx = lastX - down.position.x
                            val finalDetent = if (abs(vx) > 420f && abs(totalDx) > flickMinDxPx) {
                                (latestIdx + if (vx > 0f) 1 else -1).coerceIn(0, 2)
                            } else {
                                (dragPos * 2f).roundToInt().coerceIn(0, 2)
                            }
                            if (finalDetent != latestIdx) {
                                if (finalDetent != lastDetent) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latestSelect(buses[finalDetent])
                            }
                        } finally {
                            dragging = false
                        }
                    }
                }
                .padding(horizontal = sidePadDp, vertical = 5.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = Txt.s(R.string.ui_selector_salida)
                    stateDescription = labels[selIdx]
                    customActions = buses.mapIndexed { i, b -> CustomAccessibilityAction(labels[i]) { latestSelect(b); true } }
                },
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                for (idx in 0..2) {
                    val isCurrent = idx == visualIdx
                    val lit = poweredOn && isCurrent && deviceReady
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PilotSquare(lit, size = 5.dp)
                        Spacer(Modifier.width(3.dp))
                        Text(
                            labels[idx],
                            style = MaterialTheme.typography.labelSmall.merge(Readout).copy(
                                fontSize = TextUnit(8.5f, TextUnitType.Sp),
                                letterSpacing = TextUnit(0.05f, TextUnitType.Em),
                            ),
                            color = when {
                                isCurrent && poweredOn -> cs.onSurface
                                isCurrent -> cs.onSurface.copy(alpha = 0.68f)
                                else -> cs.onSurfaceVariant.copy(alpha = if (poweredOn) 0.72f else 0.45f)
                            },
                            maxLines = 1,
                        )
                    }
                }
            }
            val capBody = if (poweredOn) cs.onSurface else cs.onSurface.copy(alpha = 0.58f)
            val capIndex = when { !poweredOn -> cs.surfaceContainerLowest; playing -> cs.primary; else -> cs.outlineVariant }
            Canvas(Modifier.fillMaxWidth().height(22.dp)) {
                val cy = size.height / 2f
                val pad = railPadDp.toPx()
                val travel = (size.width - 2f * pad).coerceAtLeast(1f)
                val grooveH = 6.dp.toPx()
                val grooveR = CornerRadius(2.dp.toPx())
                drawRoundRect(cs.surfaceContainerLowest, Offset(0f, cy - grooveH / 2f), Size(size.width, grooveH), grooveR)
                drawRoundRect(cs.outlineVariant, Offset(0f, cy - grooveH / 2f), Size(size.width, grooveH), grooveR, style = Stroke(1.dp.toPx()))
                for (d in 0..2) {
                    val dx = pad + (d / 2f) * travel
                    val a = if (d == visualIdx) 0.9f else 0.45f
                    drawLine(cs.outline.copy(alpha = a), Offset(dx, cy - grooveH / 2f - 3.dp.toPx()), Offset(dx, cy - grooveH / 2f - 1.dp.toPx()), strokeWidth = 1.dp.toPx())
                    drawLine(cs.outline.copy(alpha = a), Offset(dx, cy + grooveH / 2f + 1.dp.toPx()), Offset(dx, cy + grooveH / 2f + 3.dp.toPx()), strokeWidth = 1.dp.toPx())
                }
                val capW = 28.dp.toPx()
                val capH = (if (dragging) 15.dp else 13.dp).toPx()
                val cx = pad + pos * travel
                drawRoundRect(capBody, Offset(cx - capW / 2f, cy - capH / 2f), Size(capW, capH), CornerRadius(2.dp.toPx()))
                drawLine(capIndex, Offset(cx, cy - capH / 2f + 2.5.dp.toPx()), Offset(cx, cy + capH / 2f - 2.5.dp.toPx()), strokeWidth = 2.dp.toPx())
            }
        }

        Row(
            Modifier
                .weight(0.53f)
                .height(52.dp)
                .tactilePressScale(displayInteraction, enabled = true, pressedScale = 0.985f)
                .clip(deckShape)
                .background(cs.surfaceContainerLowest)
                .indication(displayInteraction, LocalIndication.current)
                .border(1.dp, cs.outlineVariant.copy(alpha = 0.8f), deckShape)
                .clickable(
                    interactionSource = displayInteraction,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = Txt.s(R.string.ui_cambiar_de_altavoz),
                    onClick = onOpenDevice,
                )
                .padding(horizontal = 9.dp)
                .semantics(mergeDescendants = true) { contentDescription = "$modeTag: $deviceLabel" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PilotSquare(pilotLit, size = 6.dp)
            Spacer(Modifier.width(7.dp))
            Text(
                modeTag,
                style = MaterialTheme.typography.labelSmall.merge(Readout).copy(
                    fontSize = TextUnit(8.5f, TextUnitType.Sp),
                    letterSpacing = TextUnit(0.06f, TextUnitType.Em),
                ),
                color = cs.onSurfaceVariant.copy(alpha = if (poweredOn) 0.9f else 0.5f),
                maxLines = 1,
                modifier = Modifier.border(1.dp, cs.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(2.dp)).padding(horizontal = 4.dp, vertical = 1.dp),
            )
            Spacer(Modifier.width(7.dp))
            ReadoutLine(
                text = AnnotatedString(deviceLabel),
                style = MaterialTheme.typography.labelMedium.merge(Readout),
                color = cs.onSurface.copy(alpha = if (poweredOn) 1f else 0.5f),
                modifier = Modifier.weight(1f),
                animate = poweredOn,
            )
        }
    }
}

/**
 * Capuchón de fader (1.14.0): esquemático. Un rectángulo plano de 8 × 22 dp, sin estrías, borde ni relieve; si mide
 * algo confirmado, una muesca índice en [index] cruza su centro. Es el signo del fader, no el dibujo de uno.
 */
fun DrawScope.drawFaderCap(x: Float, cy: Float, body: Color, index: Color?, pressed: Boolean = false) {
    val w = 8.dp.toPx()
    val h = (if (pressed) 24.dp else 22.dp).toPx()
    drawRoundRect(body, Offset(x - w / 2, cy - h / 2), Size(w, h), CornerRadius(1.5.dp.toPx()))
    if (index != null) drawLine(index, Offset(x - w / 2, cy), Offset(x + w / 2, cy), strokeWidth = 2.dp.toPx())
}

/**
 * Carril del fader (1.14.0): una línea de 2 dp, el tramo recorrido en [fill], y la regla debajo.
 * [ticks] son posiciones 0–1 de las marcas; [majors] las que van más largas.
 */
fun DrawScope.drawFaderRail(
    fraction: Float, cy: Float, rail: Color, fill: Color?, tick: Color, ticks: List<Float>, majors: Set<Int> = emptySet(),
) {
    val h = 2.dp.toPx()
    drawRect(rail, Offset(0f, cy - h / 2), Size(size.width, h))
    if (fill != null && fraction > 0f) drawRect(fill, Offset(0f, cy - h / 2), Size(size.width * fraction, h))
    val top = cy + 14.dp.toPx()
    ticks.forEachIndexed { i, t ->
        val tx = (t * size.width).coerceIn(0.5.dp.toPx(), size.width - 0.5.dp.toPx())
        val major = i in majors
        drawLine(tick.copy(alpha = if (major) 0.9f else 0.55f), Offset(tx, top), Offset(tx, top + (if (major) 6.dp else 3.dp).toPx()), strokeWidth = 1.dp.toPx())
    }
}

/**
 * Escala de pilotos (1.14.0): fila de [count] cuadraditos sobre el carril que repite, de reojo, el nivel que marca el
 * fader. No reacciona al sonido: se enciende hasta donde se ha puesto el fader a mano. Verde y, desde [warnFrom]
 * (posición 0–1), ámbar.
 */
fun DrawScope.drawPilotScale(fraction: Float, top: Float, lit: Color, warn: Color, off: Color, warnFrom: Float, count: Int = 20) {
    val cell = size.width / count
    val sq = minOf(cell - 2.dp.toPx(), 6.dp.toPx())
    for (i in 0 until count) {
        val center = (i + 0.5f) / count
        val on = center <= fraction
        val color = when { !on -> off; center >= warnFrom -> warn; else -> lit }
        drawRect(color, Offset(cell * i + (cell - sq) / 2, top), Size(sq, sq))
    }
}

/**
 * Fader de mesa sobre el Slider de Material (despertador, ecualizador): mismo comportamiento y accesibilidad que el
 * control del sistema, con el capuchón y el carril del lenguaje de instrumento. [accent] rellena el carril en verde.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FaderSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    accent: Boolean = true,
    tickCount: Int = 10,
    centerMajor: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val fill = if (accent) cs.primary else null
    val ticks = (0..tickCount).map { it / tickCount.toFloat() }
    val majors = buildSet { add(0); add(tickCount); if (centerMajor || tickCount % 2 == 0) add(tickCount / 2) }
    Slider(
        value = value, onValueChange = onValueChange, valueRange = valueRange, modifier = modifier,
        thumb = {
            Canvas(Modifier.size(width = 12.dp, height = 56.dp)) {
                drawFaderCap(size.width / 2, size.height / 2, cs.onSurface, if (accent) cs.primary else null)
            }
        },
        track = { state: SliderState ->
            val span = (state.valueRange.endInclusive - state.valueRange.start).takeIf { it > 0f } ?: 1f
            val fraction = ((state.value - state.valueRange.start) / span).coerceIn(0f, 1f)
            Canvas(Modifier.fillMaxWidth().height(56.dp)) {
                drawFaderRail(fraction, size.height / 2, cs.surfaceContainerHighest, fill, cs.outline, ticks, majors)
            }
        },
    )
}
