# Arquitetura do Projeto: App de Música Nativo Android (Uso Pessoal)

## 1. Alvo e Restrições de Hardware
- Dispositivo alvo: Samsung Galaxy A23 4G (Android 14 / API 34, Snapdragon 680, 4 GB RAM).
- Funcionamento: 100% offline, lendo arquivos de áudio locais (MP3, FLAC, WAV, OGG) e letras (.lrc).
- Prioridade: Reprodução de áudio contínua sem cortes em segundo plano, interface minimalista fluida (60 FPS na UI) e uso controlado de memória na aba de jogos 3D.

## 2. Stack Tecnológica
- Linguagem & UI: Kotlin + Jetpack Compose + Material 3 (`compileSdk = 34`, `minSdk = 26`, `targetSdk = 34`).
- Motor de Áudio: AndroidX Media3 (`ExoPlayer` + `MediaSessionService` + `media3-ui` para tela de bloqueio, notificação e controles Bluetooth).
- Efeitos DSP (Fase 2): `PlaybackParameters` (Speed/Pitch independentes), `PresetReverb`/`Equalizer` nativos, `AudioProcessor` customizado (Áudio 8D) e players auxiliares leves para Camadas de Som Ambiente.
- Banco de Dados Local: Room (SQLite) para playlists, etiquetas de humor, histórico de check-ins e registro de reproduções (regra dos 50%).
- Preferências: Jetpack DataStore (tema, cores, toggle de check-in diário, qualidade/FPS dos jogos, pasta SAF opcional para `.lrc`).
- Imagens & Extração de Cores: Coil (cache leve configurado para 4 GB RAM) e AndroidX Palette API (decodificação em `Dispatchers.IO` e quantização em `Dispatchers.Default`).
- Aba de Experiências/Jogos (Fase 2): WebView offline local (carregando assets de `assets/games/`) com HTML5 Canvas e Three.js minificado local (zero dependência de internet).
- Build Automatizado: GitHub Actions gerando `.apk` de debug/release a cada push na branch `main`.

## 3. Estrutura de Pastas
```text
app/src/main/
├── assets/
│   ├── ambient/              # Loops curtos leves (rain.wav, wind.wav, fireplace.wav, vinyl.wav)
│   └── games/                # Experiências & Jogos 100% offline (Three.js r128 local + HTML5 Canvas)
│       ├── lib/
│       │   ├── three.min.js
│       │   └── music-hud.js  # Ponte PulseBridge + FPS cap + WebGL dispose + Mini-HUD flutuante
│       ├── flower_field/     # 3D Low-Poly: Campo de Flores (Modo Apreciar)
│       ├── endless_road/     # 3D Low-Poly: Estrada Infinita (Modo Viagem + Passageiro)
│       ├── flappy/           # 2D Canvas: Flappy Minimalista
│       ├── zen_bubbles/      # 2D Canvas: Gotas Zen
│       ├── constellations/   # 2D Canvas: Constelações
│       └── focus_orbit/      # 2D Canvas: Órbita de Foco
├── java/com/personal/musicapp/
│   ├── audio/                # MediaSessionService, PlayerController, AudioLabEngine, Audio8D, AmbientMixer, export/ (M4A/WAV offline + Remix)
│   ├── widget/               # Home Screen Widgets nativos (4x1 Compacto e 4x2 Expandido)
│   ├── data/
│   │   ├── local/            # Room Database v4 (MIGRATION_1_2, 2_3, 3_4), DAOs, Entities (TrackMeta, Playlist, Mood, CustomDspPreset, TrackSpeedAutomation, PlayHistory)
│   │   ├── model/            # Domain models imutáveis (Track, StatsAggregator, SpeedAutomationModels, TrackSorter, GamesCatalog, LrcLine)
│   │   ├── scanner/          # MediaStore scanner + parser de arquivos .lrc (direto + SAF)
│   │   └── prefs/            # DataStore (tema, cores, performance, gameHighScores, ambientMasterVolume, lockScreen settings, SAF lyrics URI)
│   ├── ui/
│   │   ├── components/       # ArtworkImage, FullTrackInfoDialog, MultiSelectBatchComponents, ThinSlider
│   │   ├── theme/            # ColorExtractor (Palette em Dispatchers.Default) + Claro/Escuro/AMOLED
│   │   ├── navigation/       # BottomBar (6 abas) + MiniPlayer persistente
│   │   ├── player/           # Tela do Player, Fila reordenável, Loop A-B, Sleep Timer, Letras (.lrc)
│   │   ├── lockscreen/       # LockScreenPlayerActivity (setShowWhenLocked sem desbloquear o aparelho)
│   │   ├── library/          # Músicas, Pastas, Álbuns, Artistas, Playlists + Seleção Múltipla em lote
│   │   ├── lab/              # Laboratório DSP, Exportação Offline, Timeline de Velocidade, Estúdio de Remix
│   │   ├── mood/             # Check-in Diário + Etiquetas + Mapa Emocional 2D
│   │   ├── games/            # Hub Compose (GamesScreen) + GameWebViewHost (WebViewAssetLoader offline + WebGL cleanup)
│   │   ├── stats/            # Estatísticas (Regra dos 50% com duração cheia + Card Compartilhável)
│   │   └── settings/         # Personalização, Tela de Bloqueio e Desempenho
│   ├── MusicApplication.kt
│   └── MainActivity.kt
└── .github/workflows/
    └── build-apk.yml         # Compilação automática do APK no GitHub
```

## 4. Roadmap Futuro (Fase 5 — 100% Offline)
- **Ideias de Expansão (Fase 5 — 100% Offline):**
  1. **Backup & Restauração Offline (`.json`):** Exportar/importar playlists, favoritos, presets manuais, etiquetas de humor, timelines de velocidade e histórico de reproduções via SAF para nunca perder dados ao trocar de celular.
  2. **Playlists Inteligentes (Smart Rules):** Regras dinâmicas offline (ex.: *Mais tocadas do mês + Humor Foco*, *Favoritas nunca tocadas há 30 dias*, *Duração > 3 min*) recalculadas automaticamente a partir do Room.
  3. **Visualizador de Áudio Reativo (Canvas 60 FPS):** Barras/ondas minimalistas sincronizadas com o ritmo da música no fundo do Player usando `Visualizer` nativo do Android (com toggle de economia de bateria para Snapdragon 680).
