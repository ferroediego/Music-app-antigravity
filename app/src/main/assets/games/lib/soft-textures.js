/* Pulse Music — Shared Procedural Soft CanvasTexture Generator (Three.js r128, 100% offline) */
(function () {
  "use strict";

  var trackedTextures = [];

  function track(tex) {
    if (tex) trackedTextures.push(tex);
    return tex;
  }

  /**
   * Circular radial glow sprite texture — eliminates square WebGL THREE.Points artifacts
   * on stars, fireflies, street-lamp halos, and headlight lenses.
   */
  function makeSoftCircleTexture(innerColor, midColor, outerColor, size) {
    var sz = size || 64;
    var c = document.createElement("canvas");
    c.width = sz;
    c.height = sz;
    var ctx = c.getContext("2d");
    var half = sz / 2;
    var g = ctx.createRadialGradient(half, half, 0, half, half, half);
    g.addColorStop(0.0, innerColor || "rgba(255,255,255,1)");
    g.addColorStop(0.35, midColor || "rgba(255,255,255,0.48)");
    g.addColorStop(1.0, outerColor || "rgba(255,255,255,0)");
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, sz, sz);
    var tex = new THREE.CanvasTexture(c);
    tex.needsUpdate = true;
    return track(tex);
  }

  /**
   * Thin elongated translucent rain streak texture for 3D rain particles (no white squares).
   */
  function makeRainStreakTexture(colorRgb) {
    var c = document.createElement("canvas");
    c.width = 32;
    c.height = 64;
    var ctx = c.getContext("2d");
    var rgb = colorRgb || "210,235,255";
    var g = ctx.createLinearGradient(16, 4, 16, 60);
    g.addColorStop(0.0, "rgba(" + rgb + ",0)");
    g.addColorStop(0.35, "rgba(" + rgb + ",0.55)");
    g.addColorStop(0.85, "rgba(" + rgb + ",0.85)");
    g.addColorStop(1.0, "rgba(" + rgb + ",0)");
    ctx.fillStyle = g;
    ctx.beginPath();
    ctx.ellipse(16, 32, 2.2, 26, 0, 0, Math.PI * 2);
    ctx.fill();
    var tex = new THREE.CanvasTexture(c);
    tex.needsUpdate = true;
    return track(tex);
  }

  /**
   * Soft additive ground headlight beam projection texture (lies flat on road plane).
   */
  function makeRoadLightGlowTexture() {
    var c = document.createElement("canvas");
    c.width = 128;
    c.height = 256;
    var ctx = c.getContext("2d");
    var g = ctx.createRadialGradient(64, 240, 6, 64, 150, 128);
    g.addColorStop(0.0, "rgba(255,244,205,0.58)");
    g.addColorStop(0.45, "rgba(255,235,180,0.22)");
    g.addColorStop(1.0, "rgba(255,230,170,0)");
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, 128, 256);
    var tex = new THREE.CanvasTexture(c);
    tex.needsUpdate = true;
    return track(tex);
  }

  /**
   * Soft contact shadow ellipse placed directly beneath the 3rd-person car (shadowMap stays off).
   */
  function makeCarShadowTexture() {
    var c = document.createElement("canvas");
    c.width = 128;
    c.height = 128;
    var ctx = c.getContext("2d");
    var g = ctx.createRadialGradient(64, 64, 10, 64, 64, 60);
    g.addColorStop(0.0, "rgba(0,0,0,0.52)");
    g.addColorStop(0.65, "rgba(0,0,0,0.22)");
    g.addColorStop(1.0, "rgba(0,0,0,0)");
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, 128, 128);
    var tex = new THREE.CanvasTexture(c);
    tex.needsUpdate = true;
    return track(tex);
  }

  /**
   * Organic 256x256 meadow grass texture with subtle blade strokes and gentle patches.
   */
  function makeDetailedGrassTexture() {
    var c = document.createElement("canvas");
    c.width = 256;
    c.height = 256;
    var ctx = c.getContext("2d");
    ctx.fillStyle = "#5b9a52";
    ctx.fillRect(0, 0, 256, 256);

    // Soft organic tonal patches
    for (var p = 0; p < 48; p++) {
      var px = Math.random() * 256;
      var py = Math.random() * 256;
      var pr = 18 + Math.random() * 34;
      var pg = ctx.createRadialGradient(px, py, 2, px, py, pr);
      pg.addColorStop(0, p % 2 === 0 ? "rgba(138,198,108,0.16)" : "rgba(58,108,54,0.14)");
      pg.addColorStop(1, "rgba(0,0,0,0)");
      ctx.fillStyle = pg;
      ctx.beginPath();
      ctx.arc(px, py, pr, 0, Math.PI * 2);
      ctx.fill();
    }

    // Crisp fine grass blades
    for (var i = 0; i < 1400; i++) {
      var x = Math.random() * 256;
      var y = Math.random() * 256;
      var h = 4 + Math.random() * 7;
      ctx.strokeStyle = i % 3 === 0
        ? "rgba(162,216,125,0.26)"
        : (i % 3 === 1 ? "rgba(48,96,46,0.24)" : "rgba(110,168,90,0.20)");
      ctx.lineWidth = 1.2;
      ctx.beginPath();
      ctx.moveTo(x, y);
      ctx.lineTo(x + (Math.random() - 0.5) * 3, y - h);
      ctx.stroke();
    }

    var tex = new THREE.CanvasTexture(c);
    tex.wrapS = THREE.RepeatWrapping;
    tex.wrapT = THREE.RepeatWrapping;
    tex.repeat.set(22, 22);
    tex.needsUpdate = true;
    return track(tex);
  }

  /**
   * Detailed 256x512 highway asphalt texture with dashed center stripes and subtle road grain.
   */
  function makeAsphaltTexture() {
    var c = document.createElement("canvas");
    c.width = 256;
    c.height = 512;
    var ctx = c.getContext("2d");
    ctx.fillStyle = "#262b35";
    ctx.fillRect(0, 0, 256, 512);

    // Tire track darkening
    ctx.fillStyle = "rgba(0,0,0,0.10)";
    ctx.fillRect(46, 0, 38, 512);
    ctx.fillRect(172, 0, 38, 512);

    // Fine mineral speckle
    for (var i = 0; i < 1600; i++) {
      ctx.fillStyle = i % 2 === 0 ? "rgba(255,255,255,0.032)" : "rgba(0,0,0,0.065)";
      ctx.fillRect(Math.random() * 256, Math.random() * 512, 2, 3);
    }

    // Crisp side shoulder lines
    ctx.fillStyle = "rgba(242,246,252,0.82)";
    ctx.fillRect(12, 0, 6, 512);
    ctx.fillRect(238, 0, 6, 512);

    // Dashed yellow center divider
    ctx.fillStyle = "rgba(255,212,102,0.90)";
    ctx.fillRect(124, 24, 8, 172);
    ctx.fillRect(124, 280, 8, 172);

    var tex = new THREE.CanvasTexture(c);
    tex.wrapS = THREE.ClampToEdgeWrapping;
    tex.wrapT = THREE.RepeatWrapping;
    tex.needsUpdate = true;
    return track(tex);
  }

  /**
   * Shimmering vertical-ray Aurora curtain CanvasTexture (emerald -> cyan -> soft violet).
   */
  function makeAuroraTexture() {
    var c = document.createElement("canvas");
    c.width = 256;
    c.height = 128;
    var ctx = c.getContext("2d");

    // Soft vertical gradient base
    var g = ctx.createLinearGradient(0, 0, 0, 128);
    g.addColorStop(0.0, "rgba(130,90,255,0)");
    g.addColorStop(0.28, "rgba(145,105,255,0.42)");
    g.addColorStop(0.58, "rgba(56,226,216,0.72)");
    g.addColorStop(0.80, "rgba(72,248,162,0.85)");
    g.addColorStop(1.0, "rgba(72,248,162,0)");
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, 256, 128);

    // Subtle vertical light curtains
    for (var x = 0; x < 256; x += 6) {
      var intensity = 0.12 + 0.28 * (0.5 + 0.5 * Math.sin(x * 0.17) * Math.cos(x * 0.05));
      var ray = ctx.createLinearGradient(x, 0, x, 128);
      ray.addColorStop(0.0, "rgba(255,255,255,0)");
      ray.addColorStop(0.55, "rgba(180,255,235," + intensity.toFixed(2) + ")");
      ray.addColorStop(1.0, "rgba(255,255,255,0)");
      ctx.fillStyle = ray;
      ctx.fillRect(x, 0, 4, 128);
    }

    // Fade left & right edges cleanly so ribbon has no hard border
    ctx.globalCompositeOperation = "destination-in";
    var edgeMask = ctx.createLinearGradient(0, 0, 256, 0);
    edgeMask.addColorStop(0.0, "rgba(255,255,255,0)");
    edgeMask.addColorStop(0.14, "rgba(255,255,255,1)");
    edgeMask.addColorStop(0.86, "rgba(255,255,255,1)");
    edgeMask.addColorStop(1.0, "rgba(255,255,255,0)");
    ctx.fillStyle = edgeMask;
    ctx.fillRect(0, 0, 256, 128);

    var tex = new THREE.CanvasTexture(c);
    tex.needsUpdate = true;
    return track(tex);
  }

  /**
   * Soft oval sakura petal / autumn leaf sprite texture (tinted via PointsMaterial vertex/material color).
   */
  function makePetalTexture() {
    var c = document.createElement("canvas");
    c.width = 48;
    c.height = 48;
    var ctx = c.getContext("2d");
    ctx.save();
    ctx.translate(24, 24);
    ctx.rotate(-0.45);
    var g = ctx.createRadialGradient(-2, -3, 2, 0, 0, 20);
    g.addColorStop(0.0, "rgba(255,255,255,1.0)");
    g.addColorStop(0.62, "rgba(255,255,255,0.92)");
    g.addColorStop(1.0, "rgba(255,255,255,0.0)");
    ctx.fillStyle = g;
    ctx.beginPath();
    ctx.ellipse(0, 0, 10.5, 17.5, 0, 0, Math.PI * 2);
    ctx.fill();
    // Subtle petal notch at tip for delicate sakura silhouette
    ctx.globalCompositeOperation = "destination-out";
    ctx.beginPath();
    ctx.arc(0, -16.5, 4.2, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();
    var tex = new THREE.CanvasTexture(c);
    tex.needsUpdate = true;
    return track(tex);
  }

  function disposeAll() {
    for (var i = 0; i < trackedTextures.length; i++) {
      try {
        if (trackedTextures[i] && typeof trackedTextures[i].dispose === "function") {
          trackedTextures[i].dispose();
        }
      } catch (_) {}
    }
    trackedTextures.length = 0;
  }

  window.PulseSoftTextures = {
    track: track,
    makeSoftCircleTexture: makeSoftCircleTexture,
    makeRainStreakTexture: makeRainStreakTexture,
    makeRoadLightGlowTexture: makeRoadLightGlowTexture,
    makeCarShadowTexture: makeCarShadowTexture,
    makeDetailedGrassTexture: makeDetailedGrassTexture,
    makeAsphaltTexture: makeAsphaltTexture,
    makeAuroraTexture: makeAuroraTexture,
    makePetalTexture: makePetalTexture,
    disposeAll: disposeAll
  };
})();
