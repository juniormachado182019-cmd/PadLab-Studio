# PadLab Studio (Android APK)

Aplicativo Android completo de **Live Worship Pads**, **Drum Pads**, **Multi-Layer SoundFont (`.sf2` / `.sf3`)**, **Controlador MIDI (USB OTG & Bluetooth LE)** e **Teclado Virtual interativo com nomes das notas e detecção de acordes em tempo real**.

## 📥 Download Direto do APK

👉 **[Baixar PadLabStudio.apk (17 MB — Android 8.0+)](https://github.com/juniormachado182019-cmd/PadLab-Studio/raw/main/dist/PadLabStudio.apk)**

Você também encontra o link na aba [**Releases**](https://github.com/juniormachado182019-cmd/PadLab-Studio/releases/latest).

- **Versão:** `v2.2.0`
- **Android mínimo:** `8.0` (`API 26`)
- **Arquiteturas:** `arm64-v8a` e `armeabi-v7a`
- **Tamanho:** `~17 MB` (já inclui o banco SoundFont inicial `starter_worship.sf2` com 10 presets!)

---

## 🎹 Recursos Principais

- **Motor de Áudio de Baixa Latência (`C++` + `AAudio` + `FluidSynth 2.6.4`)**
  - Carrega **qualquer arquivo `.sf2` / `.sf3`** do aparelho com listagem automática de bancos e presets.
  - Já vem com o SoundFont inicial **PadLab Worship Starter** (*Grand Piano*, *Worship Rhodes*, *Warm Worship Pad*, *Shimmer Pad*, *Lush Strings*, *Church Organ*, *Worship Brass*, *Deep Sub Bass*, *Glass Bell*, *Arp Synth Pluck*).
- **Teclado Virtual Interativo + Espelho de Controlador MIDI Físico**
  - Destaca em tempo real as teclas pressionadas:
    - **Ciano**: controlador MIDI físico
    - **Verde**: toque na tela
    - **Âmbar**: notas seguradas pelo pedal **Sustain (`CC64`)**
  - Mostra o nome das notas em todas as teclas (brancas e pretas) com alternância rápida entre **`C, D, E`** e **`Dó, Ré, Mi`**.
  - **Reconhecimento automático de acordes** (ex.: `Cmaj7`, `G/B`, `Am7`, `Fsus4`).
  - Zoom de `1` a `4` oitavas, navegação `C1–C8`, barras de **Split** de camadas, botão **SUS** e rodas de **Pitch Bend (`PB`)** e **Modulation (`MD`)**.
- **Suporte Completo a Controlador MIDI (USB OTG & Bluetooth LE)**
  - Detecção plug-and-play, `Note On/Off`, `Velocity`, `Sustain (CC64)`, `Modulation (CC1)`, `Pitch Bend`, `Program Change`, `MIDI Learn`, **Monitor MIDI ao vivo** e botão **PANIC**.
- **5 Abas de Performance ao Vivo**
  - **Pads**: 12 tons (`C`–`B`) com crossfade suave, modos (*Maior, Menor, 5ª Aberta*), 6 texturas, Cutoff, Shimmer e Crossfade.
  - **StageLab**: mixer de até **8 camadas `.sf2` simultâneas** com split, oitava, transpose, canal MIDI, mute/solo, reverb/chorus sends, attack/release e FX.
  - **Drums**: 16 drum pads multi-toque com 4 kits (*Worship Acoustic, Worship 808, Cinematic Epic, Electronic Pulse*) e importação de **`.wav` customizado**.
  - **ARP/Click**: metrônomo compartilhado (`40–240 BPM`, Tap Tempo, compassos `2/4`–`7/8`) + arpejador/sequenciador de 16 passos com **24 presets worship**.
  - **Config**: **Sets salvos**, biblioteca de `.sf2`, MIDI/Monitor/Learn, Volume Master + **Ganho até `+9 dB`**, **EQ de 8 bandas**, Reverb, Delay Ping-Pong, Chorus, Drive e manter tela ligada.

---

## 🛠️ Como Compilar

Requer **JDK 17+**, **Android SDK (`compileSdk 35`)**, **NDK `27.3.13750724`**, **CMake `3.22.1`** e **Gradle `8.8+`**:

```bash
gradle assembleRelease
```

O APK será gerado em `app/build/outputs/apk/release/app-release.apk`.
