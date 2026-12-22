package io.github.soundtouchradio.data

/**
 * Emisoras precargadas en el primer arranque (presets 1–8): las 6 de origen más RNE Clásica y RNE Radio 3
 * (las cuatro emisoras nacionales de RNE junto a Onda Cero, Cadena SER, COPE y esRadio).
 * Todas son URLs http directas (MP3/AAC, sin HLS), compatibles tanto con el renderer UPnP del SoundTouch
 * como con el reproductor local. Se pueden editar, reordenar o borrar libremente.
 */
object Seed {
    const val PRESET_COUNT = 10

    val stations = listOf(
        Station(id = "seed-ondacero", name = "Onda Cero", url = "http://playerservices.streamtheworld.com/api/livestream-redirect/OCAAC.aac", codec = "AAC"),
        Station(id = "seed-rne", name = "RNE", url = "http://dispatcher.rndfnk.com/crtve/rne1/main/mp3/high", codec = "MP3", bitrateKbps = 128),
        Station(id = "seed-rnec", name = "RNE Clásica", url = "http://dispatcher.rndfnk.com/crtve/rnerc/main/mp3/high", codec = "MP3", bitrateKbps = 128),
        Station(id = "seed-rne3", name = "RNE Radio 3", url = "http://dispatcher.rndfnk.com/crtve/rner3/main/mp3/high", codec = "MP3", bitrateKbps = 128),
        Station(id = "seed-rne5", name = "RNE Radio 5", url = "http://dispatcher.rndfnk.com/crtve/rne5/main/mp3/high", codec = "MP3", bitrateKbps = 128),
        Station(id = "seed-ser", name = "Cadena SER", url = "http://playerservices.streamtheworld.com/api/livestream-redirect/CADENASER.mp3", codec = "MP3", bitrateKbps = 128),
        Station(id = "seed-cope", name = "COPE", url = "http://flucast12-h-cloud.flumotion.com/cope/net1.mp3", codec = "MP3", bitrateKbps = 96),
        Station(id = "seed-esradio", name = "esRadio", url = "http://livestreaming.esradio.fm/stream64.mp3", codec = "MP3", bitrateKbps = 56),
    )

    val presets: List<String?> = stations.map { it.id } + List(PRESET_COUNT - stations.size) { null }
}
