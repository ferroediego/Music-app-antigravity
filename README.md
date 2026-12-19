# Pulse Music — App de Música Nativo Android (100% Offline)

App pessoal nativo para Android desenvolvido em **Kotlin + Jetpack Compose + Material 3 + Media3**, otimizado para **Samsung Galaxy A23 4G** (Android 14 / API 34, Snapdragon 680, 4 GB RAM).

## Status das Fases

### Fase 1 (Implementada)
- **Motor de Áudio Media3**: `MusicPlaybackService` (`MediaSessionService` + `ExoPlayer`) com reprodução contínua em segundo plano, controles na tela de bloqueio, notificação e Bluetooth.
- **Biblioteca Offline Completa**: Scanner `MediaStore` para MP3, FLAC, WAV, OGG, M4A, OPUS e AAC, organizado em **Músicas**, **Pastas**, **Álbuns**, **Artistas** e **Playlists** (Room), com busca e favoritos.
- **Player Completo**: MiniPlayer persistente, tela expandida, fila de reprodução, **Loop A-B**, letras sincronizadas offline (`.lrc`) e registro automático de reproduções pela **regra dos 50%**.
- **Tema Dinâmico & Desempenho**: Modos **AMOLED**, **Escuro**, **Claro** e **Sistema** (DataStore) + extração de cores das capas em thread de background (`Palette API` com cache LRU).
- **Assets Offline Prontos**: Loops sintetizados sem cliques em `app/src/main/assets/ambient/` (`rain.wav`, `wind.wav`, `fireplace.wav`, `vinyl.wav`) e `three.min.js` local em `app/src/main/assets/games/lib/`.
- **CI/CD**: GitHub Actions (`.github/workflows/build-apk.yml`) gera `.apk` de debug/release e roda testes unitários a cada push.

### Fase 2 (Próxima Etapa)
- **Laboratório DSP**: Speed/Pitch independentes, Equalizer, PresetReverb, `Audio8DProcessor` customizado e mixer de camadas ambiente.
- **Humor**: Check-in diário, etiquetas por faixa e Mapa Emocional 2D.
- **Experiências / Jogos Offline**: WebView com ciclo de vida otimizado de RAM rodando `flower_field`, `endless_road`, `flappy` e `zen_bubbles`.
- **Estatísticas Avançadas**: Gráficos Semana / Mês / Ano sobre o histórico Room.
