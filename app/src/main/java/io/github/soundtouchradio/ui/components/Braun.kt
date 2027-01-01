package io.github.soundtouchradio.ui.components

import io.github.soundtouchradio.ui.Txt
import io.github.soundtouchradio.R

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.soundtouchradio.ui.theme.Tabular

enum class Pilot { OFF, ON, BUSY, STANDBY, WARN, ERROR }

/** Luz piloto Braun: cuadradito con cavidad física apagada e inercia óptica LED (90/140 ms). */
@Composable
fun PilotLight(state: Pilot, modifier: Modifier = Modifier, size: Dp = 8.dp) {
    val cs = MaterialTheme.colorScheme
    val standby = standbyColor()
    val lit = state != Pilot.OFF
    val color = when (state) {
        Pilot.ON -> cs.primary
        Pilot.BUSY -> cs.primary.copy(alpha = 0.50f)
        Pilot.STANDBY -> standby
        Pilot.WARN -> cs.tertiary
        Pilot.ERROR -> cs.error
        Pilot.OFF -> cs.primary
    }
    PilotSquare(lit = lit, modifier = modifier, color = color, size = size)
}

@Composable
fun rememberReduceMotion(): Boolean {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    fun read() = runCatching {
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
    var reduced by remember(ctx) { mutableStateOf(read()) }
    DisposableEffect(lifecycleOwner, ctx) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) reduced = read()
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    return reduced
}

/** STANDBY (1.13.0): altavoz listo pero sin sonar; puntos en ámbar tenue, quietos. IDLE: sin altavoz. */
enum class GrilleMode { OFF, IDLE, STANDBY, PLAYING, LOADING, ERROR }

/**
 * Gesto propio: la rejilla de perforaciones del altavoz como indicador real.
 * Puntos verdes ∝ volumen; laten solo con reproducción confirmada; barren filas al cargar;
 * grises detenido; contorno rojo en error. Estático si «Quitar animaciones».
 */
@Composable
fun SpeakerGrille(volume: Int?, mode: GrilleMode, description: String, modifier: Modifier = Modifier, size: Dp = 64.dp) {
    val cs = MaterialTheme.colorScheme
    val reduce = rememberReduceMotion()
    val transition = rememberInfiniteTransition(label = "grille")
    // Los State de la animación se leen dentro del Canvas (fase de dibujo): solo se redibuja, no se recompone.
    // Solo existen mientras suena o carga: en reposo no hay animación ni redibujado.
    val pulseState = if (!reduce && mode == GrilleMode.PLAYING)
        transition.animateFloat(0.72f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "pulse") else null
    val sweepState = if (!reduce && mode == GrilleMode.LOADING)
        transition.animateFloat(0f, N.toFloat(), infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "sweep") else null

    val lit = ((volume ?: 0).coerceIn(0, 100) / 100f * N * N).toInt()
    Canvas(modifier.size(size).semantics { contentDescription = description }) {
        val pulse = pulseState?.value ?: 1f
        val sweep = sweepState?.value ?: -1f
        val step = this.size.minDimension / N
        val r = step * 0.3f
        for (row in 0 until N) for (col in 0 until N) {
            // Se llena desde abajo, como un nivel.
            val index = (N - 1 - row) * N + col
            val center = Offset(step * (col + 0.5f), step * (row + 0.5f))
            val on = index < lit
            val sweepRow = sweep >= 0 && (N - 1 - row) == sweep.toInt() % N
            val color = when (mode) {
                GrilleMode.OFF -> cs.outlineVariant.copy(alpha = 0.35f)
                GrilleMode.PLAYING -> if (on) cs.primary.copy(alpha = pulse) else cs.outlineVariant
                GrilleMode.LOADING -> if (sweepRow) cs.primary.copy(alpha = 0.7f) else cs.outlineVariant
                GrilleMode.ERROR -> cs.outlineVariant
                GrilleMode.STANDBY, GrilleMode.IDLE -> if (on) cs.onSurfaceVariant.copy(alpha = 0.44f) else cs.outlineVariant.copy(alpha = 0.45f)
            }
            drawCircle(color, r, center)
            if (mode == GrilleMode.ERROR) drawCircle(cs.error, r, center, style = Stroke(width = 1.5f.dp.toPx()))
        }
    }
}

private const val N = 6

/**
 * Tecla de memoria (1.13.0): circular, como los mandos de una mesa de sonido, con el número en lectura (Plex Mono).
 * Asignada: tonal. Libre: contorno de 1 dp y sin etiqueta. Sonando: corona de 11 segmentos alrededor que marca el
 * volumen real del altavoz, como el anillo de LED de un potenciómetro. Las demás teclas reservan el mismo hueco.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PresetKey(
    number: Int,
    label: String?,
    playing: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Volumen 0–100 para la corona; solo se dibuja en la tecla que suena. */
    level: Int? = null,
    /** false cuando el aparato está apagado (apagón del cuadro de mandos). */
    enabled: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    val filled = label != null
    val desc = if (filled) Txt.s(R.string.ui_preset_lleno, number, label, if (playing && enabled) Txt.s(R.string.ui_coma_sonando) else "")
    else Txt.s(R.string.ui_preset_vacio_manten_pulsado_para, number)
    Column(
        modifier.alpha(if (enabled) 1f else 0.36f).semantics(mergeDescendants = true) { contentDescription = desc },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(70.dp), contentAlignment = Alignment.Center) {
            // Muescas físicas permanentes en los 10 presets (1.23.0): las sombras apagadas nunca desaparecen.
            SegmentRing(level = if (playing && enabled) (level ?: 0) else 0, active = playing && enabled, modifier = Modifier.size(70.dp))
            val presetInteraction = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .size(54.dp)
                    .tactilePressScale(presetInteraction, enabled = enabled, pressedScale = 0.965f)
                    .clip(CircleShape)
                    .then(if (filled) Modifier.background(cs.secondaryContainer) else Modifier.border(1.dp, cs.outline, CircleShape))
                    .combinedClickable(
                        interactionSource = presetInteraction,
                        indication = LocalIndication.current,
                        enabled = enabled,
                        role = Role.Button,
                        onClick = onClick,
                        onLongClick = onLongClick,
                        onLongClickLabel = Txt.s(R.string.ui_cambiar_preset),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "$number",
                    style = MaterialTheme.typography.titleMedium.merge(io.github.soundtouchradio.ui.theme.Readout),
                    color = when { !enabled -> cs.onSurfaceVariant; filled -> cs.onSecondaryContainer; else -> cs.onSurfaceVariant },
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            // Libre: sin etiqueta. Nombres siempre en tinta neutra (1.22.0): solo los pilotos expresan estado.
            label ?: "",
            color = when { !enabled -> cs.onSurfaceVariant; filled -> cs.onSurface; else -> cs.onSurfaceVariant },
            // Siempre dos líneas reservadas: las teclas de la fila siguiente quedan alineadas (1.9.0).
            maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            lineHeight = MaterialTheme.typography.labelSmall.fontSize * 1.15f,
            // Corte equilibrado entre palabras («RNE / Radio 5») y nunca con guion dentro de una palabra.
            style = MaterialTheme.typography.labelSmall.copy(lineBreak = LineBreak.Heading, hyphens = Hyphens.None),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        )
    }
}

/**
 * Rótulo de panel (1.12.0): como la serigrafía que delimita zonas en el frontal de un equipo. Mayúsculas espaciadas
 * en tinta atenuada y una línea de 1 dp hasta el borde (o hasta la acción de la sección, si la hay).
 */
@Composable
fun PanelLabel(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    androidx.compose.foundation.layout.Row(
        modifier.fillMaxWidth().padding(start = 16.dp, end = if (action == null) 16.dp else 8.dp, top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text.uppercase(java.util.Locale.ROOT),
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = androidx.compose.ui.unit.TextUnit(0.14f, androidx.compose.ui.unit.TextUnitType.Em)),
            color = cs.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f).height(1.dp).background(cs.outlineVariant))
        if (action != null) { Spacer(Modifier.width(4.dp)); action() }
    }
}

/** Encabezado de sección (1.13.0): en toda la app, el rótulo de panel en mayúsculas con su línea hasta el borde. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) = PanelLabel(text, modifier)



/**
 * Encendido del altavoz. Verde relleno = el altavoz confirma que está encendido (misma semántica que
 * la luz piloto); contorno gris = en reposo; anillo de progreso mientras cambia; desactivado si no se sabe.
 */
@Composable
fun PowerButton(
    on: Boolean?,
    pending: Boolean,
    speakerName: String,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    allowWhenUnknown: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val mainsOff = mainsStandbyColor()
    val isOn = on == true
    val clickableEnabled = !pending && (on != null || allowWhenUnknown)
    val interaction = remember { MutableInteractionSource() }
    val desc = if (isOn) Txt.s(R.string.ui_apagar_dispositivo, speakerName) else Txt.s(R.string.ui_encender_dispositivo, speakerName)
    val state = when { pending -> Txt.s(R.string.ui_cambiando); on == true -> Txt.s(R.string.ui_encendido); on == false -> Txt.s(R.string.ui_apagado); else -> Txt.s(R.string.ui_estado_desconocido) }
    val ledAlpha = rememberLedAlpha(isOn)
    val pilotColor = when {
        on == null -> cs.outlineVariant.copy(alpha = 0.45f)
        else -> lerp(mainsOff, cs.primary, ledAlpha)
    }
    val iconTint = if (clickableEnabled) cs.onSurface else cs.onSurfaceVariant
    Box(
        modifier.height(48.dp)
            .clickable(interactionSource = interaction, indication = null, enabled = clickableEnabled, role = Role.Button, onClick = { onToggle(!isOn) })
            .semantics(mergeDescendants = true) { contentDescription = desc; stateDescription = state },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .tactilePressScale(interaction, enabled = clickableEnabled)
                .clip(KeyShape)
                .backlitKeySurface(
                    active = isOn,
                    activeAlpha = ledAlpha,
                    enabled = clickableEnabled,
                    accentColor = cs.primary,
                    surfaceColor = cs.surfaceContainerLow,
                    borderIdle = cs.outline,
                    borderDisabled = cs.outlineVariant.copy(alpha = 0.55f),
                    pilotOriginXFraction = 0.24f,
                )
                .indication(interaction, LocalIndication.current)
                .padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (pending) androidx.compose.material3.CircularProgressIndicator(Modifier.size(10.dp), strokeWidth = 1.5.dp, color = cs.primary)
            else Box(Modifier.size(6.dp).clip(RoundedCornerShape(1.dp)).background(pilotColor))
            Spacer(Modifier.width(6.dp))
            androidx.compose.material3.Icon(painterResource(R.drawable.ic_power), contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
        }
    }
}
