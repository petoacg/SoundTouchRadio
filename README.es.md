# SoundTouch Radio

*[Read in English](README.md)*

**Radio por internet libre y sin nube para Android (licencia MIT).**

Nació como respuesta al cierre de la nube de Bose SoundTouch (6 de mayo de 2026) para que los altavoces sigan funcionando sin cuentas ni servidores de terceros. Hoy va mucho más allá: funciona con **altavoces Wi-Fi Bose SoundTouch** en tu red local, con **cualquier altavoz o auricular Bluetooth** y directamente en **el propio móvil**, con acceso a **miles de emisoras de todo el mundo** y a tu **propia biblioteca de URLs de stream**.

<p align="center">
  <a href="https://github.com/petoacg/SoundTouchRadio/releases/latest">
    <img src="https://img.shields.io/badge/DESCARGAR_APK-v1.24.3-2A6F47?style=for-the-badge&logo=android&logoColor=E3E3E0&labelColor=1B1C1E" alt="Descargar APK v1.24.3">
  </a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/petoacg/SoundTouchRadio">
    <img src="https://img.shields.io/badge/ACTUALIZAR_CON-OBTAINIUM-1B1C1E?style=for-the-badge&logo=github&logoColor=8BD5A2&labelColor=2D2E30" alt="Instalar con Obtainium">
  </a>
  <a href="https://petoacg.github.io/SoundTouchRadio/">
    <img src="https://img.shields.io/badge/DEMO_WEB-INTERACTIVA-1B1C1E?style=for-the-badge&logo=googlechrome&logoColor=FFB870&labelColor=2D2E30" alt="Probar demo interactiva">
  </a>
</p>

<p align="center">
  <a href="https://github.com/petoacg/SoundTouchRadio/actions/workflows/android.yml">
    <img src="https://github.com/petoacg/SoundTouchRadio/actions/workflows/android.yml/badge.svg" alt="Android CI">
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-1B1C1E?style=flat&logo=android&logoColor=8BD5A2" alt="Android 8.0+">
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/Licencia-MIT-1B1C1E?style=flat" alt="Licencia MIT">
  </a>
  <a href="CHANGELOG.md">
    <img src="https://img.shields.io/badge/Cambios-v1.24.3-1B1C1E?style=flat" alt="Historial de cambios">
  </a>
  <a href="INSTALAR.md">
    <img src="https://img.shields.io/badge/Gu%C3%ADa-INSTALAR-1B1C1E?style=flat" alt="Guía de instalación">
  </a>
</p>

<!-- CAPTURAS-START -->
<p align="center">
  <table>
    <tr>
      <td align="center"><img src="docs/capturas/01-radio-wifi.png" width="230" alt="Consola principal reproduciendo en Bose SoundTouch 10"><br><sub><b>Radio al aire</b> · Wi-Fi y 10 presets</sub></td>
      <td align="center"><img src="docs/capturas/02-salidas.png" width="230" alt="Selector de salida de audio: móvil, Bluetooth y Wi-Fi"><br><sub><b>Salida de audio</b> · Móvil, BT y Wi-Fi</sub></td>
      <td align="center"><img src="docs/capturas/03-apagado-standby.png" width="230" alt="Consola en reposo con piloto marfil en el botón de encendido"><br><sub><b>Reposo (⏻)</b> · Piloto de red y fader fijo</sub></td>
    </tr>
    <tr>
      <td align="center"><img src="docs/capturas/04-buscar-emisoras.png" width="230" alt="Buscador mundial de emisoras radio-browser.info"><br><sub><b>Buscar emisoras</b> · radio-browser.info</sub></td>
      <td align="center"><img src="docs/capturas/05-sonido-eq.png" width="230" alt="Ecualizador de 5 bandas independiente por salida"><br><sub><b>Sonido (EQ)</b> · 5 bandas por salida</sub></td>
      <td align="center"><img src="docs/capturas/06-despertador.png" width="230" alt="Despertador semanal y puntual con radio"><br><sub><b>Despertador</b> · Semanal y una vez</sub></td>
    </tr>
  </table>
</p>
<!-- CAPTURAS-END -->

## Qué hace

- **Radio en altavoces Wi-Fi (Bose SoundTouch):** el altavoz descarga la emisora por sí mismo mediante la API local (puertos `8090`/`8091`); puedes cerrar la app y sigue sonando. Solo marca «sonando» cuando el propio altavoz confirma `PLAY_STATE`.
- **Móvil, auriculares y Bluetooth:** reproduce también en tu teléfono Android (altavoz interno, cable o **cualquier altavoz o auricular Bluetooth**), por Wi-Fi o datos móviles, con soporte nativo de **HTTPS y HLS**, controles en pantalla de bloqueo y pausa automática al desconectar la salida.
- **Emisoras de todo el mundo:** buscador integrado en el directorio abierto [radio-browser.info](https://www.radio-browser.info), con filtros por país, género y compatibilidad con el altavoz.
- **Biblioteca propia de URLs de stream:** añade, edita, ordena, importa y exporta tus emisoras (`JSON`, `M3U`, `PLS`). Incluye **10 presets** propios y 8 emisoras precargadas listas para usar (Onda Cero, RNE, RNE Clásica, RNE Radio 3, RNE Radio 5, Cadena SER, COPE y esRadio).
- **Emisoras HTTPS en SoundTouch:** el altavoz rechaza URLs `https://` directas, pero sigue redirecciones. La app resuelve la versión HTTP o usa un ligero **puente de redirección local** en el móvil (el audio nunca pasa por el teléfono).
- **Ecualizador por salida:** 4 perfiles rápidos (`Neutro`, `Voz`, `Graves`, `Noche`) y ajuste fino de 5 bandas (`Mío`) independientes para cada dispositivo móvil o Bluetooth.
- **Despertador y temporizador:** alarmas **semanal** y **de una vez** con subida gradual de volumen, más temporizador de apagado con desvanecimiento.
- **Configuración Wi-Fi sin la app de Bose:** asistente para conectar un SoundTouch recién restablecido a tu red doméstica.
- **Diagnóstico integrado:** estado real del altavoz, registro de peticiones e informe compartible sin MAC ni IP completas.

## Diseño y física de instrumento

SoundTouch Radio es un **homenaje discreto a los equipos de radiodifusión, receptores y mesas de estudio de los años 80 y 90**, sin pretender ser una imitación ni una caricatura retro: no hay texturas metálicas, perillas en relieve, reflejos de cristal, brillos LCD ni dígitos de 7 segmentos. Todo se construye con geometría plana, signos esquemáticos, tipografía monoespaciada (`IBM Plex Mono`) y la disciplina mecánica de un instrumento real.

- **Faders que se empujan, no se teletransportan:** la barra de volumen aplica seguridad nocturna —ignora cualquier toque en el carril vacío para evitar subidas bruscas a oscuras—. Solo responde al agarrar el tirador (`±24 dp`) y avanza en relativo (`dragTo`), sin saltos. Su recorrido usa una **curva cuadrática** (`volumen = 100 · p²`, inversa `p = √(v/100)`), de modo que el tramo bajo ofrece unas **3 veces más precisión física** que uno lineal.
- **Dinámica sobreamortiguada y gestos interrumpibles:** tanto el fader de volumen como el conmutador de salida de 3 topes (`MÓVIL · BT · WI-FI`, con lectura de velocidad para gestos rápidos *flick*) asientan con un **resorte sobreamortiguado** (`dampingRatio = 0.88`, `stiffness = 600`): movimiento firme, preciso y sin rebotes artificiales. Cada paso devuelve respuesta háptica (`TextHandleMove`).
- **Continuidad mecánica estricta (nada se mueve solo):** pulsar `MUTE` corta la ganancia y apaga los 20 pilotos LED de la escala, pero deja el capuchón y la cifra atenuada exactamente en su posición. Apagar con `⏻`, pausar o desconectar un Bluetooth jamás desplaza un deslizador por su cuenta.
- **Geometría fija y serigrafía inmutable:** igual que en un frontal físico, los rótulos grabados de las teclas nunca cambian de texto al cambiar de estado (`USAR`, `MUTE`, `SLEEP`, `EQ`, `SCAN`, `PUENTE`, `VER`, `COMPAT.`). El tamaño de las cajas, visores y filas permanece constante: ningún elemento salta ni empuja la pantalla.
- **El botón de encendido (`⏻`) y el testigo de red:** al abrir la app en frío (si nada suena ya), el frontal arranca en reposo atenuado. El único punto encendido es el testigo interior de `⏻` en **marfil cálido muy tenue** (`#D8D4C8` en oscuro / `#7B786E` en claro), como el piloto de *mains standby* de un equipo enchufado a la red eléctrica pero apagado. Al encender, pasa a verde y el cuadro recupera su contraste pleno.
- **Semántica estricta de pilotos y color:**
  - **Verde** (`#8BD5A2` oscuro / `#2A6F47` claro): exclusivamente estado confirmado o en marcha (`AIRE`, `⏻` encendido, salida conectada, preset activo).
  - **Marfil cálido tenue** (`#D8D4C8` / `#7B786E`): exclusivo testigo de red eléctrica en `⏻` apagado.
  - **Ámbar** (`#FFB870` / `#7A4600`): espera y avisos técnicos que requieren atención (`ESPERA`, `MUTE`, `DATOS`, `https`, y la zona alta del nivel desde 80 / los dos últimos segmentos del anillo).
  - **Rojo**: únicamente errores o acciones destructivas aisladas.
  - **Gris neutro y cavidad física**: los pilotos apagados muestran una cavidad hundida sutil, sin desaparecer ni flotar.
- **Inercia óptica LED y micro-tacto:** los pilotos y contornos retroiluminados (`1 dp` con doble trazo interior ultrafino) responden con inercia óptica (`90 ms` de encendido / `140 ms` de apagado). Las teclas ofrecen micro-recorrido táctil en GPU (`scale 0.97`, `100 ms` al pulsar / `160 ms` al soltar, curva `cubic-bezier(0.23, 1, 0.32, 1)`) y transiciones de pantalla asimétricas (`200 ms` entrada / `130 ms` salida). Todo se desactiva al instante (`0 ms`) si Android tiene activada la opción *Quitar animaciones*.

## Instalar

### Opción 1 — APK directo (GitHub Releases)

1. Descarga **`SoundTouchRadio-1.24.3.apk`** desde la **[última release](https://github.com/petoacg/SoundTouchRadio/releases/latest)** ([enlace directo al APK](https://github.com/petoacg/SoundTouchRadio/releases/download/v1.24.3/SoundTouchRadio-1.24.3.apk)).
2. Ábrela en tu móvil Android (8.0 o posterior), permite instalar apps desde esa fuente si Android lo solicita e instala.
3. Guía detallada: [INSTALAR.md](INSTALAR.md).

### Opción 2 — Actualizaciones automáticas con Obtainium

Si usas **[Obtainium](https://github.com/ImranR98/Obtainium)**, pulsa **[Añadir a Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/petoacg/SoundTouchRadio)** (o pega `https://github.com/petoacg/SoundTouchRadio`) para instalar y recibir actualizaciones automáticas directamente desde GitHub Releases.

### Compilar desde el código

Abre la carpeta en Android Studio o ejecuta con JDK 17:

```bash
./gradlew assembleDebug
./gradlew test   # 116 pruebas unitarias, incluido un altavoz simulado
```

## Compatibilidad

| Dispositivo | Estado |
|---|---|
| Cualquier móvil Android 8+, auriculares o altavoz Bluetooth | **Compatible** (reproductor local Media3 / ExoPlayer) |
| Bose SoundTouch 10 (firmware 27.0.6) | **Verificado** (vinculación, reproducción, HTTPS por redirección, volumen, despertador, temporizador y configuración Wi-Fi) |
| SoundTouch 20, 30, 300, Portable, Wave, SA-5 | Comparten la misma API local de Bose; pendientes de confirmar por usuarios |

*Nota:* los botones físicos de preset del propio altavoz dependían de la nube de Bose y no pueden controlarse localmente.

## Privacidad y red

- Sin cuentas, sin analítica, sin anuncios y sin telemetría remota.
- Tus emisoras, presets y ajustes se guardan únicamente en el móvil.
- La app solo se comunica con tu altavoz en la red local, con el servidor de la emisora que escuchas y, cuando buscas, con `radio-browser.info`.

## Licencia

Software libre bajo licencia [MIT](LICENSE). No afiliado a Bose Corporation; «Bose» y «SoundTouch» son marcas de sus respectivos propietarios.
