/**
 * ORBI Web Living Garbhagriha Mandir Scene
 * - Live-weather jharokha window behind the sanctum
 * - 9 deities with live gaze tracking, blinking, head tilt, nod & Abhaya Ashirwad glow
 * - Automatic 6:00 AM Subah Aarti & 6:30 PM Sandhya Aarti welcome celebration
 * - Interactive swinging bells, lightable diyas, bhog thali, pushpa varsha, shayan curtains
 * - Custom deity photo support with subtle tilt & golden halo flare
 */
window.OrbiTempleScene = (function () {
  const DEFAULT_MORNING = 360; // 6:00 AM
  const DEFAULT_NOON = 720;    // 12:00 PM
  const DEFAULT_EVENING = 1110; // 6:30 PM
  const DEFAULT_SHAYAN = 1260;  // 9:00 PM

  const diyaX = [0.09, 0.21, 0.34, 0.66, 0.79, 0.91];
  const diyaY = [0.885, 0.840, 0.870, 0.870, 0.840, 0.885];
  const diyaLit = [false, false, true, true, false, false];
  const bellX = [0.10, 0.25, 0.75, 0.90];
  const bellLen = [0.185, 0.125, 0.125, 0.185];
  const bellAmp = [0, 0, 0, 0];
  const bellPhase = [0, 0, 0, 0];

  const petalColors = ['#FFA726', '#FF7043', '#F06292', '#FFD54F', '#FFF8E1'];
  const petals = Array.from({ length: 64 }, () => ({ active: false, x: 0, y: 0, vy: 0, sway: 0, rot: 0, spin: 0, size: 6, color: '#FFA726' }));
  const motes = Array.from({ length: 24 }, () => ({ active: false, x: 0, y: 0, vx: 0, vy: 0, life: 0, size: 4 }));

  let deity = 'ganesh';
  let phaseOverride = 'auto';
  let phase = 'DARSHAN';
  let prevPhase = '';
  let photoImg = null;

  let lie = 0, curtain = 0, wakeTimer = 0, demoShayanTimer = 0;
  let lookX = 0, lookY = 0, targetLookX = 0, targetLookY = 0, lookHold = 0;
  let headTilt = 0, targetHeadTilt = 0, nodPhase = 0;
  let blinkTimer = 3.5, isBlinking = false;
  let blessingPulse = 0, blissClose = 0, tapGlow = 0;
  let gestureTimer = 4.8, petalClock = 0;
  let toast = '', toastTimer = 0;

  // Offscreen cached layers for zero-lag performance!
  let wallCanvas = null, wallKey = '';
  let seatCanvas = null, bodyCanvas = null, headCanvas = null, reclineCanvas = null, cacheDeity = '';

  let W = 0, H = 0, unit = 0, floorY = 0, seatY = 0, artScale = 0;

  function damp(a, b, r, dt) { return a + (b - a) * (1 - Math.exp(-r * dt)); }
  function ramp(v, a, b) { return Math.max(0, Math.min(1, (v - a) / (b - a))); }

  function computePhase() {
    if (demoShayanTimer > 0) return 'SHAYAN';
    if (phaseOverride === 'morning') return 'MORNING_AARTI';
    if (phaseOverride === 'bhog') return 'BHOG';
    if (phaseOverride === 'sandhya') return 'SANDHYA_AARTI';
    if (phaseOverride === 'night') return 'NIGHT_BHOG';
    if (phaseOverride === 'shayan') return 'SHAYAN';
    if (phaseOverride === 'darshan') return 'DARSHAN';
    const now = new Date();
    const m = now.getHours() * 60 + now.getMinutes();
    if (m >= DEFAULT_SHAYAN || m < DEFAULT_MORNING) return 'SHAYAN';
    if (m >= DEFAULT_MORNING && m < DEFAULT_MORNING + 90) return 'MORNING_AARTI';
    if (m >= DEFAULT_EVENING && m < DEFAULT_EVENING + 90) return 'SANDHYA_AARTI';
    if (m >= DEFAULT_SHAYAN - 60 && m < DEFAULT_SHAYAN) return 'NIGHT_BHOG';
    if (m >= DEFAULT_NOON && m < DEFAULT_NOON + 90) return 'BHOG';
    return 'DARSHAN';
  }

  function isAarti() { return phase === 'MORNING_AARTI' || phase === 'SANDHYA_AARTI'; }

  function setConfig(cfg) {
    if (cfg.templeDeity && cfg.templeDeity !== deity) {
      deity = cfg.templeDeity;
      cacheDeity = '';
      lie = 0; curtain = 0; wakeTimer = 0;
      triggerBlessing('🙏 ' + (cfg.deityLabel || 'Jai Shri Ram'), false);
    }
    if (cfg.templePhase && cfg.templePhase !== phaseOverride) {
      phaseOverride = cfg.templePhase;
      wakeTimer = 0; demoShayanTimer = 0;
      prevPhase = '';
    }
  }

  function setPhoto(dataUrl) {
    if (!dataUrl) { photoImg = null; return; }
    const img = new Image();
    img.onload = () => { photoImg = img; };
    img.src = dataUrl;
  }

  function lookAt(x, y, hold = 2.4) {
    if (!W) return;
    const faceX = W * 0.5, faceY = seatY - 680 * artScale;
    const dx = Math.max(-1, Math.min(1, (x - faceX) / Math.max(120, W * 0.42)));
    const dy = Math.max(-1, Math.min(1, (y - faceY) / Math.max(120, H * 0.36)));
    targetLookX = dx;
    targetLookY = dy;
    targetHeadTilt = dx * 4.8;
    lookHold = hold;
  }

  function spawnMotes(cx, cy, count) {
    let made = 0;
    for (const m of motes) {
      if (m.active) continue;
      const a = -Math.PI / 2 + (Math.random() - 0.5) * 2.5;
      const spd = unit * (0.06 + Math.random() * 0.10);
      m.active = true; m.x = cx + (Math.random() - 0.5) * unit * 0.1; m.y = cy;
      m.vx = Math.cos(a) * spd; m.vy = Math.sin(a) * spd - unit * 0.03;
      m.life = 1; m.size = unit * (0.008 + Math.random() * 0.009);
      if (++made >= count) return;
    }
  }

  function shower(x, y, count, eco) {
    const cap = eco ? 24 : 60;
    let act = petals.filter((p) => p.active).length;
    let made = 0;
    for (const p of petals) {
      if (p.active) continue;
      if (act >= cap) return;
      p.active = true;
      p.x = x + (Math.random() - 0.5) * unit * 0.48;
      p.y = y - Math.random() * unit * 0.12;
      p.vy = unit * (0.09 + Math.random() * 0.09);
      p.sway = Math.random() * 6.28;
      p.rot = Math.random() * 360;
      p.spin = (Math.random() - 0.5) * 90;
      p.size = unit * (0.011 + Math.random() * 0.010);
      p.color = petalColors[Math.floor(Math.random() * petalColors.length)];
      act++;
      if (++made >= count) return;
    }
  }

  function triggerBlessing(msg, closeBriefly, sx, sy) {
    blessingPulse = 1;
    nodPhase = 1;
    tapGlow = Math.max(tapGlow, 0.85);
    if (closeBriefly) blissClose = 0.65;
    if (msg) { toast = msg; toastTimer = 2.8; }
    spawnMotes(sx || W * 0.5, sy || seatY - 430 * artScale, 9);
  }

  function onPointerMove(x, y) {
    if (phase === 'SHAYAN' && curtain > 0.4 && wakeTimer <= 0) return;
    lookAt(x, y, 1.8);
  }

  function onTap(x, y, eco) {
    if (!W) return;
    if (phase === 'SHAYAN' && (curtain > 0.2 || lie > 0.2)) {
      if (curtain > 0.6) lie = 0;
      demoShayanTimer = 0; wakeTimer = 24;
      lookAt(x, y, 2.8);
      triggerBlessing('🙏 Shubh Darshan', false, W * 0.5, seatY - 450 * artScale);
      return;
    }
    lookAt(x, y, 2.8);

    // Check bells
    for (let i = 0; i < bellX.length; i++) {
      const bx = bellX[i] * W, by = bellLen[i] * H;
      if (Math.hypot(x - bx, y - by) < unit * 0.115) {
        bellAmp[i] = 17; bellPhase[i] = 0;
        window.OrbiAudio && window.OrbiAudio.playBellChime();
        triggerBlessing('🔔 Ghanti • Ashirwad', false, bx, by);
        return;
      }
    }
    // Check diyas
    for (let i = 0; i < diyaX.length; i++) {
      const dx = diyaX[i] * W, dy = diyaY[i] * H;
      if (Math.hypot(x - dx, y - dy) < unit * 0.095) {
        diyaLit[i] = true;
        triggerBlessing('🪔 Deep Jyoti', false, dx, dy);
        return;
      }
    }
    // Direct deity touch
    if (Math.abs(x - W * 0.5) < unit * 0.34 && y > seatY - 980 * artScale && y < seatY) {
      triggerBlessing('🙏 Shubh Ashirwad', true, W * 0.5, seatY - 480 * artScale);
      shower(W * 0.5, H * 0.16, eco ? 8 : 18, eco);
      return;
    }
    triggerBlessing('🌸 Pushpa Varsha', false, x, y);
    shower(x, y, eco ? 7 : 15, eco);
  }

  function quickAction(action, eco) {
    if (action !== 'sleep' && phase === 'SHAYAN' && wakeTimer <= 0) {
      if (curtain > 0.6) lie = 0;
      demoShayanTimer = 0; wakeTimer = 24;
    }
    if (action === 'flip') {
      for (let i = 0; i < 4; i++) { bellAmp[i] = 16; bellPhase[i] = i * 0.7; }
      window.OrbiAudio && window.OrbiAudio.playBellChime();
      lookAt(W * 0.25, H * 0.15, 2.2);
      triggerBlessing('🔔 Aarti Ghanti', false);
    } else if (action === 'sleep') {
      if (phase === 'SHAYAN' && wakeTimer <= 0) {
        demoShayanTimer = 0; wakeTimer = 24; if (curtain > 0.6) lie = 0;
        triggerBlessing('🙏 Darshan Khula', false);
      } else {
        wakeTimer = 0; demoShayanTimer = 14;
        toast = '🌙 Shayan Vishram'; toastTimer = 2.6;
      }
    } else if (action === 'love') {
      diyaLit.fill(true);
      lookAt(W * 0.5, H * 0.85, 2.0);
      triggerBlessing('🪔 Sarva Deep', true);
      shower(W * 0.5, H * 0.24, eco ? 8 : 16, eco);
    } else {
      triggerBlessing('🌸 Pushpa Varsha', true);
      shower(W * 0.5, H * 0.15, eco ? 12 : 26, eco);
    }
  }

  function makeLayer(uw, uh, ox, oy, drawFn) {
    const k = Math.min(artScale, 1.0);
    const cv = document.createElement('canvas');
    cv.width = Math.max(1, Math.round(uw * k));
    cv.height = Math.max(1, Math.round(uh * k));
    const cx = cv.getContext('2d');
    cx.scale(k, k); cx.translate(ox, oy);
    drawFn(cx);
    return cv;
  }

  function ensureDeityCache() {
    if (cacheDeity === deity && seatCanvas && bodyCanvas && headCanvas && reclineCanvas) return;
    cacheDeity = deity;
    seatCanvas = makeLayer(1080, 810, 540, 760, (c) => window.OrbiDeityArt.drawSeatLayer(c, deity));
    bodyCanvas = makeLayer(1000, 1150, 500, 1100, (c) => window.OrbiDeityArt.drawFigureBodyOnly(c, deity));
    headCanvas = makeLayer(680, 740, 340, 1080, (c) => window.OrbiDeityArt.drawHeadNoEyes(c, deity));
    reclineCanvas = makeLayer(1260, 760, 630, 720, (c) => window.OrbiDeityArt.drawRecline(c, deity));
  }

  function buildWindowPath(c, cx, half, top, bottom) {
    const sp = top + half * 0.9;
    c.beginPath();
    c.moveTo(cx - half, bottom);
    c.lineTo(cx - half, sp);
    c.bezierCurveTo(cx - half, sp - half * 0.45, cx - half * 0.42, top + half * 0.22, cx, top);
    c.bezierCurveTo(cx + half * 0.42, top + half * 0.22, cx + half, sp - half * 0.45, cx + half, sp);
    c.lineTo(cx + half, bottom);
    c.closePath();
  }

  function ensureWall() {
    const key = `${Math.round(W)}x${Math.round(H)}`;
    if (wallCanvas && wallKey === key) return;
    wallKey = key;
    wallCanvas = document.createElement('canvas');
    wallCanvas.width = Math.max(1, Math.round(W));
    wallCanvas.height = Math.max(1, Math.round(H));
    const c = wallCanvas.getContext('2d');
    const cx = W * 0.5, half = unit * 0.34, top = H * 0.17, bottom = H * 0.66;

    // Wall with arch cut out using evenodd rule
    c.save();
    c.beginPath();
    c.rect(0, 0, W, floorY);
    const sp = top + half * 0.9;
    c.moveTo(cx - half, bottom);
    c.lineTo(cx - half, sp);
    c.bezierCurveTo(cx - half, sp - half * 0.45, cx - half * 0.42, top + half * 0.22, cx, top);
    c.bezierCurveTo(cx + half * 0.42, top + half * 0.22, cx + half, sp - half * 0.45, cx + half, sp);
    c.lineTo(cx + half, bottom);
    c.closePath();
    const g = c.createLinearGradient(0, 0, 0, floorY);
    g.addColorStop(0, '#3B1722'); g.addColorStop(1, '#7A3A2A');
    c.fillStyle = g; c.fill('evenodd');
    c.clip('evenodd');
    c.strokeStyle = 'rgba(0,0,0,0.14)'; c.lineWidth = unit * 0.004;
    const bh = unit * 0.11;
    for (let row = 0, y = 0; y < floorY; y += bh, row++) {
      c.beginPath(); c.moveTo(0, y); c.lineTo(W, y); c.stroke();
      for (let x = row % 2 === 0 ? 0 : unit * 0.11; x < W; x += unit * 0.22) {
        c.beginPath(); c.moveTo(x, y); c.lineTo(x, Math.min(y + bh, floorY)); c.stroke();
      }
    }
    c.restore();

    // Carved arch frame
    for (const [col, lw] of [['#5A2E12', 0.055], ['#D99A3C', 0.028], ['#FFE2A0', 0.006]]) {
      buildWindowPath(c, cx, half, top, bottom);
      c.strokeStyle = col; c.lineWidth = unit * lw; c.stroke();
    }
    c.fillStyle = '#D99A3C';
    c.fillRect(cx - half - unit * 0.05, H * 0.655, (half + unit * 0.05) * 2, unit * 0.022);

    // Kalash
    c.fillStyle = '#F2C14E';
    c.beginPath(); c.arc(cx, top - unit * 0.048, unit * 0.026, 0, Math.PI * 2); c.fill();
    c.fillStyle = '#2F8F5B';
    c.beginPath(); c.ellipse(cx - unit * 0.022, top - unit * 0.072, unit * 0.018, unit * 0.01, -0.4, 0, Math.PI * 2); c.fill();
    c.beginPath(); c.ellipse(cx + unit * 0.022, top - unit * 0.072, unit * 0.018, unit * 0.01, 0.4, 0, Math.PI * 2); c.fill();

    // Pillars
    const pw = unit * 0.105;
    const drawPillar = (px) => {
      const pg = c.createLinearGradient(px - pw * 0.5, 0, px + pw * 0.5, 0);
      pg.addColorStop(0, '#6E4A34'); pg.addColorStop(0.42, '#E0BC8C'); pg.addColorStop(1, '#7A523A');
      c.fillStyle = pg;
      c.fillRect(px - pw * 0.36, H * 0.05, pw * 0.72, floorY - H * 0.05);
      for (const band of [0.07, 0.22, 0.50, 0.67, 0.735]) {
        c.fillRect(px - pw * 0.5, H * band, pw, unit * 0.032);
      }
    };
    drawPillar(pw * 0.55); drawPillar(W - pw * 0.55);
    if (W > unit * 1.35) { drawPillar(cx - unit * 0.58); drawPillar(cx + unit * 0.58); }

    // Toran
    const ty = H * 0.045, step = unit * 0.07;
    c.strokeStyle = '#6B3F14'; c.lineWidth = unit * 0.008;
    c.beginPath(); c.moveTo(0, ty); c.lineTo(W, ty); c.stroke();
    for (let x = step * 0.5, i = 0; x < W; x += step, i++) {
      const drop = i % 2 === 0 ? unit * 0.075 : unit * 0.052;
      c.fillStyle = i % 2 === 0 ? '#2E7D46' : '#45A05C';
      c.beginPath(); c.moveTo(x, ty);
      c.quadraticCurveTo(x - step * 0.42, ty + drop * 0.45, x, ty + drop);
      c.quadraticCurveTo(x + step * 0.42, ty + drop * 0.45, x, ty);
      c.closePath(); c.fill();
      c.fillStyle = '#FF9800'; c.beginPath(); c.arc(x + step * 0.5, ty + unit * 0.006, unit * 0.018, 0, Math.PI * 2); c.fill();
      c.fillStyle = '#FFC93C'; c.beginPath(); c.arc(x + step * 0.5, ty + unit * 0.006, unit * 0.008, 0, Math.PI * 2); c.fill();
    }

    // Reflective floor & perspective tiles
    const fg = c.createLinearGradient(0, floorY, 0, H);
    fg.addColorStop(0, '#9C6A4A'); fg.addColorStop(1, '#2A1512');
    c.fillStyle = fg; c.fillRect(0, floorY, W, H - floorY);
    c.strokeStyle = 'rgba(255,224,176,0.18)'; c.lineWidth = unit * 0.004;
    for (let k = -9; k <= 9; k++) {
      c.beginPath(); c.moveTo(cx + k * unit * 0.11, floorY); c.lineTo(cx + k * unit * 0.34, H); c.stroke();
    }
    // Chauki pedestal
    c.fillStyle = '#6E3116'; c.fillRect(cx - unit * 0.40, seatY, unit * 0.80, floorY + H * 0.035 - seatY);
    c.fillStyle = '#D99A3C'; c.fillRect(cx - unit * 0.415, seatY - unit * 0.004, unit * 0.83, unit * 0.022);
  }

  function flame(c, x, y, s, t, seed) {
    const f = 1 + 0.09 * Math.sin(t * 9 + seed) + 0.05 * Math.sin(t * 17 + seed * 2);
    const lean = Math.sin(t * 3 + seed) * s * 0.12;
    c.fillStyle = '#FF8F1F';
    c.beginPath(); c.moveTo(x + lean, y - s * 2.1 * f);
    c.bezierCurveTo(x + s * 0.95, y - s * 0.8, x + s * 0.6, y, x, y);
    c.bezierCurveTo(x - s * 0.6, y, x - s * 0.95, y - s * 0.8, x + lean, y - s * 2.1 * f);
    c.closePath(); c.fill();
    c.fillStyle = '#FFF3B0';
    c.beginPath(); c.ellipse(x, y - s * 0.58 * f, s * 0.28, s * 0.46 * f, 0, 0, Math.PI * 2); c.fill();
  }

  function render(c, width, height, t, dt, weather, eco) {
    if (width !== W || height !== H) {
      W = width; H = height;
      unit = Math.min(W, H * 0.68);
      floorY = H * 0.76; seatY = H * 0.755;
      artScale = Math.min((unit * 0.84) / 1000, (H * 0.54) / 1100);
      cacheDeity = '';
      wallKey = '';
    }

    phase = computePhase();
    if (phase !== prevPhase) {
      prevPhase = phase;
      if (isAarti()) {
        diyaLit.fill(true);
        for (let i = 0; i < 4; i++) { bellAmp[i] = Math.max(bellAmp[i], 13); bellPhase[i] = i * 0.55; }
        triggerBlessing(phase === 'MORNING_AARTI' ? '🌅 Subah Aarti • Suprabhat' : '🪔 Sandhya Aarti', false);
        shower(W * 0.5, H * 0.12, eco ? 8 : 18, eco);
      } else if (phase === 'BHOG') {
        toast = '🍛 Dopahar Bhog'; toastTimer = 3.2;
        lookAt(W * 0.5, floorY + H * 0.05, 3.0);
      } else if (phase === 'SHAYAN') {
        for (let i = 0; i < 6; i++) diyaLit[i] = i === 2 || i === 3;
        if (lie === 0 && demoShayanTimer <= 0) { lie = 1; curtain = 1; }
      }
    }

    if (wakeTimer > 0) wakeTimer = Math.max(0, wakeTimer - dt);
    if (demoShayanTimer > 0) demoShayanTimer = Math.max(0, demoShayanTimer - dt);
    if (tapGlow > 0) tapGlow = Math.max(0, tapGlow - dt * 1.1);
    if (blessingPulse > 0) blessingPulse = Math.max(0, blessingPulse - dt * 0.72);
    if (nodPhase > 0) nodPhase = Math.max(0, nodPhase - dt * 1.35);
    if (blissClose > 0) blissClose = Math.max(0, blissClose - dt);
    if (toastTimer > 0) toastTimer = Math.max(0, toastTimer - dt);

    const sleeping = phase === 'SHAYAN' && wakeTimer <= 0;
    if (!sleeping && curtain < 0.25) {
      blinkTimer -= dt;
      if (blinkTimer <= 0) { isBlinking = !isBlinking; blinkTimer = isBlinking ? 0.16 : 3.2 + Math.random() * 3; }
      if (lookHold > 0) lookHold -= dt;
      else if (isAarti() && lie < 0.05) {
        const a = t * 1.35;
        targetLookX = Math.cos(a) * 0.65; targetLookY = 0.28 + Math.sin(a) * 0.35;
        targetHeadTilt = targetLookX * 3;
      } else if (phase === 'BHOG' || phase === 'NIGHT_BHOG') {
        targetLookX = Math.sin(t * 0.5) * 0.18; targetLookY = 0.52; targetHeadTilt = Math.sin(t * 0.4) * 1.5;
      } else {
        targetLookX = damp(targetLookX, 0, 1.8, dt);
        targetLookY = damp(targetLookY, 0, 1.8, dt);
        targetHeadTilt = damp(targetHeadTilt, 0, 1.8, dt);
      }

      gestureTimer -= dt;
      if (gestureTimer <= 0) {
        gestureTimer = isAarti() ? 4.5 + Math.random() * 2.5 : 6.0 + Math.random() * 3.8;
        const roll = Math.random();
        if (roll < 0.44) triggerBlessing('', false);
        else if (roll < 0.74) {
          targetLookX = Math.random() < 0.5 ? -0.78 : 0.78;
          targetLookY = Math.random() < 0.5 ? -0.25 : 0.42;
          targetHeadTilt = targetLookX * 3.5; lookHold = 2.0;
        } else { nodPhase = 0.9; blissClose = 0.55; }
      }
    }
    lookX = damp(lookX, targetLookX, 5.2, dt);
    lookY = damp(lookY, targetLookY, 5.2, dt);
    headTilt = damp(headTilt, targetHeadTilt, 4.5, dt);

    if (sleeping) lie = Math.min(1, lie + dt / 2.6);
    else if (curtain < 0.02 || curtain > 0.9) lie = curtain > 0.9 ? 0 : Math.max(0, lie - dt / 1.2);
    const cTarget = phase === 'SHAYAN' && wakeTimer <= 0 && lie > 0.97 ? 1 : 0;
    curtain = cTarget > curtain ? Math.min(cTarget, curtain + dt / 2.4) : Math.max(cTarget, curtain - dt / 1.8);

    // Base fill
    c.fillStyle = '#1A0E14'; c.fillRect(0, 0, W, H);

    // Live Jharokha sky behind arch
    const cx = W * 0.5, half = unit * 0.34, top = H * 0.17, bottom = H * 0.66;
    if (curtain < 0.995) {
      c.save();
      buildWindowPath(c, cx, half, top, bottom);
      c.clip();
      const sky = phase === 'MORNING_AARTI' ? 'sunrise' : phase === 'SANDHYA_AARTI' ? 'sunset' : (phase === 'NIGHT_BHOG' || phase === 'SHAYAN') ? 'night' : 'day';
      const sg = c.createLinearGradient(0, top, 0, bottom);
      if (sky === 'sunrise') { sg.addColorStop(0, '#5B6CB8'); sg.addColorStop(1, '#FFC27A'); }
      else if (sky === 'sunset') { sg.addColorStop(0, '#4A2D6E'); sg.addColorStop(1, '#FF8A4C'); }
      else if (sky === 'night') { sg.addColorStop(0, '#0B1238'); sg.addColorStop(1, '#27356E'); }
      else { sg.addColorStop(0, '#4FA8E8'); sg.addColorStop(1, '#C9ECFF'); }
      c.fillStyle = sg; c.fillRect(cx - half, top, half * 2, bottom - top);

      if (sky === 'night') {
        for (let i = 0; i < 20; i++) {
          const sx = cx - half + (((i * 73) % 101) / 101) * half * 2;
          const sy = top + 10 + (((i * 37) % 89) / 89) * (H * 0.22);
          c.fillStyle = `rgba(255,250,230,${0.4 + 0.5 * Math.sin(t * 1.4 + i)})`;
          c.beginPath(); c.arc(sx, sy, 2, 0, Math.PI * 2); c.fill();
        }
        c.fillStyle = '#F4F1E0'; c.beginPath(); c.arc(cx + half * 0.5, top + half * 0.72, unit * 0.04, 0, Math.PI * 2); c.fill();
      } else {
        c.fillStyle = sky === 'sunset' ? '#FFA04A' : '#FFE27A';
        c.beginPath(); c.arc(cx + (sky === 'sunset' ? -half * 0.5 : half * 0.5), top + (sky === 'day' ? half * 0.75 : half * 1.05), unit * 0.052, 0, Math.PI * 2); c.fill();
      }
      // Shikhara silhouette
      c.fillStyle = sky === 'night' ? '#121A3C' : 'rgba(91,90,134,0.5)';
      c.beginPath(); c.moveTo(cx - half, bottom); c.lineTo(cx - half, H * 0.55);
      c.quadraticCurveTo(cx, H * 0.49, cx + half, H * 0.55); c.lineTo(cx + half, bottom); c.closePath(); c.fill();
      if (weather === 'rain' || weather === 'storm') {
        c.strokeStyle = 'rgba(207,230,255,0.6)'; c.lineWidth = 2;
        for (let i = 0; i < 24; i++) {
          const rx = cx - half + (((i * 61) % 97) / 97) * half * 2;
          const ry = top + ((t * 0.75 + i * 0.137) % 1) * (bottom - top);
          c.beginPath(); c.moveTo(rx, ry); c.lineTo(rx - 4, ry + 18); c.stroke();
        }
      }
      c.restore();
    }

    ensureWall();
    c.drawImage(wallCanvas, 0, 0, W, H);

    // Phase dimming
    const dimA = phase === 'SHAYAN' ? 0.42 : phase === 'NIGHT_BHOG' ? 0.28 : phase === 'SANDHYA_AARTI' ? 0.14 : 0;
    if (dimA > 0) { c.fillStyle = `rgba(14,6,24,${dimA})`; c.fillRect(0, 0, W, H); }

    // Deity layer
    if (curtain < 0.995) {
      const s = artScale, breathe = 0.5 + 0.5 * Math.sin(t * 1.1);
      const nodY = Math.sin(nodPhase * Math.PI) * 14 * s;
      const boost = blessingPulse * 0.28 + (isAarti() ? 0.16 : 0) + tapGlow * 0.12;
      const ease = lie * lie * (3 - 2 * lie);
      const haloA = 1 - ramp(ease, 0, 0.6);

      if (haloA > 0) {
        const rg = c.createRadialGradient(cx, seatY - 670 * s, 20 * s, cx, seatY - 670 * s, (370 + boost * 130) * s);
        rg.addColorStop(0, `rgba(255,240,184,${0.65 * haloA})`);
        rg.addColorStop(0.55, `rgba(255,200,87,${0.32 * haloA})`);
        rg.addColorStop(1, 'rgba(255,200,87,0)');
        c.fillStyle = rg; c.beginPath(); c.arc(cx, seatY - 670 * s, (370 + boost * 130) * s, 0, Math.PI * 2); c.fill();

        if (blessingPulse > 0.05 && !eco) {
          c.strokeStyle = `rgba(255,232,150,${blessingPulse * 0.65 * haloA})`;
          c.lineWidth = 5 * s;
          c.beginPath(); c.arc(cx, seatY - 640 * s, (260 + (1 - blessingPulse) * 280) * s, 0, Math.PI * 2); c.stroke();
        }
        c.strokeStyle = `rgba(255,214,120,${(0.5 + boost * 0.35) * haloA})`;
        c.lineWidth = 6 * s;
        const speed = isAarti() || blessingPulse > 0.2 ? 0.14 : 0.03;
        for (let i = 0; i < 24; i++) {
          const a = (i * Math.PI) / 12 + t * speed;
          c.beginPath();
          c.moveTo(cx + Math.cos(a) * 300 * s, seatY - 670 * s + Math.sin(a) * 300 * s);
          c.lineTo(cx + Math.cos(a) * (340 + boost * 55) * s, seatY - 670 * s + Math.sin(a) * (340 + boost * 55) * s);
          c.stroke();
        }
      }

      if (photoImg) {
        const bw = 640 * s, bh = 880 * s;
        const k = Math.min(bw / photoImg.width, bh / photoImg.height);
        const pw = photoImg.width * k, ph = photoImg.height * k;
        c.save(); c.translate(cx, seatY - ph * 0.5 - 24 * s + nodY * 0.5);
        c.rotate((headTilt * 0.35 * Math.PI) / 180);
        c.drawImage(photoImg, -pw / 2, -ph / 2, pw, ph);
        c.strokeStyle = '#F2C14E'; c.lineWidth = 20 * s;
        c.strokeRect(-pw / 2, -ph / 2, pw, ph);
        c.restore();
      } else {
        ensureDeityCache();
        if (ease < 0.86) {
          c.save();
          c.globalAlpha = 1 - ramp(ease, 0.45, 0.85);
          c.drawImage(seatCanvas, cx - 540 * s, seatY - 760 * s, 1080 * s, 810 * s);
          c.restore();

          const bA = 1 - ramp(ease, 0.35, 0.62);
          const tilt = ramp(ease, 0.05, 0.7);
          c.save();
          c.globalAlpha = bA;
          c.translate(cx - 140 * s * tilt, seatY - 200 * s + 50 * s * tilt);
          c.rotate((-34 * tilt * Math.PI) / 180);
          c.scale(1, 1 + 0.01 * Math.sin(t * 1.15));
          c.drawImage(bodyCanvas, -500 * s, -900 * s, 1000 * s, 1150 * s);

          if (ease < 0.1 && blessingPulse > 0.02) {
            c.save(); c.translate(0, 200 * s); c.scale(s, s);
            window.OrbiDeityArt.drawBlessingGlow(c, deity, blessingPulse, Math.sin(blessingPulse * Math.PI) * 18);
            c.restore();
          }

          c.save();
          c.translate(0, -400 * s + nodY);
          c.rotate(((headTilt * (1 - tilt)) * Math.PI) / 180);
          c.translate(0, 400 * s);
          c.drawImage(headCanvas, -340 * s, -880 * s, 680 * s, 740 * s);
          if (bA > 0.05) {
            c.save(); c.translate(0, 200 * s); c.scale(s, s);
            window.OrbiDeityArt.drawLiveEyes(c, deity, lookX, lookY, ease > 0.04 || isBlinking || blissClose > 0, blessingPulse);
            c.restore();
          }
          c.restore();
          c.restore();
        }
        if (ease > 0.42) {
          const rs = Math.min(s, W / 1270);
          c.save(); c.globalAlpha = ramp(ease, 0.42, 0.74);
          c.translate(cx, seatY); c.scale(1, 1 + 0.008 * Math.sin(t * 0.9));
          c.drawImage(reclineCanvas, -630 * rs, -720 * rs, 1260 * rs, 760 * rs);
          c.restore();
        }
      }
    }

    // Incense smoke & bhog & orbiting aarti thali
    if (curtain < 0.9) {
      for (const side of [-1, 1]) {
        const ix = cx + side * unit * 0.37, by = floorY + H * 0.012;
        c.fillStyle = '#D99A3C'; c.beginPath(); c.ellipse(ix, by + 6, unit * 0.024, unit * 0.01, 0, 0, Math.PI * 2); c.fill();
        c.strokeStyle = '#6B3F22'; c.lineWidth = 3; c.beginPath(); c.moveTo(ix, by); c.lineTo(ix, by - unit * 0.1); c.stroke();
        c.fillStyle = '#FF7A2E'; c.beginPath(); c.arc(ix, by - unit * 0.1, 3, 0, Math.PI * 2); c.fill();
        c.lineWidth = unit * 0.008;
        let px = ix, py = by - unit * 0.1;
        for (let i = 1; i <= 10; i++) {
          const ny = by - unit * 0.1 - i * unit * 0.028;
          const nx = ix + Math.sin(t * 0.9 + i * 0.55 + side) * unit * 0.004 * i;
          c.strokeStyle = `rgba(235,232,240,${0.32 * (1 - i / 11)})`;
          c.beginPath(); c.moveTo(px, py); c.lineTo(nx, ny); c.stroke();
          px = nx; py = ny;
        }
      }
      if (phase === 'BHOG' || phase === 'NIGHT_BHOG') {
        const ty = floorY + H * 0.052;
        c.fillStyle = '#F2C14E'; c.beginPath(); c.ellipse(cx, ty, unit * 0.155, unit * 0.032, 0, 0, Math.PI * 2); c.fill();
        for (let i = -2; i <= 2; i++) {
          c.fillStyle = deity === 'ganesh' ? '#FFF0C2' : deity === 'hanuman' ? '#F29A1F' : '#FFD54F';
          c.beginPath(); c.arc(cx + i * unit * 0.05, ty - unit * 0.012, unit * 0.024, 0, Math.PI * 2); c.fill();
        }
      }
      if (isAarti() && lie < 0.05) {
        const a = t * 1.35;
        const ax = cx + Math.cos(a) * unit * 0.19, ay = seatY - 250 * artScale + Math.sin(a) * unit * 0.14;
        const ag = c.createRadialGradient(ax, ay - 15, 2, ax, ay - 15, unit * 0.16);
        ag.addColorStop(0, 'rgba(255,214,120,0.6)'); ag.addColorStop(1, 'rgba(255,180,70,0)');
        c.fillStyle = ag; c.beginPath(); c.arc(ax, ay - 15, unit * 0.16, 0, Math.PI * 2); c.fill();
        c.fillStyle = '#F2C14E'; c.beginPath(); c.ellipse(ax, ay, unit * 0.08, unit * 0.02, 0, 0, Math.PI * 2); c.fill();
        flame(c, ax, ay - 2, unit * 0.022, t, 1);
      }
    }

    // Sacred sparkles
    for (const m of motes) {
      if (!m.active) continue;
      m.x += m.vx * dt; m.y += m.vy * dt; m.vy -= unit * 0.02 * dt; m.life -= dt * 0.9;
      if (m.life <= 0) { m.active = false; continue; }
      c.fillStyle = `rgba(255,246,195,${m.life * 0.9})`;
      c.beginPath(); c.arc(m.x, m.y, m.size * m.life, 0, Math.PI * 2); c.fill();
    }

    // Velvet shayan curtains
    const reach = unit * 0.50, cv = curtain * curtain * (3 - 2 * curtain);
    const cTop = H * 0.085, cBot = floorY + H * 0.045;
    if (cv > 0.005) {
      for (const side of [-1, 1]) {
        const outer = cx + side * (reach + unit * 0.02);
        const inner = outer - side * (unit * 0.07 + cv * (reach - unit * 0.05));
        const hem = cTop + (cBot - cTop) * (0.3 + 0.7 * Math.min(1, cv * 1.25));
        c.fillStyle = '#9E1B32';
        c.beginPath(); c.moveTo(outer, cTop); c.lineTo(inner, cTop); c.lineTo(inner, hem); c.lineTo(outer, hem - 6); c.closePath(); c.fill();
        c.strokeStyle = '#F2C14E'; c.lineWidth = unit * 0.01; c.stroke();
      }
    }
    // Top valance
    const vl = cx - reach - unit * 0.035, vSpan = (reach + unit * 0.035) * 2;
    c.fillStyle = '#8E1630'; c.fillRect(vl, cTop - unit * 0.022, vSpan, unit * 0.034);
    for (let i = 0; i < 7; i++) {
      const a = vl + (vSpan * i) / 7, b = vl + (vSpan * (i + 1)) / 7;
      c.beginPath(); c.moveTo(a, cTop + unit * 0.01); c.quadraticCurveTo((a + b) / 2, cTop + unit * 0.078, b, cTop + unit * 0.01); c.closePath(); c.fill();
      c.strokeStyle = '#F2C14E'; c.lineWidth = 3; c.stroke();
    }

    // Diyas
    const ds = unit * 0.042;
    for (let i = 0; i < diyaX.length; i++) {
      const dx = diyaX[i] * W, dy = diyaY[i] * H;
      if (diyaLit[i]) {
        const dg = c.createRadialGradient(dx, dy - ds, 2, dx, dy - ds, ds * 3.1);
        dg.addColorStop(0, 'rgba(255,210,122,0.55)'); dg.addColorStop(1, 'rgba(255,179,71,0)');
        c.fillStyle = dg; c.beginPath(); c.arc(dx, dy - ds, ds * 3.1, 0, Math.PI * 2); c.fill();
      }
      c.fillStyle = '#9A6A1C';
      c.beginPath(); c.moveTo(dx - ds, dy); c.quadraticCurveTo(dx, dy + ds * 1.15, dx + ds, dy); c.lineTo(dx + ds * 1.32, dy - ds * 0.22); c.closePath(); c.fill();
      c.fillStyle = '#F2C14E'; c.beginPath(); c.ellipse(dx, dy, ds, ds * 0.24, 0, 0, Math.PI * 2); c.fill();
      if (diyaLit[i]) flame(c, dx + ds * 0.52, dy - ds * 0.08, ds * 0.42, t, i * 1.7);
      else { c.strokeStyle = '#EFE3C2'; c.lineWidth = 3; c.beginPath(); c.moveTo(dx, dy); c.lineTo(dx + ds * 0.55, dy - ds * 0.28); c.stroke(); }
    }

    // Swinging bells
    const bs = unit * 0.05;
    for (let i = 0; i < bellX.length; i++) {
      bellPhase[i] += dt * 5.2;
      bellAmp[i] *= Math.exp(-dt * 0.9);
      const ang = Math.sin(bellPhase[i]) * Math.max(bellAmp[i], isAarti() ? 3.5 : 0.6);
      const bx = bellX[i] * W, blen = bellLen[i] * H - H * 0.045;
      c.save(); c.translate(bx, H * 0.045); c.rotate((ang * Math.PI) / 180);
      c.strokeStyle = '#B9893A'; c.lineWidth = bs * 0.14;
      c.beginPath(); c.moveTo(0, 0); c.lineTo(0, blen - bs); c.stroke();
      c.fillStyle = '#D99A2B';
      c.beginPath(); c.moveTo(-bs * 0.3, blen - bs);
      c.bezierCurveTo(-bs * 0.95, blen - bs * 0.8, -bs * 0.55, blen + bs * 0.45, -bs * 1.12, blen + bs * 0.75);
      c.lineTo(bs * 1.12, blen + bs * 0.75);
      c.bezierCurveTo(bs * 0.55, blen + bs * 0.45, bs * 0.95, blen - bs * 0.8, bs * 0.3, blen - bs);
      c.closePath(); c.fill();
      c.fillStyle = '#9A6A1C'; c.beginPath(); c.arc(0, blen + bs * 1.05, bs * 0.24, 0, Math.PI * 2); c.fill();
      c.restore();
    }

    // Continuous petals during Morning Aarti!
    if (phase === 'MORNING_AARTI') {
      petalClock -= dt;
      if (petalClock <= 0) { petalClock = 0.34; shower(W * (0.3 + Math.random() * 0.4), H * 0.12, 1, eco); }
    }
    for (const p of petals) {
      if (!p.active) continue;
      p.y += p.vy * dt; p.sway += dt * 1.6; p.rot += p.spin * dt;
      if (p.y > floorY + H * 0.14) { p.active = false; continue; }
      c.save(); c.translate(p.x + Math.sin(p.sway) * unit * 0.02, p.y); c.rotate((p.rot * Math.PI) / 180);
      c.fillStyle = p.color; c.beginPath(); c.ellipse(0, 0, p.size, p.size * 0.58, 0, 0, Math.PI * 2); c.fill();
      c.restore();
    }

    if (curtain > 0.97) {
      c.fillStyle = 'rgba(27,15,36,0.82)';
      const cw = unit * 0.78, ch = unit * 0.09;
      c.beginPath(); c.roundRect(cx - cw / 2, H * 0.60, cw, ch, ch / 2); c.fill();
      c.fillStyle = '#FFE9A6'; c.font = `700 ${Math.round(unit * 0.036)}px system-ui, sans-serif`; c.textAlign = 'center';
      c.fillText('🌙 Shayan: darshan ke liye click / touch karein', cx, H * 0.60 + ch * 0.62);
    }

    if (toastTimer > 0 && toast) {
      const a = Math.min(1, toastTimer * 1.4);
      c.font = `700 ${Math.round(Math.max(13, unit * 0.034))}px system-ui, sans-serif`;
      const tw = c.measureText(toast).width + 28, th = 34;
      c.fillStyle = `rgba(28,14,34,${a * 0.85})`;
      c.beginPath(); c.roundRect(cx - tw / 2, H * 0.11, tw, th, 17); c.fill();
      c.strokeStyle = `rgba(242,193,78,${a * 0.8})`; c.lineWidth = 1.5; c.stroke();
      c.fillStyle = `rgba(255,242,200,${a})`; c.textAlign = 'center';
      c.fillText(toast, cx, H * 0.11 + 22);
    }
  }

  return { setConfig, setPhoto, onPointerMove, onTap, quickAction, render, getPhase: () => phase };
})();
