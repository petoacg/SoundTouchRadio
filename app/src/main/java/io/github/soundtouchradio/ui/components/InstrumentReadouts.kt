package io.github.soundtouchradio.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import io.github.soundtouchradio.ui.theme.Readout

/*
 * Piezas de lectura e indicadores de instrumento (1.13.0; escindido de Instrument.kt en 1.24.0):
 * pilotos rotulados, líneas RDS con marquesina atenuada, corona de 11 segmentos LED y teclas de panel.
 */

/**
 * Ámbar tenue de espera: el piloto de *standby* de los equipos de los 70 a los 90. Listo, detenido, en pausa o en
 * reposo. No late y es más apagado que el ámbar pleno de los avisos (https, datos móviles), que siempre llevan texto.
 */
@Composable
fun standbyColor(): Color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.62f)

/** Delegación de compatibilidad al token centralizado en `ui.theme.Theme.kt` (1.24.0). */
@Composable
fun mainsStandbyColor(): Color = io.github.soundtouchradio.ui.theme.mainsStandbyColor()

/**
 * Piloto indicador rotulado, como los «ON AIR», «REC» o «STEREO» de un frontal: un cuadradito y su rótulo fijo. Nunca
 * aparece ni desaparece: se enciende en su color o queda apagado, así el panel no cambia.
 */
@Composable
fun Annunciator(label: String, lit: Boolean, color: Color, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val led = rememberLedAlpha(lit)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(7.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(lerp(cs.outlineVariant.copy(alpha = 0.45f), color, led)),
        )
        Spacer(Modifier.width(3.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.merge(Readout).copy(
                fontSize = TextUnit(9f, TextUnitType.Sp), letterSpacing = TextUnit(0.02f, TextUnitType.Em),
            ),
            color = lerp(cs.onSurfaceVariant.copy(alpha = 0.6f), color, led),
            maxLines = 1,
        )
    }
}

/**
 * Línea de lectura de una sola línea: si no cabe, se desplaza despacio con bordes atenuados como un visor RDS.
 * Con «Quitar animaciones», se corta con puntos suspensivos. Mantiene siempre la misma altura.
 */
@Composable
fun ReadoutLine(text: AnnotatedString, style: TextStyle, color: Color, modifier: Modifier = Modifier, animate: Boolean = true) {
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

/** Une datos de lectura con « · » en la letra normal: en mono, el punto con espacios ocuparía tres caracteres anchos. */
fun readoutJoin(parts: List<String>): AnnotatedString = buildAnnotatedString {
    parts.filter { it.isNotBlank() }.forEachIndexed { i, p ->
        if (i > 0) withStyle(SpanStyle(fontFamily = FontFamily.Default)) { append(" · ") }
        append(p)
    }
}

/**
 * Corona de segmentos alrededor de un mando redondo, como el anillo de LED de un potenciómetro de mesa de los 80.
 * 11 segmentos en 270°, abiertos abajo. [level] 0–100 enciende los segmentos con inercia óptica LED; los dos últimos, ámbar.
 */
@Composable
fun SegmentRing(level: Int, modifier: Modifier = Modifier, stroke: Dp = 3.dp, active: Boolean = true) {
    val cs = MaterialTheme.colorScheme
    val reduce = rememberReduceMotion()
    val targetLit = if (active) Math.round(level.coerceIn(0, 100) / 100f * RING_SEGMENTS) else 0
    val animatedLit by animateFloatAsState(
        targetValue = targetLit.toFloat(),
        animationSpec = tween(durationMillis = if (reduce) 0 else if (targetLit > 0) 110 else 140, easing = EmilEaseOut),
        label = "ringLit",
    )
    val litFloat = if (reduce) targetLit.toFloat() else animatedLit
    Canvas(modifier) {
        val sw = stroke.toPx()
        val inset = sw / 2
        val each = 270f / RING_SEGMENTS
        val gap = 4f
        val offColor = cs.outlineVariant.copy(alpha = 0.42f)
        for (i in 0 until RING_SEGMENTS) {
            val segAlpha = (litFloat - i).coerceIn(0f, 1f)
            val litColor = if (i >= RING_SEGMENTS - 2) cs.tertiary else cs.primary
            val color = if (segAlpha <= 0.01f) offColor else lerp(offColor, litColor, segAlpha)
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
    val ledAlpha = rememberLedAlpha(active && enabled)
    Box(
        modifier
            .height(48.dp)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                if (description != null) contentDescription = description
                if (active) stateDescription = io.github.soundtouchradio.ui.Txt.s(io.github.soundtouchradio.R.string.ui_tecla_activa)
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .then(if (fixedWidth != null) Modifier.width(fixedWidth) else Modifier)
                .tactilePressScale(interaction, enabled = enabled)
                .clip(KeyShape)
                .backlitKeySurface(
                    active = active && enabled,
                    activeAlpha = ledAlpha,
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
                PilotSquare(active && enabled, color = activeColor, size = 6.dp)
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
