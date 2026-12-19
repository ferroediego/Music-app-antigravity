# Pulse Music — App de Música Nativo Android (100% Offline)

App pessoal nativo para Android desenvolvido em **Kotlin + Jetpack Compose + Material 3 + Media3**, otimizado para **Samsung Galaxy A23 4G** (Android 14 / API 34, Snapdragon 680, 4 GB RAM). Veja a especificação completa em [`ARCHITECTURE.md`](ARCHITECTURE.md).

## Status das Fases

### Fase 1 (Completa)
- **Motor de Áudio Media3**: `MusicPlaybackService` (`MediaSessionService` + `ExoPlayer`) em foreground com controles na notificação, tela de bloqueio e Bluetooth.
- **Player em Tela Cheia 100% Opaco**: Abertura automática ao tocar qualquer faixa, layout minimalista limpo com capa quadrada, ações rápidas (Favoritar, Etiquetar Humor, Playlist, Info, Menu `•••` com Loop A–B recolhível), slider fino, 5 controles inferiores (incluindo BottomSheet de **Volume / Saída de Áudio** e atalho direto para o **Lab**), Sleep Timer com restauração segura de volume, Fila reordenável e Letras sincronizadas `.lrc`.
- **Biblioteca Offline**: Scanner `MediaStore` (MP3, FLAC, WAV, OGG, M4A, OPUS, AAC), capas embutidas com cache leve Coil (4 GB RAM), busca rápida e 5 abas (**Músicas**, **Pastas**, **Álbuns**, **Artistas**, **Playlists** com criar/editar/excluir no Room).
- **Tema Dinâmico & CI/CD**: Modos **AMOLED**, **Escuro**, **Claro** e **Sistema** + `Palette` em `Dispatchers.Default` + GitHub Actions (`.github/workflows/build-apk.yml`).

### Fase 2 (Completa — DSP & Humor)
- **Laboratório de Áudio (aba `Lab`)**:
  - Sliders independentes de **Velocidade e Tom (Pitch)** (`0.50x–2.00x`) + toggle **Vincular Velocidade + Tom**.
  - **Presets de 1 toque**: `Normal`, `Speed Up`, `Slowed + Reverb`, `Nightcore`.
  - **Reverb & Equalizador nativos** ligados ao `audioSessionId` do ExoPlayer (`PresetReverb` com `AuxEffectInfo` + `Equalizer` seguro).
  - **Áudio 8D real**: `Audio8DProcessor` (`BaseAudioProcessor` customizado) com panning estéreo senoidal e controle de velocidade de rotação.
  - **Camadas de Som Ambiente**: `AmbientMixer` com os 4 loops offline (`rain.wav`, `wind.wav`, `fireplace.wav`, `vinyl.wav`) pausando automaticamente com a música.
  - **Crossfade Inteligente**: transição suave configurável de `0s` a `10s`.
- **Sistema de Humor & Mapa Emocional 2D (aba `Humor`)**:
  - Etiquetas no Room (`TrackMoodCrossRef` com migração segura `v1 → v2`) acessíveis pelo Player, menu `⋮` da Biblioteca e modal de Playlist.
  - **Check-in Diário** na primeira abertura do dia (e manual na aba Humor) com os 6 humores + **"Não sei"** (mix equilibrado ou Mapa 2D).
  - **Mapa Emocional 2D interativo** (Valência × Intensidade) com cursor arrastável e reprodução instantânea das faixas mais próximas.

### Fase 3 (Próxima Etapa)
- **Experiências / Jogos Offline**: WebView com ciclo de vida otimizado de RAM rodando `flower_field`, `endless_road`, `flappy` e `zen_bubbles` (`three.min.js` já empacotado).
- **Estatísticas Avançadas**: Gráficos Semana / Mês / Ano sobre o histórico Room (regra dos 50% já ativa).
