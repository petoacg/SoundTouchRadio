# SoundTouch Radio

*[Leer en español](README.es.md)*

**Free, cloud-free internet radio for Android (MIT licence).**

Created in response to the Bose SoundTouch cloud shutdown (6 May 2026) so speakers keep working with no accounts or third-party servers. It goes well beyond Bose: play on **Bose SoundTouch Wi-Fi speakers** over your local network, on **any Bluetooth speaker or headphones**, or directly on **your Android phone**, with **worldwide stations** and your **own custom stream URL library**.

- **[Download APK v1.24.3](../../releases/tag/v1.24.3)** (Android 8 or later)
- **[Try the interactive web demo](https://petoacg.github.io/SoundTouchRadio/)**
- **[Installation guide (Spanish)](INSTALAR.md)**

<!-- CAPTURAS-START -->
<p align="center">
  <table>
    <tr>
      <td align="center"><img src="docs/capturas/01-radio-wifi.png" width="230" alt="Main console playing on Bose SoundTouch 10"><br><sub><b>On air</b> · Wi-Fi &amp; 10 presets</sub></td>
      <td align="center"><img src="docs/capturas/02-salidas.png" width="230" alt="Audio output selector: phone, Bluetooth and Wi-Fi"><br><sub><b>Audio output</b> · Phone, BT &amp; Wi-Fi</sub></td>
      <td align="center"><img src="docs/capturas/03-apagado-standby.png" width="230" alt="Standby panel with warm-ivory mains pilot inside power button"><br><sub><b>Standby (⏻)</b> · Mains pilot &amp; fixed fader</sub></td>
    </tr>
    <tr>
      <td align="center"><img src="docs/capturas/04-buscar-emisoras.png" width="230" alt="Worldwide station search powered by radio-browser.info"><br><sub><b>Station search</b> · radio-browser.info</sub></td>
      <td align="center"><img src="docs/capturas/05-sonido-eq.png" width="230" alt="5-band per-output equalizer"><br><sub><b>Sound (EQ)</b> · 5 bands per output</sub></td>
      <td align="center"><img src="docs/capturas/06-despertador.png" width="230" alt="Weekly and one-off radio alarm clock"><br><sub><b>Alarm clock</b> · Weekly &amp; one-off</sub></td>
    </tr>
  </table>
</p>
<!-- CAPTURAS-END -->

## Features

- **Wi-Fi speakers (Bose SoundTouch):** the speaker streams directly via the local API (ports `8090`/`8091`); you can close the app and playback continues. A station only shows as playing once the speaker confirms `PLAY_STATE`.
- **Phone, headphones & Bluetooth:** listen on your Android phone, wired headphones, or **any Bluetooth speaker/headphones**, on Wi-Fi or mobile data, with native **HTTPS and HLS** playback, lock-screen controls and auto-pause on disconnect.
- **Worldwide stations:** built-in search powered by the open [radio-browser.info](https://www.radio-browser.info) directory, with filters for country, genre and speaker compatibility.
- **Custom stream URL library:** add, edit, reorder, import and export stations (`JSON`, `M3U`, `PLS`). Includes **10 presets** and 8 preloaded Spanish stations (Onda Cero, RNE, RNE Clásica, RNE Radio 3, RNE Radio 5, Cadena SER, COPE, esRadio).
- **HTTPS stations on SoundTouch:** SoundTouch rejects direct `https://` URLs, but follows redirects. The app uses an HTTP stream when available or a lightweight **local redirect bridge** on your phone (audio never relays through the phone).
- **Per-output equalizer:** 4 quick presets (`Neutral`, `Voice`, `Bass`, `Night`) plus a 5-band custom EQ (`Custom`) saved independently for each phone/Bluetooth output.
- **Alarm clock & sleep timer:** **weekly** and **one-off** alarms with gradual fade-in, plus a sleep timer with fade-out.
- **Wi-Fi setup without the Bose app:** wizard to reconnect a factory-reset SoundTouch to your home network.
- **Built-in diagnostics:** real speaker status, request log and a privacy-safe report ready to share (MAC and IP masked).

## Instrument design & physical interaction

SoundTouch Radio is a **restrained homage to 1980s–90s broadcast gear, receivers and studio mixing consoles** — not a caricature or skeuomorphic imitation. There are no faux brushed-metal textures, 3D knobs, glass reflections, LCD glow or 7-segment fonts; only flat schematic geometry, fixed silk-screened typography (`IBM Plex Mono`) and the mechanical predictability of real audio hardware.

- **Faders you push, never teleport:** the volume bar enforces night safety by ignoring taps on the empty track (no accidental volume blasts in the dark). It only engages when you grab the cap (`±24 dp`) and moves relatively (`dragTo`) along a **quadratic curve** (`volume = 100 · p²`, inverse `p = √(v/100)`), giving low listening levels roughly **3× more physical travel** than a linear slider.
- **Overdamped spring physics:** both the volume fader and the 3-detent output selector (`PHONE · BT · WI-FI`, which supports fast flick gestures via velocity tracking) settle with an **overdamped spring** (`dampingRatio = 0.88`, `stiffness = 600`) — crisp, interruptible, and free of loose bounce, with subtle haptic feedback (`TextHandleMove`) across detents.
- **Strict mechanical continuity (controls never move on their own):** pressing `MUTE` kills local gain and extinguishes the 20 LED scale pilots while keeping the physical cap and dimmed readout exactly where you left them. Powering off (`⏻`), pausing, or disconnecting Bluetooth never shifts a slider or switch by itself.
- **Fixed geometry & immutable key engraving:** just like engraved hardware keys, action labels never rewrite themselves when state changes (`USE`, `MUTE`, `SLEEP`, `EQ`, `SCAN`, `BRIDGE`, `SHOW`, `COMPAT.`). State lives in the indicator pilot, never in shifting layout or mutating text.
- **The power button (`⏻`) & mains standby pilot:** when launched cold (with nothing playing), the front panel wakes dimmed. The only lit element is the tiny indicator inside `⏻` in **muted warm ivory** (`#D8D4C8` dark / `#7B786E` light) — like the mains-connected standby LED of an amplifier plugged into the wall. Turning power on shifts it to green and restores full contrast across the board.
- **Strict LED pilot semantics:**
  - **Green** (`#8BD5A2` dark / `#2A6F47` light): confirmed live signal or active state only (`ON AIR`, power on, connected output, active preset).
  - **Warm ivory** (`#D8D4C8` / `#7B786E`): reserved exclusively for the mains-standby pilot on `⏻` when off.
  - **Amber** (`#FFB870` / `#7A4600`): wait and technical notices (`STANDBY`, `MUTE`, `DATA`, `https`, and high-output warning ≥ 80 / top 2 ring segments).
  - **Red**: errors and destructive actions only.
  - **Neutral grey & recessed cavity**: unlit pilots render as a subtle recessed lens instead of disappearing.
- **Optical LED inertia & GPU micro-travel:** pilots and backlit contoured borders (`1 dp` with subtle inner contour) transition with optical LED inertia (`90 ms` attack / `140 ms` decay). Keys use GPU-only micro-travel (`scale 0.97`, `100 ms` press / `160 ms` release, `cubic-bezier(0.23, 1, 0.32, 1)`) and asymmetric screen transitions (`200 ms` enter / `130 ms` exit). All motion drops instantly to `0 ms` when system "Remove animations" is enabled.

## Install

1. Download **`SoundTouchRadio-1.24.3.apk`** from the [latest release](../../releases/latest).
2. Open it on your Android device (8.0 or later), allow installation from that source if prompted, and install.
3. Step-by-step guide (Spanish): [INSTALAR.md](INSTALAR.md).

### Build from source

Open the project in Android Studio or run with JDK 17:

```bash
./gradlew assembleDebug
./gradlew test   # 116 unit tests, including a simulated speaker
```

## Compatibility

| Device | Status |
|---|---|
| Any Android 8+ phone, wired headphones or Bluetooth speaker | **Supported** (local Media3 / ExoPlayer) |
| Bose SoundTouch 10 (firmware 27.0.6) | **Verified** (linking, playback, HTTPS redirect, volume, alarm, sleep timer and Wi-Fi setup) |
| SoundTouch 20, 30, 300, Portable, Wave, SA-5 | Share the same local Bose API; untested with this app |

*Note:* the speaker's physical preset buttons relied on the Bose cloud and cannot be controlled locally.

## Privacy

- No accounts, analytics, ads or remote crash reporting.
- Stations, presets and settings stay solely on your device.
- Network traffic goes strictly to your local speaker, the station you play, and `radio-browser.info` when you search.

## Licence

Open source under the [MIT](LICENSE) licence. Not affiliated with Bose Corporation; "Bose" and "SoundTouch" are trademarks of their respective owners.
