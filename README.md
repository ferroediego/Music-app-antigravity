# Pulse Music — v1.0.0 Final (App de Música Nativo Android 100% Offline)

App pessoal nativo para Android desenvolvido em **Kotlin + Jetpack Compose + Material 3 + Media3**, otimizado para **Samsung Galaxy A23 4G** (Android 14 / API 34, Snapdragon 680, 4 GB RAM). Estética **iOS Soft Bento** com dock flutuante em pílula, animações spring leves (60 FPS) e suporte aos temas **Claro**, **Escuro** e **AMOLED** com cor dinâmica extraída da capa do álbum.

Veja a especificação completa em [`ARCHITECTURE.md`](ARCHITECTURE.md).

## Versão Atual: `v1.0.0` (Fases 1–5 Completas)

### Fase 1 — Base, Media3 & Biblioteca
- **Motor de Áudio Media3**: `MusicPlaybackService` (`MediaSessionService` + `ExoPlayer`) em foreground com controles na notificação, tela de bloqueio e Bluetooth.
- **Player em Tela Cheia 100% Opaco**: Abertura automática com swipe-down para recolher, capa quadrada, ações rápidas, slider fino, Loop A–B recolhível, 5 controles inferiores (Volume/Saída de Áudio + atalho Lab), Sleep Timer com restauração segura de volume, Fila reordenável e Letras sincronizadas `.lrc` (direto + SAF).
- **Biblioteca Offline**: Scanner `MediaStore` (MP3, FLAC, WAV, OGG, M4A, OPUS, AAC), capas embutidas com cache leve Coil (4 GB RAM), busca rápida e 5 abas (**Músicas**, **Pastas**, **Álbuns**, **Artistas**, **Playlists**).

### Fase 2 — Laboratório DSP & Sistema de Humor
- **Laboratório de Áudio (`Lab`)**: Speed/Pitch independentes + vínculo, 4 presets padrão (`Normal`, `Speed Up`, `Slowed + Reverb`, `Nightcore`), `PresetReverb` + `Equalizer` nativos, `Audio8DProcessor` real e `AmbientMixer` (Chuva, Vento, Lareira, Vinil pausando junto com a música).
- **Sistema de Humor & Mapa Emocional 2D (`Humor`)**: Etiquetas no Room (`TrackMoodCrossRef`), Check-in Diário (com opção *"Não sei"*) e Mapa Emocional 2D interativo.

### Fase 3 — Presets Manuais, Transição Suave, Stats & Card
- **Presets Manuais de 1 Toque (Room v3 `MIGRATION_2_3`)**: Salvar, aplicar, renomear, sobrescrever e excluir presets completos.
- **Transição Suave Quadrática (Fade-out → Fade-in)**: Sliders independentes `0s–10s`, curva perceptual $t^2$, fade-in exclusivo em transições automáticas (`MEDIA_ITEM_TRANSITION_REASON_AUTO`) e polling adaptativo.
- **Aba Estatísticas (`Stats`) + Card Compartilhável**: Períodos (`Esta semana`, Mês, Ano, `Tempo todo`), navegação histórica, alternância Músicas/Artistas/Histórico, humor dominante, Shuffle, busca, e Card com Top `5/10/15/20`, 6 paletas, **SALVAR** via `MediaStore` (`Pictures/PulseMusic`, `IS_PENDING`) e **COMPARTILHAR** via `FileProvider`.
- **Informações Completas (`i`) + Edição Local de Tags**: Extração técnica via `MediaMetadataRetriever`/`MediaExtractor` em `Dispatchers.IO` com `release()` garantido e override local seguro no Room (`TrackMetadataOverrideEntity`).
- **Ordenação Automática & Ajustes**: 9 critérios persistidos no DataStore, 8 cores de destaque, temas `Claro`/`Escuro`/`AMOLED`, Check-in Diário e desempenho (`30/60 FPS`, Qualidade 3D `Leve`/`Equilibrada`).

### Fase 3.5 — Exportação Offline, Timeline, Remix, Widgets & Tela de Bloqueio
- **Tempo Total Corrigido nas Stats**: Mantém a regra dos 50% para validar reproduções e soma a duração completa (`track.durationMs`) para cada reprodução válida.
- **Camadas de Som Ambiente Aprimoradas**: Botões `-`/`+` (5%), mute com memória de volume, **Volume geral (`0%–150%`)** com `LoudnessEnhancer` seguro e persistência no Room v4 (`MIGRATION_3_4`) e DataStore.
- **Exportação Offline (`M4A`/`WAV`)**: Pipeline em streaming (`MediaExtractor` → `MediaCodec` → 44.1 kHz estéreo → `SonicAudioProcessor` → `Audio8DProcessor` → reverb → mix ambiente → AAC/WAV) salvando em `Music/PulseMusic Exports/` (`IS_PENDING`).
- **Automação de Velocidade por Trechos (Timeline)**: Editor visual de blocos com rampa suave, execução em tempo real e suporte na exportação.
- **Estúdio de Remix**: Unir 2+ faixas com recorte fino (`±0.5s`), speed/pitch vinculado individual, volume, crossfade (`0s–8s`), prévia ao vivo e exportação em streaming.
- **Widgets na Tela Inicial (4×1 & 4×2)**: Atualização por eventos com capas reduzidas (`160×160` `RGB_565`).
- **Tela de Bloqueio (Android 14 / One UI)**: Notificação `VISIBILITY_PUBLIC` com `Favoritar`, `Aleatório` e `Trocar música`, `C.WAKE_MODE_LOCAL`, e `LockScreenPlayerActivity` opcional.
- **Seleção Múltipla em Lote**: Long-press ou botão Selecionar em Músicas, Pastas, Álbuns, Artistas, Playlists e Stats.

### Fase 4 & 4.5 — Design iOS Soft Bento & 9 Experiências/Jogos 100% Offline
- **Dock Flutuante em Pílula com Física Spring**: Indicador deslizante horizontal e transições direcionais suaves entre abas.
- **Hub `Jogos` + Host `WebView` Otimizado**: Carregamento estritamente offline (`WebViewAssetLoader`, `blockNetworkLoads = true`), `safeTopDp` para barra de status, pausa automática em background e limpeza WebGL (`WEBGL_lose_context`).
- **2 Cenários 3D Low-Poly (Three.js r128, `shadowMap = false`):**
  - **Campo de Flores (Modo Apreciar)**: Flores em `InstancedMesh`, horários, climas, céus (incluindo Aurora & vaga-lumes), joystick virtual e **Sentar e Apreciar**.
  - **Estrada Infinita (Modo Viagem)**: 5 biomas (*Serra & Lago*, *Cidade à Noite*, *Costa / Praia*, *Deserto / Cânion*, *Floresta*), chuva simétrica 360° em 3ª pessoa, gotas limpas no vidro, câmera livre com arrasto multi-toque nas 3 visões (`Passageiro`, `1ª Pessoa`, `3ª Pessoa`) e modo **Dirigir Manual** com pedais.
- **7 Mini-Jogos Casuais & Foco (Canvas 2D / DOM):**
  - **Flappy Minimalista**, **Gotas Zen**, **Constelações**, **Órbita de Foco**, **Sequência de Luz**, **Grade de Foco 1→25 (Schulte)** (recordes separados `4×4`/`5×5` + peso `×2.0` no Hub) e **Cor ou Palavra (Stroop)** (~15% congruente + feedback da rodada anterior com ponto colorido).

### Fase 5 (`v1.0.0`) — Backup Offline, Playlists Inteligentes & Visualizador Reativo
- **Backup & Restauração Offline (`.json` via SAF)**: Exporta/restaura em formato versionado (`schemaVersion: 1`, `MinimalJson` puro Kotlin) cobrindo playlists manuais e inteligentes, favoritas, histórico, humores, check-ins, presets DSP (`ambientMasterVolume`), overrides de tags, timelines de velocidade, recordes dos jogos e preferências. Religamento resiliente entre aparelhos (`trackId` → `fileName + durationMs` → `title + artist + durationMs`) com prévia e modos **Mesclar (Seguro)** ou **Substituir dados** em transação Room.
- **Playlists Inteligentes (DataStore JSON, sem alterar Room v4)**: 5 listas prontas (*Mais tocadas do mês*, *Favoritas*, *Adicionadas recentemente*, *Nunca ouvidas*, *Vibe do Humor Atual*) + criador **"+ Nova Playlist Inteligente"** com regras combináveis avaliadas pelo `SmartPlaylistEvaluator`.
- **Visualizador de Áudio Reativo (Canvas 30/60 FPS)**: 3 estilos (**Barras Minimalistas**, **Anel / Pulso da Capa**, **Onda Suave**) + **Desligado** e modo **Tela Cheia**. Usa `android.media.audiofx.Visualizer` somente com opt-in e permissão contextual `RECORD_AUDIO` (nada é gravado), com fallback procedural rítmico automático em caso de recusa, erro ou bloqueio Bluetooth/One UI.

## Testes Unitários (JVM)
Execute localmente com:
```bash
./gradlew testDebugUnitTest assembleDebug --no-daemon
```
Suítes principais em `app/src/test/java/com/personal/musicapp/`:
- `BackupSerializerAndRelinkerTest` — serialização/validação JSON, corrupção/esquema inválido, religamento 3 camadas e merges seguros.
- `SmartPlaylistEvaluatorTest` — 5 listas padrão, regra combinada e codec JSON.
- `StatsAggregatorTest` — regra dos 50% com soma da duração cheia.
- `GamesCatalogTest` — cobertura dos 6 humores e ponte JS das 9 experiências.
- `TrackSorterTest`, `SpeedAutomationTest`, `AmbientMixerTest`, `TransitionFadeTest`, `ExportPipelineTest`, `LrcParserTest`, `EmotionalMapTest`.

## Roadmap Futuro Opcional (`v1.1+`)
- **Backup agendado opcional** para pasta local escolhida via SAF.
- **Letras com tradução lado a lado** (`.lrc` bilíngue offline).
- **Equalizador paramétrico 10 bandas** em DSP customizado.
- **Novos biomas sazonais** (Neve / Outono) na Estrada Infinita.
