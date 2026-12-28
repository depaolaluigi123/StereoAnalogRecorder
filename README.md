<details open>
<summary><b>EN English</b></summary>

<p align="center">
  <img src="readme-images/icon.png" width="128" height="128" alt="Stereo Analog Recorder icon">
</p>

<h1 align="center">Stereo Analog Recorder</h1>

<p align="center">
  <b>Stereo Analog Recorder</b> is an Android app that lets you <b>measure and control the microphone input gain</b> in real time, <b>record</b> it to a file, and <b>adjust the headphone listening volume</b> of the mics while "Live listen" is on — all so loud sources never clip at 0 dB and your recordings stay clean.
</p>

The main goal is simple: give you precise control over microphone sensitivity — both **boost** (when the source is too quiet) and, more importantly, **attenuation** (when the source is loud and would otherwise distort). As a bonus, the same gain setting also keeps your recordings clean when you open the camera, record a voice memo or do a WhatsApp / Telegram call, because the gain is applied at the codec (root) or DSP layer **before** the samples leave the app process — and is left in place by the always-on capture that survives the user switching apps.

## Screenshots

<div align="center">

<table>
  <tr>
    <td align="center"><a href="readme-images/main.png"><img src="readme-images/main.png" width="320" alt="Main screen"></a></td>
    <td align="center"><a href="readme-images/recording.png"><img src="readme-images/recording.png" width="320" alt="Recording"></a></td>
  </tr>
  <tr>
    <td align="center">Control type, recording format, sample rate and meters</td>
    <td align="center">Recording in progress with active meters, Stop, gain sliders, Link and Live listen</td>
  </tr>
  <tr>
    <td align="center"><a href="readme-images/settings.png"><img src="readme-images/settings.png" width="320" alt="Settings"></a></td>
    <td align="center"><a href="readme-images/notification.png"><img src="readme-images/notification.png" width="320" alt="Notification"></a></td>
  </tr>
  <tr>
    <td align="center">Settings: theme, language, gain scale, meter style, notifications</td>
    <td align="center">Notification with per-mic −/+ controls and Stop recording</td>
  </tr>
  <tr>
    <td colspan="2" align="center"><a href="readme-images/widget.png"><img src="readme-images/widget.png" width="660" alt="Home screen widget"></a></td>
  </tr>
  <tr>
    <td colspan="2" align="center">Home screen widget: compact controls, meters and peak reset</td>
  </tr>
</table>

</div>

## Installation scripts

This repository ships **one** install script:

- **[`install-android-with-build-alsa-driver.sh`](install-android-with-build-alsa-driver.sh)** — *Developer build + install script*. Cross-compiles `tinymix` from the bundled tinyalsa source (via the NDK's clang toolchain) **for every supported ABI** and writes the binaries straight into the APK assets folder, then builds the debug APK with Gradle (via the Android SDK) so the freshly-compiled `tinymix` ends up in the APK, and finally installs the APK on the connected device and grants runtime permissions. Both rely on a locally-installed Android SDK + NDK — Gradle uses the SDK, the C/C++ build uses the NDK. Requires JDK 17+, Android SDK with `platform-tools`, `platforms;android-34`, `build-tools;34.0.0`, and an NDK (r27 family).

For users who don't want to rebuild anything: grab the latest APK from [Releases](../../releases) and install it with `adb install -r app-debug.apk`. **The APK is already self-contained**: the `tinymix` binary for all four ABIs is packaged as an asset, and the app extracts it automatically into its private files directory on first launch.

---

## Bundled dependencies

The repository only carries the source needed to build the `tinymix` binaries:

| Dependency | Version | Source |
|---|---|---|
| `tinymix` / `libtinyalsa` (source) | tinyalsa **2.0.0**, commit `9fab97c` (master, 2026-07-27) | [github.com/tinyalsa/tinyalsa](https://github.com/tinyalsa/tinyalsa) |

The final APK, with the `tinymix` binaries for all four ABIs bundled in, is published to [GitHub Releases](../../releases) on every release. The build script compiles `tinymix` from source for the 4 supported ABIs (arm64-v8a, armeabi-v7a, x86_64, x86), drops them as assets into the APK, builds the APK, and installs it — without relying on any prebuilt binaries committed to the repo.

License details for the bundled third-party components (BSD-3-Clause for `tinymix` / `libtinyalsa`, Apache-2.0 for AndroidX and Google Material) are in [`THIRD-PARTY-NOTICES.md`](THIRD-PARTY-NOTICES.md).

---

## What the app lets you do

### Per-microphone gain control
- Two independent horizontal sliders: **Mic 1** and **Mic 2**, mapped to the left and right channels of a stereo microphone capture.
- Each slider controls gain in **dB**, with positive values to boost the signal and negative values to attenuate it.
- A **Link** switch moves both mics together with a single shared gain value, so you can adjust them in lockstep when needed.
- The maximum boost and attenuation range is configurable from settings (the gain scale slider).

### Two-tier gain architecture
- **Analog pre-ADC attenuation (ALSA / tinyalsa)** — on rooted devices, the app lowers the codec preamp gain *before* the analog-to-digital converter. This is the only way to stop clipping at the source, because anything digital-only would still be applied to already-clipped samples.
- **Digital DSP gain** — a multiply-and-clamp stage applied to the captured PCM data, used as a fallback when root or the ALSA helper is not available.
- The status line in the UI clearly tells you which path is active (analog + digital, or digital only).

### Real-time monitoring
- Two **level meters**, one per channel, showing the live dB level of each mic while a recording is running.
- Two selectable **meter styles**:
  - **Digital (DAW-style)**
  - **Analog (tape-style)**
- **Per-channel peak indicator** (numeric, in dB) that remembers the highest level reached since the recording started.
- A **CLIP** marker lights up whenever a channel hits 0 dB.
- An **elapsed-time counter** while recording.

### Live headphone monitoring
- A "Live listen" toggle that lets you hear the microphones through connected wired or Bluetooth headphones, even when you are not recording. Useful for checking what the mics are picking up in real time.
- A **Listen volume** slider (-100 % … +100 %, 0 % = unity) appears the moment "Live listen" is on and headphones are connected. Negative values attenuate the listening volume while positive values amplify it. A second **Max range** slider underneath (0 – 75 dB, default ±20 dB) sets the dB reach at the volume slider's extremes: the linear gain applied to the monitor tap is `10^((volumePercent / 100) × (maxDb / 20))`. Both values are persisted in `SharedPreferences` and restored on relaunch.
- The gain is delivered in two stages: the part that fits inside `AudioTrack.setVolume()` (per-instance, channel-symmetric, **does not touch the system media / ring / call / alarm volume**, and does not touch the recording going to disk) is fed to `setVolume`; the leftover boost is applied as a per-sample buffer multiplication inside the monitor tap with rounding + 16-bit clamping. This two-stage split is what makes boost above unity actually audible on devices whose `AudioTrack.getMaxVolume()` is capped at 1.0 (every modern Android) — `setVolume` alone would clip silently at unity on those devices.

### Recording
- One-tap **Record** / **Stop** buttons (the classic red circle and white square).
- Three output formats:
  - **WAV 16-bit** (uncompressed PCM).
  - **WAV 24-bit** (uncompressed PCM, higher dynamic range).
  - **M4A (AAC)** — compressed, with a selectable bitrate from the device's supported range (typically 32–320 kbps).
- **Sample rate** is auto-detected from what your phone can actually capture, so the dropdown only lists rates that are guaranteed to work end-to-end.
- Recordings can run in the background with a persistent notification that exposes quick −/+ per-mic controls and a start/stop action.

### Settings and personalization
- **Theme**: Light or Dark, applied app-wide, including the notification.
- **Language**: English or Italiano, fully translated UI.
- **Gain scale**: choose the maximum ± dB range used by the sliders.
- **Control type**: choose between real analog **Gain** (root only, the only path that truly prevents clipping) and **Level** (digital volume scaling that works on every device).
- **Notification style**: classic controls (−/+ per mic, rec/stop) or a minimal "recording in background" notification.

### Home screen widget
- A compact **4×2 home screen widget** controls the main settings without opening the app.
- **Control type** and **Format** switch directly in the widget; **Sample rate** and **Bitrate** open dropdown menus. **Bitrate** is visible only when **Format** is **M4A**.
- Two vertical meters show the live level, with **Digital** (default) and **Analog** styles. The measured peak is shown under each meter: tap it to reset the peak.
- **−/+** buttons adjust each mic gain, with the **Link** switch to move both gains together. The **REC/STOP** button starts or stops recording.
- Settings that change the capture format are locked while recording, as in the app; meter style, gain and Link stay active.

### Gain stays in effect across apps (root path)
When **Control type = "Gain (root only)"** is selected and root is available, the requested dB is split into an analog portion applied *before* the ADC (ALSA, via the bundled `tinymix` helper) and a residual digital portion applied to the PCM. The codec value is latched at the hardware level and the residual is applied by the always-on foreground capture. **As long as the app is left running in the background**, both numbers remain at whatever level you dialed them to — opening another app that records from the microphone (the stock camera with audio on, a voice memo, WhatsApp or Telegram audio messages, WhatsApp or Telegram voice / video calls, …) will keep capturing at your gain: a quiet source you lifted with **+12 dB** stays lifted, a loud concert source you cut with **−18 dB** stays cut. The classic-controls foreground notification keeps working too, so you can fine-tune both mic gains up or down from the shade without leaving the other app. Stop the foreground service from the notification (or close Stereo Analog Recorder from the app) and the codec is restored to its boot default — your other apps go back to their normal mic level.

### Warning
- The app reminds you that large positive gains can damage your hearing and distort the recording. With loud sources, the recommended approach is **negative gain** to stay below 0 dB.

---

## How it works at a glance

| Step | What happens |
|---|---|
| Capture | `AudioRecord` reads the two internal mics as a stereo PCM stream (L = Mic 1, R = Mic 2). |
| Analog stage (root only) | The requested dB is split: the part the codec can deliver is applied *before* the ADC via ALSA; the residual stays for digital. |
| Digital stage | The residual dB is multiplied into the PCM samples and clamped. |
| Meters / peak | Each buffer's level is converted to dB and pushed to the meters and the peak memory. |
| Recording | The processed PCM is encoded to the chosen format and written to disk. |
| Live listen | A second consumer (`AudioTrack`) taps the same processed PCM in parallel and plays it through the connected headphones. The headphone level is split into an `AudioTrack.setVolume()` portion (per-instance, both channels together, no system stream volume touched) plus a per-sample buffer multiplier for any boost that exceeds the platform's `AudioTrack.getMaxVolume()`. |
| Always-on capture | While the foreground service is running (i.e. you haven't killed it from the notification, exited the app, or stopped the service), the AudioRecord and the ALSA codec state stay alive in the background — so any other app that opens the microphone inherits the gain you've dialed in. |

---

## Compatibility

- **Android 8.0 (API 26)** or later.
- Works on any phone with two microphones, no root required for the digital path.
- **Root (Magisk recommended)** is required for the analog pre-ADC attenuation that prevents clipping at the source.
- "Live listen" requires a wired headset, wired headphones, USB headset, or Bluetooth A2DP output. The listen-volume slider can boost up to the chosen **Max range** (0 – 75 dB) on every device — the per-sample buffer multiplier in the monitor tap takes over for any gain that `AudioTrack.setVolume()` can't express (typically above 1.0), so positive volume values are always audible regardless of the platform's `getMaxVolume()` cap. The AudioManager stream volume is never modified.

---

## Project info

- Language: **Kotlin**
- Min SDK: 26 — Target SDK: 34
- Package: `com.stereoanalogrecorder.app`


---

## License

Copyright (C) 2026 Luigi De Paola

Stereo Analog Recorder is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License v3.0 (GPL-3.0).

</details>

<details>
<summary><b>IT Italiano</b></summary>

<p align="center">
  <img src="readme-images/icon.png" width="128" height="128" alt="Icona Stereo Analog Recorder">
</p>

<h1 align="center">Stereo Analog Recorder</h1>

<p align="center">
  <b>Stereo Analog Recorder</b> è un'app Android che ti permette di <b>misurare e controllare in tempo reale il guadagno (gain) del microfono</b>, di <b>registrarlo</b> su file, e di <b>regolare il volume di ascolto in cuffia</b> dei microfoni mentre "Ascolto diretto" è attivo — il tutto per evitare che le sorgenti forti vadano in clipping a 0 dB e le registrazioni restino pulite.
</p>

L'obiettivo principale è semplice: darti un controllo preciso sulla sensibilità del microfono — sia in **boost** (quando la sorgente è troppo silenzioso) sia, soprattutto, in **attenuazione** (quando la sorgente è forte e altrimenti distorcerebbe). Come bonus, lo stesso gain mantiene pulite le registrazioni anche quando apri la fotocamera, registri un memo vocale o fai una chiamata WhatsApp / Telegram, perché il gain viene applicato a livello di codec (root) o DSP **prima** che i campioni lascino il processo dell'app — e resta in vigore grazie alla cattura sempre attiva che sopravvive al cambio app da parte dell'utente.

## Schermate

<div align="center">

<table>
  <tr>
    <td align="center"><a href="readme-images/main.png"><img src="readme-images/main.png" width="320" alt="Schermata principale"></a></td>
    <td align="center"><a href="readme-images/recording.png"><img src="readme-images/recording.png" width="320" alt="Registrazione"></a></td>
  </tr>
  <tr>
    <td align="center">Tipo di controllo, formato di registrazione, frequenza di campionamento e misuratori</td>
    <td align="center">Registrazione in corso con misuratori attivi, Stop, slider di gain, Link e Ascolto diretto</td>
  </tr>
  <tr>
    <td align="center"><a href="readme-images/settings.png"><img src="readme-images/settings.png" width="320" alt="Impostazioni"></a></td>
    <td align="center"><a href="readme-images/notification.png"><img src="readme-images/notification.png" width="320" alt="Notifica"></a></td>
  </tr>
  <tr>
    <td align="center">Impostazioni: tema, lingua, scala di gain, stile misuratori, notifiche</td>
    <td align="center">Notifica con controlli −/+ per microfono e Interrompi registrazione</td>
  </tr>
  <tr>
    <td colspan="2" align="center"><a href="readme-images/widget.png"><img src="readme-images/widget.png" width="660" alt="Widget per la schermata Home"></a></td>
  </tr>
  <tr>
    <td colspan="2" align="center">Widget per la schermata Home: controlli compatti, meter e reset del picco</td>
  </tr>
</table>

</div>

## Script di installazione

**[`install-android-with-build-alsa-driver.sh`](install-android-with-build-alsa-driver.sh)** — *Script di build + install per sviluppatori*. Cross-compila `tinymix` dai sorgenti di tinyalsa inclusi (tramite il toolchain clang dell'NDK) **per tutte e quattro le ABI supportate** e scrive i binari direttamente dentro la cartella asset dell'APK, poi compila l'APK debug con Gradle (tramite l'SDK Android) in modo che le modifiche a `tinymix` finiscano nell'APK risultante, e infine installa l'APK sul dispositivo e grant dei permessi runtime. Entrambi si appoggiano a SDK Android + NDK installati localmente — Gradle usa l'SDK, il build C/C++ usa l'NDK. Richiede JDK 17+, Android SDK con `platform-tools`, `platforms;android-34`, `build-tools;34.0.0` e un NDK (famiglia r27).

Per gli utenti che non vogliono rebuildare nulla: scarica l'ultima APK da [Releases](../../releases) e installala con `adb install -r app-debug.apk`. **L'APK è già self-contained**: il binario `tinymix` per tutte e quattro le ABI è impacchettato come asset e l'app lo estrae automaticamente al primo avvio nella propria directory privata.

---

## Dipendenze incluse

Il repository contiene solo i sorgenti necessari alla compilazione dei binari `tinymix`:

| Dipendenza | Versione | Provenienza |
|---|---|---|
| `tinymix` / `libtinyalsa` (sorgenti) | tinyalsa **2.0.0**, commit `9fab97c` (master, 2026-07-27) | [github.com/tinyalsa/tinyalsa](https://github.com/tinyalsa/tinyalsa) |

L'APK finale, incluso il binario `tinymix` per tutte e quattro le ABI, viene pubblicato nelle [Releases di GitHub](../../releases) ad ogni release. Lo script di build ricompila `tinymix` da sorgente per le 4 ABI supportate (arm64-v8a, armeabi-v7a, x86_64, x86), li inserisce come asset dentro l'APK, builda l'APK e lo installa — senza fare affidamento su binari prebuilt committati.

I dettagli delle licenze dei componenti di terze parti inclusi (BSD-3-Clause per `tinymix` / `libtinyalsa`, Apache-2.0 per AndroidX e Google Material) sono in [`THIRD-PARTY-NOTICES.md`](THIRD-PARTY-NOTICES.md).

---

## Cosa permette di fare l'app

### Controllo del gain per singolo microfono
- Due slider orizzontali indipendenti: **Mic 1** e **Mic 2**, mappati sui canali sinistro e destro di una cattura microfonica stereo.
- Ogni slider controlla il guadagno in **dB**, con valori positivi per amplificare il segnale e valori negativi per attenuarlo.
- Uno switch **Collega** muove entrambi i microfoni insieme con un unico valore di gain condiviso, utile per regolarli in sincrono quando serve.
- L'escursione massima di boost e attenuazione è configurabile dalle impostazioni (lo slider "Scala del guadagno").

### Architettura del gain a due livelli
- **Attenuazione analogica pre-ADC (ALSA / tinyalsa)** — sui dispositivi rootati, l'app abbassa il guadagno del preamplificatore del codec *prima* del convertitore analogico-digitale. Questo è l'unico modo per evitare il clipping alla sorgente, perché un intervento solo digitale verrebbe applicato a campioni già clippati.
- **Gain DSP digitale** — uno stadio di moltiplica e clamp applicato ai campioni PCM catturati, usato come fallback quando il root o l'helper ALSA non sono disponibili.
- La riga di stato nell'interfaccia indica chiaramente quale percorso è attivo (analogico + digitale, oppure solo digitale).

### Monitoraggio in tempo reale
- Due **meter di livello**, uno per canale, che mostrano il livello in dB di ogni microfono in diretta durante la registrazione.
- Due **stili di meter** selezionabili:
  - **Digitale (stile DAW)**
  - **Analogico (stile tape)**
- **Indicatore di picco per canale** (numerico, in dB) che memorizza il livello massimo raggiunto dall'inizio della registrazione.
- Un marker **CLIP** si accende quando un canale raggiunge 0 dB.
- Un **contatore del tempo trascorso** durante la registrazione.

### Ascolto in cuffia in tempo reale
- Un interruttore "Ascolto diretto" che ti permette di sentire i microfoni tramite cuffie cablate o Bluetooth collegate, anche quando non stai registrando. Utile per verificare al volo cosa stanno captando i microfoni.
- Uno slider **Volume di ascolto** (-100 % … +100 %, 0 % = unity) compare nel momento in cui "Ascolto diretto" è acceso e le cuffie sono collegate. I valori negativi attenuano il volume di ascolto mentre quelli positivi lo amplificano. Sotto compare un secondo slider **Escursione massima** (0 – 75 dB, default ±20 dB) che imposta l'escursione in dB agli estremi dello slider del volume: il guadagno lineare applicato al tap del monitor è `10^((volumePercent / 100) × (maxDb / 20))`. Entrambi i valori sono memorizzati nelle `SharedPreferences` e ripristinati al riavvio.
- Il guadagno è distribuito su due stadi: la parte che sta dentro `AudioTrack.setVolume()` (per-instance, simmetrico sui due canali, **non tocca il volume di sistema media / suoneria / chiamate / sveglia**, e non tocca la registrazione che va a disco) viene data a `setVolume`; l'eventuale boost in eccesso viene applicato come moltiplicazione per campione dentro il tap del monitor, con arrotondamento e clamp a 16 bit. È proprio questa divisione su due stadi che rende il boost sopra unity effettivamente udibile sui dispositivi il cui `AudioTrack.getMaxVolume()` è bloccato a 1.0 (tutti gli Android moderni) — la sola `setVolume` su quei dispositivi si sarebbe clampata silenziosamente a unity.

### Registrazione
- Pulsanti **Registra** / **Stop** con un tocco (il classico cerchio rosso e il quadrato bianco).
- Tre formati di uscita:
  - **WAV 16-bit** (PCM non compresso).
  - **WAV 24-bit** (PCM non compresso, gamma dinamica maggiore).
  - **M4A (AAC)** — compresso, con bitrate selezionabile dal range supportato dal dispositivo (tipicamente 32–320 kbps).
- La **frequenza di campionamento** viene rilevata automaticamente in base a ciò che il telefono è effettivamente in grado di catturare, così il menu a tendina elenca solo frequenze garantite per funzionare end-to-end.
- Le registrazioni possono continuare in background con una notifica persistente che espone controlli rapidi −/+ per microfono e un'azione di avvio/stop.

### Impostazioni e personalizzazione
- **Tema**: Chiaro o Scuro, applicato a tutta l'app, inclusa la notifica.
- **Lingua**: English o Italiano, interfaccia completamente tradotta.
- **Scala del guadagno**: scegli l'escursione massima ± dB usata dagli slider.
- **Tipo di controllo**: scegli tra **Guadagno** analogico reale (solo root, l'unico percorso che previene davvero il clipping) e **Livello** (scalatura digitale del volume che funziona su qualsiasi dispositivo).
- **Stile notifica**: controlli classici (−/+ per mic, rec/stop) oppure una notifica minimale "registrazione in background".

### Widget per la schermata Home
- Un **widget compatto 4×2** per la schermata Home controlla le impostazioni principali senza aprire l'app.
- **Tipo di controllo** e **Formato** si cambiano direttamente dal widget; **Frequenza di campionamento** e **Bitrate** aprono menu a tendina. Il **Bitrate** è visibile solo quando il **Formato** è **M4A**.
- Due meter verticali mostrano il livello in diretta, con stili **Digitale** (predefinito) e **Analogico**. Sotto ogni meter è mostrato il picco misurato: toccalo per azzerarlo.
- I pulsanti **−/+** regolano il gain di ogni microfono, con lo switch **Link** per muoverli insieme. Il pulsante **REC/STOP** avvia o ferma la registrazione.
- Le impostazioni che cambiano il formato di cattura sono bloccate durante la registrazione, come nell'app; stile meter, gain e Link restano attivi.

### Il gain resta attivo passando da un'app all'altra (percorso root)
Quando **Tipo di controllo = "Guadagno (solo root)"** è selezionato e il root è disponibile, il dB richiesto viene suddiviso in una parte analogica applicata *prima* dell'ADC (ALSA, tramite l'helper `tinymix` incluso) e una parte digitale residua applicata al PCM. Il valore sul codec viene bloccato a livello hardware e il residuo è applicato dalla cattura foreground sempre attiva. **Finché l'app resta in esecuzione in background**, entrambi i numeri rimangono al livello che hai impostato — aprire un'altra app che registra dal microfono (fotocamera stock con audio, memo vocale, messaggi audio WhatsApp o Telegram, chiamate vocali / videochiamate WhatsApp o Telegram, …) continua a catturare con il tuo gain: una sorgente silenziosa che hai alzato di **+12 dB** resta alzata, una sorgente forte di un concerto che hai tagliato di **−18 dB** resta tagliata. Anche la notifica con i controlli classici continua a funzionare, così puoi affinare entrambi i gain dei microfoni dalla tendina senza lasciare l'altra app. Fermando il servizio foreground dalla notifica (o chiudendo Stereo Analog Recorder dall'app) il codec viene riportato al default di boot — le altre app tornano al loro normale livello del microfono.

### Avvertenza
- L'app ti ricorda che gain positivi elevati possono danneggiare l'udito e distorcere la registrazione. Con sorgenti forti, l'approccio consigliato è il **gain negativo** per restare sotto 0 dB.

---

## Come funziona, in sintesi

| Fase | Cosa succede |
|---|---|
| Cattura | `AudioRecord` legge i due microfoni interni come flusso PCM stereo (L = Mic 1, R = Mic 2). |
| Stadio analogico (solo root) | Il dB richiesto viene suddiviso: la parte che il codec può erogare viene applicata *prima* dell'ADC via ALSA; il residuo resta per il digitale. |
| Stadio digitale | Il dB residuo viene moltiplicato nei campioni PCM e clampato. |
| Meter / picco | Il livello di ogni buffer viene convertito in dB e inviato ai meter e alla memoria di picco. |
| Registrazione | Il PCM processato viene codificato nel formato scelto e scritto su disco. |
| Ascolto diretto | Un secondo consumer (`AudioTrack`) attinge allo stesso PCM processato in parallelo e lo riproduce nelle cuffie collegate. Il livello in cuffia è suddiviso in una porzione data a `AudioTrack.setVolume()` (per-instance, entrambi i canali insieme, nessuno stream di sistema toccato) più un moltiplicatore per campione per l'eventuale boost che supera il `AudioTrack.getMaxVolume()` della piattaforma. |
| Cattura sempre attiva | Finché il servizio foreground è in esecuzione (cioè non l'hai terminato dalla notifica, chiuso dall'app, o fermato il servizio), l'AudioRecord e lo stato ALSA del codec restano vivi in background — così qualsiasi altra app che apre il microfono eredita il gain che hai impostato. |

---

## Compatibilità

- **Android 8.0 (API 26)** o successivo.
- Funziona su qualsiasi telefono con due microfoni, senza root per il percorso digitale.
- Il **root (consigliato Magisk)** è necessario per l'attenuazione analogica pre-ADC che previene il clipping alla sorgente.
- "Ascolto diretto" richiede un'uscita audio cuffie cablate, cuffie Bluetooth A2DP, oppure un headset USB. Lo slider del volume di ascolto può amplificare fino alla **Escursione massima** scelta (0 – 75 dB) su qualsiasi dispositivo — il moltiplicatore per campione nel tap del monitor si prende carico di qualunque guadagno che `AudioTrack.setVolume()` non riesce a esprimere (tipicamente sopra 1.0), quindi i valori positivi del volume sono sempre udibili a prescindere dal cap di `getMaxVolume()` della piattaforma. Il volume degli stream AudioManager non viene mai modificato.

---

## Info sul progetto

- Linguaggio: **Kotlin**
- Min SDK: 26 — Target SDK: 34
- Package: `com.stereoanalogrecorder.app`


---

## Licenza

Copyright (C) 2026 Luigi De Paola

Stereo Analog Recorder è software libero: puoi redistribuirlo e/o modificarlo secondo i termini della GNU General Public License v3.0 (GPL-3.0).

</details>
