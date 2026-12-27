/**
 * ORBI Web Parallax Worlds (City, NEW Garden Park, Summer Beach, Ocean Reef)
 * + ALL 19 expressive companions + Daily Routine Props (Chai, Lunch, Exercise, Play, Butterfly)
 * + Friend Meetup Emote Bubbles!
 */
window.OrbiWorldPets = (function () {
  const PET_PAL = {
    orbi:      ['#FFD43B', '#F08C00', '#FFF3A8', '#FFF9DB', '#FF8787'],
    dog:       ['#D9A066', '#A66B38', '#F2CFA0', '#FFF0D4', '#6B3E26'],
    cat:       ['#F4A261', '#C7733A', '#FFCFA3', '#FFF4E6', '#8D5524'],
    bunny:     ['#F5E6E8', '#D5B6BC', '#FFFFFF', '#FFF9FA', '#F4A6B8'],
    panda:     ['#F5F5F7', '#CBD5E1', '#FFFFFF', '#FFFFFF', '#1F2937'],
    fox:       ['#EA580C', '#B43D06', '#FB923C', '#FFF7ED', '#3E2723'],
    bear:      ['#8D5B4C', '#5D3A30', '#B58374', '#E6CCB2', '#3D251E'],
    frog:      ['#4ADE80', '#16A34A', '#86EFAC', '#ECFCCB', '#166534'],
    alien:     ['#34D399', '#059669', '#99F6E4', '#CCFBF1', '#0F766E'],
    bird:      ['#60A5FA', '#2563EB', '#93C5FD', '#F8FAFC', '#F59E0B'],
    owl:       ['#A16207', '#713F12', '#D99A4E', '#FEF3C7', '#451A03'],
    parrot:    ['#22C55E', '#15803D', '#86EFAC', '#FEF08A', '#EF4444'],
    peacock:   ['#0284C7', '#0369A1', '#38BDF8', '#0F766E', '#10B981'],
    eagle:     ['#78350F', '#451A03', '#B45309', '#F8FAFC', '#F59E0B'],
    penguin:   ['#1E293B', '#0F172A', '#475569', '#F8FAFC', '#F97316'],
    clownfish: ['#F97316', '#C2410C', '#FDBA74', '#FFFFFF', '#1E293B'],
    goldfish:  ['#F59E0B', '#D97706', '#FDE68A', '#FFF7ED', '#EA580C'],
    jellyfish: ['#F472B6', '#DB2777', '#FBCFE8', '#FCE7F3', '#93C5FD'],
    dolphin:   ['#38BDF8', '#0284C7', '#BAE6FD', '#F0F9FF', '#0369A1']
  };
  const SKIN_PAL = {
    gold: ['#FFD43B', '#E69500', '#FFF3B0', '#FFF8DC'],
    peach: ['#FFAD87', '#E07A5F', '#FFD6C2', '#FFF1E6'],
    mint: ['#6EE7B7', '#10B981', '#A7F3D0', '#ECFDF5'],
    cyan: ['#38BDF8', '#0284C7', '#BAE6FD', '#E0F2FE'],
    lavender: ['#C4B5FD', '#8B5CF6', '#EDE9FE', '#F5F3FF'],
    rose: ['#F9A8D4', '#EC4899', '#FCE7F3', '#FFF1F2'],
    midnight: ['#F59E0B', '#B45309', '#FDE68A', '#FEF3C7']
  };

  function isBird(t) { return ['bird', 'owl', 'parrot', 'peacock', 'eagle', 'penguin'].includes(t); }
  function isFish(t) { return ['clownfish', 'goldfish', 'jellyfish', 'dolphin'].includes(t); }
  function getPalette(pet, skin) {
    const b = PET_PAL[pet] || PET_PAL.orbi;
    if (skin && skin !== 'natural' && SKIN_PAL[skin]) {
      const s = SKIN_PAL[skin];
      return { main: s[0], shade: s[1], light: s[2], belly: s[3], accent: b[4] };
    }
    return { main: b[0], shade: b[1], light: b[2], belly: b[3], accent: b[4] };
  }

  function drawWorld(c, world, sky, W, H, t, pxOff) {
    const isNight = sky === 'night' || sky === 'aurora';
    const isSunset = sky === 'sunset';
    const base = H * 0.56;

    if (world === 'ocean') {
      const og = c.createLinearGradient(0, 0, 0, H);
      og.addColorStop(0, '#0077B6'); og.addColorStop(0.55, '#023E8A'); og.addColorStop(1, '#03045E');
      c.fillStyle = og; c.fillRect(0, 0, W, H);
      // Sunlight shafts
      c.fillStyle = 'rgba(173,232,244,0.14)';
      for (let i = 0; i < 4; i++) {
        const rx = W * (0.1 + i * 0.24) + Math.sin(t * 0.3 + i) * 14;
        c.beginPath(); c.moveTo(rx, 0); c.lineTo(rx + W * 0.08, 0);
        c.lineTo(rx + W * 0.19, H * 0.72); c.lineTo(rx - W * 0.04, H * 0.72); c.closePath(); c.fill();
      }
      // Swaying kelp
      for (let i = 0; i < 8; i++) {
        const kx = W * (0.06 + i * 0.12);
        const kh = H * (0.20 + (i % 3) * 0.08);
        c.strokeStyle = i % 2 === 0 ? 'rgba(10,147,150,0.68)' : 'rgba(82,183,136,0.6)';
        c.lineWidth = 12; c.lineCap = 'round';
        c.beginPath(); c.moveTo(kx, H);
        c.bezierCurveTo(kx - 20 + Math.sin(t + i) * 12, H - kh * 0.35, kx + 20 - Math.cos(t + i) * 12, H - kh * 0.7, kx + Math.sin(t * 1.2 + i) * 16, H - kh);
        c.stroke();
      }
      c.fillStyle = '#022B5B';
      c.beginPath(); c.moveTo(0, H); c.lineTo(0, H * 0.87); c.quadraticCurveTo(W * 0.5, H * 0.80, W, H * 0.88); c.lineTo(W, H); c.closePath(); c.fill();
      return;
    }

    // Sky gradient
    const sg = c.createLinearGradient(0, 0, 0, H);
    if (sky === 'sunrise') { sg.addColorStop(0, '#FF7E5F'); sg.addColorStop(0.55, '#FEB47B'); sg.addColorStop(1, '#FFE29F'); }
    else if (sky === 'sunset') { sg.addColorStop(0, '#2C1654'); sg.addColorStop(0.55, '#B83B5E'); sg.addColorStop(1, '#F08A5D'); }
    else if (sky === 'night') { sg.addColorStop(0, '#060918'); sg.addColorStop(0.55, '#0F1B3D'); sg.addColorStop(1, '#1B2E59'); }
    else if (sky === 'aurora') { sg.addColorStop(0, '#050B14'); sg.addColorStop(0.55, '#0B2E3B'); sg.addColorStop(1, '#14535E'); }
    else if (sky === 'pastel') { sg.addColorStop(0, '#F8BBD0'); sg.addColorStop(0.55, '#E1BEE7'); sg.addColorStop(1, '#BBDEFB'); }
    else { sg.addColorStop(0, '#1E90FF'); sg.addColorStop(0.55, '#56CCF2'); sg.addColorStop(1, '#B2EBF2'); }
    c.fillStyle = sg; c.fillRect(0, 0, W, H);

    // Stars or Sun/Moon
    if (isNight) {
      for (let i = 0; i < 42; i++) {
        const sx = ((i * 97 + 19) % 100) / 100 * W;
        const sy = ((i * 53 + 7) % 58) / 100 * H;
        const tw = 0.35 + 0.65 * (0.5 + 0.5 * Math.sin(t * (1.1 + (i % 4) * 0.4) + i));
        c.fillStyle = `rgba(255,255,255,${tw * 0.9})`;
        c.beginPath(); c.arc(sx, sy, i % 7 === 0 ? 2.4 : 1.4, 0, Math.PI * 2); c.fill();
      }
      const mx = W * 0.80, my = H * 0.16, mr = Math.min(W, H) * 0.055;
      const mg = c.createRadialGradient(mx, my, mr * 0.3, mx, my, mr * 2.8);
      mg.addColorStop(0, 'rgba(255,249,214,0.45)'); mg.addColorStop(1, 'rgba(255,232,163,0)');
      c.fillStyle = mg; c.beginPath(); c.arc(mx, my, mr * 2.8, 0, Math.PI * 2); c.fill();
      c.fillStyle = '#FFF9D6'; c.beginPath(); c.arc(mx, my, mr, 0, Math.PI * 2); c.fill();
    } else {
      const sx = W * 0.80, sy = sky === 'day' ? H * 0.15 : H * 0.24, sr = Math.min(W, H) * 0.055;
      const sunG = c.createRadialGradient(sx, sy, sr * 0.3, sx, sy, sr * 2.6);
      sunG.addColorStop(0, 'rgba(255,236,153,0.55)'); sunG.addColorStop(1, 'rgba(255,209,102,0)');
      c.fillStyle = sunG; c.beginPath(); c.arc(sx, sy, sr * 2.6, 0, Math.PI * 2); c.fill();
      c.fillStyle = '#FFEC99'; c.beginPath(); c.arc(sx, sy, sr, 0, Math.PI * 2); c.fill();
      // Gentle clouds
      c.fillStyle = 'rgba(255,255,255,0.34)';
      for (let i = 0; i < 4; i++) {
        const cx = (((i * 0.28 + t * 0.008 * (1 + i * 0.15)) % 1.3) - 0.15) * W;
        const cy = H * (0.12 + (i % 2) * 0.09), r = Math.min(W, H) * 0.04;
        c.beginPath(); c.arc(cx, cy, r, 0, Math.PI * 2); c.arc(cx + r * 0.9, cy - r * 0.2, r * 0.8, 0, Math.PI * 2);
        c.arc(cx + r * 1.7, cy, r * 0.65, 0, Math.PI * 2); c.fill();
      }
    }

    if (world === 'garden') {
      // Far hills
      c.fillStyle = isNight ? '#0E2936' : isSunset ? '#4C3A57' : '#3FA074';
      c.beginPath(); c.moveTo(-40, H); c.lineTo(-40, H * 0.64);
      c.bezierCurveTo(W * 0.25 + pxOff * 0.3, H * 0.50, W * 0.52, H * 0.72, W * 0.76, H * 0.56);
      c.quadraticCurveTo(W * 0.92, H * 0.50, W + 40, H * 0.62); c.lineTo(W + 40, H); c.closePath(); c.fill();

      // Mid hill + picket fence + trees + park bench
      c.fillStyle = isNight ? '#0E3832' : isSunset ? '#355E4B' : '#4CB963';
      c.beginPath(); c.moveTo(-40, H); c.lineTo(-40, H * 0.72);
      c.bezierCurveTo(W * 0.3 + pxOff * 0.6, H * 0.60, W * 0.65, H * 0.76, W + 40, H * 0.66); c.lineTo(W + 40, H); c.closePath(); c.fill();

      c.fillStyle = isNight ? 'rgba(148,163,184,0.45)' : 'rgba(245,241,227,0.78)';
      for (let fx = 0; fx < W; fx += 28) c.fillRect(fx + pxOff * 0.6, H * 0.72, 8, H * 0.05);

      const leaf1 = isNight ? '#1A5745' : '#2B9348', leaf2 = isNight ? '#2B7A5D' : '#55A630';
      for (const [xf, yf, sc] of [[0.10, 0.68, 1.1], [0.24, 0.70, 0.8], [0.78, 0.70, 0.85], [0.90, 0.67, 1.15]]) {
        const tx = W * xf + pxOff * 0.7, ty = H * yf;
        c.fillStyle = isNight ? '#3B2820' : '#6F4E37'; c.fillRect(tx - 8 * sc, ty, 16 * sc, H * 0.14);
        c.fillStyle = leaf1;
        c.beginPath(); c.arc(tx, ty - 14 * sc, 42 * sc, 0, Math.PI * 2);
        c.arc(tx - 28 * sc, ty + 6 * sc, 28 * sc, 0, Math.PI * 2);
        c.arc(tx + 28 * sc, ty + 6 * sc, 28 * sc, 0, Math.PI * 2); c.fill();
        c.fillStyle = leaf2; c.beginPath(); c.arc(tx - 10 * sc, ty - 26 * sc, 20 * sc, 0, Math.PI * 2); c.fill();
      }
      // Wooden bench
      const bx = W * 0.68 + pxOff * 0.7, by = H * 0.76;
      c.fillStyle = isNight ? '#432A1F' : '#8B5A2B';
      c.fillRect(bx - 42, by, 84, 8); c.fillRect(bx - 42, by - 18, 84, 8);
      c.fillRect(bx - 34, by - 20, 7, 42); c.fillRect(bx + 27, by - 20, 7, 42);

      // Foreground lush lawn + stepping path + flowers + lantern
      const gg = c.createLinearGradient(0, H * 0.78, 0, H);
      gg.addColorStop(0, isNight ? '#12463A' : '#5DC46A'); gg.addColorStop(1, isNight ? '#0A2822' : '#2E7D43');
      c.fillStyle = gg;
      c.beginPath(); c.moveTo(0, H); c.lineTo(0, H * 0.80); c.quadraticCurveTo(W * 0.5, H * 0.75, W, H * 0.80); c.lineTo(W, H); c.closePath(); c.fill();

      c.fillStyle = isNight ? '#4B5563' : '#D6C7A9';
      c.beginPath(); c.moveTo(W * 0.12, H * 0.94); c.quadraticCurveTo(W * 0.5, H * 0.86, W * 0.88, H * 0.94);
      c.lineTo(W * 0.94, H); c.quadraticCurveTo(W * 0.5, H * 0.94, W * 0.06, H); c.closePath(); c.fill();

      const fCols = ['#FF9800', '#FFD54F', '#EC407A', '#FCE4EC'];
      for (let i = 0; i < 20; i++) {
        const fx = W * (0.04 + (i / 20) * 0.92), fy = H * (i % 3 === 0 ? 0.94 : 0.83 + (i % 2) * 0.02);
        c.fillStyle = fCols[i % 4]; c.beginPath(); c.arc(fx, fy, 5.5, 0, Math.PI * 2); c.fill();
        c.fillStyle = '#FFF8E1'; c.beginPath(); c.arc(fx, fy, 2, 0, Math.PI * 2); c.fill();
      }
      // Warm garden lantern
      const lx = W * 0.17, ly = H * 0.80;
      c.strokeStyle = isNight ? '#334155' : '#5D4037'; c.lineWidth = 5;
      c.beginPath(); c.moveTo(lx, ly + 12); c.lineTo(lx, ly - 52); c.stroke();
      if (isNight || isSunset) { c.fillStyle = 'rgba(255,212,59,0.28)'; c.beginPath(); c.arc(lx, ly - 58, 28, 0, Math.PI * 2); c.fill(); }
      c.fillStyle = isNight || isSunset ? '#FFE082' : '#FFF3C4'; c.fillRect(lx - 7, ly - 66, 14, 16);
    } else if (world === 'beach') {
      const og = c.createLinearGradient(0, H * 0.62, 0, H * 0.82);
      og.addColorStop(0, isNight ? '#0A2463' : '#00B4D8'); og.addColorStop(1, isNight ? '#06163E' : '#0077B6');
      c.fillStyle = og; c.fillRect(0, H * 0.64, W, H * 0.22);
      c.fillStyle = isNight ? '#5D576B' : '#FFE599';
      c.beginPath(); c.moveTo(0, H); c.lineTo(0, H * 0.80); c.quadraticCurveTo(W * 0.5, H * 0.72, W, H * 0.82); c.lineTo(W, H); c.closePath(); c.fill();
      // Umbrella
      const ux = W * 0.80, uy = H * 0.78;
      c.strokeStyle = '#6B4F35'; c.lineWidth = 5; c.beginPath(); c.moveTo(ux, uy + 40); c.lineTo(ux - 14, uy - 50); c.stroke();
      c.fillStyle = '#EF476F'; c.beginPath(); c.moveTo(ux - 60, uy - 24); c.quadraticCurveTo(ux - 14, uy - 82, ux + 38, uy - 40); c.closePath(); c.fill();
      // Palm tree
      const px = W * 0.14, py = H * 0.84;
      c.strokeStyle = isNight ? '#3E2C23' : '#8D6E63'; c.lineWidth = 14;
      c.beginPath(); c.moveTo(px, py + 24); c.quadraticCurveTo(px + 20, py - 44, px + 44, py - 120); c.stroke();
      c.fillStyle = isNight ? '#1B4332' : '#2D6A4F';
      for (const a of [-0.4, 0.2, 0.9, 2.5, 3.3]) {
        c.save(); c.translate(px + 44, py - 120); c.rotate(a);
        c.beginPath(); c.ellipse(36, 0, 38, 11, 0, 0, Math.PI * 2); c.fill(); c.restore();
      }
    } else {
      // City 3D parallax skyline
      c.fillStyle = isNight ? 'rgba(11,18,38,0.88)' : 'rgba(29,64,104,0.45)';
      const n = 11, bw = W / n;
      for (let i = 0; i < n; i++) {
        const bh = H * (0.10 + ((i * 37) % 13) * 0.014);
        const x = i * bw + pxOff * 0.5;
        c.fillRect(x - 1, H - bh, bw + 2, bh);
        if (isNight || isSunset) {
          c.fillStyle = 'rgba(255,224,130,0.58)';
          for (let r = 0; r < 3; r++) {
            if ((i + r) % 2 === 0) c.fillRect(x + bw * 0.25, H - bh + 18 + r * 22, 6, 10);
            if ((i * 2 + r) % 3 === 0) c.fillRect(x + bw * 0.62, H - bh + 28 + r * 22, 6, 10);
          }
          c.fillStyle = isNight ? 'rgba(11,18,38,0.88)' : 'rgba(29,64,104,0.45)';
        }
      }
      c.fillStyle = isNight ? '#133330' : '#2E7D5B';
      c.fillRect(0, H * 0.91, W, H * 0.09);
    }
    void base;
  }

  function drawCreature(c, p) {
    const pal = getPalette(p.petType, p.skin);
    const r = Math.max(16, p.r);
    const t = p.t;
    const fish = isFish(p.petType), bird = isBird(p.petType);

    if (!fish) {
      const shW = r * (0.9 + 0.1 * p.squashX);
      const shY = bird ? p.groundY - 4 : Math.max(p.cy + r * 0.96, p.groundY - 4);
      const alpha = Math.max(0.2, Math.min(1, 1 - (shY - p.cy) / (r * 4.5)));
      c.fillStyle = `rgba(6,12,24,${0.28 * alpha})`;
      c.beginPath(); c.ellipse(p.cx, shY, shW, r * 0.17, 0, 0, Math.PI * 2); c.fill();
    }

    // Background routine prop (butterfly/firefly)
    if (!p.isVisitor && !p.sleeping && (p.routine === 'garden_walk' || p.routine === 'stroll') && !fish) {
      const fx = p.cx + p.facing * r * 1.2 + Math.sin(t * 1.6) * r * 0.36;
      const fy = p.cy - r * 0.78 + Math.cos(t * 2.8) * r * 0.2;
      if (p.routine === 'stroll') {
        c.fillStyle = 'rgba(253,224,71,0.34)'; c.beginPath(); c.arc(fx, fy, r * 0.16, 0, Math.PI * 2); c.fill();
        c.fillStyle = '#FFF3A8'; c.beginPath(); c.arc(fx, fy, r * 0.06, 0, Math.PI * 2); c.fill();
      } else {
        const wing = Math.abs(Math.sin(t * 12)) * r * 0.13 + r * 0.04;
        c.fillStyle = '#FF99C8'; c.beginPath(); c.ellipse(fx - wing * 0.6, fy, wing, r * 0.08, 0, 0, Math.PI * 2); c.fill();
        c.fillStyle = '#FDE047'; c.beginPath(); c.ellipse(fx + wing * 0.6, fy, wing, r * 0.08, 0, 0, Math.PI * 2); c.fill();
      }
    }

    // Aura glow
    if (p.aura && !p.eco && !p.isVisitor) {
      const ag = c.createRadialGradient(p.cx, p.cy, r * 0.25, p.cx, p.cy, r * 1.5);
      ag.addColorStop(0, p.sleeping ? 'rgba(255,243,176,0.18)' : 'rgba(255,243,176,0.34)');
      ag.addColorStop(1, 'rgba(125,211,252,0)');
      c.fillStyle = ag; c.beginPath(); c.arc(p.cx, p.cy, r * 1.5, 0, Math.PI * 2); c.fill();
    }

    const exJump = !p.sleeping && p.routine === 'exercise' && !p.isVisitor ? -Math.abs(Math.sin(t * 5.2)) * r * 0.18 : 0;
    const sipNod = !p.sleeping && (p.routine === 'chai_morning' || p.routine === 'chai_evening') && !p.isVisitor && Math.sin(t * 1.4) > 0.65 ? (Math.sin(t * 1.4) - 0.65) * 26 * p.facing : 0;
    const munchNod = !p.sleeping && p.routine === 'lunch' && !p.isVisitor ? Math.sin(t * 6.5) * 4.5 + 4 : 0;

    c.save();
    c.translate(p.cx, p.cy + exJump);
    c.rotate(((p.tilt + p.spin + sipNod + munchNod) * Math.PI) / 180);
    c.scale(p.squashX, p.squashY);

    if (fish) {
      const dir = p.facing >= 0 ? 1 : -1;
      c.scale(dir, 1);
      const swish = Math.sin(t * 7) * r * 0.16;
      if (p.petType === 'jellyfish') {
        c.strokeStyle = pal.light; c.lineWidth = r * 0.08; c.lineCap = 'round';
        for (let i = -2; i <= 2; i++) {
          const tx = i * r * 0.24;
          c.beginPath(); c.moveTo(tx, r * 0.15);
          c.bezierCurveTo(tx + Math.sin(t * 4 + i) * r * 0.18, r * 0.55, tx - Math.sin(t * 4 + i) * r * 0.18, r * 0.9, tx, r * 1.15);
          c.stroke();
        }
        c.fillStyle = pal.main; c.beginPath(); c.arc(0, 0, r * 0.88, Math.PI, 0); c.closePath(); c.fill();
      } else {
        c.fillStyle = pal.shade;
        c.beginPath(); c.moveTo(-r * 0.72, 0); c.lineTo(-r * 1.32, -r * 0.48 + swish); c.lineTo(-r * 1.32, r * 0.48 + swish); c.closePath(); c.fill();
        c.beginPath(); c.moveTo(-r * 0.2, -r * 0.62); c.quadraticCurveTo(r * 0.05, -r * 1.05, r * 0.42, -r * 0.54); c.closePath(); c.fill();
        c.fillStyle = pal.main; c.beginPath(); c.ellipse(0, 0, r * 0.95, r * 0.68, 0, 0, Math.PI * 2); c.fill();
        if (p.petType === 'clownfish') {
          c.fillStyle = '#FFFFFF'; c.fillRect(-r * 0.36, -r * 0.62, r * 0.22, r * 1.24); c.fillRect(r * 0.16, -r * 0.56, r * 0.2, r * 1.12);
        }
      }
      c.fillStyle = '#FFFFFF'; c.beginPath(); c.arc(r * 0.42, -r * 0.12, r * 0.16, 0, Math.PI * 2); c.fill();
      c.fillStyle = '#0F172A'; c.beginPath(); c.arc(r * 0.46, -r * 0.12, r * 0.1, 0, Math.PI * 2); c.fill();
      c.restore();
      return;
    }

    // Walking legs / flapping wings
    if (!p.sleeping) {
      const swing = Math.sin(p.walkPhase) * p.walkSpeed * r * 0.18;
      if (bird) {
        const flap = Math.sin(t * (p.routine === 'exercise' ? 14 : 8)) * 0.38;
        for (const side of [-1, 1]) {
          c.save(); c.translate(side * r * 0.78, r * 0.05); c.rotate(side * (-0.4 + flap));
          c.fillStyle = pal.shade; c.beginPath(); c.ellipse(side * r * 0.32, 0, r * 0.34, r * 0.24, 0, 0, Math.PI * 2); c.fill();
          c.restore();
        }
        c.strokeStyle = '#F59E0B'; c.lineWidth = r * 0.09; c.lineCap = 'round';
        for (const side of [-1, 1]) {
          const fx = side * r * 0.28 + (side < 0 ? swing : -swing) * 0.4;
          c.beginPath(); c.moveTo(fx, r * 0.85); c.lineTo(fx, r * 1.12); c.stroke();
        }
      } else {
        c.fillStyle = pal.shade;
        c.beginPath(); c.roundRect(-r * 0.48 + swing, r * 0.78, r * 0.36, r * 0.34, r * 0.18); c.fill();
        c.beginPath(); c.roundRect(r * 0.12 - swing, r * 0.78, r * 0.36, r * 0.34, r * 0.18); c.fill();
      }
    }

    // Ears & tails
    const wag = Math.sin(t * (p.mood === 'happy' || p.routine === 'play' ? 12 : 3.2)) * 0.3;
    if (['dog', 'fox', 'cat'].includes(p.petType)) {
      c.save(); c.translate(-p.facing * r * 0.72, r * 0.46); c.rotate(-p.facing * (0.5 + wag));
      c.fillStyle = p.petType === 'fox' ? pal.main : pal.shade;
      c.beginPath(); c.roundRect(-r * 0.18, -r * 0.65, r * 0.36, r * 0.76, r * 0.18); c.fill();
      c.restore();
    }
    if (p.petType === 'cat' || p.petType === 'fox') {
      for (const side of [-1, 1]) {
        c.fillStyle = p.petType === 'fox' ? pal.accent : pal.main;
        c.beginPath(); c.moveTo(side * r * 0.25, -r * 0.74); c.lineTo(side * r * 0.8, -r * 1.24); c.lineTo(side * r * 0.86, -r * 0.45); c.closePath(); c.fill();
        c.fillStyle = '#FFB4C4';
        c.beginPath(); c.moveTo(side * r * 0.38, -r * 0.72); c.lineTo(side * r * 0.7, -r * 1.05); c.lineTo(side * r * 0.74, -r * 0.54); c.closePath(); c.fill();
      }
    } else if (p.petType === 'dog') {
      for (const side of [-1, 1]) {
        c.save(); c.translate(side * r * 0.82, -r * 0.32); c.rotate(side * 0.28);
        c.fillStyle = pal.shade; c.beginPath(); c.ellipse(0, r * 0.28, r * 0.26, r * 0.38, 0, 0, Math.PI * 2); c.fill(); c.restore();
      }
    } else if (p.petType === 'bunny') {
      for (const side of [-1, 1]) {
        c.save(); c.translate(side * r * 0.38, -r * 0.82); c.rotate(side * 0.18);
        c.fillStyle = pal.main; c.beginPath(); c.ellipse(0, -r * 0.4, r * 0.22, r * 0.48, 0, 0, Math.PI * 2); c.fill();
        c.fillStyle = pal.accent; c.beginPath(); c.ellipse(0, -r * 0.38, r * 0.11, r * 0.30, 0, 0, Math.PI * 2); c.fill(); c.restore();
      }
    } else if (p.petType === 'panda' || p.petType === 'bear') {
      for (const side of [-1, 1]) {
        c.fillStyle = p.petType === 'panda' ? pal.accent : pal.shade;
        c.beginPath(); c.arc(side * r * 0.68, -r * 0.68, r * 0.3, 0, Math.PI * 2); c.fill();
      }
    } else if (p.petType === 'frog') {
      for (const side of [-1, 1]) { c.fillStyle = pal.main; c.beginPath(); c.arc(side * r * 0.5, -r * 0.76, r * 0.3, 0, Math.PI * 2); c.fill(); }
    } else if (p.petType === 'alien') {
      c.strokeStyle = pal.shade; c.lineWidth = r * 0.08;
      for (const side of [-1, 1]) {
        c.beginPath(); c.moveTo(side * r * 0.3, -r * 0.82); c.lineTo(side * r * 0.55, -r * 1.28); c.stroke();
        c.fillStyle = '#FDE047'; c.beginPath(); c.arc(side * r * 0.55, -r * 1.28, r * 0.12, 0, Math.PI * 2); c.fill();
      }
    }

    // Main sculpted orb/head
    c.fillStyle = pal.shade; c.beginPath(); c.arc(0, r * 0.06, r * 0.96, 0, Math.PI * 2); c.fill();
    c.fillStyle = pal.main; c.beginPath(); c.arc(0, 0, r * 0.96, 0, Math.PI * 2); c.fill();
    c.fillStyle = pal.belly; c.globalAlpha = 0.72;
    c.beginPath(); c.ellipse(0, r * 0.52, r * 0.56, r * 0.34, 0, 0, Math.PI * 2); c.fill();
    c.globalAlpha = 1;
    c.fillStyle = 'rgba(255,255,255,0.38)';
    c.save(); c.translate(-r * 0.36, -r * 0.42); c.rotate(-0.5);
    c.beginPath(); c.ellipse(0, 0, r * 0.18, r * 0.08, 0, 0, Math.PI * 2); c.fill(); c.restore();

    // Eyes & cheeks
    const lx = p.lookX * r * 0.14, ly = p.lookY * r * 0.10, ey = -r * 0.14 + ly, ink = '#1F2937';
    if (p.petType === 'panda') {
      c.fillStyle = pal.accent;
      for (const s of [-1, 1]) { c.beginPath(); c.ellipse(s * r * 0.34 + lx * 0.5, ey, r * 0.22, r * 0.18, 0, 0, Math.PI * 2); c.fill(); }
    }
    c.fillStyle = p.mood === 'love' || p.mood === 'happy' ? 'rgba(255,118,148,0.62)' : 'rgba(255,118,148,0.36)';
    for (const s of [-1, 1]) { c.beginPath(); c.ellipse(s * r * 0.52 + lx * 0.4, r * 0.12 + ly * 0.4, r * 0.14, r * 0.09, 0, 0, Math.PI * 2); c.fill(); }

    c.strokeStyle = ink; c.lineWidth = Math.max(2.5, r * 0.068); c.lineCap = 'round';
    for (const s of [-1, 1]) {
      const ex = s * r * 0.34 + lx;
      if (p.sleeping || p.blink) {
        c.beginPath(); c.moveTo(ex - r * 0.13, ey); c.quadraticCurveTo(ex, ey + r * 0.12, ex + r * 0.13, ey); c.stroke();
      } else if (p.mood === 'happy' || (p.mood === 'wink' && s === 1)) {
        c.beginPath(); c.moveTo(ex - r * 0.13, ey + r * 0.04); c.quadraticCurveTo(ex, ey - r * 0.15, ex + r * 0.13, ey + r * 0.04); c.stroke();
      } else if (p.mood === 'love') {
        c.fillStyle = '#FF4D6D';
        c.beginPath(); c.arc(ex - r * 0.06, ey - r * 0.04, r * 0.08, 0, Math.PI * 2); c.arc(ex + r * 0.06, ey - r * 0.04, r * 0.08, 0, Math.PI * 2); c.fill();
        c.beginPath(); c.moveTo(ex - r * 0.14, ey - r * 0.02); c.lineTo(ex, ey + r * 0.14); c.lineTo(ex + r * 0.14, ey - r * 0.02); c.fill();
      } else {
        const er = r * (p.mood === 'surprised' ? 0.18 : 0.15);
        c.fillStyle = p.petType === 'panda' || p.petType === 'penguin' ? '#FFFFFF' : ink;
        c.beginPath(); c.arc(ex, ey, er, 0, Math.PI * 2); c.fill();
        if (p.petType === 'panda' || p.petType === 'penguin') { c.fillStyle = ink; c.beginPath(); c.arc(ex + p.lookX * r * 0.04, ey + p.lookY * r * 0.03, er * 0.6, 0, Math.PI * 2); c.fill(); }
        c.fillStyle = '#FFFFFF'; c.beginPath(); c.arc(ex - er * 0.32, ey - er * 0.34, er * 0.35, 0, Math.PI * 2); c.fill();
      }
    }

    // Mouth / beak
    const mx = lx * 0.6, my = r * 0.22 + ly * 0.45;
    if (bird) {
      c.fillStyle = '#FF9F1C'; c.beginPath(); c.moveTo(mx - r * 0.12, my - r * 0.18); c.lineTo(mx + r * 0.12, my - r * 0.18); c.lineTo(mx, my + r * 0.04); c.closePath(); c.fill();
    } else if (p.sleeping) {
      c.fillStyle = '#FB7185'; c.beginPath(); c.arc(mx, my, r * 0.055, 0, Math.PI * 2); c.fill();
    } else if (p.mood === 'silly') {
      c.beginPath(); c.moveTo(mx - r * 0.14, my - r * 0.02); c.quadraticCurveTo(mx, my + r * 0.12, mx + r * 0.14, my - r * 0.02); c.stroke();
      c.fillStyle = '#FB7185'; c.beginPath(); c.ellipse(mx, my + r * 0.1, r * 0.06, r * 0.08, 0, 0, Math.PI * 2); c.fill();
    } else {
      c.beginPath(); c.moveTo(mx - r * 0.16, my - r * 0.02); c.quadraticCurveTo(mx, my + r * 0.16, mx + r * 0.16, my - r * 0.02); c.stroke();
    }

    // Pop-out cute hands (waving / exercise / meeting!)
    if (!p.sleeping) {
      const wave = p.mood === 'wave' || p.isVisitor ? Math.sin(t * 10) * r * 0.14 : 0;
      const exRaise = p.routine === 'exercise' && !p.isVisitor ? -Math.abs(Math.sin(t * 5.2)) * r * 0.56 : 0;
      c.fillStyle = pal.main; c.strokeStyle = pal.shade; c.lineWidth = Math.max(2, r * 0.04);
      c.beginPath(); c.arc(-r * 1.06, r * 0.16 + exRaise, r * 0.18, 0, Math.PI * 2); c.fill(); c.stroke();
      c.beginPath(); c.arc(r * 1.06, r * 0.16 + exRaise + wave - (p.mood === 'wave' ? r * 0.24 : 0), r * 0.18, 0, Math.PI * 2); c.fill(); c.stroke();
    }

    // Exercise headband or sleeping nightcap
    if (p.sleeping) {
      c.fillStyle = '#4F46E5'; c.beginPath(); c.moveTo(-r * 0.68, -r * 0.66); c.quadraticCurveTo(0, -r * 1.48, r * 0.9, -r * 0.9); c.lineTo(r * 0.68, -r * 0.66); c.closePath(); c.fill();
      c.fillStyle = '#FFFFFF'; c.beginPath(); c.roundRect(-r * 0.72, -r * 0.74, r * 1.44, r * 0.18, r * 0.09); c.fill();
      c.beginPath(); c.arc(r * 0.92, -r * 0.88, r * 0.12, 0, Math.PI * 2); c.fill();
    } else if (p.routine === 'exercise' && !p.isVisitor) {
      c.fillStyle = '#EF4444'; c.beginPath(); c.roundRect(-r * 0.84, -r * 0.64, r * 1.68, r * 0.16, r * 0.08); c.fill();
      c.fillStyle = '#FFFFFF'; c.fillRect(-r * 0.22, -r * 0.61, r * 0.44, r * 0.1);
    }

    c.restore();

    // Foreground daily routine props!
    if (!p.isVisitor && !p.sleeping) {
      const side = p.propSide != null ? p.propSide : (p.facing >= 0 ? 1 : -1);
      if (p.routine === 'chai_morning' || p.routine === 'chai_evening') {
        const lift = Math.sin(t * 1.4) > 0.65 ? (Math.sin(t * 1.4) - 0.65) * r * 0.85 : 0;
        const cx = p.cx + side * r * 1.15, cy = p.cy + r * 0.46 - lift;
        c.fillStyle = '#FFF8E7'; c.beginPath(); c.ellipse(cx, cy + r * 0.2, r * 0.34, r * 0.08, 0, 0, Math.PI * 2); c.fill();
        c.fillStyle = p.routine === 'chai_morning' ? '#C26A3E' : '#FDE68A';
        c.beginPath(); c.moveTo(cx - r * 0.22, cy - r * 0.18); c.lineTo(cx + r * 0.22, cy - r * 0.18);
        c.lineTo(cx + r * 0.16, cy + r * 0.19); c.lineTo(cx - r * 0.16, cy + r * 0.19); c.closePath(); c.fill();
        c.fillStyle = '#9C5221'; c.beginPath(); c.ellipse(cx, cy - r * 0.18, r * 0.2, r * 0.06, 0, 0, Math.PI * 2); c.fill();
        c.strokeStyle = 'rgba(255,255,255,0.68)'; c.lineWidth = 2.5; c.lineCap = 'round';
        for (let k = -1; k <= 1; k++) {
          const sy = cy - r * 0.28 - ((t * 0.9 + k * 0.33 + 1) % 1) * r * 0.48;
          const sx = cx + k * r * 0.09 + Math.sin(t * 3.5 + k) * r * 0.05;
          c.beginPath(); c.moveTo(sx, sy); c.lineTo(sx + Math.sin(t * 4) * r * 0.04, sy - r * 0.14); c.stroke();
        }
      } else if (p.routine === 'lunch') {
        const bx = p.cx + side * r * 1.12, by = p.cy + r * 0.68;
        c.fillStyle = '#EF4444';
        c.beginPath(); c.moveTo(bx - r * 0.38, by); c.lineTo(bx + r * 0.38, by);
        c.lineTo(bx + r * 0.28, by + r * 0.26); c.lineTo(bx - r * 0.28, by + r * 0.26); c.closePath(); c.fill();
        c.fillStyle = '#FFD166';
        for (let i = -2; i <= 2; i++) { c.beginPath(); c.arc(bx + i * r * 0.1, by - r * 0.04, r * 0.085, 0, Math.PI * 2); c.fill(); }
      } else if (p.routine === 'play') {
        const bx = p.cx + side * (r * 1.25 + Math.sin(t * 2.1) * r * 0.3);
        const by = p.cy + r * 0.72 - Math.abs(Math.sin(t * 4.2)) * r * 0.9;
        c.fillStyle = '#EF4444'; c.beginPath(); c.arc(bx, by, r * 0.24, 0, Math.PI * 2); c.fill();
        c.fillStyle = '#FDE047'; c.beginPath(); c.ellipse(bx, by, r * 0.24, r * 0.08, 0, 0, Math.PI * 2); c.fill();
      } else if (p.routine === 'exercise') {
        c.font = `${Math.round(r * 0.34)}px system-ui, sans-serif`; c.textAlign = 'center';
        c.fillText('⚡', p.cx - side * r * 0.95, p.cy - r * 0.65 + Math.sin(t * 6) * r * 0.06);
      }
    }
  }

  function drawMeetupBubble(c, x, y, emote, size, alpha) {
    if (alpha <= 0.02) return;
    c.save(); c.globalAlpha = Math.max(0, Math.min(1, alpha));
    c.fillStyle = 'rgba(255,253,245,0.96)';
    c.strokeStyle = 'rgba(255,212,59,0.92)'; c.lineWidth = 2.5;
    c.beginPath(); c.roundRect(x - size * 0.72, y - size * 0.54, size * 1.44, size * 1.08, size * 0.48); c.fill(); c.stroke();
    c.font = `${Math.round(size * 0.58)}px system-ui, sans-serif`; c.textAlign = 'center'; c.textBaseline = 'middle';
    c.fillText(emote, x, y + 2);
    c.restore();
  }

  return { isBird, isFish, getPalette, drawWorld, drawCreature, drawMeetupBubble };
})();
