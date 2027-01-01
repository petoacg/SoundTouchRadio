# Historial de cambios

- **1.24.3**: **preparación completa para F-Droid e IzzyOnDroid.**
  - Desactivado el bloque `dependenciesInfo` en el APK/Bundle release para builds limpios y reproducibles sin metadatos de Google Play.
  - Añadida la estructura completa `fastlane/metadata/android/` en español e inglés (descripciones, notas de versión, icono 512×512, gráfica promocional Braun 1024×500 y capturas reales).
  - Demo web interactiva alineada con los cambios de diseño y física de la app.

- **1.24.2**: **pulido técnico, coherencia Braun y APK más ligero.**
  - **Estética y física de instrumento:** pilotos cuadrados con cavidad física e inercia óptica LED (`90 / 140 ms`) unificados en toda la app (incluidas `EMISORAS` y `Buscar emisoras`), inercia óptica LED en el testigo marfil/verde de `⏻`, micro-tacto GPU en `+`, rótulo `NOMBRE` en «Salida de audio», serigrafía neutra en la carátula de pantalla de bloqueo y actualización en caliente de «Quitar animaciones».
  - **Rendimiento y APK ligero:** eliminada la dependencia `material-icons-extended` sustituyendo los 2 únicos iconos usados por vectores propios; compresión de carátula fuera del hilo principal y caché de `PanelArt` respetada al ajustar el volumen.
  - **Fiabilidad y batería:** polling de volumen local acotado a primer plano o reproducción activa, `WAKE_MODE_NETWORK` en ExoPlayer para el temporizador de apagado en móvil, renovación de `WakeLock` en `SleepTimerService`, `goAsync()` en los botones de notificación, protección de reconexión en `SoundTouchSocket`, cancelación limpia y error traducido en `RadioBrowser`, y puente de redirección HTTPS enlazado a la IP Wi-Fi local.

- **1.24.1**: **primera versión estable pública.**
  - Radio sin nube en altavoces Wi-Fi **Bose SoundTouch** (API local `8090`/`8091`, confirmación real de reproducción, puente de redirección HTTPS y asistente Wi-Fi sin la app de Bose).
  - Reproducción directa en el **móvil, auriculares y cualquier altavoz Bluetooth** (Wi-Fi y datos móviles), con soporte HTTPS/HLS y controles en la pantalla de bloqueo.
  - Buscador mundial en **radio-browser.info** y biblioteca propia de URLs de stream (`JSON`, `M3U`, `PLS`) con **10 presets** y 8 emisoras precargadas.
  - **Diseño y física de instrumento (homenaje a los años 80–90):** faders con arrastre relativo de seguridad nocturna y curva cuadrática (`100 · p²`), resorte sobreamortiguado (`0.88 / 600`), continuidad mecánica estricta, rótulos serigrafiados inmutables, piloto de red en marfil cálido en `⏻` apagado e inercia óptica LED (`90 / 140 ms`).
  - **Ecualizador de 5 bandas** independiente por salida, **despertador** semanal y de una vez, **temporizador** con bajada gradual de volumen, interfaz ES/EN, tema oscuro/claro y **Diagnóstico** integrado.
