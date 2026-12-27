/**
 * ORBI v5.0.0 Cross-Platform Interactive App Controller
 * Runs cool & battery-friendly on Android phones, tablets, iPads, Windows/Mac/Linux PCs.
 */
(function () {
  const DEITIES = [
    ['ganesh', '🙏 Ganesh Ji'], ['shiv', '🔱 Shiv Ji'], ['narayan', '🐚 Narayan Ji'],
    ['krishna', '🦚 Krishna Ji'], ['ram', '🏹 Ram Ji'], ['durga', '🦁 Maa Durga'],
    ['lakshmi', '🪷 Maa Lakshmi'], ['hanuman', '🚩 Hanuman Ji'], ['saraswati', '🎵 Saraswati Ji']
  ];
  const WORLDS = [
    ['auto', '✨ Auto'], ['temple', '🛕 Mandir'], ['garden', '🌿 Garden'],
    ['city', '🏙️ City'], ['beach', '🏖️ Beach'], ['ocean', '🌊 Ocean']
  ];
  const PETS = [
    ['orbi', '🟡 Orbi'], ['dog', '🐶 Doggy'], ['cat', '🐱 Kitty'], ['bunny', '🐰 Bunny'],
    ['panda', '🐼 Panda'], ['fox', '🦊 Fox'], ['bear', '🐻 Bear'], ['frog', '🐸 Frog'],
    ['alien', '👾 Alien'], ['bird', '🐦 Sparrow'], ['owl', '🦉 Owl'], ['parrot', '🦜 Parrot'],
    ['peacock', '🦚 Peacock'], ['eagle', '🦅 Eagle'], ['penguin', '🐧 Penguin'],
    ['clownfish', '🐠 Clownfish'], ['goldfish', '🐟 Goldfish'], ['jellyfish', '🪼 Jellyfish'], ['dolphin', '🐬 Dolphin']
  ];
  const ROUTINES = [
    ['auto', '🕒 Live Clock'], ['chai_morning', '☕ Morning Chai'], ['exercise', '🤸 Exercise'],
    ['garden_walk', '🌿 Garden Walk'], ['lunch', '🍱 Lunch'], ['play', '⚽ Playtime'],
    ['chai_evening', '🍵 Evening Chai'], ['stroll', '🌆 Stroll'], ['sleep', '😴 Sleep']
  ];
  const TEMPLE_PHASES = [
    ['auto', '🕒 Live Clock'], ['morning', '🌅 6 AM Aarti'], ['darshan', '🙏 Darshan'],
    ['bhog', '🍛 Bhog'], ['sandhya', '🪔 Sandhya'], ['night', '🌙 Prasad'], ['shayan', '😴 Shayan']
  ];
  const SKINS = [['natural', 'Natural'], ['gold', 'Gold'], ['peach', 'Peach'], ['mint', 'Mint'], ['cyan', 'Cyan'], ['lavender', 'Lavender'], ['rose', 'Rose']];
  const ECO_MODES = [['auto', '🤖 Auto Cool'], ['eco', '🔋 Eco'], ['balanced', '⚖️ Balanced'], ['smooth', '✨ Smooth']];

  const DEFAULT_CFG = {
    worldTheme: 'temple',
    petType: 'orbi',
    skin: 'natural',
    routineOverride: 'auto',
    templeDeity: 'ganesh',
    templePhase: 'auto',
    musicMode: 'off',
    ecoMode: 'auto',
    enableMeetups: true,
    weather: 'sunny'
  };

  let cfg = Object.assign({}, DEFAULT_CFG);
  try {
    const saved = localStorage.getItem('orbi_v5_cfg');
    if (saved) cfg = Object.assign(cfg, JSON.parse(saved));
  } catch (_) {}

  function saveCfg() {
    try { localStorage.setItem('orbi_v5_cfg', JSON.stringify(cfg)); } catch (_) {}
  }

  const canvas = document.getElementById('stage');
  const ctx = canvas.getContext('2d');
  let W = 0, H = 0, DPR = 1;
  let visible = !document.hidden;
  let lowBattery = false;
  const reducedMotion = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  // Pet physics & interactive state
  let orbiX = 0, orbiY = 0, orbiVy = 0, orbiR = 90;
  let roamX = 0.5, roamTarget = 0.5, roamTimer = 4, facing = 1, walkPhase = 0, walkSpeed = 0;
  let lookX = 0, lookY = 0, tLookX = 0, tLookY = 0, lookHold = 0;
  let squashX = 1, squashY = 1, tilt = 0, tTilt = 0, spinTimer = 0;
  let mood = 'idle', moodTimer = 0, blinkTimer = 2.6, isBlinking = false, actionTimer = 3.5;
  let pointerDown = false, lastTapMs = 0, lastPx = 0, lastPy = 0;
  let lastActiveMs = performance.now();

  // Friend meetup state
  let meetupState = 0, meetupCooldown = 12, meetupTimer = 0, meetupPet = 'cat';
  let meetupFromLeft = true, meetupX = -0.15, meetupWalk = 0, meetupEmote = '👋', meetupCount = 0;
  let toast = '', toastTimer = 0;

  // Particles & bubbles
  const bubbles = Array.from({ length: 10 }, () => ({ x: Math.random(), y: Math.random(), r: 16 + Math.random() * 18, spd: 0.025 + Math.random() * 0.02, ph: Math.random() * 6.28, cd: 0 }));
  const particles = Array.from({ length: 36 }, () => ({ active: false, x: 0, y: 0, vx: 0, vy: 0, life: 0, em: '✨', sz: 22 }));
  const rainDrops = Array.from({ length: 28 }, () => ({ x: Math.random(), y: Math.random(), len: 18 + Math.random() * 20, spd: 0.9 + Math.random() * 0.5 }));

  function isEco() { return cfg.ecoMode === 'eco' || lowBattery || reducedMotion; }
  function damp(a, b, r, dt) { return a + (b - a) * (1 - Math.exp(-r * dt)); }

  function resolveRoutine() {
    if (cfg.routineOverride !== 'auto') return cfg.routineOverride;
    const h = new Date().getHours();
    const m = new Date().getMinutes();
    const mins = h * 60 + m;
    if (h >= 23 || h < 6) return 'sleep';
    if (mins < 450) return 'chai_morning';     // 6:00 - 7:30 AM
    if (mins < 540) return 'exercise';         // 7:30 - 9:00 AM
    if (mins < 720) return 'garden_walk';      // 9:00 - 12:00 PM
    if (mins < 840) return 'lunch';            // 12:00 - 2:00 PM
    if (mins < 990) return 'play';             // 2:00 - 4:30 PM
    if (mins < 1110) return 'chai_evening';    // 4:30 - 6:30 PM
    if (mins < 1260) return 'stroll';          // 6:30 - 9:00 PM
    return 'garden_walk';
  }

  function resolveWorld(routine) {
    if (window.OrbiWorldPets.isFish(cfg.petType)) return 'ocean';
    if (cfg.worldTheme !== 'auto') return cfg.worldTheme;
    if (['exercise', 'garden_walk', 'play', 'chai_evening', 'stroll'].includes(routine)) return 'garden';
    return 'city';
  }

  function resolveSky(routine) {
    if (routine === 'chai_morning') return 'sunrise';
    if (routine === 'chai_evening') return 'sunset';
    if (routine === 'sleep') return 'night';
    const h = new Date().getHours();
    if (h >= 5 && h <= 7) return 'sunrise';
    if (h >= 8 && h <= 16) return 'day';
    if (h >= 17 && h <= 19) return 'sunset';
    return 'night';
  }

  function spawnEmoji(x, y, em, count) {
    let made = 0;
    for (const p of particles) {
      if (p.active) continue;
      const a = -Math.PI / 2 + (Math.random() - 0.5) * 2.2;
      const spd = 70 + Math.random() * 90;
      p.active = true; p.x = x; p.y = y; p.vx = Math.cos(a) * spd; p.vy = Math.sin(a) * spd - 20;
      p.life = 1; p.em = em; p.sz = 20 + Math.random() * 10;
      if (++made >= count) return;
    }
  }

  function triggerFriend() {
    if (cfg.worldTheme === 'temple') { window.OrbiTempleScene.quickAction('love', isEco()); return; }
    if (meetupState !== 0) return;
    meetupCount++;
    const pool = window.OrbiWorldPets.isFish(cfg.petType)
      ? ['clownfish', 'goldfish', 'jellyfish', 'dolphin'].filter((x) => x !== cfg.petType)
      : PETS.map((x) => x[0]).filter((x) => x !== cfg.petType && !window.OrbiWorldPets.isFish(x));
    meetupPet = pool[(Math.floor(Math.random() * pool.length) + meetupCount) % pool.length];
    meetupFromLeft = Math.random() < 0.5;
    meetupX = meetupFromLeft ? -0.14 : 1.14;
    meetupState = 1; meetupTimer = 0;
    const r = resolveRoutine();
    meetupEmote = (r === 'chai_morning' || r === 'chai_evening') ? '☕' : r === 'lunch' ? '🍱' : r === 'exercise' ? '💪' : r === 'play' ? '⚽' : '👋';
    toast = '👋 Friend Visit!'; toastTimer = 2.6;
    lastActiveMs = performance.now();
  }

  function resize() {
    const rect = canvas.getBoundingClientRect();
    W = Math.max(1, rect.width); H = Math.max(1, rect.height);
    DPR = Math.min(isEco() ? 1.25 : 2, window.devicePixelRatio || 1);
    canvas.width = Math.round(W * DPR);
    canvas.height = Math.round(H * DPR);
    ctx.setTransform(DPR, 0, 0, DPR, 0, 0);
    if (!orbiX) { orbiX = W * 0.5; orbiY = H * 0.62; }
  }

  function getPointer(e) {
    const rect = canvas.getBoundingClientRect();
    return [e.clientX - rect.left, e.clientY - rect.top];
  }

  canvas.addEventListener('pointermove', (e) => {
    const [x, y] = getPointer(e);
    lastActiveMs = performance.now();
    if (cfg.worldTheme === 'temple') {
      window.OrbiTempleScene.onPointerMove(x, y);
    } else {
      tLookX = Math.max(-1, Math.min(1, (x - orbiX) / Math.max(120, W * 0.35)));
      tLookY = Math.max(-1, Math.min(1, (y - orbiY) / Math.max(120, H * 0.35)));
      lookHold = 1.6;
      if (pointerDown && Math.hypot(x - lastPx, y - lastPy) > 36) {
        mood = 'love'; moodTimer = 1.8;
        spawnEmoji(x, y - 10, '❤️', 1);
        lastPx = x; lastPy = y;
      }
    }
  });

  canvas.addEventListener('pointerdown', (e) => {
    window.OrbiAudio.unlock();
    const [x, y] = getPointer(e);
    pointerDown = true; lastPx = x; lastPy = y; lastActiveMs = performance.now();
    if (cfg.worldTheme === 'temple') {
      window.OrbiTempleScene.onTap(x, y, isEco());
      return;
    }
    // Check bubbles
    for (const b of bubbles) {
      if (b.cd > 0) continue;
      const bx = b.x * W, by = b.y * H;
      if (Math.hypot(x - bx, y - by) < b.r * 1.6) {
        b.cd = 3.5; b.y = 1.1; spawnEmoji(bx, by, '✨', 3);
        tLookX = Math.max(-1, Math.min(1, (bx - orbiX) / 180)); lookHold = 1.2;
        mood = 'happy'; moodTimer = 1.4; return;
      }
    }
    tLookX = Math.max(-1, Math.min(1, (x - orbiX) / 200));
    tLookY = Math.max(-1, Math.min(1, (y - orbiY) / 200));
    tTilt = tLookX * 6; lookHold = 2.2;
    const now = performance.now();
    if (now - lastTapMs < 320) {
      spinTimer = 0.65; orbiVy = -280; squashX = 0.88; squashY = 1.14;
      mood = 'happy'; moodTimer = 2.2; spawnEmoji(orbiX, orbiY - 20, '✨', 5);
    } else {
      const m = ['happy', 'love', 'wink', 'silly', 'wave'];
      mood = m[Math.floor(Math.random() * m.length)]; moodTimer = 2.2;
      orbiVy = -190; squashX = 1.12; squashY = 0.88;
      spawnEmoji(x, y, mood === 'love' ? '❤️' : '⭐', 3);
    }
    lastTapMs = now;
  });
  window.addEventListener('pointerup', () => { pointerDown = false; tTilt = 0; });

  function syncAudio() {
    if (cfg.musicMode === 'auto') {
      if (cfg.worldTheme === 'temple') {
        const ph = window.OrbiTempleScene.getPhase();
        window.OrbiAudio.sync((ph === 'MORNING_AARTI' || ph === 'SANDHYA_AARTI') ? 'aarti' : 'off', 0.42, visible);
      } else {
        window.OrbiAudio.sync(cfg.weather === 'rain' || cfg.weather === 'storm' ? 'rain' : 'lofi', 0.35, visible);
      }
    } else {
      window.OrbiAudio.sync(cfg.musicMode, 0.45, visible);
    }
  }

  let lastFrame = performance.now(), lastDraw = 0;
  function loop(now) {
    requestAnimationFrame(loop);
    if (!visible) return;

    const active = (now - lastActiveMs) < 3000 || meetupState !== 0 || spinTimer > 0;
    const minInterval = isEco() ? (active ? 33 : 66) : cfg.ecoMode === 'smooth' ? (active ? 0 : 25) : (active ? 16 : 33);
    if (minInterval > 0 && (now - lastDraw) < minInterval) return;

    const dt = Math.min(0.05, Math.max(0.001, (now - lastFrame) / 1000));
    lastFrame = now; lastDraw = now;
    const t = now / 1000;

    if (cfg.worldTheme === 'temple') {
      window.OrbiTempleScene.render(ctx, W, H, t, dt, cfg.weather, isEco());
    } else {
      const routine = resolveRoutine();
      const world = resolveWorld(routine);
      const sky = resolveSky(routine);
      const sleeping = routine === 'sleep';
      const groundY = world === 'garden' ? H * 0.86 : world === 'beach' ? H * 0.85 : H * 0.90;
      const baseSpan = Math.min(W, H) * 0.38;
      orbiR = damp(orbiR, Math.max(46, Math.min(110, baseSpan * (sleeping ? 0.34 : 0.40))), 5, dt);

      // Keep active companion & friend clear of the open right-side Studio drawer on desktop/tablet
      const drawerEl = document.getElementById('drawer');
      const drawerOpenDesktop = drawerEl && !drawerEl.classList.contains('collapsed') && W >= 720;
      const safeMaxX = drawerOpenDesktop ? Math.max(0.42, (W - 380) / W) : 0.88;
      const safeMinX = 0.14;
      const safeCenter = (safeMinX + safeMaxX) * 0.5;

      // Meetup logic
      if (cfg.enableMeetups && !sleeping) {
        if (meetupState === 0) {
          meetupCooldown -= dt;
          if (meetupCooldown <= 0) { meetupCooldown = 22 + Math.random() * 18; triggerFriend(); }
        } else {
          const gap = Math.min(0.28, (safeMaxX - safeMinX) * 0.42);
          const stopX = meetupFromLeft ? Math.max(safeMinX, roamX - gap) : Math.min(safeMaxX, roamX + gap);
          if (meetupState === 1) {
            const dx = stopX - meetupX;
            if (Math.abs(dx) < 0.015) { meetupX = stopX; meetupState = 2; meetupTimer = 3.2; mood = 'wave'; moodTimer = 3.0; spawnEmoji(W * ((roamX + meetupX) / 2), orbiY - orbiR, '✨', 3); }
            else { meetupX += Math.sign(dx) * 0.22 * dt; meetupWalk += dt * 8.5; }
            tLookX = meetupFromLeft ? -0.85 : 0.85; lookHold = 0.5;
          } else if (meetupState === 2) {
            meetupTimer -= dt; facing = meetupFromLeft ? -1 : 1;
            tLookX = meetupFromLeft ? -0.85 : 0.85; lookHold = 0.5;
            if (meetupTimer <= 0) meetupState = 3;
          } else {
            const exitX = meetupFromLeft ? -0.18 : 1.18;
            const dx = exitX - meetupX;
            if (Math.abs(dx) < 0.02) { meetupState = 0; meetupCooldown = 24 + Math.random() * 16; }
            else { meetupX += Math.sign(dx) * 0.25 * dt; meetupWalk += dt * 8.5; }
          }
        }
      }

      if (!sleeping && meetupState !== 2 && world !== 'ocean') {
        roamTimer -= dt;
        if (roamTimer <= 0) {
          const span = Math.max(0.12, safeMaxX - safeMinX - 0.16);
          roamTarget = (routine === 'chai_morning' || routine === 'chai_evening' || routine === 'lunch')
            ? safeCenter + (Math.random() - 0.5) * Math.min(0.16, span)
            : safeMinX + 0.08 + Math.random() * span;
          roamTimer = routine === 'play' ? 2.6 + Math.random() * 2 : 4.5 + Math.random() * 4;
        }
        roamTarget = Math.max(safeMinX + 0.06, Math.min(safeMaxX - 0.06, roamTarget));
      } else if (world === 'ocean') {
        roamTarget = safeCenter + Math.sin(t * 0.35) * Math.min(0.2, (safeMaxX - safeMinX) * 0.3);
        facing = Math.cos(t * 0.35) >= 0 ? 1 : -1;
      }
      const dxR = roamTarget - roamX;
      if (!sleeping && meetupState !== 2 && Math.abs(dxR) > 0.01) {
        roamX += Math.sign(dxR) * Math.min(Math.abs(dxR), dt * 0.09);
        if (world !== 'ocean') facing = dxR >= 0 ? 1 : -1;
        walkSpeed = damp(walkSpeed, 1, 5, dt); walkPhase += dt * 7.8;
      } else walkSpeed = damp(walkSpeed, 0, 5, dt);

      const homeY = (world === 'ocean' || window.OrbiWorldPets.isBird(cfg.petType)) ? H * 0.56 : groundY - orbiR * 1.12;
      orbiVy += 920 * dt; orbiY += orbiVy * dt;
      const bob = Math.sin(t * (sleeping ? 1.4 : 2.3)) * (sleeping ? 4 : 7);
      if (orbiY >= homeY + bob) { orbiY = homeY + bob; orbiVy = 0; }
      orbiX = damp(orbiX, W * roamX, 4.5, dt);
      squashX = damp(squashX, 1, 8, dt); squashY = damp(squashY, 1, 8, dt); tilt = damp(tilt, tTilt, 7, dt);
      if (spinTimer > 0) spinTimer = Math.max(0, spinTimer - dt);
      const spinDeg = spinTimer > 0 ? (1 - spinTimer / 0.65) * 360 : 0;

      if (moodTimer > 0) { moodTimer -= dt; if (moodTimer <= 0) mood = 'idle'; }
      if (lookHold > 0) lookHold -= dt; else { tLookX = damp(tLookX, 0, 2.5, dt); tLookY = damp(tLookY, 0, 2.5, dt); }
      lookX = damp(lookX, tLookX, 6.5, dt); lookY = damp(lookY, tLookY, 6.5, dt);
      blinkTimer -= dt; if (blinkTimer <= 0) { isBlinking = !isBlinking; blinkTimer = isBlinking ? 0.14 : 2.4 + Math.random() * 2.8; }
      if (toastTimer > 0) toastTimer = Math.max(0, toastTimer - dt);
      actionTimer -= dt;
      if (actionTimer <= 0) {
        actionTimer = 3.8 + Math.random() * 3.5;
        if (sleeping) spawnEmoji(orbiX + orbiR * 0.4, orbiY - orbiR * 0.6, '💤', 1);
        else if (meetupState === 0) {
          const r = Math.random();
          if (r < 0.4) { tLookX = (Math.random() - 0.5) * 1.4; tLookY = (Math.random() - 0.5) * 0.8; lookHold = 1.6; }
          else if (r < 0.8) { mood = ['happy', 'wink', 'love', 'wave'][Math.floor(Math.random() * 4)]; moodTimer = 1.8; }
          else orbiVy = -160;
        }
      }

      // Draw world
      window.OrbiWorldPets.drawWorld(ctx, world, sky, W, H, t, isEco() ? 0 : Math.sin(t * 0.25) * 12);

      // Rain
      if (cfg.weather === 'rain' || cfg.weather === 'storm') {
        ctx.strokeStyle = 'rgba(207,232,255,0.48)'; ctx.lineWidth = 2;
        for (const d of rainDrops) {
          d.y += d.spd * dt; d.x -= d.spd * 0.12 * dt;
          if (d.y > 1) { d.y = -0.05; d.x = Math.random() * 1.1; }
          ctx.beginPath(); ctx.moveTo(d.x * W, d.y * H); ctx.lineTo(d.x * W - 4, d.y * H + d.len); ctx.stroke();
        }
      }

      // Bubbles
      const bCap = isEco() ? 5 : bubbles.length;
      for (let i = 0; i < bCap; i++) {
        const b = bubbles[i];
        if (b.cd > 0) { b.cd -= dt; continue; }
        b.y -= b.spd * dt; if (b.y < -0.08) { b.y = 1.08; b.x = Math.random(); }
        const bx = (b.x + Math.sin(t + b.ph) * 0.01) * W, by = b.y * H;
        ctx.fillStyle = 'rgba(224,242,254,0.16)'; ctx.strokeStyle = 'rgba(255,255,255,0.38)'; ctx.lineWidth = 1.4;
        ctx.beginPath(); ctx.arc(bx, by, b.r, 0, Math.PI * 2); ctx.fill(); ctx.stroke();
      }

      // Visitor friend
      if (meetupState !== 0) {
        const vx = W * meetupX, vr = orbiR * 0.72;
        const vy = (window.OrbiWorldPets.isFish(meetupPet) || window.OrbiWorldPets.isBird(meetupPet) ? homeY : groundY - vr * 1.12) - (meetupState === 2 ? Math.abs(Math.sin(t * 7)) * vr * 0.14 : 0);
        const vf = meetupState === 3 ? (meetupFromLeft ? -1 : 1) : (meetupFromLeft ? 1 : -1);
        window.OrbiWorldPets.drawCreature(ctx, {
          petType: meetupPet, skin: 'natural', cx: vx, cy: vy, r: vr, groundY, facing: vf,
          lookX: vf * 0.7, lookY: 0, squashX: 1, squashY: 1, tilt: meetupState === 2 ? Math.sin(t * 6) * 5 : 0, spin: 0,
          walkPhase: meetupWalk, walkSpeed: meetupState === 2 ? 0 : 1, mood: meetupState === 2 ? 'wave' : 'happy',
          blink: false, sleeping: false, aura: false, eco: isEco(), t, routine: 'idle', isVisitor: true
        });
        if (meetupState === 2) {
          const ba = Math.min(1, Math.min(meetupTimer * 1.5, (3.2 - meetupTimer) * 2.5));
          window.OrbiWorldPets.drawMeetupBubble(ctx, (orbiX + vx) / 2, Math.min(orbiY, vy) - orbiR * 1.15 + Math.sin(t * 4) * 5, meetupEmote, orbiR * 0.42, ba);
        }
      }

      // Active pet (put routine prop on opposite side of visiting friend!)
      window.OrbiWorldPets.drawCreature(ctx, {
        petType: cfg.petType, skin: cfg.skin, cx: orbiX, cy: orbiY, r: orbiR, groundY, facing,
        lookX, lookY, squashX, squashY, tilt, spin: spinDeg, walkPhase, walkSpeed,
        mood: meetupState === 2 && mood === 'idle' ? 'wave' : mood, blink: isBlinking, sleeping,
        aura: true, eco: isEco(), t, routine, isVisitor: false,
        propSide: meetupState !== 0 ? (meetupFromLeft ? 1 : -1) : null
      });

      // Emoji particles
      ctx.textAlign = 'center';
      for (const p of particles) {
        if (!p.active) continue;
        p.x += p.vx * dt; p.y += p.vy * dt; p.vy += 80 * dt; p.life -= dt * 0.9;
        if (p.life <= 0) { p.active = false; continue; }
        ctx.save(); ctx.globalAlpha = p.life; ctx.font = `${Math.round(p.sz)}px system-ui, sans-serif`;
        ctx.fillText(p.em, p.x, p.y); ctx.restore();
      }

      // Routine badge
      const badgeEl = document.getElementById('statusPill');
      if (badgeEl) {
        const labels = {
          chai_morning: '☕ Morning Chai', exercise: '🤸 Exercise', garden_walk: '🌿 Garden Walk',
          lunch: '🍱 Lunch Time', play: '⚽ Playtime', chai_evening: '🍵 Evening Chai', stroll: '🌆 Evening Stroll', sleep: '😴 Sleep'
        };
        badgeEl.textContent = (PETS.find((x) => x[0] === cfg.petType)?.[1] || 'ORBI') + ' • ' + (labels[routine] || routine);
      }

      if (toastTimer > 0 && toast) {
        const a = Math.min(1, toastTimer * 1.4);
        ctx.font = '700 14px system-ui, sans-serif';
        const tw = ctx.measureText(toast).width + 28;
        ctx.fillStyle = `rgba(11,19,43,${a * 0.85})`;
        ctx.beginPath(); ctx.roundRect(W / 2 - tw / 2, H * 0.11, tw, 34, 17); ctx.fill();
        ctx.strokeStyle = `rgba(255,212,59,${a * 0.8})`; ctx.lineWidth = 1.5; ctx.stroke();
        ctx.fillStyle = `rgba(248,250,252,${a})`; ctx.textAlign = 'center'; ctx.fillText(toast, W / 2, H * 0.11 + 22);
      }
    }

    if (cfg.worldTheme === 'temple') {
      const badgeEl = document.getElementById('statusPill');
      if (badgeEl) badgeEl.textContent = (DEITIES.find((x) => x[0] === cfg.templeDeity)?.[1] || 'Mandir') + ' • ' + window.OrbiTempleScene.getPhase().replace('_', ' ');
    }
  }

  // Build interactive chip rows
  function buildChips(id, items, activeKey, onPick) {
    const el = document.getElementById(id);
    if (!el) return;
    el.innerHTML = '';
    for (const [k, label] of items) {
      const b = document.createElement('button');
      b.type = 'button';
      b.className = 'chip' + (k === activeKey ? ' active' : '');
      b.textContent = label;
      b.addEventListener('click', () => {
        window.OrbiAudio.unlock();
        onPick(k, label);
        buildChips(id, items, k, onPick);
      });
      el.appendChild(b);
    }
  }

  function refreshPanels() {
    const isT = cfg.worldTheme === 'temple';
    document.getElementById('secMandir').style.display = isT ? 'block' : 'none';
    document.getElementById('secCompanion').style.display = isT ? 'none' : 'block';
    document.getElementById('btnActHappy').textContent = isT ? '🌸 Pushpa' : '😊 Happy';
    document.getElementById('btnActBell').textContent = isT ? '🔔 Ghanti' : '🤸 Flip';
    document.getElementById('btnActDiya').textContent = isT ? '🪔 Diya' : '💖 Love';
    document.getElementById('btnActSleep').textContent = isT ? '🌙 Parda' : '😴 Sleep';
    document.getElementById('btnActFriend').textContent = isT ? '🙏 Aarti' : '👋 Friend';
  }

  function initUi() {
    buildChips('chipsWorld', WORLDS, cfg.worldTheme, (k) => { cfg.worldTheme = k; saveCfg(); refreshPanels(); syncAudio(); });
    buildChips('chipsDeity', DEITIES, cfg.templeDeity, (k, lbl) => { cfg.templeDeity = k; saveCfg(); window.OrbiTempleScene.setConfig({ templeDeity: k, deityLabel: lbl }); });
    buildChips('chipsTemplePhase', TEMPLE_PHASES, cfg.templePhase, (k) => { cfg.templePhase = k; saveCfg(); window.OrbiTempleScene.setConfig({ templePhase: k }); syncAudio(); });
    buildChips('chipsPet', PETS, cfg.petType, (k) => { cfg.petType = k; saveCfg(); });
    buildChips('chipsRoutine', ROUTINES, cfg.routineOverride, (k) => { cfg.routineOverride = k; saveCfg(); toast = ROUTINES.find((x) => x[0] === k)?.[1] || ''; toastTimer = 2.4; });
    buildChips('chipsSkin', SKINS, cfg.skin, (k) => { cfg.skin = k; saveCfg(); });
    buildChips('chipsEco', ECO_MODES, cfg.ecoMode, (k) => { cfg.ecoMode = k; saveCfg(); resize(); });

    const meetChk = document.getElementById('chkMeetups');
    meetChk.checked = cfg.enableMeetups;
    meetChk.addEventListener('change', () => { cfg.enableMeetups = meetChk.checked; saveCfg(); });

    const selMusic = document.getElementById('selMusic');
    selMusic.value = cfg.musicMode;
    selMusic.addEventListener('change', () => { window.OrbiAudio.unlock(); cfg.musicMode = selMusic.value; saveCfg(); syncAudio(); });

    const selWeather = document.getElementById('selWeather');
    selWeather.value = cfg.weather;
    selWeather.addEventListener('change', () => { cfg.weather = selWeather.value; saveCfg(); syncAudio(); });

    document.getElementById('btnActHappy').addEventListener('click', () => { window.OrbiAudio.unlock(); lastActiveMs = performance.now(); if (cfg.worldTheme === 'temple') window.OrbiTempleScene.quickAction('happy', isEco()); else { mood = 'happy'; moodTimer = 2.4; orbiVy = -180; spawnEmoji(orbiX, orbiY - 30, '⭐', 4); } });
    document.getElementById('btnActBell').addEventListener('click', () => { window.OrbiAudio.unlock(); lastActiveMs = performance.now(); if (cfg.worldTheme === 'temple') window.OrbiTempleScene.quickAction('flip', isEco()); else { spinTimer = 0.65; orbiVy = -280; spawnEmoji(orbiX, orbiY - 20, '✨', 5); } });
    document.getElementById('btnActDiya').addEventListener('click', () => { window.OrbiAudio.unlock(); lastActiveMs = performance.now(); if (cfg.worldTheme === 'temple') window.OrbiTempleScene.quickAction('love', isEco()); else { mood = 'love'; moodTimer = 2.4; spawnEmoji(orbiX, orbiY - 20, '❤️', 4); } });
    document.getElementById('btnActSleep').addEventListener('click', () => { window.OrbiAudio.unlock(); lastActiveMs = performance.now(); if (cfg.worldTheme === 'temple') window.OrbiTempleScene.quickAction('sleep', isEco()); else { cfg.routineOverride = cfg.routineOverride === 'sleep' ? 'auto' : 'sleep'; buildChips('chipsRoutine', ROUTINES, cfg.routineOverride, (k) => { cfg.routineOverride = k; saveCfg(); }); } });
    document.getElementById('btnActFriend').addEventListener('click', () => { window.OrbiAudio.unlock(); triggerFriend(); });

    const photoInput = document.getElementById('inpDeityPhoto');
    photoInput.addEventListener('change', (e) => {
      const f = e.target.files && e.target.files[0]; if (!f) return;
      const rd = new FileReader(); rd.onload = () => window.OrbiTempleScene.setPhoto(rd.result); rd.readAsDataURL(f);
    });
    document.getElementById('btnClearPhoto').addEventListener('click', () => window.OrbiTempleScene.setPhoto(null));

    const drawer = document.getElementById('drawer');
    if (window.innerWidth <= 900) drawer.classList.add('collapsed');
    document.getElementById('btnToggleDrawer').addEventListener('click', () => drawer.classList.toggle('collapsed'));
    document.getElementById('btnFullscreen').addEventListener('click', () => {
      if (!document.fullscreenElement) document.documentElement.requestFullscreen?.().catch(() => {});
      else document.exitFullscreen?.().catch(() => {});
    });
    document.getElementById('btnZen').addEventListener('click', () => document.body.classList.toggle('zen'));

    // PC keyboard shortcuts
    window.addEventListener('keydown', (e) => {
      if (e.target.tagName === 'INPUT' || e.target.tagName === 'SELECT') return;
      if (e.code === 'Space') { e.preventDefault(); document.getElementById('btnActHappy').click(); }
      else if (e.key === 'f' || e.key === 'F') triggerFriend();
      else if (e.key === 'h' || e.key === 'H') document.body.classList.toggle('zen');
      else if (e.key === 's' || e.key === 'S') document.getElementById('btnActSleep').click();
    });

    // Battery API auto-eco
    if (navigator.getBattery) {
      navigator.getBattery().then((bat) => {
        const upd = () => { lowBattery = !bat.charging && bat.level <= 0.2; };
        upd(); bat.addEventListener('levelchange', upd); bat.addEventListener('chargingchange', upd);
      }).catch(() => {});
    }

    document.addEventListener('visibilitychange', () => {
      visible = !document.hidden;
      syncAudio();
      if (visible) lastFrame = performance.now();
    });

    // Register offline PWA service worker when served over HTTP(S)
    if ('serviceWorker' in navigator && location.protocol.startsWith('http')) {
      navigator.serviceWorker.register('./sw.js').catch(() => {});
    }

    window.OrbiTempleScene.setConfig({ templeDeity: cfg.templeDeity, templePhase: cfg.templePhase });
    refreshPanels();
    resize();
    window.addEventListener('resize', resize);
    requestAnimationFrame(loop);
  }

  // Optional silent live weather fetch (graceful offline fallback)
  try {
    fetch('https://api.open-meteo.com/v1/forecast?latitude=28.6139&longitude=77.2090&current=weather_code')
      .then((r) => r.ok ? r.json() : null)
      .then((j) => {
        if (!j || !j.current) return;
        const code = j.current.weather_code;
        if (code >= 95) cfg.weather = 'storm';
        else if (code >= 51 && code <= 82) cfg.weather = 'rain';
        else if (code === 2 || code === 3) cfg.weather = 'cloudy';
      }).catch(() => {});
  } catch (_) {}

  window.addEventListener('DOMContentLoaded', initUi);
})();
