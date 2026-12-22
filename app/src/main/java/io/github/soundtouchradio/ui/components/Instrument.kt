package io.github.soundtouchradio.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import io.github.soundtouchradio.R
import io.github.soundtouchradio.data.OutputBus
import io.github.soundtouchradio.ui.Txt
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import io.github.soundtouchradio.ui.theme.Readout

/*
 * Piezas de «instrumento» (1.13.0): el lenguaje de los equipos de sonido y radiofonía clásicos, dibujado en plano y
 * digital. Nada imita el objeto (sin relieve, sin brillo, sin texturas): pilotos rotulados, corona de segmentos,
 * fader con su carril y escala. Animación mínima y siempre con «Quitar animaciones» respetado.
 */

/**
 * Ámbar tenue de espera: el piloto de *standby* de los equipos de los 70 a los 90. Listo, detenido, en pausa o en
 * reposo. No late y es más apagado que el ámbar pleno de los avisos (https, datos móviles), que siempre llevan texto.
 */
@Composable
fun standbyColor(): Color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.62f)

/**
 * Testigo de red eléctrica de ⏻ en estado APAGADO (1.22.0): blanco cálido / marfil muy tenue,
 * inconfundible frente al verde encendido, al ámbar de espera/avisos y al rojo de errores.
 */
@Composable
fun mainsStandbyColor(): Color = if (isSystemInDarkTheme()) Color(0xFFD8D4C8) else Color(0xFF7B786E)

/**
 * Piloto indicador rotulado, como los «ON AIR», «REC» o «STEREO» de un frontal: un cuadradito y su rótulo fijo. Nunca
 * aparece ni desaparece: se enciende en su color o queda apagado, así el panel no cambia.
 */
@Composable
fun Annunciator(label: String, lit: Boolean, color: Color, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(RoundedCornerShape(1.dp)).background(if (lit) color else cs.outlineVariant.copy(alpha = 0.45f)))
        Spacer(Modifier.width(3.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.merge(Readout).copy(
                fontSize = TextUnit(9f, TextUnitType.Sp), letterSpacing = TextUnit(0.02f, TextUnitType.Em),
            ),
            color = if (lit) color else cs.onSurfaceVariant.copy(alpha = 0.6f),
            maxLines = 1,
        )
    }
}

/**
 * Línea de lectura de una sola línea: si no cabe, se desplaza despacio, como el rótulo de un display de matriz de
 * puntos. Con «Quitar animaciones», se corta con puntos suspensivos. Mantiene siempre la misma altura.
 */
@Composable
fun ReadoutLine(text: androidx.compose.ui.text.AnnotatedString, style: TextStyle, color: Color, modifier: Modifier = Modifier, animate: Boolean = true) {
    val still = rememberReduceMotion() || !animate
    var boxW by remember { mutableStateOf(0) }
    var textW by remember(text) { mutableStateOf(0) }
    val scrolls = !still && boxW > 0 && textW > boxW
    Box(
        modifier
            .onSizeChanged { boxW = it.width }
            .then(
                if (!scrolls) Modifier else Modifier
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        val fadePx = 8.dp.toPx().coerceAtMost(size.width * 0.12f)
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0f to Color.Transparent,
                                1f to Color.Black,
                                startX = 0f,
                                endX = fadePx,
                            ),
                            size = Size(fadePx, size.height),
                            blendMode = BlendMode.DstIn,
                        )
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0f to Color.Black,
                                1f to Color.Transparent,
                                startX = size.width - fadePx,
                                endX = size.width,
                            ),
                            topLeft = Offset(size.width - fadePx, 0f),
                            size = Size(fadePx, size.height),
                            blendMode = BlendMode.DstIn,
                        )
                    }
            ),
    ) {
        Text(
            text, style = style, color = color, maxLines = 1, softWrap = false,
            overflow = if (still) TextOverflow.Ellipsis else TextOverflow.Clip,
            onTextLayout = { textW = it.size.width },
            modifier = if (still) Modifier else Modifier.basicMarquee(
                iterations = Int.MAX_VALUE, initialDelayMillis = 2_000, repeatDelayMillis = 4_000, velocity = 22.dp,
            ),
        )
    }
}

/** Símbolo fijo ▶❚❚ (1.21.0): ambos signos conviven siempre en el mismo mando. */
@Composable
fun PlayPauseGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(width = 22.dp, height = 16.dp)) {
        val tri = Path().apply {
            moveTo(1.dp.toPx(), 2.dp.toPx()); lineTo(1.dp.toPx(), 14.dp.toPx()); lineTo(10.5.dp.toPx(), 8.dp.toPx()); close()
        }
        drawPath(tri, color = color)
        val barW = 2.6.dp.toPx(); val barH = 11.dp.toPx(); val top = 2.5.dp.toPx()
        drawRect(color, Offset(13.dp.toPx(), top), Size(barW, barH))
        drawRect(color, Offset(17.6.dp.toPx(), top), Size(barW, barH))
    }
}

/**
 * Módulo unificado de salida de audio (1.22.0 — Opción A):
 * Combina en una sola pieza fija de 52 dp de altura:
 *  - Izquierda (47 %): selector deslizante horizontal compacto de 3 paradas (MÓVIL · BT · WI-FI) con clic háptico.
 *  - Derecha (53 %): visor empotrado de tamaño 100 % fijo estilo equipo de los 80 con piloto de 2 estados
 *    (verde = encendido y dispositivo listo; apagado = aparato apagado o sin dispositivo), etiqueta de modo
 *    (INT / BT / WI-FI), desplazamiento RDS horizontal para nombres largos y signo fijo ▾.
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
    var dragging by remember { mutableStateOf(false) }
    var dragPos by remember { mutableFloatStateOf(targetFrac) }
    val anim = remember { Animatable(targetFrac) }
    LaunchedEffect(targetFrac, dragging) {
        if (!dragging) anim.animateTo(targetFrac, tween(160, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(dragging) {
        if (dragging) snapshotFlow { dragPos }.collect { anim.snapTo(it) }
    }
    val pos = anim.value
    val visualIdx = (pos * 2f).roundToInt().coerceIn(0, 2)
    val density = LocalDensity.current
    val railPadDp = 16.dp
    val grabSlopPx = with(density) { 24.dp.toPx() }
    val deckShape = KeyShape
    val pilotLit = poweredOn && deviceReady
    val reduce = rememberReduceMotion()
    val displayInteraction = remember { MutableInteractionSource() }

    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).height(52.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier.weight(0.47f).height(52.dp).clip(deckShape)
                .background(cs.surfaceContainerLow)
                .border(1.dp, cs.outlineVariant.copy(alpha = 0.65f), deckShape)
                .padding(horizontal = 8.dp, vertical = 5.dp)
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
                    val pColor = if (lit) cs.primary else cs.outlineVariant.copy(alpha = 0.45f)
                    Row(
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = androidx.compose.ui.semantics.Role.RadioButton,
                        ) {
                            if (idx != latestIdx) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latestSelect(buses[idx])
                            }
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(5.dp).clip(RoundedCornerShape(1.dp)).background(pColor))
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
            Canvas(
                Modifier.fillMaxWidth().height(22.dp).pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val pad = railPadDp.toPx()
                        val travel = (size.width - 2f * pad).coerceAtLeast(1f)
                        val startFrac = latestIdx / 2f
                        val capX = pad + startFrac * travel
                        if (abs(down.position.x - capX) > grabSlopPx) {
                            val tapFrac = ((down.position.x - pad) / travel).coerceIn(0f, 1f)
                            val detent = (tapFrac * 2f).roundToInt().coerceIn(0, 2)
                            if (detent != latestIdx) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latestSelect(buses[detent])
                            }
                            return@awaitEachGesture
                        }
                        down.consume()
                        dragPos = startFrac; dragging = true
                        var lastDetent = latestIdx
                        try {
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) break
                                ch.consume()
                                val nextFrac = ((ch.position.x - pad) / travel).coerceIn(0f, 1f)
                                dragPos = nextFrac
                                val detent = (nextFrac * 2f).roundToInt().coerceIn(0, 2)
                                if (detent != lastDetent) {
                                    lastDetent = detent
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            val finalDetent = (dragPos * 2f).roundToInt().coerceIn(0, 2)
                            if (finalDetent != latestIdx) latestSelect(buses[finalDetent])
                        } finally { dragging = false }
                    }
                }
            ) {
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
            Modifier.weight(0.53f).height(52.dp).clip(deckShape)
                .background(cs.surfaceContainerLowest)
                .indication(displayInteraction, LocalIndication.current)
                .border(1.dp, cs.outlineVariant.copy(alpha = 0.8f), deckShape)
                .clickable(
                    interactionSource = displayInteraction,
                    indication = null,
                    role = androidx.compose.ui.semantics.Role.Button,
                    onClickLabel = Txt.s(R.string.ui_cambiar_de_altavoz),
                    onClick = onOpenDevice,
                )
                .padding(horizontal = 9.dp)
                .semantics(mergeDescendants = true) { contentDescription = "$modeTag: $deviceLabel" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(6.dp).clip(RoundedCornerShape(1.dp)).background(if (pilotLit) cs.primary else cs.outlineVariant.copy(alpha = 0.45f)))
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
            Text(
                deviceLabel,
                style = MaterialTheme.typography.labelMedium.merge(Readout),
                color = cs.onSurface.copy(alpha = if (poweredOn) 1f else 0.5f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.weight(1f).then(if (!reduce && poweredOn) Modifier.basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = 3_000, velocity = 28.dp) else Modifier),
            )
        }
    }
}

/** Une datos de lectura con « · » en la letra normal: en mono, el punto con espacios ocuparía tres caracteres anchos. */
fun readoutJoin(parts: List<String>): androidx.compose.ui.text.AnnotatedString = androidx.compose.ui.text.buildAnnotatedString {
    parts.filter { it.isNotBlank() }.forEachIndexed { i, p ->
        if (i > 0) withStyle(androidx.compose.ui.text.SpanStyle(fontFamily = androidx.compose.ui.text.font.FontFamily.Default)) { append(" · ") }
        append(p)
    }
}

/**
 * Corona de segmentos alrededor de un mando redondo, como el anillo de LED de un potenciómetro de mesa de los 80.
 * 11 segmentos en 270°, abiertos abajo. [level] 0–100 enciende los segmentos en proporción; los dos últimos, ámbar.
 */
@Composable
fun SegmentRing(level: Int, modifier: Modifier = Modifier, stroke: Dp = 3.dp, active: Boolean = true) {
    val cs = MaterialTheme.colorScheme
    val lit = if (active) Math.round(level.coerceIn(0, 100) / 100f * RING_SEGMENTS) else 0
    Canvas(modifier) {
        val sw = stroke.toPx()
        val inset = sw / 2
        val each = 270f / RING_SEGMENTS
        val gap = 4f
        for (i in 0 until RING_SEGMENTS) {
            val on = i < lit
            val color = when {
                !on -> cs.outlineVariant.copy(alpha = 0.42f)
                i >= RING_SEGMENTS - 2 -> cs.tertiary
                else -> cs.primary
            }
            drawArc(
                color, startAngle = 135f + i * each + gap / 2, sweepAngle = each - gap, useCenter = false,
                topLeft = Offset(inset, inset), size = Size(size.width - sw, size.height - sw),
                style = Stroke(width = sw, cap = StrokeCap.Butt),
            )
        }
    }
}

const val RING_SEGMENTS = 11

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
 * Tecla rotulada de frontal (1.14.0): MUTE, SLEEP, EQ. Sin pictogramas: un rótulo en mono dentro de un rectángulo de
 * 1 dp. Activa: un cuadradito encendido en [activeColor] delante del rótulo. Área táctil de 48 dp.
 */
@Composable
fun PanelKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    activeColor: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    description: String? = null,
    hasPilot: Boolean = true,
    fixedWidth: Dp? = null,
    trailingChevron: Boolean = false,
    icon: (@Composable () -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val ink = if (enabled) cs.onSurface else cs.onSurface.copy(alpha = 0.38f)
    Box(
        modifier
            .height(48.dp)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                if (description != null) contentDescription = description
                if (active) stateDescription = io.github.soundtouchradio.ui.Txt.s(io.github.soundtouchradio.R.string.ui_tecla_activa)
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .then(if (fixedWidth != null) Modifier.width(fixedWidth) else Modifier)
                .clip(KeyShape)
                .backlitKeySurface(
                    active = active && enabled,
                    enabled = enabled,
                    accentColor = activeColor,
                    surfaceColor = cs.surfaceContainerLow,
                    borderIdle = cs.outline,
                    borderDisabled = cs.outlineVariant.copy(alpha = 0.55f),
                    pilotOriginXFraction = if (hasPilot) 0.16f else 0.5f,
                )
                .indication(interaction, LocalIndication.current)
                .padding(horizontal = if (fixedWidth != null) 8.dp else 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (hasPilot) {
                val lit = active && enabled
                val pShape = RoundedCornerShape(1.dp)
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(pShape)
                        .background(if (lit) activeColor else cs.surfaceContainerLowest)
                        .then(if (!lit) Modifier.border(1.dp, cs.outline.copy(alpha = 0.5f), pShape) else Modifier),
                )
                if (label.isNotEmpty() || icon != null) Spacer(Modifier.width(6.dp))
            }
            if (label.isNotEmpty()) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium.merge(Readout).copy(letterSpacing = TextUnit(0.08f, TextUnitType.Em)),
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (icon != null) {
                if (label.isNotEmpty()) Spacer(Modifier.width(4.dp))
                icon()
            }
            if (trailingChevron) {
                Spacer(Modifier.width(2.dp))
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = ink, modifier = Modifier.size(16.dp))
            }
        }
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
