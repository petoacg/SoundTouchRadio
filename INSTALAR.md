# Instalar SoundTouch Radio en tu móvil Android

Requiere **Android 8.0 o posterior**.

## A. Instalar el APK (recomendado)

1. Ve a la página de **[Releases](../../releases/latest)** en GitHub.
2. Descarga **`SoundTouchRadio-1.24.1.apk`** en tu móvil.
3. Abre la app **Archivos** → **Descargas** y toca el archivo APK.
4. Si Android lo pide, toca **Ajustes**, activa **Permitir de esta fuente** y vuelve atrás.
5. Pulsa **Instalar**. (Al no distribuirse por Google Play, puede aparecer un aviso de Play Protect; puedes elegir **Instalar de todas formas**.)
6. Abre **SoundTouch Radio**: puedes escuchar al instante en el móvil o Bluetooth, o vincular tu altavoz Wi-Fi Bose SoundTouch.

## B. Compilar desde Android Studio (opcional)

1. Instala **Android Studio** (estable actual).
2. Abre la carpeta del proyecto (la que contiene `settings.gradle.kts`) y espera a que Gradle termine de sincronizar.
3. Activa **Depuración por USB** en tu móvil y pulsa **▶ Run**.
4. Para generar el APK desde terminal: `./gradlew assembleDebug` (JDK 17).
