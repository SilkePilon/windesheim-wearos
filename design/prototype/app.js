/* Windesheim Wear OS prototype – interaction layer.
   Emulates: page navigation, TransformingLazyColumn scaling, ScrollIndicator,
   shape-morphing press, pager, dynamic color, RemoteInput mock. */
(() => {
  const screen = document.getElementById('screen');
  const pages = [...screen.querySelectorAll('.page')];
  const stack = ['home'];
  const scrollInd = screen.querySelector('.scrollind');
  const thumb = document.getElementById('scrollThumb');

  const LESSONS = [
    { time: '08:30 – 10:30', room: 'T4.03', name: 'BC1 1.1a', teacher: 'R Hulsing', cls: 'ICTBC1c' },
    { time: '11:30 – 14:30', room: 'T4.03', name: 'BC1 1.2a', teacher: 'TG Huizinga', cls: 'ICTBC1c' },
    { time: '14:30 – 15:30', room: 'T3.06', name: 'BC1 SB-PL-Leerteam', teacher: 'MF Reuvers', cls: 'ICTBC1c1' },
    { time: '15:30 – 16:30', room: 'T4.03', name: 'BC1 1.2b', teacher: 'TG Huizinga', cls: 'ICTBC1c' },
  ];

  /* ---------- Navigation ---------- */
  function pageEl(name) { return pages.find(p => p.dataset.page === name); }
  function show(name, { back = false } = {}) {
    const cur = pageEl(stack[stack.length - 1]);
    const next = pageEl(name);
    if (!next || cur === next) return;
    cur.classList.remove('active');
    cur.classList.add(back ? 'back-out' : 'leaving');
    setTimeout(() => cur.classList.remove('leaving', 'back-out'), 450);
    next.classList.add('active');
    if (back) stack.pop(); else stack.push(name);
    updateNav();
    requestAnimationFrame(() => { transformList(next); updateScrollIndicator(next); });
    if (name === 'home') animateRing();
    if (name === 'phone') setTimeout(() => { if (stack.at(-1) === 'phone') { show('done'); setTimeout(() => goHome(), 1600); } }, 2200);
  }
  function goBack() { if (stack.length > 1) show(stack[stack.length - 2], { back: true }); }
  function goHome() { while (stack.length > 1) stack.pop(); pageEl('home').querySelector('[data-tlc]').scrollTop = 0; pages.forEach(p => p.classList.remove('active', 'leaving', 'back-out')); pageEl('home').classList.add('active'); updateNav(); animateRing(); }

  screen.addEventListener('click', e => {
    const t = e.target.closest('[data-open],[data-back],[data-toggle],[data-refresh],[data-validate]');
    if (!t) return;
    press(t);
    if (t.dataset.open) {
      if (t.dataset.open === 'detail') fillDetail(+t.dataset.idx || 0);
      setTimeout(() => show(t.dataset.open), 120);
    } else if ('back' in t.dataset) setTimeout(goBack, 100);
    else if ('toggle' in t.dataset) t.querySelector('.sw').classList.toggle('on');
    else if ('refresh' in t.dataset) { const c = document.getElementById('travelCountdown'); c.firstChild.textContent = String(10 + Math.floor(Math.random() * 5)); document.getElementById('updatedAt').textContent = 'Bijgewerkt ' + new Date().toLocaleTimeString('nl-NL', { hour: '2-digit', minute: '2-digit' }) + ' · automatisch elke minuut'; }
    else if ('validate' in t.dataset) { show('done'); setTimeout(goHome, 1800); }
  });
  function press(el) { el.classList.add('pressed'); setTimeout(() => el.classList.remove('pressed'), 220); }

  function fillDetail(i) {
    const l = LESSONS[i];
    document.getElementById('dTime').textContent = l.time;
    document.getElementById('dRoom').textContent = l.room;
    document.getElementById('dName').textContent = l.name;
    document.getElementById('dTeacher').textContent = l.teacher;
    document.getElementById('dClass').textContent = l.cls;
  }

  /* Swipe-right-to-dismiss (Wear OS back gesture) + keyboard */
  let sx = null;
  screen.addEventListener('pointerdown', e => { if (e.clientX - screen.getBoundingClientRect().left < 40) sx = e.clientX; });
  screen.addEventListener('pointerup', e => { if (sx !== null && e.clientX - sx > 70) goBack(); sx = null; });
  document.addEventListener('keydown', e => {
    if (e.key === 'ArrowLeft' || e.key === 'Escape') goBack();
    if (stack.at(-1) === 'keyInput' && /^[0-9a-f-]$/i.test(e.key)) typeKey(e.key);
    if (stack.at(-1) === 'keyInput' && e.key === 'Backspace') typeKey(null);
  }, true);

  /* ---------- TransformingLazyColumn emulation ----------
     Each item is scaled (a) by distance from the vertical centre, like the
     TransformingLazyColumn morphing, and (b) horizontally to the chord width of
     the round display at that height, so cards visibly "fit" the circle. */
  const R = 192, SIDE = 30;                       // screen radius, list side padding (px)
  function transformList(page) {
    const list = page.querySelector('[data-tlc]');
    if (!list) return;
    const r = list.getBoundingClientRect();
    const cy = r.top + r.height / 2;
    const fullW = r.width - SIDE * 2;
    list.querySelectorAll('.tlc-item').forEach(el => {
      const b = el.getBoundingClientRect();
      const c = b.top + b.height / 2;
      const dy = Math.min(R, Math.abs(c - cy));
      const d = dy / R;                                          // 0 centre .. 1 edge
      const edge = Math.max(0, (d - 0.5) / 0.5);
      const ease = edge * edge * (3 - 2 * edge);                 // smoothstep
      const sy = 1 - ease * 0.32;
      const chord = 2 * Math.sqrt(Math.max(0, R * R - dy * dy)) - 24;
      const sx = Math.min(sy, Math.max(0.55, chord / fullW));
      el.style.transform = `scale(${sx}, ${sy})`;
      el.style.opacity = String(1 - ease * 0.85);
    });
    /* EdgeButton (ScreenScaffold): fades/scales in as the list nears its end */
    const eb = page.querySelector('.edge-button');
    if (eb) {
      const remaining = list.scrollHeight - list.clientHeight - list.scrollTop;
      eb.classList.toggle('hidden', list.scrollHeight > list.clientHeight + 4 && remaining > 140);
    }
  }
  const TRACK = 200 * Math.PI * (Math.asin(54 / 200) * 2) / Math.PI; // approx arc length, fine for demo
  function updateScrollIndicator(page) {
    const list = page.querySelector('[data-tlc]');
    if (!list || list.scrollHeight <= list.clientHeight + 4) { scrollInd.classList.remove('visible'); return; }
    scrollInd.classList.add('visible');
    const ratio = list.clientHeight / list.scrollHeight;
    const pos = list.scrollTop / (list.scrollHeight - list.clientHeight);
    const len = thumb.getTotalLength();
    const seg = Math.max(14, len * ratio);
    thumb.style.strokeDasharray = `${seg} ${len}`;
    thumb.style.strokeDashoffset = String(-(len - seg) * pos);
    clearTimeout(scrollInd._t); scrollInd._t = setTimeout(() => scrollInd.classList.remove('visible'), 1400);
  }
  screen.querySelectorAll('[data-tlc]').forEach(list => {
    list.addEventListener('scroll', () => { const p = list.closest('.page'); transformList(p); updateScrollIndicator(p); }, { passive: true });
  });
  /* Crown: wheel anywhere on watch scrolls the active list */
  document.getElementById('watch').addEventListener('wheel', e => {
    const list = pageEl(stack.at(-1)).querySelector('[data-tlc]');
    if (list) { list.scrollTop += e.deltaY; e.preventDefault(); }
  }, { passive: false });

  /* ---------- Hero ring ---------- */
  function animateRing() {
    const ring = document.getElementById('ringFg');
    ring.style.strokeDashoffset = '163';
    requestAnimationFrame(() => requestAnimationFrame(() => { ring.style.strokeDashoffset = String(163 * (1 - 0.62)); }));
  }

  /* ---------- RemoteInput mock ---------- */
  const keyField = document.getElementById('keyField');
  let keyVal = '';
  function typeKey(ch) { keyVal = ch === null ? keyVal.slice(0, -1) : (keyVal + ch).slice(0, 36); keyField.innerHTML = keyVal + '<span class="caret"></span>'; }
  keyField.addEventListener('click', () => { // simulate voice / phone keyboard paste
    const full = '6015c61d-105f-48ca-aabc-d160903aa30e'; let i = keyVal.length;
    const iv = setInterval(() => { if (i >= full.length) return clearInterval(iv); typeKey(full[i++]); }, 25);
  });

  /* ---------- Clock ---------- */
  function tick() { const d = new Date(); document.getElementById('timeText').textContent = d.toLocaleTimeString('nl-NL', { hour: '2-digit', minute: '2-digit' }); }
  tick(); setInterval(tick, 10000);

  /* ---------- Dynamic color ---------- */
  const SEEDS = [ ['Ultraviolet', 265], ['Oceaan', 215], ['Mint', 160], ['Zonsondergang', 40], ['Framboos', 350], ['Lavendel', 300], ['Olijf', 120] ];
  const sw = document.getElementById('swatches'); const hue = document.getElementById('hue');
  SEEDS.forEach(([n, h]) => { const b = document.createElement('button'); b.title = n; b.style.background = `oklch(0.8 0.12 ${h})`; b.dataset.h = h; b.addEventListener('click', () => setHue(h)); sw.appendChild(b); });
  function setHue(h) { document.documentElement.style.setProperty('--h', h); hue.value = h; [...sw.children].forEach(b => b.classList.toggle('on', +b.dataset.h === +h)); }
  hue.addEventListener('input', () => setHue(+hue.value)); setHue(265);

  /* ---------- Screen nav in side panel ---------- */
  const NAMES = { home: 'Vandaag', detail: 'Les', travel: 'Reis', trainDetail: 'Trein', week: 'Week', settings: 'Instellingen', link: 'Koppelen', keyInput: 'Sleutel', phone: 'Telefoon', done: 'Klaar' };
  const nav = document.getElementById('nav');
  Object.entries(NAMES).forEach(([k, v]) => { const b = document.createElement('button'); b.textContent = v; b.dataset.p = k; b.addEventListener('click', () => { if (k === 'detail') fillDetail(1); if (k === 'home') goHome(); else show(k); }); nav.appendChild(b); });
  function updateNav() { [...nav.children].forEach(b => b.classList.toggle('on', b.dataset.p === stack.at(-1))); }

  updateNav(); animateRing(); transformList(pageEl('home')); updateScrollIndicator(pageEl('home'));
  window.addEventListener('resize', () => transformList(pageEl(stack.at(-1))));
})();
