# Arquitetura do Projeto: Pulse Music v1.0.0 Final (Android 100% Offline)

## 1. Alvo e Restrições de Hardware
- Dispositivo alvo: **Samsung Galaxy A23 4G** (Android 14 / API 34, Snapdragon 680, 4 GB RAM).
- Funcionamento: **100% offline**, lendo arquivos de áudio locais (MP3, FLAC, WAV, OGG, M4A, OPUS, AAC) e letras (`.lrc`).
- Prioridade: Reprodução contínua sem cortes em segundo plano, interface minimalista fluida (60 FPS na UI estilo iOS Soft Bento sem `Modifier.blur()` contínuo sobre listas), e uso controlado de memória na aba de jogos 3D e no visualizador.

## 2. Stack Tecnológica
- **Linguagem & UI:** Kotlin + Jetpack Compose + Material 3 (`compileSdk = 34`, `minSdk = 26`, `targetSdk = 34`, `versionCode = 5`, `versionName = "1.0.0"`).
- **Motor de Áudio:** AndroidX Media3 (`ExoPlayer` + `MediaSessionService` + `media3-ui` para notificação, tela de bloqueio e Bluetooth).
- **DSP & Exportação Offline:** `PlaybackParameters`, `PresetReverb`/`Equalizer` nativos, `Audio8DProcessor`, `AmbientMixer` com `LoudnessEnhancer`, Timeline de velocidade/tom por trechos e pipeline streaming `MediaExtractor`/`MediaCodec`/`SonicAudioProcessor` (`M4A` AAC / `WAV`).
- **Visualizador de Áudio:** Compose `Canvas` leve (`BARS`, `RING`, `WAVE` + Tela Cheia) respeitando `30/60 FPS`, com `android.media.audiofx.Visualizer` opt-in (`RECORD_AUDIO`) e fallback procedural automático.
- **Banco de Dados Local:** Room **v4** (`AppDatabase.kt` e `Entities.kt` preservados com migrações `1→2→3→4`).
- **Preferências & Listas Inteligentes:** Jetpack DataStore (tema, cores, check-in, FPS/qualidade dos jogos, `gameHighScores`, `ambientMasterVolume`, tela de bloqueio, estilo do visualizador e definições JSON das Playlists Inteligentes).
- **Backup Offline:** Serializador JSON puro Kotlin (`MinimalJson.kt` — zero dependências extras) via SAF (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`) com religamento resiliente de faixas entre dispositivos.
- **Imagens & Cores:** Coil (cache leve para 4 GB RAM) + AndroidX Palette API (`Dispatchers.IO`/`Dispatchers.Default`).
- **Experiências & Jogos Offline:** `WebViewAssetLoader` (`blockNetworkLoads = true`), Three.js **r128** local (`shadowMap.enabled = false`) e HTML5 Canvas 2D / DOM.
- **Build Automatizado:** GitHub Actions (`.github/workflows/build-apk.yml`) rodando testes JVM e gerando APKs `debug` e `release` a cada push na `main`.

## 3. Estrutura de Pastas
```text
app/src/main/
├── assets/
│   ├── ambient/              # Loops leves (rain.wav, wind.wav, fireplace.wav, vinyl.wav)
│   └── games/                # 9 experiências & jogos 100% offline
│       ├── lib/
│       │   ├── three.min.js  # Three.js r128 local
│       │   └── music-hud.js  # Ponte PulseBridge + FPS cap + safe-top + WebGL dispose + Mini-HUD
│       ├── flower_field/     # 3D Low-Poly: Campo de Flores (Modo Apreciar)
│       ├── endless_road/     # 3D Low-Poly: Estrada Infinita (5 biomas + câmera livre + pedais)
│       ├── flappy/           # 2D Canvas: Flappy Minimalista
│       ├── zen_bubbles/      # 2D Canvas: Gotas Zen
│       ├── constellations/   # 2D Canvas: Constelações
│       ├── focus_orbit/      # 2D Canvas: Órbita de Foco
│       ├── light_sequence/   # 2D DOM: Sequência de Luz (memória)
│       ├── schulte_grid/     # 2D DOM: Grade de Foco 1→25 (recordes 4×4/5×5 separados)
│       └── stroop_focus/     # 2D DOM: Cor ou Palavra (Efeito Stroop)
├── java/com/personal/musicapp/
│   ├── audio/                # MediaSessionService, PlayerController, AudioLabEngine (expõe audioSessionId), Audio8D, AmbientMixer, export/
│   ├── widget/               # Home Screen Widgets nativos (4×1 Compacto & 4×2 Expandido)
│   ├── data/
│   │   ├── backup/           # MinimalJson, BackupModels, TrackRelinker, BackupSerializer, BackupManager
│   │   ├── local/            # Room Database v4 (MIGRATION_1_2, 2_3, 3_4), MusicDao (batch/snapshot helpers), Entities
│   │   ├── model/            # Track, StatsAggregator, SmartPlaylistModels/Evaluator/Codec, SpeedAutomation, TrackSorter, GamesCatalog, LrcLine
│   │   ├── scanner/          # MediaStore scanner + parser .lrc (direto + SAF)
│   │   └── prefs/            # DataStore (tema, cores, performance, visualizador, smartPlaylists, gameHighScores, ambientMasterVolume, lockScreen)
│   ├── ui/
│   │   ├── components/       # BentoCard, ArtworkImage, FullTrackInfoDialog, MultiSelectBatchComponents
│   │   ├── theme/            # ColorExtractor, MotionTokens (springs iOS), Claro/Escuro/AMOLED
│   │   ├── navigation/       # FloatingPillDock (pílula deslizante spring) + MiniPlayer flutuante
│   │   ├── player/           # PlayerScreen, AudioVisualizerEngine/Canvas (+ Tela Cheia), Fila, Loop A-B, Sleep Timer, Letras
│   │   ├── lockscreen/       # LockScreenPlayerActivity (setShowWhenLocked sem desbloquear)
│   │   ├── library/          # Músicas, Pastas, Álbuns, Artistas, Playlists (Inteligentes + Manuais) + SmartPlaylistEditorDialog
│   │   ├── lab/              # Laboratório DSP, Exportação Offline, Timeline, Estúdio de Remix
│   │   ├── mood/             # Check-in Diário + Etiquetas + Mapa Emocional 2D
│   │   ├── games/            # Hub Compose (GamesScreen) + GameWebViewHost (WebViewAssetLoader + WebGL cleanup)
│   │   ├── stats/            # Estatísticas (regra dos 50% + duração cheia) + Card Compartilhável
│   │   └── settings/         # Tema, Cores, Humor, Tela de Bloqueio, Desempenho, Visualizador, BackupDialogs (.json SAF)
│   ├── MusicApplication.kt
│   └── MainActivity.kt
└── .github/workflows/
    └── build-apk.yml         # Testes unitários + compilação automática debug/release
```

## 4. Integridade do Esquema Room v4
Na **Fase 5 (`v1.0.0`)**, o esquema Room v4 (`AppDatabase.kt` e `Entities.kt`) foi mantido **100% inalterado**. Novas persistências (Playlists Inteligentes e preferências do Visualizador) residem em Jetpack DataStore com codecs JSON puros, e o `BackupManager` adiciona apenas métodos auxiliares de snapshot/batch/clear em `MusicDao.kt` dentro de `database.withTransaction`.

## 5. Roadmap Futuro Opcional (`v1.1+`)
1. Backup local agendado em pasta SAF escolhida pelo usuário.
2. Suporte a letras `.lrc` bilíngues (tradução sincronizada).
3. Equalizador paramétrico de 10 bandas via `AudioProcessor` customizado.
4. Novos biomas sazonais (*Neve* e *Outono*) na Estrada Infinita.
