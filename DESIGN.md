---
name: SoundTouch Radio
description: Mando local para Bose SoundTouch con estética «Radio Braun»
colors:
  primary: "#2A6F47"
  primary-dark: "#8BD5A2"
  on-primary: "#FFFFFF"
  carcasa: "#ECEDEB"
  carcasa-dark: "#1B1C1E"
  ink: "#1A1C1D"
  ink-dark: "#E3E3E0"
  ink-muted: "#45474A"
  ink-muted-dark: "#C5C6C9"
  key-tonal: "#D9DDDF"
  key-tonal-dark: "#3F4447"
  panel: "#DFE0DE"
  panel-dark: "#2D2E30"
  outline: "#75777A"
  outline-variant: "#C5C6C4"
  warning: "#7A4600"
  warning-dark: "#FFB870"
  error: "#B3261E"
  error-dark: "#FFB4AB"
typography:
  title:
    fontFamily: "Roboto, sans-serif"
    fontSize: "22sp"
    fontWeight: 400
    lineHeight: 1.27
  station:
    fontFamily: "Roboto, sans-serif"
    fontSize: "16sp"
    fontWeight: 500
    lineHeight: 1.5
  body:
    fontFamily: "Roboto, sans-serif"
    fontSize: "14sp"
    fontWeight: 400
    lineHeight: 1.43
  data:
    fontFamily: "IBM Plex Mono, monospace"
    fontSize: "12sp"
    fontWeight: 500
    fontFeature: "tnum"
  key-number:
    fontFamily: "IBM Plex Mono, monospace"
    fontSize: "16sp"
    fontWeight: 500
    fontFeature: "tnum"
rounded:
  xs: "4dp"
  sm: "8dp"
  md: "12dp"
  lg: "16dp"
  xl: "24dp"
  full: "9999dp"
spacing:
  xs: "4dp"
  sm: "8dp"
  md: "12dp"
  lg: "16dp"
  xl: "24dp"
components:
  button-primary:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    rounded: "{rounded.full}"
  stop-key:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    rounded: "{rounded.full}"
    size: "56dp"
  preset-key-filled:
    backgroundColor: "{colors.key-tonal}"
    textColor: "{colors.ink}"
    typography: "{typography.key-number}"
    rounded: "{rounded.full}"
    size: "54dp"
  preset-key-empty:
    textColor: "{colors.ink-muted}"
    typography: "{typography.key-number}"
    rounded: "{rounded.full}"
    size: "54dp"
  now-playing-panel:
    backgroundColor: "{colors.panel}"
    rounded: "{rounded.lg}"
    padding: "16dp"
  pilot-light:
    backgroundColor: "{colors.primary}"
    rounded: "{rounded.full}"
    size: "10dp"
---

> **Criterios del autor:** la filosofía estética y funcional completa (inspiración radiofónica de los 70–90, permanencia de mandos, lenguaje de pilotos y estados eléctricos) está documentada en **[CRITERIOS.md](CRITERIOS.md)**.

# Design System: SoundTouch Radio

## Overview

**«Radio Braun».** La app es un aparato de radio de sobremesa bien diseñado, no un reproductor de streaming: carcasa gris fría, texto casi negro, un único color de mando y orden estricto. La estructura, la navegación y los controles son Material 3 nativo; el mundo solo aporta paleta, tipografía, densidad y un gesto propio. Rechaza la plantilla del sector (fondo negro, carátula gigante, ecualizador neón) y la radio retro de madera.

Principio rector: **el verde es luz de estado vivo**: lo que está en marcha, elegido, activado o confirmado por el altavoz (1.19.0, formulado por el usuario). **Las acciones van en tinta.** Nada se pinta de verde por decoración ni por ser pulsable.

**Instrumento (1.12.0; 1.13.0, pedido del usuario).** Homenaje discreto a las mesas de sonido y los equipos de radiofonía de los 70 a los 90: mandos redondos con corona de segmentos, pilotos rotulados, faders con su carril y su escala, displays fijos con rótulos que se desplazan despacio. **Un panel nunca cambia de tamaño.** Todo se dibuja de forma esquemática y sintáctica (1.14.0): signos, no dibujos; nada de relieve, sombras ni estrías.

**Regla de los rótulos (1.14.0):** un frontal técnico rotula sus teclas, no las ilustra. En el panel no hay pictogramas de consumo (altavoz, barritas, luna): las teclas dicen **MUTE**, **SLEEP** y **EQ**. Los únicos signos permitidos son los de transporte (❚❚ ▶ ■), que sí llevan los equipos. La app se lee como el frontal de un equipo técnico (receptor, transistor profesional, sintetizador) con raíz digital: zonas rotuladas, teclado de memorias, ventana de lectura, escala graduada y cifras en lectura. Nunca se imita el objeto físico: nada de perillas, diales, LCD con brillo, fuentes de 7 segmentos, líneas de barrido ni texturas.

## Sistema del frontal (1.15.0)

Toda la app es **un mismo aparato**. Las piezas viven en `ui/components/Controls.kt` e `Instrument.kt` y sustituyen a los controles de Material con el mismo nombre y la misma firma, así que la coherencia es estructural: ninguna pantalla puede salirse del lenguaje.

**De la parte al todo:**

| Nivel | Pieza | Regla |
|---|---|---|
| Signo | Piloto cuadrado | Único indicador de estado. Verde = activo o confirmado; ámbar tenue = espera; ámbar = aviso; rojo = fallo; gris = apagado. Sustituye a ✓, a los círculos de selección y a la píldora de los interruptores. |
| Signo | Rótulo serigrafiado | Mayúsculas en Plex Mono con 0,08 em: teclas (MUTE, SLEEP, EQ, SCAN, DIAG, NOMBRE, VER, CLR), etiquetas (WPA, ALARMA, 1 VEZ, DIR, URL, ARCH) y los pilotos del display (AIRE, ESPERA, DATOS). |
| Signo | Signos de equipo | Los únicos dibujos permitidos: transporte (❚❚ ▶ ■), encendido ⏻, ▾ / ▴ de desplegable, + de añadir, ⋮ y la flecha Atrás del sistema. |
| Pieza | Tecla «+» | Cuadradito de 30 dp con contorno de 1 dp y el signo + en tinta (1.19.0; en la 1.18.0 fue ámbar y se retiró porque el ámbar significa espera). Acción secundaria discreta que no compite con el contenido. Área táctil de 48 dp. |
| Pieza | Tecla | Rectángulo de radio 4 dp (`KeyShape`), nunca píldora ni sombra. Rótulo **serigrafiado**: mayúsculas en Plex Mono de 12 sp, como ALARMA y MUTE (1.19.0). **Principal: rellena en tinta** (clara en oscuro, negra en claro) con letra en el color de fondo. **Secundaria: contorno de 1 dp y rótulo en tinta.** Ninguna acción es texto suelto (1.17.0) ni verde (1.19.0). |
| Pieza | Desplegable | Fila a todo el ancho con contorno de 1 dp, piloto (verde si está abierta: es un estado), rótulo en tinta y letra normal (es una pregunta) y ▾ / ▴ en tinta. El rótulo no cambia al abrir. |
| Pieza | Interruptor | Tecla de 1 dp con piloto y ON / OFF. |
| Pieza | Selector | Una opción: solo el piloto (gris o verde). Varias: recuadro de 1 dp con el piloto dentro (1.17.0). |
| Pieza | Escalas | Fader esquemático con regla; escala de pilotos de nivel (volumen) y de señal (Wi-Fi, en escalera). |
| Conjunto | Zona rotulada | `PanelLabel` en mayúsculas con su línea hasta el borde. |
| Conjunto | Display | Ventana de lectura de tamaño fijo con pilotos rotulados. |
| Conjunto | Frontal | El panel «Ahora suena»: tres franjas fijas (lectura y transporte · fader · teclas rotuladas). |

## Colors

### Primary
- **Verde piloto** (`#2A6F47` claro, `#8BD5A2` oscuro): acción principal (Stop, «Usar este altavoz», «Vincular»), luz piloto, puntos encendidos de la rejilla y el texto «Sonando». Contraste 5,2:1 sobre la carcasa clara y 9,9:1 sobre la oscura.

### Tertiary
- **Ámbar de aviso** (`#7A4600` / `#FFB870`): avisos de stream (https, HLS, redirección a https) y el piloto DATOS. Siempre con texto.
- **Ámbar tenue de espera** (1.13.0; el ámbar al 62 %, `standbyColor()`): el piloto de *standby* de los equipos clásicos. Listo, detenido, en pausa o en reposo: rejilla quieta, piloto ESPERA y palabra de estado. No late.

### Neutral
- **Carcasa** (`#ECEDEB` / `#1B1C1E`): fondo de toda la app; gris frío, sin calidez.
- **Tinta** (`#1A1C1D` / `#E3E3E0`) y **tinta atenuada** (`#45474A` / `#C5C6C9`, 7,9:1 y 10:1).
- **Panel** (`#DFE0DE` / `#2D2E30`): «Ahora suena», un escalón tonal por encima de la carcasa.
- **Tecla tonal** (`#D9DDDF` / `#3F4447`): presets asignados.

### Named Rules
- **Regla del piloto:** verde = el altavoz confirma que suena (es el botón ON de canal de las mesas de emisión). Ámbar tenue = en espera. Ámbar pleno = aviso. Gris = sin altavoz o pendiente. Rojo = fallo.
- **Regla del color único:** no hay un segundo acento. El color dinámico (Material You) es una opción del usuario y está desactivado por defecto.

## Typography

Dos voces (1.12.0; en toda la app desde la 1.13.0: `Tabular` es Plex Mono, y `ProseNumbers` deja en Roboto las frases con cifras). **Roboto** del sistema para todo lo que se *nombra* (títulos, emisoras, textos), con la escala de Material 3 en sp. **IBM Plex Mono** (incluida en la app, SIL OFL 1.1; licencia en `docs/LICENCIA-IBM-Plex-Mono.txt`; nunca se descarga) para lo que se *mide*: números de canal y de preset, códec y kbps, estado en la ventana de lectura, volumen y escala. Estilo `Readout` en `Theme.kt`. Las demás pantallas siguen con Roboto y `tnum` hasta que se extienda el lenguaje.

### Hierarchy
- Título de pantalla: titleLarge (TopAppBar).
- Rótulos de panel en Radio (1.12.0, `PanelLabel`): «PRESETS», «EMISORAS» en labelMedium, mayúsculas con 0,14 em de espaciado, tinta atenuada, y una línea de 1 dp en outlineVariant hasta el borde o hasta la acción de la sección. Es la serigrafía que delimita zonas del frontal. El resto de pantallas sigue con titleSmall (`SectionTitle`) hasta extenderlo.
- Nombre de emisora: bodyLarge / titleMedium en el panel.
- Datos técnicos: labelMedium tabular, alineados a la derecha.

### Named Rules
- **Regla de las cifras:** todo número que pueda cambiar o compararse lleva `tnum`.

## Layout

Rejilla de 8 dp. Márgenes laterales de 16 dp. Presets en una rejilla de 5×2 repartida a lo ancho. La lista de emisoras queda entre los presets y el panel «Ahora suena», anclado abajo con los insets de la barra de navegación. «Añadir» va en la cabecera de «Emisoras» (sin FAB: tapaba filas sobre el panel, 1.6.2). Edge-to-edge.

## Elevation & Depth

Sin sombras decorativas: la profundidad es tonal. La carcasa, el panel (surfaceContainerHigh) y los contenedores de hojas y avisos son escalones de gris. No hay ninguna sombra (desde la 1.6.2, sin FAB).

## Shapes

Radios de 4/8/12/16/24 dp. Los mandos de reproducción y las teclas de preset son circulares. El panel «Ahora suena» tiene 24 dp arriba. Los avisos usan 12 dp.

## Components

### Buttons
- Teclas rectangulares de radio `4 dp` (`KeyShape`) con serigrafía en IBM Plex Mono y micro-tacto GPU (`0.97`).
- Teclas activas con acabado **Opción A · Contorno** (`backlitKeySurface`): interior transparente, piloto cuadrado con inercia óptica LED (`90/140 ms`) y contorno fino de `1 dp` (`44 %` oscuro / `62 %` claro) con doble trazo interior (`0,5 dp`).
- Transporte en el panel: `▶❚❚` y `■`, círculos permanentes de `48 dp` con contorno de `1 dp`; `▶❚❚` enciende su contorno en verde al aire y `■` permanece en tinta clara disponible para detener (nunca verde ni relleno).

### Módulo de salida (`OutputDeck`)
- Izquierda (47 %): conmutador deslizante de 3 paradas (`MÓVIL · BT · WI-FI`) con resorte sobreamortiguado (`0.88 / 600`), clic háptico, arrastre/*flick* y toque directo.
- Derecha (53 %): visor empotrado de tamaño fijo sin flecha `▾`, con piloto cuadrado, etiqueta de bus (`MÓV`, `BT`, `WI-FI`) y nombre del dispositivo real (p. ej. `Pixel 10`, altavoz BT o SoundTouch). Al pulsar abre la hoja unificada «Salida de audio».

### Cards / Containers
- Avisos: superficie de 12 dp en tertiaryContainer (aviso) o errorContainer (fallo), con texto de causa y una única acción alineada a la derecha. Sin bordes laterales de color.

### Inputs / Fields
- OutlinedTextField de Material. URL e IP en cifras tabulares, con texto de ayuda siempre visible.

### Navigation
- Pila de pantallas con NavHost y fade-through de 200 ms (instantáneo con «Quitar animaciones»).
- Gesto Atrás predictivo activado.
- Hojas inferiores para altavoces y presets.

### Teclas de preset (1.13.0: mandos de mesa)
- **Circulares** (son identidad: los mandos de una mesa de sonido son redondos; las cuadradas de la 1.12.0 se retiraron). 54 dp, número en Plex Mono dentro y el nombre (hasta 2 líneas) debajo.
- Asignada: tonal. Libre: contorno de 1 dp y **sin etiqueta**; la descripción accesible explica que se asigna manteniendo pulsado.
- Sonando: **corona de 11 segmentos** en 270° alrededor (70 dp), abierta abajo, como el anillo de LED de un potenciómetro: enciende tantos segmentos como el volumen real del altavoz; los dos últimos en ámbar. Las demás teclas reservan el hueco.
- Tocar reproduce; mantener pulsado abre las opciones.

### Rejilla de perforaciones (gesto propio)
- Canvas de 6×6 puntos (64 dp en el panel), que se llena desde abajo en proporción al volumen.
- **Sonando:** los puntos encendidos son verdes y laten (alfa 0,72–1, 1,4 s).
- **Cargando:** una fila verde barre la rejilla.
- **Detenido:** gris.
- **Error:** contorno rojo en todos los puntos.
- Estática con «Quitar animaciones». Tiene descripción para TalkBack.

### Encendido (`⏻`)
- Tecla permanente de 48 dp en la barra superior en las tres salidas (`MÓVIL`, `BT`, `WI-FI`), con piloto cuadrado interior e inercia óptica LED (`90/140 ms`).
- Encendido confirmado: piloto **verde** y contorno retroiluminado (Opción A · Contorno). En reposo/apagado (*mains standby*): piloto **marfil cálido tenue** (`#D8D4C8` oscuro / `#7B786E` claro) y contorno neutro. Cambiando: anillo de progreso, no se puede pulsar. Sin conexión en Wi-Fi: desactivado (si no hay ningún altavoz vinculado, pulsar abre «Vincular»).
- Sin diálogo de confirmación (se deshace con otro toque).

### Configurar la Wi-Fi
- Asistente de cinco pasos con la misma lista de luces piloto que la vinculación (componente `StepList` compartido).
- Una sola acción verde por etapa: «Conectar con el altavoz», «Enviar a SoundTouch», «Usar este altavoz».
- Redes con candado (protegida) y barras de señal de Material; «Otra red…» para redes ocultas; contraseña con mostrar/ocultar.
- Espera de 30 s con la rejilla de perforaciones en barrido y la cuenta atrás en grande, en cifras tabulares.
- Dos puertas al mismo flujo, con igual dignidad: «Conectar con el altavoz» (aviso de Android) y «Abrir ajustes de Wi-Fi» (conectarse a «Bose ST 10 (…)» y volver; la app lo detecta al volver y continúa). Tras un fallo de conexión, las dos siguen ahí («Reintentar» y «Abrir ajustes de Wi-Fi»).
- El formulario web del propio altavoz (192.0.2.1) es un último recurso, plegado bajo «Si nada de esto funciona…».

### Renombrar altavoz
- Icono de lápiz en cada altavoz de la hoja de altavoces → diálogo con el nombre; se guarda en el propio altavoz. No admite & < > (rompen la reproducción UPnP).

### Despertador
- Hora en grande (displayLarge, cifras tabulares), como un despertador de mesa; al tocarla se abre el selector de hora de Material.
- Días L M X J V S D como teclas redondas de 44 dp: tonal = suena; contorno = no suena (mismo lenguaje que las teclas de preset).
- Emisoras con su número de preset a la derecha; volumen al despertar con su cifra; interruptor «Subir el volumen poco a poco».
- En Radio, con el despertador activado: fila «7:30 · L–V · Cadena SER» con icono de alarma, encima del teclado.
- El interruptor de activación es un control Material (usa el color primario como cualquier interruptor); no es una luz piloto.
- Desde la 1.7.0, dos pestañas: «Semanal» (la rutina) y «Una vez» (fecha concreta con el selector de fecha de Material). Conviven: una alarma suelta no obliga a desmarcar la rutina. El interruptor de la barra es el de la pestaña visible, y la pestaña lleva un icono de alarma cuando la suya está activada. Días marcados: relleno tonal y borde de 2 dp en el color del texto.
- En Radio, la fila muestra la alarma que suena antes; si es «Una vez», debajo dice que después sigue la semanal.

### Buscar emisoras (1.7.0)
- Pantalla propia con campo de búsqueda, chip de país (menú; España por defecto), «Solo compatibles» (activado: oculta HLS, caídas y formatos que el altavoz no reproduce) y chips de género.
- Filas sin logotipos (son imágenes de terceros): nombre; «ES · MP3 · 128 kbps · etiquetas» en cifras tabulares; «Guardada» si ya está en la lista.
- Al tocar una fila: «Probar en el altavoz» (contorno) y «Guardar» (relleno). La luz piloto de la fila se pone verde solo si el altavoz confirma que suena.
- «Guardar» abre una hoja: solo en la lista (por defecto) o en una tecla, con las libres primero.
- «+ Añadir» de Radio abre una hoja con tres entradas: buscar en el directorio, escribir una URL o importar archivo.

### Hojas inferiores
- Siempre se abren desplegadas del todo. El margen inferior es el mayor entre la barra de navegación de la ventana principal y la de la hoja, más 16 dp.

### Temporizador
- Tecla rotulada `SLEEP` en la tira inferior del panel (compacta a la izquierda junto a `MUTE` y `EQ`): contorno neutro si está inactiva; piloto verde y contorno retroiluminado si hay un temporizador activo.
- Hoja «Apagar en…»: banco de teclas `SegmentedKeyBank` con 15/30/45/60/90 min en cifras tabulares, interruptor de bajada gradual y acción «Iniciar».
- Estado en el panel: «Sonando · se apaga en 23 min».
- Durante la bajada final, la rejilla refleja el volumen real.

### Vista ancha (≥ 600 dp)
- Izquierda (45 %): «Ahora suena» como tarjeta (24 dp en las cuatro esquinas) y debajo el teclado. Derecha (55 %): emisoras.

### Panel «Ahora suena» (1.12.0; fijo desde la 1.13.0)
- Esquinas de 16 dp y una junta de 1 dp (outlineVariant al 60 %) en el borde: pieza de la misma carcasa.
- **Tamaño fijo.** No crece ni encoge con el estado ni con el nombre de la emisora. Los avisos (https, fallo con su acción y «No responde en la red» con la tecla BUSCAR) van en una franja **encima** del panel, nunca dentro, sobre fondo opaco para que no asome la lista. **En reposo no hay franja** (1.20.0): lo dicen el ámbar, el piloto ESPERA y «Altavoz en reposo», y el ⏻ de la barra superior pasa a tinta clara porque es la acción que toca.
- **Ventana de lectura:** rectángulo de 8 dp en surfaceContainerLowest con borde de 1 dp, plano y sin brillo, con tres líneas fijas:
  1. nombre (Roboto), una sola línea;
  2. estado · formato · temporizador (Plex Mono), una sola línea;
  3. **pilotos rotulados** (cuadradito de 7 dp y rótulo en mono de 9 sp): **AIRE** (verde), **ESPERA** (ámbar tenue) y, con «Este móvil», **DATOS** (ámbar). Nunca aparecen ni desaparecen: se encienden o quedan apagados.
- Si una línea no cabe, se **desplaza despacio** (22 dp/s, 2 s de espera, 4 s entre pasadas), como el rótulo de un display de matriz de puntos. Con «Quitar animaciones», puntos suspensivos.
- Tres franjas fijas (1.14.0; consolidadas en 1.24.x):
  1. rejilla de 56 dp, ventana de lectura y **transporte** en huecos fijos (`▶❚❚` y `■`, círculos de `48 dp` con contorno de 1 dp; `▶❚❚` ilumina su contorno en verde al aire y `■` queda en tinta clara). Un mando se desactiva, no desaparece;
  2. **fader** a todo el ancho con la cifra a la derecha;
  3. **tira de teclas rotuladas** `MUTE · SLEEP · EQ` compactas a la izquierda (permanencia física: `EQ` siempre presente, atenuado en `WI-FI`): rectángulo de 1 dp, rótulo en Plex Mono y piloto cuadrado de 6 dp con inercia óptica LED (`MUTE` en ámbar, `SLEEP` y `EQ` en verde).
- Animación: solo el latido de la rejilla y el desplazamiento lento del texto. Sin colores nuevos.

### Volumen (1.8.0; 1.9.0)
- Panel en dos filas (1.9.0). Arriba, la rejilla, la emisora y su estado, y los controles: temporizador, pausa y Stop, todos de 48 dp con 4 dp entre ellos. Abajo, silencio · barra larga · cifra. Sin teclas − / + (las hubo en la 1.8.x); la barra larga da el recorrido fino.
- La cifra (Plex Mono, titleSmall) tiene dos estados: tenue mientras está pedida y normal cuando el altavoz confirma el valor. No es verde: el verde queda para la luz piloto.
- Escala graduada bajo la pista (1.12.0): una marca cada 10 en su posición real de la curva (más juntas arriba), más larga en 0, 50 y 100, con esas tres cifras en Plex Mono de 9 sp.
- **Fader esquemático** (1.14.0): carril de 2 dp con el tramo recorrido en verde; capuchón plano de 8 × 22 dp (radio 1,5 dp) en tinta, con una muesca índice verde de 2 dp que lo cruza. Sin estrías, borde ni relieve. El mismo fader (`FaderSlider`) se usa en el volumen del despertador y, en vertical y sin verde, en el ajuste fino del ecualizador.
- **Escala de pilotos** (1.14.0) sobre el carril del volumen: 20 cuadraditos de 6 dp que se encienden hasta donde está el capuchón (verde; ámbar desde la posición del 80). No reaccionan al sonido: repiten, de reojo y desde lejos, el nivel puesto a mano. Con MUTE se apagan.
- El tamaño del paso de los botones del móvil se elige en Ajustes → Volumen (1, 2, 3 o 5).
- La barra solo se mueve arrastrando el tirador, en relativo. Un toque en la pista no salta (seguridad nocturna, 1.8.2).
- La barra usa una curva (volumen = 100·p²): el tramo bajo, el de la noche, ocupa más recorrido. Vibración en cada punto.
- Los botones de volumen del móvil mueven el altavoz de punto en punto con la app abierta y, mientras suena, también con la pantalla bloqueada (sesión multimedia remota, sin notificación).

### Pantalla Radio (1.9.0)
- Despertadores (1.9.1): una línea por cada alarma activada, ordenadas por hora. Semanal con icono de alarma; «una vez» con icono de calendario y «· una vez». La próxima va en onSurface y la otra en onSurfaceVariant.
- Etiquetas de preset siempre con dos líneas reservadas, para que las teclas queden alineadas.
- Rótulos de panel (`SectionTitle` = `PanelLabel` desde la 1.13.0) en **todas** las pantallas.
- Filas de emisora (1.12.0): columna de canal a la izquierda con la luz piloto (8 dp) y el número de memoria en Plex Mono; el número ya no desaparece cuando suena. Línea secundaria en lectura: «códec · kbps» (el dominio solo si no se conoce el formato), con los avisos https y HLS en ámbar al principio. A la derecha, solo ⋮.
- Entre el encendido y el chip del altavoz, 8 dp.
- **Decisión del usuario (10 de noviembre de 2026):** el verde se queda tal como está, también en Stop, en la barra de volumen y en «Añadir». No proponerlo como hallazgo en futuras auditorías.

### Pantalla de bloqueo y persiana (1.9.1; frontal desde la 1.16.0)
- Android dibuja el reproductor del sistema con su propia letra, colores y botones; la app solo controla la imagen de fondo. Esa imagen es el **frontal** (`PanelArt`, 960 × 480): rejilla de perforaciones a la derecha llena según el volumen, pilotos rotulados AIRE / ESPERA en Plex Mono encima y la escala de 20 pilotos con su carril abajo. Verde en el aire; ámbar tenue en pausa; la escala en ámbar desde el 80. La zona izquierda queda lisa para el título del sistema. Igual con el SoundTouch y con «Este móvil».
- Notificación multimedia de Android con la sesión de la app: título = emisora, subtítulo = «Suena en SoundTouch 10», acciones pausa/continuar y detener. Icono pequeño: la rejilla de perforaciones. Carátula: la rejilla en gris con la fila inferior verde.
- Solo mientras suena o está en pausa; al detener, desaparece.

### Emisoras solo https (1.9.6)
- Ajustes: interruptor «Emisoras que solo emiten por https», activado por defecto, con una línea que explica el puerto local.
- Diagnóstico: luz verde («activado» o «verificado») o gris («desactivado»), botón «Probar redirección» y, en el registro, líneas «PUENTE».
- Si una emisora solo https falla con el puente desactivado, el aviso de error ofrece «Activar el puente y reintentar».

### Este móvil (1.10.0)
- Chip de la barra: con «Este móvil» muestra un icono de teléfono en lugar de la luz piloto, y el texto «Este móvil». La hoja se llama «Dónde suena»: los altavoces vinculados y, debajo, «Este móvil» con la salida actual.
- El panel trata al móvil como un altavoz más: título «Este móvil · Edifier R1855DB», el mismo verde de «Sonando» (confirmado por el reproductor), pausa siempre y sin botón de encendido. Fuera de la Wi-Fi, una línea ámbar: «Usando datos móviles».

### Sonido (1.10.2)
- Botón de ecualizador en la fila de controles del panel, solo con «Este móvil».
- Hoja «Sonido»: selector segmentado con los cuatro ajustes, y «Ajuste fino» plegado con deslizadores verticales en gris (sin verde), cifra en dB arriba y frecuencia abajo, en cifras tabulares, como el ecualizador gráfico de un equipo de música.
- Despertador sin emisora: la línea en ámbar (tertiary), «sin emisora: toca para elegir una».

### Luz piloto
- Punto de 10 dp (8 dp en listas densas).
- Misma semántica en el chip, las filas, los presets, los pasos de vinculación, el banco de pruebas y el registro.

## Do's and Don'ts

### Do:
- Usar el verde solo para lo confirmado y para la acción principal.
- Dar a cada fallo su causa y una acción concreta.
- Alinear los datos técnicos a la derecha, con cifras tabulares.
- Aislar Borrar al final del menú, tras un separador y en rojo.

### Don't:
- No dibujar perillas, carcasas, plástico ni texturas: el mundo no se disfraza. El carácter de instrumento sale de rótulos, rejilla, escalas y cifras, nunca de imitar el objeto.
- No usar un segundo color de acento ni gradientes.
- No marcar «http» como si fuera noticia: solo se marcan https y HLS.
- No usar sombras como decoración.
