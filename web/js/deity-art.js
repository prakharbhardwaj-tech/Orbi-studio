/**
 * ORBI Web Living Deity Art — faithful iconographic art for all 9 deities,
 * separated into body + head (no baked eyes) + live tracking gaze eyes + blessing mudra glow.
 * Local space: x=0 center, y=0 seat bottom, negative is up. Fits x [-500,500], y [-1100,40].
 */
window.OrbiDeityArt = (function () {
  const gold = '#F2C14E', goldDark = '#B97F1E', goldLight = '#FFE9A6';
  const ink = '#3A2218', red = '#C62833', white = '#FDFBF4', green = '#2F8F5B';

  const STYLES = {
    ganesh:    { skin: '#F2A07B', shade: '#D27A58', cloth: '#F6C128', dark: '#C98A10', sash: '#C62833' },
    shiv:      { skin: '#B9CBDD', shade: '#8CA2BC', cloth: '#D9822B', dark: '#A55B14', sash: '#6B4A2F' },
    narayan:   { skin: '#7FA8E0', shade: '#587FBC', cloth: '#F7C62F', dark: '#C89411', sash: '#8E2C8C' },
    krishna:   { skin: '#78A4E4', shade: '#527CC0', cloth: '#FFCE33', dark: '#CD970C', sash: '#1F8A70' },
    ram:       { skin: '#86B7C4', shade: '#5E909F', cloth: '#F29A1F', dark: '#BF700A', sash: '#2F8F5B' },
    durga:     { skin: '#F6C08F', shade: '#D6996A', cloth: '#C1121F', dark: '#870A14', sash: '#F2C14E' },
    lakshmi:   { skin: '#F8C9A0', shade: '#DAA277', cloth: '#D7263D', dark: '#9C142A', sash: '#1F8A70' },
    hanuman:   { skin: '#EE7B35', shade: '#C4561A', cloth: '#D7263D', dark: '#98142A', sash: '#F2C14E' },
    saraswati: { skin: '#F8CDA8', shade: '#D9A782', cloth: '#FBF7EC', dark: '#D8CDB0', sash: '#F2C14E' }
  };

  function styleOf(id) { return STYLES[id] || STYLES.ganesh; }
  function isDevi(id) { return id === 'durga' || id === 'lakshmi' || id === 'saraswati'; }

  function dot(c, x, y, r, col) {
    c.fillStyle = col;
    c.beginPath(); c.arc(x, y, Math.max(0.5, r), 0, Math.PI * 2); c.fill();
  }
  function oval(c, l, t, r, b, col) {
    c.fillStyle = col;
    c.beginPath();
    c.ellipse((l + r) / 2, (t + b) / 2, Math.abs(r - l) / 2, Math.abs(b - t) / 2, 0, 0, Math.PI * 2);
    c.fill();
  }
  function seg(c, x1, y1, x2, y2, col, w) {
    c.strokeStyle = col; c.lineWidth = w; c.lineCap = 'round'; c.lineJoin = 'round';
    c.beginPath(); c.moveTo(x1, y1); c.lineTo(x2, y2); c.stroke();
  }
  function curve(c, x1, y1, qx, qy, x2, y2, col, w) {
    c.strokeStyle = col; c.lineWidth = w; c.lineCap = 'round';
    c.beginPath(); c.moveTo(x1, y1); c.quadraticCurveTo(qx, qy, x2, y2); c.stroke();
  }
  function rrect(c, l, t, r, b, rad, col) {
    const w = r - l, h = b - t, rr = Math.min(rad, w / 2, h / 2);
    c.fillStyle = col;
    c.beginPath();
    c.moveTo(l + rr, t);
    c.arcTo(r, t, r, b, rr); c.arcTo(r, b, l, b, rr);
    c.arcTo(l, b, l, t, rr); c.arcTo(l, t, r, t, rr);
    c.closePath(); c.fill();
  }
  function petal(c, cx, cy, angDeg, len, wid, col) {
    c.save();
    c.translate(cx, cy);
    c.rotate((angDeg * Math.PI) / 180);
    c.beginPath();
    c.moveTo(0, 0);
    c.bezierCurveTo(-wid, -len * 0.35, -wid * 0.55, -len * 0.85, 0, -len);
    c.bezierCurveTo(wid * 0.55, -len * 0.85, wid, -len * 0.35, 0, 0);
    c.closePath();
    c.fillStyle = col; c.fill();
    c.strokeStyle = 'rgba(128,16,64,0.3)'; c.lineWidth = 4; c.stroke();
    c.restore();
  }
  function lotus(c, x, y, s) {
    for (const a of [-66, 66, -40, 40]) petal(c, x, y, a, 74 * s, 26 * s, '#EC5F99');
    for (const a of [-18, 18, 0]) petal(c, x, y, a, 90 * s, 28 * s, '#F78DB7');
    oval(c, x - 26 * s, y - 16 * s, x + 26 * s, y + 8 * s, gold);
  }
  function modak(c, x, y, s) {
    c.beginPath();
    c.moveTo(x, y - 46 * s);
    c.bezierCurveTo(x + 12 * s, y - 20 * s, x + 44 * s, y - 12 * s, x + 38 * s, y + 14 * s);
    c.quadraticCurveTo(x, y + 40 * s, x - 38 * s, y + 14 * s);
    c.bezierCurveTo(x - 44 * s, y - 12 * s, x - 12 * s, y - 20 * s, x, y - 46 * s);
    c.closePath();
    c.fillStyle = '#FFF0C2'; c.fill();
    c.strokeStyle = '#C9973A'; c.lineWidth = 4; c.stroke();
  }
  function arm(c, s, side, sy, ex, ey, hx, hy) {
    const sx = side * 148;
    seg(c, sx, sy, ex, ey, s.shade, 64); seg(c, ex, ey, hx, hy, s.shade, 52);
    seg(c, sx, sy, ex, ey, s.skin, 54); seg(c, ex, ey, hx, hy, s.skin, 42);
    dot(c, sx + (ex - sx) * 0.45, sy + (ey - sy) * 0.45, 29, gold);
    dot(c, sx + (ex - sx) * 0.45, sy + (ey - sy) * 0.45, 11, red);
    dot(c, hx + (ex - hx) * 0.2, hy + (ey - hy) * 0.2, 26, gold);
  }
  function fist(c, s, x, y) { dot(c, x, y, 31, s.shade); dot(c, x, y, 27, s.skin); }
  function blessingPalm(c, s, x, y) {
    for (let k = 0; k < 4; k++) {
      const fx = x - 24 + k * 16;
      const tip = y - 66 + Math.abs(k - 1.4) * 8;
      seg(c, fx, y - 8, fx, tip, s.shade, 17);
      seg(c, fx, y - 8, fx, tip, s.skin, 13);
    }
    oval(c, x - 34, y - 30, x + 34, y + 34, s.skin);
    seg(c, x - 26, y + 8, x - 48, y - 22, s.skin, 17);
    dot(c, x, y + 2, 12, '#D6336C');
  }
  function trishul(c, x, bottom, top, damru) {
    seg(c, x, bottom, x, top + 120, goldDark, 22);
    seg(c, x, bottom, x, top + 120, gold, 12);
    curve(c, x - 76, top + 20, x - 80, top + 130, x, top + 124, gold, 20);
    curve(c, x + 76, top + 20, x + 80, top + 130, x, top + 124, gold, 20);
    petal(c, x, top + 122, 0, 140, 30, goldLight);
    dot(c, x, top + 130, 22, red);
    if (damru) {
      const y = top + 210;
      c.beginPath(); c.moveTo(x - 46, y - 34); c.lineTo(x + 46, y - 34); c.lineTo(x - 46, y + 34); c.lineTo(x + 46, y + 34); c.closePath();
      c.fillStyle = '#8A3A20'; c.fill(); c.strokeStyle = gold; c.lineWidth = 6; c.stroke();
    }
  }
  function chakra(c, x, y) {
    for (let i = 0; i < 12; i++) petal(c, x, y, i * 30, 74, 17, goldLight);
    c.strokeStyle = gold; c.lineWidth = 16;
    c.beginPath(); c.arc(x, y, 50, 0, Math.PI * 2); c.stroke();
    dot(c, x, y, 15, red);
  }
  function shankh(c, x, y, sc) {
    c.beginPath();
    c.moveTo(x - 10 * sc, y - 70 * sc);
    c.bezierCurveTo(x + 62 * sc, y - 56 * sc, x + 62 * sc, y + 30 * sc, x + 4 * sc, y + 66 * sc);
    c.bezierCurveTo(x - 30 * sc, y + 40 * sc, x - 56 * sc, y + 6 * sc, x - 46 * sc, y - 26 * sc);
    c.closePath();
    c.fillStyle = white; c.fill(); c.strokeStyle = '#C9B48C'; c.lineWidth = 5; c.stroke();
  }
  function gada(c, x, y, sc) {
    seg(c, x, y - 110 * sc, x, y + 130 * sc, goldDark, 30 * sc);
    dot(c, x, y - 168 * sc, 74 * sc, goldDark);
    dot(c, x, y - 168 * sc, 62 * sc, gold);
    petal(c, x, y - 236 * sc, 0, 40 * sc, 18 * sc, goldLight);
  }
  function bow(c, x, y, sc) {
    c.strokeStyle = '#8A5A24'; c.lineWidth = 24;
    c.beginPath(); c.moveTo(x + 40 * sc, y - 250 * sc);
    c.bezierCurveTo(x - 80 * sc, y - 180 * sc, x - 20 * sc, y - 70 * sc, x, y);
    c.bezierCurveTo(x - 20 * sc, y + 70 * sc, x - 80 * sc, y + 180 * sc, x + 40 * sc, y + 250 * sc);
    c.stroke();
    c.strokeStyle = gold; c.lineWidth = 10; c.stroke();
    seg(c, x + 40 * sc, y - 250 * sc, x + 40 * sc, y + 250 * sc, goldLight, 3);
  }

  function blessingAnchor(id) {
    const map = {
      ganesh: [196, -430], shiv: [205, -432], ram: [205, -432],
      durga: [188, -420], lakshmi: [190, -420], hanuman: [200, -437]
    };
    return map[id] || null;
  }

  function drawSeatLayer(c, id) {
    const s = styleOf(id);
    if (id === 'durga') {
      oval(c, 300, -250, 470, -40, '#D08A2C');
      for (let i = 0; i < 18; i++) petal(c, 362, -238, i * 20, 152, 34, i % 2 === 0 ? '#A5561A' : '#7E3C0E');
      dot(c, 362, -235, 92, '#E9A83F');
      dot(c, 330, -250, 10, ink); dot(c, 394, -250, 10, ink);
      dot(c, 362, -206, 16, '#4A2410');
    } else if (id === 'hanuman') {
      c.strokeStyle = s.shade; c.lineWidth = 52; c.lineCap = 'round';
      c.beginPath(); c.moveTo(150, -120); c.bezierCurveTo(520, -130, 500, -620, 330, -640); c.stroke();
      c.strokeStyle = s.skin; c.lineWidth = 34; c.stroke();
      dot(c, 330, -640, 30, s.shade);
    } else if (id === 'saraswati') {
      oval(c, 250, -190, 460, -60, white);
      curve(c, 410, -140, 480, -270, 400, -300, white, 38);
      dot(c, 398, -302, 30, white);
      seg(c, 378, -300, 340, -288, '#F29A1F', 18);
      dot(c, 396, -310, 6, ink);
    }
    // Golden pedestal
    rrect(c, -370, -54, 370, 30, 26, goldDark);
    rrect(c, -348, -46, 348, 8, 18, gold);
    for (let i = -6; i <= 6; i++) dot(c, i * 52, -18, 11, i % 2 === 0 ? red : green);
    if (id === 'shiv') {
      oval(c, -370, -170, 370, -30, '#E0A04A');
      for (let i = -5; i <= 5; i++) curve(c, i * 62 - 14, -150, i * 62 + 14, -110, i * 62 - 6, -62, '#4A2A12', 13);
    } else if (id === 'hanuman') {
      oval(c, -350, -140, 350, -38, '#8C1C24');
    } else {
      for (let i = -5; i <= 5; i++) petal(c, i * 62, -50, i * 9, 112, 46, '#D94E86');
      for (let i = -4; i <= 4; i++) petal(c, i * 70 + 2, -46, i * 7, 84, 40, '#F58AB5');
    }
  }

  function drawFigureBodyOnly(c, id) {
    const s = styleOf(id);
    // Back arms
    if (id === 'ganesh') {
      arm(c, s, -1, -520, -285, -470, -300, -590); seg(c, -302, -560, -302, -740, '#8A5A24', 18); fist(c, s, -300, -590);
      arm(c, s, 1, -520, 285, -470, 300, -590); lotus(c, 302, -622, 0.95); fist(c, s, 300, -590);
    } else if (id === 'narayan') {
      arm(c, s, -1, -520, -290, -480, -305, -620); chakra(c, -305, -712); fist(c, s, -305, -620);
      arm(c, s, 1, -520, 290, -480, 305, -620); shankh(c, 312, -700, 1); fist(c, s, 305, -620);
    } else if (id === 'durga') {
      arm(c, s, -1, -530, -270, -590, -285, -720); chakra(c, -285, -800); fist(c, s, -285, -720);
      arm(c, s, 1, -530, 270, -590, 285, -720); shankh(c, 292, -790, 0.85); fist(c, s, 285, -720);
      arm(c, s, -1, -505, -325, -500, -385, -590); seg(c, -390, -590, -390, -790, '#DCE7F2', 26); fist(c, s, -385, -590);
      arm(c, s, 1, -505, 325, -500, 385, -590); bow(c, 390, -590, 0.65); fist(c, s, 385, -590);
    } else if (id === 'lakshmi') {
      arm(c, s, -1, -520, -275, -460, -285, -585); lotus(c, -288, -622, 1.05); fist(c, s, -285, -585);
      arm(c, s, 1, -520, 275, -460, 285, -585); lotus(c, 288, -622, 1.05); fist(c, s, 285, -585);
    } else if (id === 'saraswati') {
      arm(c, s, -1, -520, -285, -480, -290, -600);
      for (let i = 0; i < 16; i++) dot(c, -296 + Math.cos(i * 0.39) * 36, -552 + Math.sin(i * 0.39) * 52, 9, '#8A4B28');
      fist(c, s, -290, -600);
      arm(c, s, 1, -520, 285, -480, 292, -600); rrect(c, 248, -674, 352, -590, 8, '#8A2F2F'); rrect(c, 258, -664, 342, -602, 4, '#F7E9C4'); fist(c, s, 292, -600);
    } else if (id === 'ram') {
      for (let k = -1; k <= 1; k++) seg(c, 196 + k * 14, -640, 240 + k * 30, -752, '#8A5A24', 9);
      seg(c, 130, -470, 200, -640, '#6B2A14', 78); seg(c, 130, -470, 200, -640, '#9C4A20', 60);
    }

    // Hair back
    if (isDevi(id) || id === 'krishna' || id === 'ram' || id === 'narayan') {
      const drop = isDevi(id) ? -330 : -500;
      c.fillStyle = '#1E1420';
      c.beginPath(); c.moveTo(0, -790);
      c.bezierCurveTo(-185, -790, -135, -600, -180, drop);
      c.quadraticCurveTo(-90, drop - 40, -55, -560);
      c.lineTo(55, -560);
      c.quadraticCurveTo(90, drop - 40, 180, drop);
      c.bezierCurveTo(135, -600, 185, -790, 0, -790);
      c.closePath(); c.fill();
    } else if (id === 'shiv') {
      for (const side of [-1, 1]) {
        curve(c, side * 80, -735, side * 158, -692, side * 150, -562, '#5A3418', 26);
        curve(c, side * 88, -722, side * 196, -702, side * 208, -556, '#5A3418', 17);
      }
    }

    // Torso
    c.beginPath();
    c.moveTo(-42, -590);
    c.bezierCurveTo(-110, -572, -168, -560, -172, -505);
    c.bezierCurveTo(-150, -420, -108, -350, -122, -250);
    c.lineTo(122, -250);
    c.bezierCurveTo(108, -350, 150, -420, 172, -505);
    c.bezierCurveTo(168, -560, 110, -572, 42, -590);
    c.closePath();
    c.fillStyle = s.skin; c.fill(); c.strokeStyle = s.shade; c.lineWidth = 5; c.stroke();

    if (isDevi(id)) {
      c.beginPath(); c.moveTo(-150, -520); c.quadraticCurveTo(0, -478, 150, -520); c.lineTo(122, -250); c.lineTo(-122, -250); c.closePath();
      c.fillStyle = s.cloth; c.fill();
      curve(c, 140, -540, -20, -420, -110, -270, s.dark, 46);
      curve(c, 140, -540, -20, -420, -110, -270, gold, 8);
    } else {
      curve(c, -135, -540, 0, -420, 112, -285, s.sash, 36);
      curve(c, -135, -540, 0, -420, 112, -285, goldLight, 6);
    }
    rrect(c, -132, -292, 132, -246, 18, goldDark);
    rrect(c, -124, -286, 124, -258, 12, gold);
    dot(c, 0, -270, 20, red);

    // Legs / Dhoti
    c.beginPath();
    c.moveTo(-125, -262);
    c.bezierCurveTo(-230, -250, -340, -190, -338, -122);
    c.bezierCurveTo(-330, -62, -190, -62, 0, -84);
    c.bezierCurveTo(190, -62, 330, -62, 338, -122);
    c.bezierCurveTo(340, -190, 230, -250, 125, -262);
    c.closePath();
    c.fillStyle = s.cloth; c.fill(); c.strokeStyle = s.dark; c.lineWidth = 5; c.stroke();
    curve(c, -318, -96, -160, -66, 0, -86, gold, 12);
    curve(c, 318, -96, 160, -66, 0, -86, gold, 12);
    oval(c, -48, -122, 80, -76, s.skin);

    // Necklaces & garland
    curve(c, -62, -572, 0, -500, 62, -572, gold, 18);
    curve(c, -88, -562, 0, -430, 88, -562, gold, 9);
    dot(c, 0, -497, 19, id === 'shiv' ? '#5A3418' : red);
    if (id === 'shiv') {
      for (let i = -5; i <= 5; i++) dot(c, i * 17, -455 - (25 - i * i) * 1.4, 10, '#7A3E22');
      curve(c, -70, -585, 0, -520, 75, -590, '#3E4A2A', 30);
      curve(c, 75, -590, 165, -640, 140, -705, '#3E4A2A', 28);
      oval(c, 112, -750, 176, -690, '#55643A');
      dot(c, 132, -724, 6, goldLight); dot(c, 158, -724, 6, goldLight);
    }
    if (['narayan', 'krishna', 'ram', 'hanuman'].includes(id)) {
      const cols = ['#FFFFFF', '#FFB32C', '#EF476F'];
      for (let i = 0; i <= 24; i++) {
        const u = i / 24;
        dot(c, -140 + 280 * u, -545 + 4 * u * (1 - u) * 340, 15, cols[i % 3]);
      }
    }
    if (isDevi(id)) {
      const cols = id === 'saraswati' ? [white, gold] : ['#FFB32C', '#FF7A1A'];
      for (let i = 0; i <= 20; i++) {
        const u = i / 20;
        dot(c, -115 + 230 * u, -550 + 4 * u * (1 - u) * 260, 13, cols[i % 2]);
      }
    }

    // Front arms
    if (id === 'ganesh') {
      arm(c, s, 1, -500, 242, -370, 196, -418); blessingPalm(c, s, 196, -430);
      arm(c, s, -1, -500, -250, -355, -175, -300); oval(c, -238, -318, -112, -270, gold);
      modak(c, -200, -322, 0.62); modak(c, -152, -324, 0.62); modak(c, -176, -350, 0.62); fist(c, s, -176, -282);
    } else if (id === 'shiv') {
      trishul(c, -300, -120, -960, true);
      arm(c, s, -1, -520, -255, -385, -300, -440); fist(c, s, -300, -440);
      arm(c, s, 1, -510, 250, -370, 205, -420); blessingPalm(c, s, 205, -432);
    } else if (id === 'narayan') {
      arm(c, s, -1, -500, -250, -370, -230, -310); gada(c, -262, -268, 0.95); fist(c, s, -230, -310);
      arm(c, s, 1, -500, 250, -370, 208, -330); lotus(c, 214, -356, 0.95); fist(c, s, 208, -330);
    } else if (id === 'krishna') {
      arm(c, s, -1, -500, -245, -420, -110, -520);
      arm(c, s, 1, -500, 260, -490, 150, -562);
      seg(c, -170, -556, 285, -602, '#8A5A24', 30); seg(c, -170, -556, 285, -602, '#E0B45C', 20);
      for (let k = 0; k < 6; k++) dot(c, -20 + k * 28, -571 - k * 2.8, 5, ink);
      curve(c, 280, -596, 320, -540, 290, -480, gold, 8);
      fist(c, s, -100, -540); fist(c, s, 150, -565);
    } else if (id === 'ram') {
      bow(c, -312, -520, 1.45);
      arm(c, s, -1, -510, -262, -420, -312, -500); fist(c, s, -312, -500);
      arm(c, s, 1, -510, 250, -370, 205, -420); blessingPalm(c, s, 205, -432);
    } else if (id === 'durga') {
      trishul(c, -255, -100, -690, false);
      arm(c, s, -1, -500, -250, -370, -255, -385); fist(c, s, -255, -385);
      arm(c, s, 1, -500, 238, -370, 188, -408); blessingPalm(c, s, 188, -420);
    } else if (id === 'lakshmi') {
      arm(c, s, 1, -500, 242, -370, 190, -408); blessingPalm(c, s, 190, -420);
      arm(c, s, -1, -500, -250, -370, -215, -320); blessingPalm(c, s, -215, -322);
      for (let k = 0; k < 8; k++) { dot(c, -235 + ((k * 37) % 70), -268 + k * 24, 15, goldDark); dot(c, -235 + ((k * 37) % 70), -268 + k * 24, 10, goldLight); }
    } else if (id === 'hanuman') {
      gada(c, -290, -300, 1.4);
      arm(c, s, -1, -510, -270, -380, -288, -350); fist(c, s, -288, -350);
      arm(c, s, 1, -505, 248, -370, 200, -425); blessingPalm(c, s, 200, -437);
    } else {
      seg(c, -250, -240, 300, -520, '#7A3E12', 54); seg(c, -250, -240, 300, -520, '#B86A22', 34);
      dot(c, -252, -238, 92, '#8A4A16'); dot(c, -252, -238, 70, '#C97A2B');
      dot(c, 262, -500, 52, '#8A4A16'); dot(c, 262, -500, 34, '#C97A2B');
      for (let k = -1; k <= 1; k++) seg(c, -250, -238 + k * 14, 322, -532 + k * 8, goldLight, 3);
      arm(c, s, -1, -500, -255, -365, -130, -305); fist(c, s, -130, -305);
      arm(c, s, 1, -500, 262, -390, 165, -450); fist(c, s, 165, -450);
    }
  }

  function drawHeadNoEyes(c, id) {
    const s = styleOf(id);
    if (id === 'ganesh') {
      for (const side of [-1, 1]) {
        c.beginPath(); c.moveTo(side * 70, -735);
        c.bezierCurveTo(side * 170, -830, side * 290, -740, side * 254, -640);
        c.bezierCurveTo(side * 236, -560, side * 140, -540, side * 76, -620);
        c.closePath(); c.fillStyle = s.skin; c.fill(); c.strokeStyle = s.shade; c.lineWidth = 5; c.stroke();
        curve(c, side * 112, -720, side * 232, -720, side * 188, -598, '#E98282', 22);
        dot(c, side * 200, -570, 17, gold);
      }
      c.beginPath(); c.moveTo(0, -795);
      c.bezierCurveTo(100, -795, 120, -715, 100, -650);
      c.bezierCurveTo(88, -600, 48, -585, 0, -585);
      c.bezierCurveTo(-48, -585, -88, -600, -100, -650);
      c.bezierCurveTo(-120, -715, -100, -795, 0, -795);
      c.closePath(); c.fillStyle = s.skin; c.fill(); c.strokeStyle = s.shade; c.lineWidth = 5; c.stroke();
      curve(c, -52, -610, -96, -566, -112, -590, white, 22);
      seg(c, 52, -610, 76, -578, white, 24);
      c.beginPath(); c.moveTo(0, -660);
      c.bezierCurveTo(8, -560, 36, -500, 6, -454);
      c.bezierCurveTo(-22, -414, -76, -424, -74, -468);
      c.strokeStyle = s.shade; c.lineWidth = 76; c.lineCap = 'round'; c.stroke();
      c.strokeStyle = s.skin; c.lineWidth = 62; c.stroke();
      for (let k = 0; k < 4; k++) curve(c, -26, -598 + k * 30, 6, -586 + k * 30, 36, -598 + k * 30, s.shade, 5);
      modak(c, -76, -486, 0.8);
      for (const side of [-1, 1]) curve(c, side * 30, -714, side * 54, -732, side * 82, -712, '#7A3E28', 6);
      curve(c, -26, -762, -20, -716, 0, -712, goldLight, 8);
      curve(c, 26, -762, 20, -716, 0, -712, goldLight, 8);
      seg(c, 0, -760, 0, -718, red, 9);
    } else if (id === 'hanuman') {
      for (const side of [-1, 1]) {
        oval(c, side * 118 - 34, -715, side * 118 + 34, -642, s.skin);
        dot(c, side * 118, -678, 16, s.shade);
        dot(c, side * 122, -628, 19, gold);
      }
      oval(c, -116, -786, 116, -574, s.skin);
      c.beginPath(); c.moveTo(0, -720);
      c.bezierCurveTo(52, -766, 106, -714, 82, -660);
      c.bezierCurveTo(110, -606, 56, -568, 0, -568);
      c.bezierCurveTo(-56, -568, -110, -606, -82, -660);
      c.bezierCurveTo(-106, -714, -52, -766, 0, -720);
      c.closePath(); c.fillStyle = '#F9C9A2'; c.fill();
      for (const side of [-1, 1]) curve(c, side * 16, -702, side * 46, -720, side * 76, -702, '#6A2E12', 7);
      dot(c, -9, -642, 5, s.shade); dot(c, 9, -642, 5, s.shade);
      curve(c, -44, -614, 0, -578, 44, -614, '#8E2538', 8);
      seg(c, 0, -770, 0, -718, red, 14);
    } else {
      c.fillStyle = s.shade; c.fillRect(-40, -620, 80, 45);
      for (const side of [-1, 1]) {
        oval(c, side * 98 - 22, -700, side * 98 + 22, -640, s.skin);
        dot(c, side * 108, -626, 19, gold);
        dot(c, side * 108, -602, 10, isDevi(id) ? red : goldLight);
      }
      c.beginPath(); c.moveTo(0, -778);
      c.bezierCurveTo(72, -778, 104, -728, 100, -674);
      c.bezierCurveTo(96, -622, 44, -582, 0, -578);
      c.bezierCurveTo(-44, -582, -96, -622, -100, -674);
      c.bezierCurveTo(-104, -728, -72, -778, 0, -778);
      c.closePath(); c.fillStyle = s.skin; c.fill(); c.strokeStyle = s.shade; c.lineWidth = 5; c.stroke();
      for (const side of [-1, 1]) {
        curve(c, side * 16, -704, side * 48, -724, side * 82, -704, '#4A2A1C', 6);
        oval(c, side * 62 - 20, -650, side * 62 + 20, -626, 'rgba(232,65,107,0.14)');
      }
      curve(c, -3, -682, -10, -650, -13, -640, s.shade, 5);
      curve(c, -13, -640, 0, -630, 13, -640, s.shade, 5);
      c.beginPath(); c.moveTo(-36, -616); c.quadraticCurveTo(-12, -622, 0, -615);
      c.quadraticCurveTo(12, -622, 36, -616); c.quadraticCurveTo(0, -588, -36, -616);
      c.closePath(); c.fillStyle = '#C4475A'; c.fill();
      if (id === 'shiv') {
        for (let k = 0; k < 3; k++) seg(c, -46, -750 + k * 11, 46, -750 + k * 11, white, 5);
        oval(c, -8, -757, 8, -718, red); dot(c, 0, -737, 4, goldLight);
      } else if (['narayan', 'krishna', 'ram'].includes(id)) {
        curve(c, -18, -756, -16, -704, 0, -702, white, 7);
        curve(c, 18, -756, 16, -704, 0, -702, white, 7);
        seg(c, 0, -752, 0, -706, red, 7);
      } else {
        dot(c, 0, -726, 11, red); seg(c, 0, -778, 0, -748, red, 7);
      }
    }

    // Crown / Jata
    if (id === 'shiv') {
      c.beginPath(); c.moveTo(-100, -722);
      c.bezierCurveTo(-110, -800, -60, -812, -58, -835);
      c.bezierCurveTo(-92, -930, 92, -930, 58, -835);
      c.bezierCurveTo(60, -812, 110, -800, 100, -722);
      c.quadraticCurveTo(0, -795, -100, -722);
      c.closePath(); c.fillStyle = '#5A3418'; c.fill(); c.strokeStyle = '#39200D'; c.lineWidth = 5; c.stroke();
      curve(c, 44, -892, 118, -860, 108, -790, goldLight, 18);
      curve(c, -16, -904, -92, -972, -148, -892, 'rgba(159,227,255,0.9)', 12);
      curve(c, -148, -892, -172, -852, -166, -806, 'rgba(159,227,255,0.65)', 8);
      return;
    }
    const top = id === 'narayan' ? -990 : (id === 'ganesh' || id === 'durga') ? -965 : (id === 'hanuman' || id === 'ram') ? -930 : -915;
    const base = id === 'ganesh' ? -778 : -752;
    c.beginPath(); c.moveTo(-98, base + 14);
    c.bezierCurveTo(-108, base - 62, -64, base - 66, -58, base - 92);
    c.bezierCurveTo(-50, top + 40, -18, top + 46, 0, top);
    c.bezierCurveTo(18, top + 46, 50, top + 40, 58, base - 92);
    c.bezierCurveTo(64, base - 66, 108, base - 62, 98, base + 14);
    c.quadraticCurveTo(0, base - 34, -98, base + 14);
    c.closePath(); c.fillStyle = gold; c.fill(); c.strokeStyle = goldDark; c.lineWidth = 5; c.stroke();
    dot(c, 0, base - 58, 21, red);
    dot(c, -50, base - 46, 11, green); dot(c, 50, base - 46, 11, green);
    dot(c, 0, top - 8, 14, goldLight);
    if (id === 'krishna') {
      c.save(); c.translate(20, top + 75); c.rotate((26 * Math.PI) / 180);
      oval(c, -40, -170, 40, -14, '#1D8A55'); oval(c, -28, -146, 28, -58, '#29B6C8');
      oval(c, -17, -128, 17, -78, '#1B3A8C'); oval(c, -8, -112, 8, -90, gold);
      seg(c, 0, -14, 0, 30, goldLight, 7); c.restore();
    }
  }

  function drawLiveEyes(c, id, lookX, lookY, closed, pulse) {
    const ey = id === 'ganesh' ? -690 : -680;
    const spread = id === 'ganesh' ? 56 : id === 'hanuman' ? 44 : 45;
    const ew = id === 'ganesh' || id === 'hanuman' ? 24 : 27;
    const gx = Math.max(-1, Math.min(1, lookX)) * 8.5;
    const gy = Math.max(-1, Math.min(1, lookY)) * 4.5;

    for (const side of [-1, 1]) {
      const ex = side * spread;
      if (closed) {
        curve(c, ex - ew, ey - 2, ex, ey + 14, ex + ew, ey - 2, ink, 6.2);
        if (pulse > 0.25) curve(c, ex - ew * 0.7, ey + 5, ex, ey + 18, ex + ew * 0.7, ey + 5, goldLight, 2.5);
      } else {
        c.beginPath();
        c.moveTo(ex - ew, ey + 2);
        c.quadraticCurveTo(ex, ey - ew * 0.82, ex + ew, ey - 2);
        c.quadraticCurveTo(ex, ey + ew * 0.56, ex - ew, ey + 2);
        c.closePath(); c.fillStyle = white; c.fill();
        dot(c, ex + gx, ey - 1 + gy, ew * 0.36, '#2A1610');
        dot(c, ex + gx + ew * 0.12, ey - ew * 0.14 + gy, ew * 0.11, white);
        curve(c, ex - ew - 6, ey + 5, ex, ey - ew * 0.92, ex + ew + 8, ey - 6, ink, 7);
      }
    }
    if (pulse > 0.1 && id !== 'ganesh' && id !== 'hanuman') {
      const a = Math.min(0.32, pulse * 0.3);
      oval(c, -84, -650, -40, -624, `rgba(255,196,120,${a})`);
      oval(c, 40, -650, 84, -624, `rgba(255,196,120,${a})`);
    }
    if (id === 'shiv' && pulse > 0.08) {
      dot(c, 0, -737, 18 + pulse * 14, `rgba(255,224,130,${pulse * 0.42})`);
      dot(c, 0, -737, 7 + pulse * 3, `rgba(255,248,220,${pulse * 0.75})`);
    }
    if (id === 'ganesh' && pulse > 0.08) {
      dot(c, -76, -492, 22 + pulse * 18, `rgba(255,220,110,${pulse * 0.4})`);
    }
  }

  function drawBlessingGlow(c, id, pulse, liftPx) {
    if (pulse <= 0.02) return;
    const anchor = blessingAnchor(id);
    const x = anchor ? anchor[0] : 0;
    const y = (anchor ? anchor[1] : -450) - liftPx;
    if (anchor && liftPx > 1) {
      c.save(); c.translate(0, -liftPx * 0.45);
      blessingPalm(c, styleOf(id), x, anchor[1]);
      c.restore();
    }
    dot(c, x, y - 10, 38 + (1 - pulse) * 95, `rgba(255,224,130,${pulse * 0.25})`);
    c.strokeStyle = `rgba(255,240,170,${pulse * 0.72})`;
    c.lineWidth = 4.5;
    c.beginPath(); c.arc(x, y - 10, 24 + (1 - pulse) * 85, 0, Math.PI * 2); c.stroke();
  }

  function drawRecline(c, id) {
    const s = styleOf(id);
    // Golden bed frame
    rrect(c, -580, -94, 580, -28, 22, goldDark);
    rrect(c, -562, -86, 562, -44, 14, gold);
    for (let i = -9; i <= 9; i++) dot(c, i * 56, -65, 9, i % 2 === 0 ? red : green);
    rrect(c, -548, -170, 548, -84, 40, id === 'narayan' ? '#52705F' : '#7A1F3A');
    oval(c, -560, -340, -260, -150, '#EBD9A8');
    oval(c, -520, -290, -180, -145, '#FDF3D6');
    // Quilt
    rrect(c, -100, -290, 468, -142, 46, id === 'saraswati' ? '#F1DFAE' : s.cloth);
    seg(c, -90, -175, 455, -175, gold, 10);
    // Head resting serenely
    c.save();
    if (id === 'ganesh') { c.translate(-245, -345); c.rotate((-40 * Math.PI) / 180); c.scale(0.8, 0.8); }
    else { c.translate(-250, -300); c.rotate((-68 * Math.PI) / 180); c.scale(0.95, 0.95); }
    c.translate(0, 680);
    drawHeadNoEyes(c, id);
    drawLiveEyes(c, id, 0, 0, true, 0);
    c.restore();
  }

  return { drawSeatLayer, drawFigureBodyOnly, drawHeadNoEyes, drawLiveEyes, drawBlessingGlow, drawRecline };
})();
