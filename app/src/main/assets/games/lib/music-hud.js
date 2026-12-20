/* Pulse Music — Shared Offline Bridge, FPS-Capped Loop, WebGL Cleanup & Collapsible Mini-HUD */
(function () {
  "use strict";

  var defaultState = {
    fpsLimit: 60,
    graphicsQuality: "LIGHT",
    currentMood: "RELAXADO",
    accentColorHex: "#7C5CFF",
    isDarkTheme: true,
    trackTitle: "",
    trackArtist: "",
    isPlaying: false,
    audioVolume: 1.0,
    highScore: 0,
    safeTopDp: 32
  };

  var state = Object.assign({}, defaultState);
  var paused = false;
  var stateListeners = [];
  var pauseListeners = [];
  var activeLoops = [];
  var customDisposeFns = [];
  var hudCollapsed = false;
  var hudHidden = false;
  var sfxEnabled = false;
  var audioCtx = null;

  function applySafeTopVar() {
    try {
      var topDp = Math.max(0, Math.min(96, Number(state.safeTopDp) || 32));
      document.documentElement.style.setProperty("--safe-top", topDp + "px");
    } catch (_) {}
  }

  function parseInitialBridgeState() {
    try {
      if (window.AndroidBridge && typeof window.AndroidBridge.getBridgeState === "function") {
        var raw = window.AndroidBridge.getBridgeState();
        if (raw) {
          var parsed = JSON.parse(raw);
          state = Object.assign({}, state, parsed);
        }
      }
    } catch (_) {}
    applySafeTopVar();
  }

  function notifyState() {
    applySafeTopVar();
    updateHudUi();
    for (var i = 0; i < stateListeners.length; i++) {
      try {
        stateListeners[i](state);
      } catch (_) {}
    }
  }

  window.__onAndroidState = function (incoming) {
    try {
      var obj = typeof incoming === "string" ? JSON.parse(incoming) : incoming;
      if (obj && typeof obj === "object") {
        state = Object.assign({}, state, obj);
        notifyState();
      }
    } catch (_) {}
  };

  window.__setPaused = function (isPaused) {
    paused = !!isPaused;
    for (var i = 0; i < pauseListeners.length; i++) {
      try {
        pauseListeners[i](paused);
      } catch (_) {}
    }
  };

  window.__disposeScene = function () {
    paused = true;
    for (var i = 0; i < activeLoops.length; i++) {
      try {
        activeLoops[i].stop();
      } catch (_) {}
    }
    activeLoops.length = 0;

    for (var j = 0; j < customDisposeFns.length; j++) {
      try {
        customDisposeFns[j]();
      } catch (_) {}
    }
    customDisposeFns.length = 0;

    if (audioCtx) {
      try {
        audioCtx.close();
      } catch (_) {}
      audioCtx = null;
    }
    return "disposed";
  };

  function getPixelRatio() {
    var dpr = window.devicePixelRatio || 1;
    var cap = state.graphicsQuality === "BALANCED" ? 1.5 : 1.0;
    return Math.min(dpr, cap);
  }

  function createLoop(onFrame) {
    var rafId = 0;
    var stopped = false;
    var lastFrameTime = 0;

    function tick(now) {
      if (stopped) return;
      rafId = window.requestAnimationFrame(tick);
      if (paused) {
        lastFrameTime = now;
        return;
      }
      var fps = state.fpsLimit <= 30 ? 30 : 60;
      var frameInterval = 1000 / fps;
      if (lastFrameTime === 0) {
        lastFrameTime = now;
        try {
          onFrame(frameInterval / 1000, now);
        } catch (_) {}
        return;
      }
      var elapsed = now - lastFrameTime;
      if (elapsed >= frameInterval - 1) {
        lastFrameTime = now - (elapsed % frameInterval);
        var dt = Math.min(elapsed / 1000, 0.1);
        try {
          onFrame(dt, now);
        } catch (_) {}
      }
    }

    rafId = window.requestAnimationFrame(tick);
    var handle = {
      stop: function () {
        stopped = true;
        if (rafId) {
          window.cancelAnimationFrame(rafId);
          rafId = 0;
        }
      }
    };
    activeLoops.push(handle);
    return handle;
  }

  function disposeMaterial(mat) {
    if (!mat) return;
    var maps = [
      "map", "alphaMap", "aoMap", "bumpMap", "displacementMap",
      "emissiveMap", "envMap", "lightMap", "metalnessMap",
      "normalMap", "roughnessMap", "specularMap"
    ];
    for (var i = 0; i < maps.length; i++) {
      if (mat[maps[i]] && typeof mat[maps[i]].dispose === "function") {
        try {
          mat[maps[i]].dispose();
        } catch (_) {}
      }
    }
    if (typeof mat.dispose === "function") {
      try {
        mat.dispose();
      } catch (_) {}
    }
  }

  function disposeThree(renderer, scene) {
    if (scene && typeof scene.traverse === "function") {
      scene.traverse(function (obj) {
        if (obj.geometry && typeof obj.geometry.dispose === "function") {
          try {
            obj.geometry.dispose();
          } catch (_) {}
        }
        if (obj.material) {
          if (Array.isArray(obj.material)) {
            for (var i = 0; i < obj.material.length; i++) {
              disposeMaterial(obj.material[i]);
            }
          } else {
            disposeMaterial(obj.material);
          }
        }
      });
    }
    if (window.PulseSoftTextures && typeof window.PulseSoftTextures.disposeAll === "function") {
      try {
        window.PulseSoftTextures.disposeAll();
      } catch (_) {}
    }
    if (renderer) {
      try {
        var gl = typeof renderer.getContext === "function" ? renderer.getContext() : null;
        if (typeof renderer.dispose === "function") renderer.dispose();
        if (gl) {
          var loseExt = gl.getExtension("WEBGL_lose_context");
          if (loseExt) loseExt.loseContext();
        }
      } catch (_) {}
    }
  }

  function loadHighScore(gameId) {
    var localBest = 0;
    try {
      var stored = window.localStorage.getItem("pulse_score_" + gameId);
      if (stored) localBest = parseInt(stored, 10) || 0;
    } catch (_) {}
    var bridgeBest = typeof state.highScore === "number" ? state.highScore : 0;
    return Math.max(localBest, bridgeBest);
  }

  function saveHighScore(gameId, score) {
    var clean = Math.max(0, Math.floor(score || 0));
    var best = Math.max(loadHighScore(gameId), clean);
    try {
      window.localStorage.setItem("pulse_score_" + gameId, String(best));
    } catch (_) {}
    try {
      if (window.AndroidBridge && typeof window.AndroidBridge.saveHighScore === "function") {
        window.AndroidBridge.saveHighScore(gameId, best);
      }
    } catch (_) {}
    return best;
  }

  function playSoftTone(freq, durationMs, volume) {
    if (!sfxEnabled || paused) return;
    try {
      var Ctx = window.AudioContext || window.webkitAudioContext;
      if (!Ctx) return;
      if (!audioCtx) audioCtx = new Ctx();
      if (audioCtx.state === "suspended") audioCtx.resume();
      var osc = audioCtx.createOscillator();
      var gain = audioCtx.createGain();
      osc.type = "sine";
      osc.frequency.value = freq || 520;
      var peak = Math.min(0.08, volume || 0.04);
      gain.gain.setValueAtTime(0.0001, audioCtx.currentTime);
      gain.gain.exponentialRampToValueAtTime(peak, audioCtx.currentTime + 0.015);
      gain.gain.exponentialRampToValueAtTime(0.0001, audioCtx.currentTime + (durationMs || 90) / 1000);
      osc.connect(gain);
      gain.connect(audioCtx.destination);
      osc.start();
      osc.stop(audioCtx.currentTime + (durationMs || 90) / 1000 + 0.02);
    } catch (_) {}
  }

  // --- Collapsible Floating Mini-HUD ---
  var hudEl = null;
  var titleEl = null;
  var artistEl = null;
  var playBtnEl = null;
  var bodyEl = null;
  var toggleBtnEl = null;

  function injectHudStyles() {
    if (document.getElementById("pulse-music-hud-style")) return;
    var style = document.createElement("style");
    style.id = "pulse-music-hud-style";
    style.textContent =
      "#pulse-hud{" +
        "position:fixed;top:calc(var(--safe-top, 32px) + 8px);left:12px;right:12px;" +
        "z-index:9999;pointer-events:none;display:flex;align-items:center;justify-content:space-between;" +
        "font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;" +
        "transition:opacity 0.25s ease,transform 0.25s ease;" +
      "}" +
      "#pulse-hud.hidden{opacity:0;pointer-events:none;transform:translateY(-14px);}" +
      "#pulse-hud .ph-pill{" +
        "pointer-events:auto;display:flex;align-items:center;gap:6px;" +
        "padding:6px 10px;border-radius:999px;backdrop-filter:blur(10px);-webkit-backdrop-filter:blur(10px);" +
        "border:1px solid rgba(255,255,255,0.16);box-shadow:0 6px 20px rgba(0,0,0,0.28);" +
        "max-width:calc(100vw - 74px);transition:all 0.2s ease;" +
      "}" +
      "#pulse-hud .ph-exit{" +
        "pointer-events:auto;width:36px;height:36px;border-radius:999px;border:1px solid rgba(255,255,255,0.18);" +
        "display:flex;align-items:center;justify-content:center;cursor:pointer;font-size:15px;font-weight:700;" +
        "backdrop-filter:blur(10px);-webkit-backdrop-filter:blur(10px);box-shadow:0 6px 18px rgba(0,0,0,0.28);" +
      "}" +
      "#pulse-hud .ph-btn{" +
        "background:transparent;border:none;color:inherit;width:28px;height:28px;border-radius:999px;" +
        "display:flex;align-items:center;justify-content:center;cursor:pointer;font-size:13px;padding:0;flex-shrink:0;" +
      "}" +
      "#pulse-hud .ph-btn:active{transform:scale(0.9);}" +
      "#pulse-hud .ph-meta{display:flex;flex-direction:column;min-width:0;max-width:128px;margin-right:2px;}" +
      "#pulse-hud .ph-title{font-size:11px;font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;line-height:1.2;}" +
      "#pulse-hud .ph-artist{font-size:9.5px;opacity:0.75;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;line-height:1.15;}" +
      "#pulse-hud .ph-body{display:flex;align-items:center;gap:4px;}" +
      "#pulse-hud .ph-body.collapsed{display:none;}";
    document.head.appendChild(style);
  }

  function mountHud() {
    if (hudEl || !document.body) return;
    applySafeTopVar();
    injectHudStyles();
    hudEl = document.createElement("div");
    hudEl.id = "pulse-hud";

    var pill = document.createElement("div");
    pill.className = "ph-pill";
    pill.id = "pulse-hud-pill";

    toggleBtnEl = document.createElement("button");
    toggleBtnEl.className = "ph-btn";
    toggleBtnEl.setAttribute("aria-label", "Recolher HUD de música");
    toggleBtnEl.textContent = "♪";
    toggleBtnEl.addEventListener("click", function (e) {
      e.stopPropagation();
      hudCollapsed = !hudCollapsed;
      if (bodyEl) bodyEl.className = hudCollapsed ? "ph-body collapsed" : "ph-body";
    });

    bodyEl = document.createElement("div");
    bodyEl.className = "ph-body";

    var meta = document.createElement("div");
    meta.className = "ph-meta";
    titleEl = document.createElement("div");
    titleEl.className = "ph-title";
    artistEl = document.createElement("div");
    artistEl.className = "ph-artist";
    meta.appendChild(titleEl);
    meta.appendChild(artistEl);

    var prevBtn = document.createElement("button");
    prevBtn.className = "ph-btn";
    prevBtn.textContent = "⏮";
    prevBtn.setAttribute("aria-label", "Anterior");
    prevBtn.addEventListener("click", function (e) {
      e.stopPropagation();
      if (window.AndroidBridge && window.AndroidBridge.prevTrack) window.AndroidBridge.prevTrack();
    });

    playBtnEl = document.createElement("button");
    playBtnEl.className = "ph-btn";
    playBtnEl.setAttribute("aria-label", "Tocar ou pausar");
    playBtnEl.addEventListener("click", function (e) {
      e.stopPropagation();
      if (window.AndroidBridge && window.AndroidBridge.togglePlayPause) window.AndroidBridge.togglePlayPause();
    });

    var nextBtn = document.createElement("button");
    nextBtn.className = "ph-btn";
    nextBtn.textContent = "⏭";
    nextBtn.setAttribute("aria-label", "Próxima");
    nextBtn.addEventListener("click", function (e) {
      e.stopPropagation();
      if (window.AndroidBridge && window.AndroidBridge.nextTrack) window.AndroidBridge.nextTrack();
    });

    bodyEl.appendChild(meta);
    bodyEl.appendChild(prevBtn);
    bodyEl.appendChild(playBtnEl);
    bodyEl.appendChild(nextBtn);

    pill.appendChild(toggleBtnEl);
    pill.appendChild(bodyEl);

    var exitBtn = document.createElement("button");
    exitBtn.className = "ph-exit";
    exitBtn.id = "pulse-hud-exit";
    exitBtn.textContent = "✕";
    exitBtn.setAttribute("aria-label", "Sair da experiência");
    exitBtn.addEventListener("click", function (e) {
      e.stopPropagation();
      if (window.AndroidBridge && window.AndroidBridge.closeGame) window.AndroidBridge.closeGame();
    });

    hudEl.appendChild(pill);
    hudEl.appendChild(exitBtn);
    document.body.appendChild(hudEl);
    updateHudUi();
  }

  function updateHudUi() {
    if (!hudEl) return;
    var accent = state.accentColorHex || "#7C5CFF";
    var dark = state.isDarkTheme !== false;
    var bg = dark ? "rgba(16, 17, 24, 0.72)" : "rgba(248, 249, 252, 0.86)";
    var fg = dark ? "#F4F5FA" : "#151722";
    var border = dark ? "rgba(255,255,255,0.14)" : "rgba(0,0,0,0.12)";

    var pill = document.getElementById("pulse-hud-pill");
    var exitBtn = document.getElementById("pulse-hud-exit");
    if (pill) {
      pill.style.background = bg;
      pill.style.color = fg;
      pill.style.borderColor = border;
    }
    if (exitBtn) {
      exitBtn.style.background = bg;
      exitBtn.style.color = fg;
      exitBtn.style.borderColor = border;
    }
    if (toggleBtnEl) toggleBtnEl.style.color = accent;
    if (titleEl) titleEl.textContent = state.trackTitle || "Pulse Music";
    if (artistEl) artistEl.textContent = state.trackArtist || "Offline · Sem faixa ativa";
    if (playBtnEl) {
      playBtnEl.textContent = state.isPlaying ? "⏸" : "▶";
      playBtnEl.style.background = accent;
      playBtnEl.style.color = "#FFFFFF";
    }
    hudEl.className = hudHidden ? "hidden" : "";
  }

  parseInitialBridgeState();
  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", mountHud);
  } else {
    mountHud();
  }

  window.PulseBridge = {
    getState: function () { return state; },
    getSafeTop: function () { return Math.max(0, Math.min(96, Number(state.safeTopDp) || 32)); },
    isPaused: function () { return paused; },
    getPixelRatio: getPixelRatio,
    createLoop: createLoop,
    disposeThree: disposeThree,
    loadHighScore: loadHighScore,
    saveHighScore: saveHighScore,
    isSfxEnabled: function () { return sfxEnabled; },
    toggleSfx: function () {
      sfxEnabled = !sfxEnabled;
      return sfxEnabled;
    },
    playSoftTone: playSoftTone,
    setHudHidden: function (hidden) {
      hudHidden = !!hidden;
      updateHudUi();
    },
    onState: function (cb) {
      if (typeof cb === "function") {
        stateListeners.push(cb);
        try { cb(state); } catch (_) {}
      }
    },
    onPauseChange: function (cb) {
      if (typeof cb === "function") pauseListeners.push(cb);
    },
    registerDispose: function (fn) {
      if (typeof fn === "function") customDisposeFns.push(fn);
    }
  };
})();
