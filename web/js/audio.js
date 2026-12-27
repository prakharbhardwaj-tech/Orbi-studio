/**
 * ORBI Web Audio Synthesizer — zero audio file bloat, silky loops for
 * Rain, Lo-Fi Pad, Night Crickets, Music Box Chimes, and Temple Aarti (Bell + Shankh + Drone).
 */
window.OrbiAudio = (function () {
  let ctx = null;
  let source = null;
  let gainNode = null;
  let currentMode = 'off';
  let currentVol = 0.45;
  let visible = true;
  let unlocked = false;

  function ensureContext() {
    if (!ctx) {
      const AC = window.AudioContext || window.webkitAudioContext;
      if (!AC) return null;
      ctx = new AC();
      gainNode = ctx.createGain();
      gainNode.gain.value = currentVol * 0.4;
      gainNode.connect(ctx.destination);
    }
    if (ctx.state === 'suspended' && unlocked) {
      ctx.resume().catch(() => {});
    }
    return ctx;
  }

  function unlock() {
    unlocked = true;
    ensureContext();
    if (visible && currentMode !== 'off' && !source) {
      sync(currentMode, currentVol, visible);
    }
  }

  function stopSource() {
    if (source) {
      try { source.stop(); source.disconnect(); } catch (_) {}
      source = null;
    }
  }

  function buildBuffer(mode, sr) {
    const loopSec = mode === 'aarti' ? 8.18 : mode === 'lofi' ? 8 : 6;
    const n = Math.floor(sr * loopSec);
    const raw = new Float32Array(n);

    if (mode === 'rain') {
      let b0 = 0, b1 = 0, dEnv = 0, dFreq = 900, dPhase = 0;
      for (let i = 0; i < n; i++) {
        const w = Math.random() * 2 - 1;
        b0 = 0.96 * b0 + w * 0.08;
        b1 = 0.78 * b1 + b0 * 0.35;
        let s = b1 * 2.1;
        if (Math.random() < 2 / sr && dEnv < 0.05) {
          dEnv = 0.16 + Math.random() * 0.12;
          dFreq = 700 + Math.random() * 650;
          dPhase = 0;
        }
        if (dEnv > 0.001) {
          dPhase += (2 * Math.PI * dFreq) / sr;
          s += Math.sin(dPhase) * dEnv * 0.25;
          dEnv *= 0.996;
        }
        raw[i] = Math.max(-1, Math.min(1, s));
      }
    } else if (mode === 'lofi') {
      const chords = [
        [261.63, 329.63, 392.0, 493.88],
        [220.0, 261.63, 329.63, 392.0],
        [174.61, 220.0, 261.63, 329.63],
        [196.0, 246.94, 293.66, 329.63]
      ];
      const cs = Math.floor(n / chords.length);
      for (let i = 0; i < n; i++) {
        const ci = Math.min(chords.length - 1, Math.floor(i / cs));
        const lt = (i % cs) / sr;
        const env = Math.pow(Math.sin((lt / (cs / sr)) * Math.PI), 2);
        let sum = 0;
        for (const f of chords[ci]) {
          const p = 2 * Math.PI * f * (i / sr);
          sum += Math.sin(p) * 0.72 + Math.sin(p * 2) * 0.14;
        }
        raw[i] = (sum / 4) * (0.28 + 0.72 * env);
      }
    } else if (mode === 'musicbox') {
      const notes = [523.25, 659.25, 783.99, 659.25, 880.0, 783.99, 659.25, 587.33];
      const sl = Math.floor(n / notes.length);
      for (let i = 0; i < n; i++) {
        const idx = Math.min(notes.length - 1, Math.floor(i / sl));
        const lt = (i % sl) / sr;
        const p = 2 * Math.PI * notes[idx] * lt;
        raw[i] = (Math.sin(p) * 0.75 + Math.sin(p * 2) * 0.18 + Math.sin(p * 3) * 0.07)
          * Math.min(1, lt / 0.015) * Math.exp(-lt * 3.8);
      }
    } else if (mode === 'crickets') {
      let breeze = 0;
      for (let i = 0; i < n; i++) {
        const t = i / sr;
        breeze = 0.985 * breeze + (Math.random() * 2 - 1) * 0.025;
        let s = breeze * 0.9;
        const c1 = t % 1.5;
        if (c1 >= 0.1 && c1 <= 0.46) {
          const p = Math.max(0, Math.sin((((c1 - 0.1) * 28) % 1) * Math.PI));
          s += (Math.sin(2 * Math.PI * 3150 * t) * 0.45 + Math.sin(2 * Math.PI * 3200 * t) * 0.25) * p * 0.22;
        }
        raw[i] = Math.max(-1, Math.min(1, s));
      }
    } else if (mode === 'aarti') {
      const strike = 0.5;
      for (let i = 0; i < n; i++) {
        const t = i / sr;
        const k = Math.floor(t / strike);
        const loc = t - k * strike;
        const base = k % 2 === 0 ? 1180 : 1320;
        const acc = k % 4 === 0 ? 1.0 : 0.65;
        const env = Math.min(1, loc / 0.004) * Math.exp(-loc * 6.5);
        const bell = (Math.sin(2 * Math.PI * base * loc) * 0.55 + Math.sin(2 * Math.PI * base * 2.76 * loc) * 0.22) * env * acc * 0.5;
        let shankh = 0;
        if (t >= 0.3 && t <= 3.3) {
          const st = t - 0.3;
          const se = Math.min(1, st / 0.5) * Math.min(1, (3.0 - st) / 0.7);
          const p = 2 * Math.PI * 233 * st + Math.sin(2 * Math.PI * 5 * st) * 0.8;
          shankh = (Math.sin(p) * 0.6 + Math.sin(p * 2) * 0.28 + Math.sin(p * 3) * 0.12) * se * 0.4;
        }
        const drone = (Math.sin(2 * Math.PI * 130 * t) + Math.sin(2 * Math.PI * 195 * t) * 0.6) * 0.09;
        raw[i] = Math.max(-1, Math.min(1, bell + shankh + drone));
      }
    }

    const fade = Math.min(Math.floor(n / 6), Math.floor(sr * 0.18));
    const loopLen = n - fade;
    const buf = ctx.createBuffer(1, loopLen, sr);
    const out = buf.getChannelData(0);
    for (let i = 0; i < loopLen; i++) {
      if (i < fade) {
        const w = i / fade;
        out[i] = raw[i] * w + raw[n - fade + i] * (1 - w);
      } else {
        out[i] = raw[i];
      }
    }
    return buf;
  }

  function playBellChime() {
    if (!unlocked || currentVol < 0.02) return;
    const ac = ensureContext();
    if (!ac) return;
    const now = ac.currentTime;
    const osc = ac.createOscillator();
    const osc2 = ac.createOscillator();
    const g = ac.createGain();
    osc.type = 'sine';
    osc2.type = 'sine';
    osc.frequency.setValueAtTime(1180, now);
    osc2.frequency.setValueAtTime(2360 * 1.38, now);
    g.gain.setValueAtTime(0.001, now);
    g.gain.linearRampToValueAtTime(currentVol * 0.18, now + 0.01);
    g.gain.exponentialRampToValueAtTime(0.0008, now + 1.4);
    osc.connect(g);
    osc2.connect(g);
    g.connect(ac.destination);
    osc.start(now);
    osc2.start(now);
    osc.stop(now + 1.45);
    osc2.stop(now + 1.45);
  }

  function sync(mode, vol, isVis) {
    currentVol = Math.max(0, Math.min(1, vol));
    visible = !!isVis;
    if (gainNode) gainNode.gain.value = currentVol * (mode === 'rain' ? 0.36 : 0.28);
    if (!visible || mode === 'off' || currentVol <= 0.01) {
      currentMode = mode;
      stopSource();
      return;
    }
    if (mode === currentMode && source) return;
    currentMode = mode;
    if (!unlocked) return;
    const ac = ensureContext();
    if (!ac) return;
    stopSource();
    const buf = buildBuffer(mode, 22050);
    const src = ac.createBufferSource();
    src.buffer = buf;
    src.loop = true;
    src.connect(gainNode);
    src.start(0);
    source = src;
  }

  return { unlock, sync, playBellChime, stop: stopSource };
})();
