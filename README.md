# Pulse Music — App de Música Nativo Android (100% Offline)

App pessoal nativo para Android desenvolvido em **Kotlin + Jetpack Compose + Material 3 + Media3**, otimizado para **Samsung Galaxy A23 4G** (Android 14 / API 34, Snapdragon 680, 4 GB RAM). Veja a especificação completa em [`ARCHITECTURE.md`](ARCHITECTURE.md).

## Status das Fases

### Fase 1 (Completa)
- **Motor de Áudio Media3**: `MusicPlaybackService` (`MediaSessionService` + `ExoPlayer`) em foreground para reprodução contínua em segundo plano, controles na notificação, tela de bloqueio e botões de fone Bluetooth.
- **Player Completo**: MiniPlayer fixo + Player em tela cheia com Play/Pause, Próxima/Anterior, Barra de progresso, Shuffle, Repeat (Off/All/One), Favoritos, **Fila de reprodução reordenável**, **Sleep Timer** (15/30/45/60 min com fade-out suave de 5s + Fim da faixa), **Loop de Trecho (A–B)** com marcador visual e **letras sincronizadas `.lrc`**.
- **Biblioteca Offline**: Scanner `MediaStore` (MP3, FLAC, WAV, OGG, M4A, OPUS, AAC) com capas embutidas (fallback `loadThumbnail` Android 14 + Coil com cache leve para 4 GB RAM), busca rápida e 5 abas (**Músicas**, **Pastas**, **Álbuns**, **Artistas**, **Playlists** com criar/editar/excluir no Room).
- **Tema Dinâmico & Desempenho**: Modos **AMOLED**, **Escuro**, **Claro** e **Sistema** (DataStore) + extração de cores da capa com `Palette` em `Dispatchers.Default` tingindo suavemente o fundo do Player.
- **Assets Offline Prontos**: Loops sintetizados sem cliques em `app/src/main/assets/ambient/` (`rain.wav`, `wind.wav`, `fireplace.wav`, `vinyl.wav`) e `three.min.js` local em `app/src/main/assets/games/lib/`.
- **CI/CD**: GitHub Actions (`.github/workflows/build-apk.yml`) compila automaticamente o APK e executa testes unitários a cada push na branch `main`.

### Fase 2 (Próxima Etapa)
- **Laboratório DSP**: Speed/Pitch independentes, Equalizer, PresetReverb, `Audio8DProcessor` customizado e mixer de camadas ambiente.
- **Humor**: Check-in diário, etiquetas por faixa e Mapa Emocional 2D.
- **Experiências / Jogos Offline**: WebView com ciclo de vida otimizado de RAM rodando `flower_field`, `endless_road`, `flappy` e `zen_bubbles`.
- **Estatísticas Avançadas**: Gráficos Semana / Mês / Ano sobre o histórico Room (regra dos 50% já ativa).
