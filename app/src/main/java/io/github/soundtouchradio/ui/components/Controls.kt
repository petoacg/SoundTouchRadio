package io.github.soundtouchradio.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.Canvas
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import io.github.soundtouchradio.ui.theme.Readout

/*
 * Controles del frontal (1.15.0). Toda la app es un mismo aparato: estas piezas sustituyen a los controles de Material
 * con el mismo nombre y la misma firma, de modo que cada pantalla las usa sin cambiar su lógica ni su accesibilidad.
 *
 * Gramática del frontal:
 *  - TECLA: rectángulo de radio 4 dp (nunca píldora). Acción principal rellena en verde; secundaria con contorno de
 *    1 dp; terciaria solo rótulo. Sin sombras.
 *  - PILOTO: cuadradito. Encendido en su color (verde = activo o confirmado, ámbar tenue = espera, ámbar = aviso,
 *    rojo = fallo), apagado en gris. Es el único indicador de estado: sustituye a los ✓, a los círculos de selección y
 *    a las píldoras de los interruptores.
 *  - RÓTULO: mayúsculas en Plex Mono con algo de espaciado, como la serigrafía de un equipo. Sin pictogramas: solo los
 *    signos que llevan los equipos (transporte ❚❚ ▶ ■, encendido ⏻, ▾ de desplegable, flecha Atrás del sistema, ⋮).
 */

val KeyShape = RoundedCornerShape(4.dp)

/** Anchura común para teclas de acción derecha en listas (Bluetooth, Vincular, etc.). */
val ActionKeyWidth = 108.dp

/** Curva de desaceleración física sin rebote para teclas, visores y transiciones (1.24.0). */
val EmilEaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

/** Curva orgánica de barrido continuo para indicadores de escaneo (1.24.0). */
val EmilEaseInOut = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)

/**
 * Micro-recorrido táctil al pulsar una tecla (1.24.0): 100 % en GPU (`graphicsLayer`),
 * nunca desplaza la geometría vecina y queda desactivado con «Quitar animaciones».
 */
@Composable
fun Modifier.tactilePressScale(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val reduce = rememberReduceMotion()
    val target = if (pressed && enabled && !reduce) pressedScale else 1f
    val scale by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = if (pressed) 100 else 160, easing = EmilEaseOut),
        label = "tactileScale",
    )
    return if (reduce) this else this.graphicsLayer { scaleX = scale; scaleY = scale }
}

/**
 * Inercia óptica de piloto LED (1.24.0): 90 ms al encender, 140 ms al apagar.
 * Instantáneo con «Quitar animaciones».
 */
@Composable
fun rememberLedAlpha(lit: Boolean): Float {
    val reduce = rememberReduceMotion()
    val target = if (lit) 1f else 0f
    if (reduce) return target
    val alpha by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = if (lit) 90 else 140, easing = EmilEaseOut),
        label = "ledAlpha",
    )
    return alpha
}

/** Detecta el nombre real del teléfono (p. ej. «Pixel 10») para el visor y la hoja de salida (1.23.0). */
fun phoneModelName(ctx: android.content.Context): String {
    val custom = runCatching {
        android.provider.Settings.Global.getString(ctx.contentResolver, android.provider.Settings.Global.DEVICE_NAME)
    }.getOrNull()?.trim()
    val model = android.os.Build.MODEL?.trim()
    val raw = custom?.takeIf { it.isNotBlank() } ?: model?.takeIf { it.isNotBlank() }
    return raw?.let(io.github.soundtouchradio.player.EqPlan::prettyName)
        ?: io.github.soundtouchradio.ui.Txt.s(io.github.soundtouchradio.R.string.ui_este_movil)
}

/**
 * Acabado de tecla «Opción A · Contorno» (1.24.1):
 * interior limpio y transparente (sin relleno plano ni halo radial), piloto nítido, texto siempre en
 * tinta neutra y contorno fino de 1 dp en [accentColor] (44 % oscuro / 62 % claro) con doble trazo
 * interior ultrafino (0,5 dp al 12 % / 18 %), animado con inercia óptica LED en todas las pantallas.
 */
fun Modifier.backlitKeySurface(
    active: Boolean,
    enabled: Boolean,
    accentColor: Color,
    surfaceColor: Color,
    borderIdle: Color,
    borderDisabled: Color,
    @Suppress("UNUSED_PARAMETER") pilotOriginXFraction: Float = 0.16f,
    shape: Shape = KeyShape,
    activeAlpha: Float = if (active) 1f else 0f,
): Modifier = this.drawBehind {
    val isCircle = shape == CircleShape
    val cr = if (isCircle) CornerRadius(size.minDimension / 2f) else CornerRadius(4.dp.toPx())
    val strokePx = 1.dp.toPx()
    if (!enabled) {
        drawRoundRect(borderDisabled, cornerRadius = cr, style = Stroke(strokePx))
        return@drawBehind
    }
    val glow = activeAlpha.coerceIn(0f, 1f)
    val isLight = surfaceColor.luminance() > 0.5f
    val borderCol = lerp(
        borderIdle.copy(alpha = 0.72f),
        accentColor.copy(alpha = if (isLight) 0.62f else 0.44f),
        glow,
    )
    drawRoundRect(borderCol, cornerRadius = cr, style = Stroke(strokePx))
    if (glow > 0.01f) {
        val inset = strokePx
        val innerPx = 0.5.dp.toPx()
        val innerCr = if (isCircle) {
            CornerRadius(((size.minDimension - inset * 2f) / 2f).coerceAtLeast(0f))
        } else {
            CornerRadius((4.dp.toPx() - inset).coerceAtLeast(0f))
        }
        drawRoundRect(
            color = accentColor.copy(alpha = (if (isLight) 0.18f else 0.12f) * glow),
            topLeft = Offset(inset, inset),
            size = Size((size.width - inset * 2f).coerceAtLeast(0f), (size.height - inset * 2f).coerceAtLeast(0f)),
            cornerRadius = innerCr,
            style = Stroke(innerPx),
        )
    }
}

/** Rótulo serigrafiado: mayúsculas en mono con espaciado de 0,08 em. */
@Composable
fun engravedStyle(size: TextUnit = TextUnit(11f, TextUnitType.Sp)) =
    MaterialTheme.typography.labelMedium.merge(Readout).copy(fontSize = size, letterSpacing = TextUnit(0.08f, TextUnitType.Em))

/** Piloto cuadrado con cavidad física legible cuando está apagado e inercia óptica LED (1.24.0). */
@Composable
fun PilotSquare(lit: Boolean, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, size: Dp = 7.dp) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(1.dp)
    val led = rememberLedAlpha(lit)
    Box(
        modifier
            .requiredSize(size)
            .clip(shape)
            .background(cs.surfaceContainerLowest)
            .then(if (led > 0.01f) Modifier.background(color.copy(alpha = led)) else Modifier)
            .then(if (led < 0.99f) Modifier.border(1.dp, cs.outline.copy(alpha = 0.55f * (1f - led)), shape) else Modifier),
    )
}

/** Etiqueta serigrafiada en un recuadro de 1 dp (WPA, ALARMA, 1 VEZ…). */
@Composable
fun EngravedTag(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text.uppercase(java.util.Locale.ROOT), style = engravedStyle(TextUnit(9f, TextUnitType.Sp)), color = color, maxLines = 1,
        modifier = modifier.border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(2.dp)).padding(horizontal = 4.dp, vertical = 1.dp),
    )
}

/**
 * Escala de pilotos de señal (Wi-Fi): [bars] cuadraditos en escalera; se encienden [level] (0–[bars]).
 * Pocos pilotos encendidos = ámbar; el resto en tinta. Sin dibujo de antena.
 */
@Composable
fun SignalScale(level: Int, modifier: Modifier = Modifier, bars: Int = 4) {
    val cs = MaterialTheme.colorScheme
    val on = if (level <= 1) cs.tertiary else cs.onSurface
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        for (i in 0 until bars) Box(
            Modifier.size(width = 4.dp, height = (5 + i * 3).dp).background(if (i < level) on else cs.outlineVariant.copy(alpha = 0.5f)),
        )
    }
}

// ---------- Teclas (sustituyen a los botones de Material con la misma firma) ----------

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    // Principal (1.19.0): rellena en tinta clara con letra oscura. El verde queda para lo que está en marcha.
    colors: ButtonColors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onSurface, contentColor = MaterialTheme.colorScheme.surface),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) = androidx.compose.material3.Button(
    onClick = onClick, modifier = modifier, enabled = enabled, shape = KeyShape, colors = colors,
    elevation = null, border = border, contentPadding = contentPadding, content = { androidx.compose.material3.ProvideTextStyle(engravedStyle(TextUnit(12f, TextUnitType.Sp))) { content() } },
)

@Composable
fun FilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) = androidx.compose.material3.FilledTonalButton(
    onClick = onClick, modifier = modifier, enabled = enabled, shape = KeyShape, colors = colors,
    elevation = null, border = border, contentPadding = contentPadding, content = { androidx.compose.material3.ProvideTextStyle(engravedStyle(TextUnit(12f, TextUnitType.Sp))) { content() } },
)

@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) = androidx.compose.material3.OutlinedButton(
    onClick = onClick, modifier = modifier, enabled = enabled, shape = KeyShape, colors = colors,
    elevation = null,
    border = border ?: BorderStroke(1.dp, if (enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant),
    contentPadding = contentPadding, content = { androidx.compose.material3.ProvideTextStyle(engravedStyle(TextUnit(12f, TextUnitType.Sp))) { content() } },
)

@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) = androidx.compose.material3.TextButton(
    // Sin texto suelto (1.17.0): toda acción secundaria es una tecla con contorno de 1 dp, para que nunca se lea
    // como un título o un enlace.
    onClick = onClick, modifier = modifier, enabled = enabled, shape = KeyShape, colors = colors,
    elevation = null,
    border = border ?: BorderStroke(1.dp, if (enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant),
    contentPadding = contentPadding, content = { androidx.compose.material3.ProvideTextStyle(engravedStyle(TextUnit(12f, TextUnitType.Sp))) { content() } },
)

// ---------- Interruptor: tecla con enclavamiento y su piloto ----------

/**
 * Interruptor del frontal: tecla de 1 dp con piloto y rótulo ON / OFF (nunca la píldora de Material). Encendido = piloto
 * verde. Misma firma que el Switch de Material: con [onCheckedChange] nulo, la fila que lo contiene gestiona el toque.
 */
@Composable
fun Switch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val cs = MaterialTheme.colorScheme
    val ink = if (enabled) cs.onSurface else cs.onSurface.copy(alpha = 0.38f)
    val interaction = remember { MutableInteractionSource() }
    val touch = if (onCheckedChange != null) Modifier.toggleable(
        value = checked,
        interactionSource = interaction,
        indication = null,
        enabled = enabled,
        role = Role.Switch,
        onValueChange = onCheckedChange,
    ) else Modifier
    val ledAlpha = rememberLedAlpha(checked && enabled)
    Box(modifier.then(touch).height(48.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .tactilePressScale(interaction, enabled = enabled && onCheckedChange != null)
                .clip(KeyShape)
                .backlitKeySurface(
                    active = checked && enabled,
                    activeAlpha = ledAlpha,
                    enabled = enabled,
                    accentColor = cs.primary,
                    surfaceColor = cs.surfaceContainerLow,
                    borderIdle = cs.outline,
                    borderDisabled = cs.outlineVariant.copy(alpha = 0.55f),
                )
                .indication(interaction, LocalIndication.current)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PilotSquare(checked && enabled, color = cs.primary)
            Spacer(Modifier.width(6.dp))
            Text(if (checked) "ON" else "OFF", style = engravedStyle(), color = ink,
                modifier = Modifier.width(32.dp), maxLines = 1)
        }
    }
}

// ---------- Selectores: piloto en lugar del círculo y de la marca ----------

/**
 * Selector de una opción (sustituye al RadioButton): un recuadro de 1 dp con el piloto dentro, encendido en verde si
 * es la opción elegida. Como las teclas de selección de canal con LED.
 */
@Composable
fun RadioButton(selected: Boolean, onClick: (() -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val cs = MaterialTheme.colorScheme
    val touch = if (onClick != null) Modifier.selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick) else Modifier
    // Solo el piloto (1.17.0): apagado en gris, encendido en verde. Sin recuadro, para no confundirse con la casilla de
    // selección múltiple.
    Box(modifier.then(touch).size(24.dp), contentAlignment = Alignment.Center) {
        PilotSquare(selected, size = 11.dp, color = if (enabled) cs.primary else cs.outline)
    }
}

/**
 * Desplegable de frontal (1.17.0): fila a todo el ancho con contorno de 1 dp, piloto encendido si está abierta, el
 * rótulo en verde y el signo ▾ / ▴ a la derecha. No se confunde con un título: tiene forma de tecla y dice su estado.
 */
@Composable
fun Disclosure(label: String, expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val ledAlpha = rememberLedAlpha(expanded)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .tactilePressScale(interaction, enabled = true, pressedScale = 0.985f)
            .clip(KeyShape)
            .backlitKeySurface(
                active = expanded,
                activeAlpha = ledAlpha,
                enabled = true,
                accentColor = cs.primary,
                surfaceColor = cs.surfaceContainerLow,
                borderIdle = cs.outline,
                borderDisabled = cs.outlineVariant.copy(alpha = 0.55f),
            )
            .clickable(interactionSource = interaction, indication = LocalIndication.current, role = Role.Button, onClick = onToggle)
            .semantics { stateDescription = if (expanded) io.github.soundtouchradio.ui.Txt.s(io.github.soundtouchradio.R.string.ui_desplegado) else io.github.soundtouchradio.ui.Txt.s(io.github.soundtouchradio.R.string.ui_plegado) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PilotSquare(expanded)
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = cs.onSurface, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(if (expanded) "▴" else "▾", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
    }
}

/**
 * Tecla «+» (1.18.0; tinta desde la 1.19.0): cuadradito de 30 dp con contorno de 1 dp y el signo + en tinta, dentro de un área táctil
 * de 48 dp. Para acciones secundarias que no deben competir con el contenido (añadir emisora).
 */
@Composable
fun AddKey(onClick: () -> Unit, description: String, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier.size(48.dp)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(30.dp)
                .tactilePressScale(interaction, enabled = true, pressedScale = 0.96f)
                .clip(KeyShape)
                .indication(interaction, LocalIndication.current)
                .border(1.dp, MaterialTheme.colorScheme.outline, KeyShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("+", style = MaterialTheme.typography.titleMedium.merge(Readout), color = ink)
        }
    }
}

/** Selección múltiple (sustituye al Checkbox): mismo recuadro; el piloto lleno marca lo elegido. */
@Composable
fun Checkbox(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val cs = MaterialTheme.colorScheme
    val touch = if (onCheckedChange != null) Modifier.toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange) else Modifier
    Box(modifier.then(touch).size(24.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(16.dp).border(1.dp, if (enabled) cs.outline else cs.outlineVariant, RoundedCornerShape(2.dp)), contentAlignment = Alignment.Center) {
            if (checked) Box(Modifier.size(10.dp).background(if (enabled) cs.primary else cs.outline))
        }
    }
}

/** Marca de opción activa en chips y teclas segmentadas: piloto cuadrado nunca estirado por slots M3 (1.23.1). */
@Composable
fun SelectedPilot() {
    Box(Modifier.padding(end = 2.dp).size(12.dp), contentAlignment = Alignment.Center) {
        PilotSquare(true, size = 7.dp)
    }
}

/** Barra de avisos en chasis Braun con bisel hairline de 1 dp para no fundirse con la carcasa oscura (1.23.1). */
@Composable
fun BraunSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        androidx.compose.material3.Surface(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            shape = KeyShape,
            color = cs.inverseSurface,
            contentColor = cs.inverseOnSurface,
            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.78f)),
            shadowElevation = 4.dp,
        ) {
            Row(
                Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.inverseOnSurface,
                    modifier = Modifier.weight(1f),
                )
                data.visuals.actionLabel?.let { action ->
                    androidx.compose.material3.TextButton(onClick = { data.performAction() }) {
                        Text(action.uppercase(), style = engravedStyle(), color = cs.inversePrimary)
                    }
                }
            }
        }
    }
}

/**
 * Banco de teclas mutuamente excluyentes en lenguaje Braun (1.24.0):
 * sustituye por completo a SegmentedButton de Material en Ecualizador, Temporizador y Ajustes.
 */
@Composable
fun <T> SegmentedKeyBank(
    items: List<T>,
    selected: T,
    labelOf: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    descriptionOf: (@Composable (T) -> String)? = null,
    fontSizeSp: Float = 10f,
) {
    val cs = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { item ->
            val isSelected = item == selected
            val interaction = remember { MutableInteractionSource() }
            val ledAlpha = rememberLedAlpha(isSelected)
            val label = labelOf(item)
            val desc = if (descriptionOf != null) descriptionOf(item) else null
            Box(
                Modifier
                    .weight(1f)
                    .height(48.dp)
                    .selectable(
                        selected = isSelected,
                        interactionSource = interaction,
                        indication = null,
                        role = Role.RadioButton,
                        onClick = { onSelect(item) },
                    )
                    .semantics(mergeDescendants = true) {
                        if (desc != null) contentDescription = desc
                    },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .tactilePressScale(interaction, enabled = true)
                        .clip(KeyShape)
                        .backlitKeySurface(
                            active = isSelected,
                            activeAlpha = ledAlpha,
                            enabled = true,
                            accentColor = cs.primary,
                            surfaceColor = cs.surfaceContainerLow,
                            borderIdle = cs.outline,
                            borderDisabled = cs.outlineVariant.copy(alpha = 0.55f),
                        )
                        .indication(interaction, LocalIndication.current)
                        .padding(horizontal = 6.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    PilotSquare(isSelected, size = 6.dp)
                    Spacer(Modifier.width(5.dp))
                    Text(
                        label.uppercase(java.util.Locale.ROOT),
                        style = engravedStyle(TextUnit(fontSizeSp, TextUnitType.Sp)),
                        color = cs.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Barra de progreso o escaneo discreta estilo Braun (3 dp) en toda la app (1.23.1; curva orgánica y modo
 * determinado en 1.24.0 para Diagnóstico).
 */
@Composable
fun BraunScanBar(modifier: Modifier = Modifier, progress: Float? = null) {
    val cs = MaterialTheme.colorScheme
    val still = rememberReduceMotion()
    if (progress != null) {
        val clamped = progress.coerceIn(0f, 1f)
        val animated by animateFloatAsState(
            targetValue = clamped,
            animationSpec = tween(durationMillis = if (still) 0 else 180, easing = EmilEaseOut),
            label = "scanDet",
        )
        val frac = if (still) clamped else animated
        Canvas(modifier.fillMaxWidth().height(3.dp)) {
            drawRect(cs.surfaceContainerHighest, size = Size(size.width, size.height))
            if (frac > 0f) drawRect(cs.primary.copy(alpha = 0.78f), size = Size(size.width * frac, size.height))
        }
        return
    }
    val phase = if (still) 0.5f else run {
        val tr = rememberInfiniteTransition(label = "scan")
        val v by tr.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1_400, easing = EmilEaseInOut), RepeatMode.Reverse),
            label = "scanPos",
        )
        v
    }
    Canvas(modifier.fillMaxWidth().height(3.dp)) {
        val track = cs.surfaceContainerHighest
        val beam = cs.primary.copy(alpha = 0.65f)
        drawRect(track, size = Size(size.width, size.height))
        val segW = size.width * 0.28f
        val x = (size.width - segW) * phase
        drawRect(beam, topLeft = Offset(x, 0f), size = Size(segW, size.height))
    }
}
