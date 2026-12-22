package io.github.soundtouchradio.ui

import io.github.soundtouchradio.AppContainer
import io.github.soundtouchradio.R
import io.github.soundtouchradio.data.Station
import io.github.soundtouchradio.directory.RbQuery
import io.github.soundtouchradio.directory.RbStation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Buscador de emisoras (directorio radio-browser.info). */
data class SearchUi(
    val query: RbQuery = RbQuery(),
    val loading: Boolean = false,
    val results: List<RbStation> = emptyList(),
    val error: String? = null,
    val searched: Boolean = false,
)

/**
 * Coordinador interno del buscador de directorio (escindido de AppViewModel en 1.24.0).
 * Solo consulta la red cuando el usuario busca explícitamente.
 */
internal class DirectoryCoordinator(
    private val scope: CoroutineScope,
    private val c: AppContainer,
    private val stations: () -> List<Station>,
    private val playStation: (Station) -> Unit,
    private val snack: (Snack) -> Unit,
) {
    private val _search = MutableStateFlow(SearchUi())
    val search: StateFlow<SearchUi> = _search
    private var searchJob: Job? = null

    fun searchStations(q: RbQuery) {
        searchJob?.cancel()
        _search.update { it.copy(query = q, loading = true, error = null) }
        searchJob = scope.launch {
            val r = runCatching { c.directory.search(q) }
            _search.update {
                it.copy(
                    loading = false,
                    searched = true,
                    results = r.getOrDefault(emptyList()),
                    error = r.exceptionOrNull()?.let { e -> e.message ?: Txt.s(R.string.ui_no_se_pudo_consultar_el) },
                )
            }
        }
    }

    fun directoryTrialId(s: RbStation) = "rb:" + s.stationuuid

    fun tryDirectoryStation(s: RbStation) =
        playStation(Station(id = directoryTrialId(s), name = s.name.trim(), url = s.streamUrl))

    fun saveDirectoryStation(s: RbStation, presetSlot: Int?, playedUrl: String? = null) {
        val url = playedUrl ?: s.streamUrl
        val existing = stations().firstOrNull { it.url.equals(url, ignoreCase = true) || it.url.equals(s.streamUrl, ignoreCase = true) }
        val st = existing ?: Station(
            name = s.name.trim().take(60),
            url = url,
            codec = s.codec.uppercase().takeIf { it.isNotBlank() },
            bitrateKbps = s.bitrate.takeIf { it > 0 },
        )
        if (existing == null) c.stations.upsert(st)
        presetSlot?.let { c.settings.assignPreset(it, st.id) }
        snack(
            Snack(
                buildString {
                    append(if (existing == null) Txt.s(R.string.ui_guardada_2, st.name) else Txt.s(R.string.ui_ya_estaba_guardada, st.name))
                    presetSlot?.let { append(Txt.s(R.string.ui_tecla, it + 1)) }
                    append(".")
                }
            )
        )
    }
}
