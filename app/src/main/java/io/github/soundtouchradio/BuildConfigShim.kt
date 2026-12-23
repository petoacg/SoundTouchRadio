package io.github.soundtouchradio

/** Versión mostrada en Ajustes y Diagnóstico (sincronizada automáticamente con versionName de app/build.gradle.kts). */
object BuildConfigShim {
    val VERSION: String get() = BuildConfig.VERSION_NAME
}
