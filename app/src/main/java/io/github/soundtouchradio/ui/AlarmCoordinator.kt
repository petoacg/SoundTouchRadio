package io.github.soundtouchradio.ui

import android.app.Application
import io.github.soundtouchradio.AlarmScheduler
import io.github.soundtouchradio.AlarmService
import io.github.soundtouchradio.AppContainer
import io.github.soundtouchradio.R
import io.github.soundtouchradio.data.AlarmSettings
import io.github.soundtouchradio.data.OnceAlarm
import io.github.soundtouchradio.data.Settings
import io.github.soundtouchradio.data.SpeakerRecord
import io.github.soundtouchradio.data.Station
import io.github.soundtouchradio.player.AlarmPlan
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Coordinador interno del despertador semanal y de una vez (escindido de AppViewModel en 1.24.0).
 * Conserva exactamente el mismo contrato de persistencia, programación y notificaciones.
 */
internal class AlarmCoordinator(
    private val app: Application,
    private val c: AppContainer,
    private val presets: () -> List<Station?>,
    private val stations: () -> List<Station>,
    private val activeSpeaker: () -> SpeakerRecord?,
    private val settings: () -> Settings,
    private val snack: (Snack) -> Unit,
) {
    fun saveAlarm(a: AlarmSettings, announce: Boolean = false) {
        val filled = a.copy(
            stationId = a.stationId ?: presets().firstOrNull { it != null }?.id ?: stations().firstOrNull()?.id,
            speakerId = a.speakerId ?: activeSpeaker()?.id,
        )
        c.settings.update { it.copy(alarm = filled) }
        reschedule(announce && filled.enabled, AlarmPlan.nextTrigger(filled, ZonedDateTime.now()))
    }

    fun saveOnce(o: OnceAlarm, announce: Boolean = false) {
        val now = ZonedDateTime.now()
        val weekly = settings().alarm
        val stale = o.date == null || runCatching { LocalDate.parse(o.date) < now.toLocalDate() }.getOrDefault(true)
        val filled = o.copy(
            date = if (stale) AlarmPlan.defaultOnceDate(now) else o.date,
            stationId = o.stationId ?: weekly.stationId ?: presets().firstOrNull { it != null }?.id ?: stations().firstOrNull()?.id,
        )
        c.settings.update { s ->
            s.copy(once = filled, alarm = if (s.alarm.speakerId == null) s.alarm.copy(speakerId = activeSpeaker()?.id) else s.alarm)
        }
        val next = AlarmPlan.nextOnce(filled, now)
        reschedule(announce && filled.enabled, next)
        if (announce && filled.enabled && next == null) snack(Snack(Txt.s(R.string.ui_esa_hora_ya_ha_pasado_2)))
    }

    private fun reschedule(announce: Boolean, next: ZonedDateTime?) {
        AlarmScheduler.schedule(app, settings())
        if (announce && next != null) snack(Snack(AlarmPlan.nextLabel(next, ZonedDateTime.now()) + "."))
    }

    fun testAlarm(once: Boolean = false) {
        val id = if (once) settings().once.stationId ?: settings().alarm.stationId else settings().alarm.stationId
        if (id == null) return snack(Snack(Txt.s(R.string.ui_elige_una_emisora_para_el)))
        AlarmService.start(app, test = true, kind = if (once) AlarmPlan.Kind.ONCE else AlarmPlan.Kind.WEEKLY)
        snack(Snack(Txt.s(R.string.ui_probando_el_despertador_encender_poner)))
    }

    fun canScheduleExactAlarm(): Boolean = AlarmScheduler.canScheduleExact(app)
}
