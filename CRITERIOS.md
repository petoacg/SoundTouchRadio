# Criterios estéticos y funcionales

Este documento fija la identidad, el criterio estético y las reglas de funcionamiento de **SoundTouch Radio**. Existe para que cualquier persona que toque este proyecto en el futuro entienda **qué quiere ser esta aplicación, qué evita expresamente y por qué ya tiene el aspecto que tiene**.

---

## 1. Qué es este objeto (y qué no es)

SoundTouch Radio **no es una aplicación genérica de streaming**. Es la reinterpretación contemporánea de un **instrumento radiofónico**: una síntesis de receptor de radioaficionado, sintonizador de alta fidelidad, mesa de mezclas y equipo de estudio de grabación de los años 70, 80 y 90, filtrada por la contención formal del diseño industrial alemán (Braun / Dieter Rams).

Se construye como **homenaje, nunca como caricatura**:

- **Sí** se hereda la gramática operativa de aquellos equipos: frontal sereno, serigrafías sobrias, pilotos luminosos con significado estricto, lectura monoespaciada, mandos permanentes y manejo físico deliberado.
- **No** se imitan sus materiales ni su volumen físico: nada de tornillos, plástico, aluminio cepillado, relieves 3D, reflejos, brillos, degradados ni texturas. Todo es plano, digital, geométrico y honesto.

El diseño actual está deliberadamente cerca de su forma definitiva. Cualquier cambio futuro debe añadir precisión o resolver una función concreta dentro de este mismo vocabulario, **sin alterar la paleta, la tipografía ni la calma del frontal**.

---

## 2. Principio de permanencia física

En un aparato real de estudio o radiofonía, **ningún mando aparece, desaparece ni se transforma en otro**:

1. **Botón de encendido (`⏻`)**: está siempre en su sitio y siempre es funcional, independientemente de la salida elegida (`MÓVIL`, `BT` o `WI-FI`).
2. **Botón de reproducción y pausa (`▶❚❚`)**: muestra siempre ambos símbolos grabados en el mismo mando, como en las pletinas, reproductores y mesas de la época. Nunca muta de `▶` a `❚❚` ni desaparece. Su estado se lee por su iluminación y por los pilotos del frontal.
3. **Botón de parada (`■`)**: permanece siempre en su hueco fijo. Cuando hay audio activo se marca en tinta clara; cuando está detenido o apagado queda atenuado, nunca oculto.
4. **Pilotos rotulados (`AIRE`, `ESPERA`, `DATOS`) y teclas del frontal (`MUTE`, `SLEEP`, `EQ`)**: ocupan siempre la misma posición. Se encienden, se atenúan o se desactivan, pero el tablero nunca salta ni cambia de geometría.
5. **La única superficie con movimiento textual es la ventana inferior (RDS)**: el desplazamiento pausado del texto cuando una emisora o estado no cabe en una línea evoca el sistema *Radio Data System* (RDS) de los receptores clásicos. Cuando el aparato está apagado, también ese desplazamiento se detiene por completo.

---

## 3. El lenguaje de los pilotos y los tres estados eléctricos

En un equipo clásico, el estado de la máquina se entiende de un vistazo por sus pilotos (las pequeñas luces testigo del frontal), no por carteles invasivos:

### Estado 1 · Apagado (en red / *mains standby*)
- Es el estado natural al abrir la aplicación en frío (salvo que la radio ya esté sonando en segundo plano, en cuyo caso el aparato refleja su estado real sin cortar el audio).
- **Solo permanece encendido el piloto del botón `⏻` en marfil cálido tenue** (`#D8D4C8` en oscuro / `#7B786E` en claro), como el testigo de corriente de un equipo enchufado a la red eléctrica pero apagado.
- No es oscuridad absoluta, sino un **apagón atenuado del cuadro de mandos**: presets, emisoras, ventana RDS, rejilla, fader y teclas quedan tenues e inactivos, y el texto RDS permanece inmóvil.
- Siguen operativos `⏻`, el selector físico de salida (`MÓVIL · BT · WI-FI`), el acceso al dispositivo activo y el menú principal.

### Estado 2 · Encendido en espera (`ESPERA`)
- Al pulsar `⏻`, el piloto de `⏻` pasa a **verde** con inercia óptica LED y el tablero recupera su contraste pleno.
- Se enciende el piloto `ESPERA` en **ámbar/ocre tenue**, mientras la rejilla, el fader y los presets permanecen en **gris suave neutro** (limpio y quieto, sin teñir la emisora ni el tablero).
- El visor RDS muestra la última emisora sintonizada en espera, lista para volver al aire al pulsar `▶❚❚` o cualquier emisora.

### Estado 3 · Al aire (`AIRE`)
- Cuando el sonido está confirmado (por el SoundTouch o por el reproductor local):
  - Piloto de `⏻` en **verde**.
  - Piloto `AIRE` en **verde**.
  - Mando `▶❚❚` con contorno retroiluminado en **verde** (interior limpio transparente, símbolo en tinta).
  - Mando `■` marcado en **tinta clara** (disponible para detener, sin verde ni rojo).
  - Emisora activa con anillo segmentado verde en su preset, piloto cuadrado verde en su fila y rejilla latiendo suavemente al nivel real de volumen.

---

## 4. Semántica estricta de color

Cada color tiene una sola responsabilidad y nunca se usa como decoración:

- **Verde Braun**: verdad confirmada y emisión activa (`⏻` encendido, `AIRE`, `▶❚❚` al aire, conexión confirmada).
- **Marfil / blanco cálido tenue**: exclusivo testigo de red eléctrica en `⏻` apagado (*mains standby*).
- **Ámbar / ocre tenue**: estado de espera en el piloto `ESPERA`.
- **Ámbar pleno**: avisos técnicos que requieren atención (`DATOS` móviles, `https`, `HLS`, `MUTE`, zona alta del fader desde 80 y los dos últimos segmentos de la corona).
- **Rojo**: exclusivamente fallos/errores o acciones destructivas aisladas (borrar). Nunca se usa como piloto de reposo ni como adorno.
- **Tinta clara / contorno**: mandos disponibles para la acción inmediata (`■` cuando hay audio, `▶❚❚` en espera, `+`).
- **Gris suave neutro**: mandos inactivos, tablero apagado y nivel quieto en detenido/pausa/espera.

---

## 5. Física analógica y manejo deliberado

Los controles críticos imitan la **seguridad mecánica** y el tacto físico de los mandos de estudio:

- **Fader de volumen**: solo responde al arrastrar su capuchón (`±24 dp`) en relativo; tocar en un punto vacío del carril no hace saltar el volumen (seguridad nocturna). Tiene curva cuadrática (`100 · p²`) para dar precisión fina en el tramo bajo nocturno, asienta con resorte sobreamortiguado (`0.88 / 600`) y devuelve clic háptico al cambiar de punto.
- **Selector de salida de 3 posiciones (`MÓVIL · BT · WI-FI`)**: conmutador deslizante compacto con tres topes grabados, piloto por posición, resorte sobreamortiguado (`0.88 / 600`) y clic háptico al cruzar cada tope. Por su tamaño compacto admite tanto **arrastre / *flick* con velocidad** como **toque directo** en la parada deseada.

---

## 6. Las tres salidas en pie de igualdad

El aparato trata por igual sus tres salidas de audio:

- **`MÓVIL`**: altavoz integrado del teléfono o auriculares con cable.
- **`BT`**: altavoces o auriculares Bluetooth emparejados y gestionados desde la propia app.
- **`WI-FI`**: altavoces Bose SoundTouch en la red local (API local + UPnP, sin nube de Bose).

Cuando la salida activa es `MÓVIL` o `BT`, la aplicación no sondea la red local en busca del altavoz Wi-Fi.

---

## 6b. Las 5 Normas Universales de coherencia (consolidadas en 1.23.0)

Toda pantalla, menú, hoja y función del aparato responde exactamente a las mismas cinco leyes:

1. **Geometría fija e inmutable y rótulos estables**: ninguna tecla, caja, visor ni filtro cambia de tamaño, anchura, forma ni texto al cambiar de estado (`USAR`, `SCAN`, `PUENTE`, `VER`, `COMPAT.`); ningún mando aparece o desaparece empujando la pantalla; toda pulsación visual queda estrictamente recortada dentro de su forma. Solo los visores RDS desplazan texto horizontalmente dentro de una ventana de tamaño constante.
2. **Teclas «Opción A · Contorno» (sin relleno ni neón)**: el verde y el ámbar nunca tiñen rótulos ni iconos ni rellenan el interior de la tecla; toda tecla activa en cualquier pantalla muestra interior limpio transparente, piloto nítido y contorno fino de `1 dp` (`44 %` oscuro / `62 %` claro) con trazo interior ultrafino (`0,5 dp` al `12 %`) a través de `backlitKeySurface`. Las coronas de 11 muescas están grabadas permanentemente en los 10 presets y se encienden solo al sonar con volumen abierto.
3. **Física mecánica estricta (nada se mueve solo)**: ningún deslizador ni barra de volumen cambia de posición por acción de un botón. `MUTE` corta la ganancia del reproductor y apaga los 20 pilotos de la escala manteniendo quieto el capuchón y la cifra atenuada; Play/Pausa/Stop, el apagado `⏻` y la desactivación Bluetooth conservan intactas las posiciones mecánicas de sus mandos.
4. **Visor de salida sin flecha y hoja unificada «Salida de audio»**: el visor superior derecho muestra el modelo real del teléfono (p. ej. `Pixel 10`, etiqueta `MÓV`), el dispositivo `BT` o el altavoz `WI-FI`, sin `▾`, y al pulsarlo abre siempre la misma hoja simplificada a 1 toque con las tres salidas en pie de igualdad y puertas explícitas (`GESTIONAR ↗`, `VINCULAR ↗`) a las pantallas avanzadas.
5. **Cuatro colores semánticos estrictos y avisos oscuros**: **verde piloto Braun** = encendido / conectado / sonando / activo confirmado; **marfil / blanco cálido tenue** = exclusivo testigo de red eléctrica en `⏻` apagado; **gris suave neutro** = apagado y estado detenido/pausa; **ámbar** = avisos (`MUTE`, `DATOS`, `https`) y `ESPERA`; **rojo** = solo errores. Los avisos temporales (`Snackbar`) usan el propio chasis oscuro del aparato en lugar de franjas blancas cegadoras.
6. **Tacto físico, inercia óptica y física sobreamortiguada (1.24.0)**: toda tecla ofrece micro-recorrido táctil en GPU (`tactilePressScale`, `0.97` sin desplazar geometría vecina), todo piloto LED y halo retroiluminado responde con inercia óptica (`90 ms` ON / `140 ms` OFF), los mandos deslizantes (`OutputDeck`, `VolumeBar`) usan resorte sobreamortiguado (`dampingRatio = 0.88`, `stiffness = 600`) con gestos interrumpibles de ≥ `48 dp` y las transiciones de pantalla siguen ritmo asimétrico (`200 ms` entrada / `130 ms` salida). Todo movimiento es `0 ms` con «Quitar animaciones».

---

## 7. Regla de oro para futuras modificaciones

Antes de proponer o añadir cualquier elemento, conviene hacerse cuatro preguntas:

1. *¿Tendría sentido en el frontal de un buen receptor o mesa de los años 80–90?*
2. *¿Mantiene la permanencia de los mandos o introduce saltos y cambios de forma innecesarios?*
3. *¿Respeta la semántica estricta de color (verde = confirmado/al aire, ámbar = espera/aviso, rojo = solo error)?*
4. *¿Añade claridad real al uso diario o es solo adorno?*

Si la respuesta a cualquiera de ellas falla, no pertenece a este frontal.
