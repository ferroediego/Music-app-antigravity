# Pulse Music — App de Música Nativo Android (100% Offline)

App pessoal nativo para Android desenvolvido em **Kotlin + Jetpack Compose + Material 3 + Media3**, otimizado para **Samsung Galaxy A23 4G** (Android 14 / API 34, Snapdragon 680, 4 GB RAM). Veja a especificação completa em [`ARCHITECTURE.md`](ARCHITECTURE.md).

## Status das Fases

### Fase 1 (Completa)
- **Motor de Áudio Media3**: `MusicPlaybackService` (`MediaSessionService` + `ExoPlayer`) em foreground com controles na notificação, tela de bloqueio e Bluetooth.
- **Player em Tela Cheia 100% Opaco**: Abertura automática ao tocar qualquer faixa, layout minimalista com capa quadrada, ações rápidas, slider fino, Loop A–B recolhível, 5 controles inferiores (Volume/Saída de Áudio + atalho Lab), Sleep Timer com restauração segura de volume, Fila reordenável e Letras `.lrc`.
- **Biblioteca Offline**: Scanner `MediaStore` (MP3, FLAC, WAV, OGG, M4A, OPUS, AAC), capas embutidas com cache leve Coil (4 GB RAM), busca rápida e 5 abas (**Músicas**, **Pastas**, **Álbuns**, **Artistas**, **Playlists**).

### Fase 2 (Completa — DSP & Humor)
- **Laboratório de Áudio (`Lab`)**: Speed/Pitch independentes + vínculo, 4 presets padrão (`Normal`, `Speed Up`, `Slowed + Reverb`, `Nightcore`), `PresetReverb` + `Equalizer` nativos, `Audio8DProcessor` real e `AmbientMixer` (Chuva, Vento, Lareira, Vinil pausando junto com a música).
- **Sistema de Humor & Mapa Emocional 2D (`Humor`)**: Etiquetas no Room (`TrackMoodCrossRef`), Check-in Diário (com opção *"Não sei"*) e Mapa Emocional 2D interativo.

### Fase 3 (Completa — Presets Manuais, Fade, Stats/Card, Info Completa, Ordenação & Ajustes)
- **Presets Manuais de 1 Toque (Room v3 `MIGRATION_2_3`)**: Salvar, aplicar em 1 toque, renomear, sobrescrever e excluir presets completos (Speed, Pitch, Reverb, EQ, 8D e volumes ambiente).
- **Transição Suave Quadrática (Fade-out → Fade-in)**: Sliders independentes `0s–10s`, curva perceptual $t^2$, fade-in exclusivo em transições automáticas (`MEDIA_ITEM_TRANSITION_REASON_AUTO`), clamp para faixas curtas e polling adaptativo (`50ms` nas janelas de fade / `250ms` fora delas).
- **Aba Estatísticas (`Stats`) + Gerador de Card Compartilhável**: Cards de período (`Esta semana`, Mês, Ano, `Tempo todo`), navegação de períodos anteriores, alternância Músicas/Artistas/Histórico, humor dominante, Shuffle, busca, e modal de Card com Top `5/10/15/20`, 6 paletas, `HorizontalPager` (2 estilos), **SALVAR** via `MediaStore` (`Pictures/PulseMusic` com `IS_PENDING`) e **COMPARTILHAR** via `FileProvider`.
- **Informações Completas da Música (`i`) + Edição Local de Tags**: Extração técnica via `MediaMetadataRetriever` e `MediaExtractor` em `Dispatchers.IO` (com `release()` em `finally` e canais formatados sem valores negativos), capa ampliável, datas convertidas de segundos para ms, limpeza de histórico da faixa e edição local segura no Room (`TrackMetadataOverrideEntity`).
- **Ordenação Automática & Ajustes**: 9 critérios de ordenação persistidos no DataStore, 8 cores de destaque minimalistas, temas `Claro`/`Escuro`/`AMOLED`, Check-in Diário e controles de desempenho (`30/60 FPS` e Qualidade 3D `Leve`/`Equilibrada`).

### Fase 3.5 (Completa — Stats Corrigidas, Exportação Offline, Timeline, Remix, Widgets, Tela de Bloqueio & Lote)
- **Estatísticas (Tempo Total Corrigido Retroativamente):** Mantém a regra dos 50% para validar reproduções, mas soma a **duração completa da música** (`track.durationMs`) para cada reprodução válida no resumo e no Card Compartilhável (com fallback seguro se o arquivo foi deletado).
- **Camadas de Som Ambiente Aprimoradas:** Botões rápidos `-`/`+` (5%), mute/desmute no ícone com memória de volume, slider **Volume geral dos ambientes (`0%–150%`)** com `LoudnessEnhancer` seguro acima de 100%, botão **Zerar tudo** e persistência no DataStore e nos presets manuais (Room v4 `MIGRATION_3_4`).
- **Exportação de Música Modificada (100% Offline):** Pipeline em streaming (`MediaExtractor` → `MediaCodec` → normalização 44.1 kHz estéreo → `SonicAudioProcessor` → `Audio8DProcessor` → reverb algorítmico → mix de ambientes → AAC `M4A` 128/192/256 kbps ou `WAV`) salvando em `Music/PulseMusic Exports/` via `MediaStore` (`IS_PENDING`).
- **Automação de Velocidade e Tom por Trechos (Timeline):** Editor visual de blocos na linha do tempo com transições instantâneas ou suaves (`0.5s–2s`), execução em tempo real com throttle `>= 90ms` e suporte completo na exportação offline.
- **Estúdio de Remix (Juntar Músicas):** Unir 2+ faixas com recorte individual (`Início/Fim`), velocidade/tom, volume, crossfade (`0s–8s`), prévia ao vivo e exportação em streaming M4A/WAV.
- **Widgets na Tela Inicial (4×1 Compacto & 4×2 Expandido):** Atualização 100% por eventos, capas reduzidas (`160×160` `RGB_565`) e respeito ao tema/cor de destaque.
- **Otimização para Tela de Bloqueio (Android 14 / One UI):** Notificação `VISIBILITY_PUBLIC` com ações `Favoritar`, `Aleatório` e `Trocar música`, `C.WAKE_MODE_LOCAL` + `WAKE_LOCK`, e `LockScreenPlayerActivity` opcional (ativada em Ajustes, sem desbloquear o aparelho).
- **Seleção Múltipla em Lote:** Long-press ou botão Selecionar em Músicas, Pastas, Álbuns, Artistas, Playlists e Stats com ações em lote (`Playlist`, `Humor`, `Fila`, `Tocar`, `Favoritar`).

### Fase 4 (Completa — Experiências 3D & Mini-Jogos 100% Offline)
- **Hub Nativo `Jogos` + Host `WebView` Otimizado (4 GB RAM):** Destaque **"Recomendados para hoje"** integrado ao humor atual, filtro pelos 6 humores, recordes persistidos em DataStore + `localStorage` (sem alterar Room v4), carregamento estritamente offline via `WebViewAssetLoader` (`blockNetworkLoads = true`), `FLAG_KEEP_SCREEN_ON` somente nos cenários 3D, pausa automática de `requestAnimationFrame` em background e limpeza completa de WebGL (`WEBGL_lose_context`) + `destroy()` ao sair.
- **Ponte Bidirecional Android ↔ JS + Mini-HUD Flutuante (`music-hud.js`):** Controle de música (Anterior / Play-Pause / Próxima / Sair) sem interromper o `Media3`, respeitando `30/60 FPS`, qualidade `LIGHT`/`BALANCED` (`devicePixelRatio` máx `1.0`/`1.5`), tema e cor de destaque.
- **2 Cenários 3D Low-Poly (Three.js r128, `shadowMap = false`):**
  - **Campo de Flores (Modo Apreciar):** Flores em `InstancedMesh` (`~240`/`~500`), Horário (`Manhã`, `Tarde`, `Pôr do Sol`, `Noite Estrelada`), Clima (`Limpo`, `Nublado`, `Chuva Suave`, `Neblina`), Céu (`Realista Suave`, `Pastel / Aquarela`, `Estrelado / Aurora`), joystick virtual e modo **Sentar e Apreciar**.
  - **Estrada Infinita (Modo Viagem):** Blocos reciclados com memória constante, Paisagem `Feliz` vs `Triste / Melancólico`, Clima (`Sol`, `Pôr do Sol`, `Noite`, `Chuva` com gotículas na janela), Velocidade de cruzeiro e 3 câmeras destacando **Passageiro (Banco de Trás)** em piloto automático.
- **4 Mini-Jogos Casuais Canvas 2D:** **Flappy Minimalista** (*Hype/Feliz*), **Gotas Zen** (*Triste/Relaxado*), **Constelações** (*Nostálgico/Triste/Foco*) e **Órbita de Foco** (*Foco/Hype*, modos Desafio e Calmo).

### Roadmap Futuro (Fase 5 — 100% Offline)
- **Backup & Restauração `.json`:** Exportar/importar playlists, favoritos, presets DSP, humores, timelines e histórico.
- **Playlists Inteligentes (Smart Rules):** Listas automáticas por critérios combinados (ex.: mais tocadas do mês + humor específico).
- **Visualizador de Áudio Reativo (Canvas 60 FPS):** Espectro/ondas minimalistas no Player com modo economia para Snapdragon 680.
