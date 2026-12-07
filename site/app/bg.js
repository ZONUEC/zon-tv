/* ZON TV animated backgrounds: fire, Makkah, nature. Original drawings, rendered on a small
   canvas and stretched to the screen, so they stay smooth on slow TVs. */
(function () {
  var cv = document.getElementById("bg");
  if (!cv) return;
  var cx = cv.getContext("2d");
  var mode = "none", raf = 0, last = 0, t0 = 0;
  var W = 0, H = 0;
  var FPS = 24;

  function size(w, h) { if (W !== w || H !== h) { W = cv.width = w; H = cv.height = h; } }

  /* ---------- fire: classic cellular fire, 160x90, warm palette ---------- */
  var FW = 160, FH = 90, heat = null, pal = [], img = null;
  for (var i = 0; i < 37; i++) {
    var k = i / 36;
    var r = Math.min(255, Math.round(40 + 600 * k)), g = Math.round(Math.max(0, Math.min(255, 360 * (k - 0.25)))), b = Math.round(Math.max(0, Math.min(255, 500 * (k - 0.72))));
    pal.push([r, g, b]);
  }
  pal[0] = [8, 4, 4];
  function fireInit() { size(FW, FH); heat = new Uint8Array(FW * FH); for (var x = 0; x < FW; x++) heat[(FH - 1) * FW + x] = 36; img = cx.createImageData(FW, FH); }
  function fire() {
    for (var x = 0; x < FW; x++) {
      heat[(FH - 1) * FW + x] = 30 + ((Math.random() * 7) | 0);
      for (var y = 1; y < FH; y++) {
        var src = y * FW + x, h = heat[src];
        if (h === 0) { heat[src - FW] = 0; continue; }
        var rnd = (Math.random() * 3.6) | 0, dst = src - rnd + 1;
        var v = h - (rnd & 1);
        heat[Math.max(0, dst - FW)] = v < 0 ? 0 : v;
      }
    }
    var d = img.data;
    for (var p = 0, n = FW * FH; p < n; p++) {
      var c = pal[heat[p]], o = p * 4;
      d[o] = c[0]; d[o + 1] = c[1]; d[o + 2] = c[2]; d[o + 3] = 255;
    }
    cx.putImageData(img, 0, 0);
  }

  /* ---------- Makkah at night: towers, Kaaba, pilgrims circling ---------- */
  var MW = 640, MH = 360, dots = [], stars = [];
  function makkahInit() {
    size(MW, MH); dots = []; stars = [];
    for (var i = 0; i < 420; i++) dots.push({ a: Math.random() * 6.283, r: 0.28 + Math.random() * 0.72, s: 0.0016 + Math.random() * 0.0016, c: Math.random() < 0.85 ? 250 : 200 });
    for (var j = 0; j < 70; j++) stars.push([Math.random() * MW, Math.random() * MH * 0.45, Math.random()]);
  }
  function makkah(t) {
    var g = cx.createLinearGradient(0, 0, 0, MH);
    g.addColorStop(0, "#050b1f"); g.addColorStop(0.55, "#14254a"); g.addColorStop(1, "#2a3550");
    cx.fillStyle = g; cx.fillRect(0, 0, MW, MH);
    for (var s = 0; s < stars.length; s++) { var st = stars[s]; cx.fillStyle = "rgba(230,236,255," + (0.25 + 0.5 * Math.abs(Math.sin(t / 1400 + st[2] * 9))) + ")"; cx.fillRect(st[0], st[1], 1.4, 1.4); }
    // clock tower and towers (silhouettes)
    cx.fillStyle = "#0b1430";
    cx.fillRect(300, 40, 40, 150); cx.beginPath(); cx.moveTo(305, 40); cx.lineTo(320, 6); cx.lineTo(335, 40); cx.fill();
    cx.fillStyle = "rgba(255,236,170,.9)"; cx.beginPath(); cx.arc(320, 64, 9, 0, 6.283); cx.fill();
    cx.fillStyle = "#0b1430";
    [[220, 110, 50, 80], [370, 105, 55, 85], [160, 140, 40, 50], [440, 135, 45, 55], [80, 150, 50, 40], [520, 150, 60, 40]].forEach(function (b) { cx.fillRect(b[0], b[1], b[2], b[3]); });
    cx.fillStyle = "rgba(255,214,140,.35)";
    for (var w = 0; w < 40; w++) cx.fillRect(225 + (w % 8) * 6 + (w > 23 ? 150 : 0), 118 + ((w / 8) | 0) * 12, 2, 4);
    // minarets
    cx.fillStyle = "#dfe3ea";
    [120, 175, 465, 520].forEach(function (x) { cx.fillRect(x, 150, 6, 50); cx.beginPath(); cx.moveTo(x - 1, 150); cx.lineTo(x + 3, 136); cx.lineTo(x + 7, 150); cx.fill(); });
    // mosque arcade
    cx.fillStyle = "#cfd4dc"; cx.fillRect(0, 196, MW, 22);
    cx.fillStyle = "#9aa3b2"; for (var a = 0; a < 32; a++) { cx.beginPath(); cx.arc(10 + a * 20, 218, 7, Math.PI, 0); cx.fill(); }
    // mataf floor
    var fg = cx.createRadialGradient(320, 300, 20, 320, 300, 360);
    fg.addColorStop(0, "#f4f1ea"); fg.addColorStop(1, "#b9bcc4");
    cx.fillStyle = fg; cx.fillRect(0, 218, MW, MH - 218);
    // pilgrims behind the Kaaba
    var CX = 320, CY = 286, RX = 250, RY = 62;
    cx.fillStyle = "rgba(255,255,255,.95)";
    for (var i = 0; i < dots.length; i++) { var d = dots[i]; d.a -= d.s; var y = CY + Math.sin(d.a) * RY * d.r; if (y < CY) { cx.fillStyle = "rgb(" + d.c + "," + d.c + "," + d.c + ")"; cx.fillRect(CX + Math.cos(d.a) * RX * d.r, y, 2.2, 3); } }
    // Kaaba
    cx.fillStyle = "#0b0b0d"; cx.beginPath(); cx.moveTo(282, 232); cx.lineTo(320, 222); cx.lineTo(358, 232); cx.lineTo(358, 300); cx.lineTo(320, 312); cx.lineTo(282, 300); cx.closePath(); cx.fill();
    cx.fillStyle = "#1c1c22"; cx.beginPath(); cx.moveTo(320, 222); cx.lineTo(358, 232); cx.lineTo(358, 300); cx.lineTo(320, 312); cx.closePath(); cx.fill();
    cx.fillStyle = "#d9b25f"; cx.beginPath(); cx.moveTo(282, 246); cx.lineTo(320, 256); cx.lineTo(358, 246); cx.lineTo(358, 253); cx.lineTo(320, 263); cx.lineTo(282, 253); cx.closePath(); cx.fill();
    // pilgrims in front
    for (var j = 0; j < dots.length; j++) { var e = dots[j], y2 = CY + Math.sin(e.a) * RY * e.r; if (y2 >= CY) { cx.fillStyle = "rgb(" + e.c + "," + e.c + "," + e.c + ")"; cx.fillRect(CX + Math.cos(e.a) * RX * e.r, y2, 2.4, 3.4); } }
    // soft light
    var lg = cx.createRadialGradient(320, 260, 10, 320, 260, 300); lg.addColorStop(0, "rgba(255,240,200,.12)"); lg.addColorStop(1, "rgba(255,240,200,0)");
    cx.fillStyle = lg; cx.fillRect(0, 0, MW, MH);
  }

  /* ---------- nature: sky, hills, swaying flowers, drifting petals ---------- */
  var flowers = [], petals = [];
  function natureInit() {
    size(MW, MH); flowers = []; petals = [];
    var cols = ["#ff6b8a", "#ffd166", "#ffffff", "#c77dff", "#ff9f1c", "#f15bb5"];
    for (var i = 0; i < 70; i++) { var depth = Math.random(); flowers.push({ x: Math.random() * MW, base: 250 + depth * 110, h: 18 + depth * 40, r: 3 + depth * 6, c: cols[(Math.random() * cols.length) | 0], p: Math.random() * 6.28, d: depth }); }
    flowers.sort(function (a, b) { return a.d - b.d; });
    for (var j = 0; j < 26; j++) petals.push({ x: Math.random() * MW, y: Math.random() * MH, v: 0.3 + Math.random() * 0.6, p: Math.random() * 6.28, c: cols[j % cols.length] });
  }
  function nature(t) {
    var g = cx.createLinearGradient(0, 0, 0, MH);
    g.addColorStop(0, "#5aa9e6"); g.addColorStop(0.6, "#bfe3f5"); g.addColorStop(1, "#f6e7c8");
    cx.fillStyle = g; cx.fillRect(0, 0, MW, MH);
    var sg = cx.createRadialGradient(500, 70, 5, 500, 70, 120); sg.addColorStop(0, "rgba(255,250,220,1)"); sg.addColorStop(0.2, "rgba(255,240,180,.8)"); sg.addColorStop(1, "rgba(255,240,180,0)");
    cx.fillStyle = sg; cx.fillRect(0, 0, MW, MH);
    // clouds
    cx.fillStyle = "rgba(255,255,255,.75)";
    for (var c = 0; c < 3; c++) { var x = ((t / 90 + c * 260) % (MW + 200)) - 100, y = 40 + c * 28; cx.beginPath(); cx.arc(x, y, 18, 0, 6.28); cx.arc(x + 22, y - 8, 22, 0, 6.28); cx.arc(x + 46, y, 17, 0, 6.28); cx.fill(); }
    // hills
    [["#7cc47f", 230, 0.012, 22], ["#4f9d5d", 262, 0.009, 18], ["#3b7f49", 300, 0.015, 14]].forEach(function (h) {
      cx.fillStyle = h[0]; cx.beginPath(); cx.moveTo(0, MH);
      for (var x = 0; x <= MW; x += 16) cx.lineTo(x, h[1] + Math.sin(x * h[2] + h[3]) * h[3]);
      cx.lineTo(MW, MH); cx.fill();
    });
    // flowers
    for (var i = 0; i < flowers.length; i++) {
      var f = flowers[i], sway = Math.sin(t / 900 + f.p) * (3 + f.d * 5), tx = f.x + sway, ty = f.base - f.h;
      cx.strokeStyle = "#2f6b3a"; cx.lineWidth = 1 + f.d * 1.5; cx.beginPath(); cx.moveTo(f.x, f.base); cx.quadraticCurveTo(f.x + sway * 0.3, f.base - f.h * 0.5, tx, ty); cx.stroke();
      cx.fillStyle = f.c;
      for (var k = 0; k < 5; k++) { var an = k * 1.2566 + t / 4000; cx.beginPath(); cx.arc(tx + Math.cos(an) * f.r, ty + Math.sin(an) * f.r, f.r * 0.75, 0, 6.28); cx.fill(); }
      cx.fillStyle = "#ffcf3f"; cx.beginPath(); cx.arc(tx, ty, f.r * 0.55, 0, 6.28); cx.fill();
    }
    // petals
    for (var j = 0; j < petals.length; j++) {
      var p = petals[j]; p.y += p.v; p.x += Math.sin(t / 700 + p.p) * 0.6;
      if (p.y > MH) { p.y = -5; p.x = Math.random() * MW; }
      cx.fillStyle = p.c; cx.beginPath(); cx.ellipse ? cx.ellipse(p.x, p.y, 3, 1.6, t / 500 + p.p, 0, 6.28) : cx.arc(p.x, p.y, 2, 0, 6.28); cx.fill();
    }
  }

  var DRAW = { fire: fire, makkah: makkah, nature: nature };
  var INIT = { fire: fireInit, makkah: makkahInit, nature: natureInit };

  function loop(ts) {
    raf = requestAnimationFrame(loop);
    if (document.hidden || window.__zonBgPaused) return;
    if (ts - last < 1000 / FPS) return;
    last = ts;
    try { DRAW[mode](ts - t0); } catch (e) { }
  }

  window.zonBackground = function (m) {
    cancelAnimationFrame(raf);
    mode = DRAW[m] ? m : "none";
    document.documentElement.setAttribute("data-bg", mode);
    if (mode === "none") { cx.clearRect(0, 0, W, H); return; }
    INIT[mode]();
    t0 = performance.now(); last = 0;
    raf = requestAnimationFrame(loop);
  };
})();
