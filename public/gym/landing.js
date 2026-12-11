// Página del gimnasio: menú, animaciones al scroll, gráfico de horarios, estado "abierto ahora", precios sincronizados y galería.
(() => {
  'use strict';
  const $ = (s, r = document) => r.querySelector(s); const $$ = (s, r = document) => [...r.querySelectorAll(s)];
  const calm = matchMedia('(prefers-reduced-motion: reduce)').matches; const fine = matchMedia('(hover: hover) and (pointer: fine)').matches;

  // Enlaces antiguos de la app (notificaciones, accesos directos): llevan "#/..." → a la app
  if (/^#\/./.test(location.hash)) { location.replace('/app' + location.hash); return; }
  document.documentElement.classList.add('js');

  // Menú móvil
  const burger = $('#burger'), drawer = $('#drawer');
  const setMenu = (open) => { burger.setAttribute('aria-expanded', String(open)); drawer.hidden = !open; };
  burger.addEventListener('click', () => setMenu(burger.getAttribute('aria-expanded') !== 'true'));
  drawer.addEventListener('click', (e) => { if (e.target.closest('a')) setMenu(false); });
  addEventListener('keydown', (e) => { if (e.key === 'Escape') setMenu(false); });

  // Títulos: cada palabra sube desde una máscara
  $$('h2.t').forEach((h) => {
    let i = 0; const parts = h.textContent.trim().split(/\s+/);
    h.setAttribute('aria-label', parts.join(' '));
    h.innerHTML = parts.map((w) => `<span class="wd" aria-hidden="true"><span style="--i:${i++}">${w}</span></span>`).join(' ');
  });

  // Manifiesto: las palabras se encienden según el scroll
  const man = $('#manifesto'); let words = [];
  if (man) { man.innerHTML = man.textContent.trim().split(/\s+/).map((w) => `<span class="w">${w}</span>`).join(' '); words = $$('.w', man); }
  // Scroll: barra de progreso, menú activo, palabras del manifiesto.
  // Primero se leen todas las medidas y después se escribe, para no forzar recálculos de diseño en cada fotograma.
  const nav = $('#nav'), bar = $('#bar'); const links = $$('.pill a'); const secs = links.map((a) => $(a.getAttribute('href')));
  let ticking = false, lastN = -1, solid = null, lastCur = -2;
  function frame() {
    ticking = false; const y = scrollY, vh = innerHeight; const max = document.documentElement.scrollHeight - vh;
    // lecturas
    let cur = -1; secs.forEach((s, i) => { if (s && s.getBoundingClientRect().top < vh * 0.4) cur = i; });
    let n = lastN; if (words.length) { const r = man.getBoundingClientRect(); const p = Math.min(1, Math.max(0, (vh * 0.85 - r.top) / (r.height + vh * 0.35))); n = Math.round(p * words.length * 1.08); }
    // escrituras
    const isSolid = y > 24; if (isSolid !== solid) { solid = isSolid; nav.classList.toggle('solid', isSolid); }
    bar.style.transform = `scaleX(${max > 0 ? Math.min(1, y / max) : 0})`;
    if (cur !== lastCur) { lastCur = cur; links.forEach((l, i) => l.classList.toggle('on', i === cur)); }
    if (n !== lastN) { lastN = n; words.forEach((w, i) => w.classList.toggle('on', i < n)); }
  }
  const tick = () => { if (!ticking) { ticking = true; requestAnimationFrame(frame); } };
  addEventListener('scroll', tick, { passive: true }); addEventListener('resize', tick); frame();

  // Aparecer al entrar en pantalla + contadores
  const countUp = (el) => {
    const to = +el.dataset.count; if (calm) { el.textContent = to; return; } const t0 = performance.now(), dur = 1400;
    const step = (t) => { const k = Math.min(1, (t - t0) / dur); el.textContent = Math.round(to * (1 - Math.pow(1 - k, 4))); if (k < 1) requestAnimationFrame(step); }; el.textContent = '0'; requestAnimationFrame(step);
  };
  const items = $$('.rv, h2.t');
  if ('IntersectionObserver' in window) {
    const io = new IntersectionObserver((es) => es.forEach((e) => { if (e.isIntersecting) { e.target.classList.add('in'); $$('[data-count]', e.target).forEach(countUp); io.unobserve(e.target); } }), { threshold: 0.15, rootMargin: '0px 0px -6% 0px' });
    items.forEach((el) => io.observe(el));
  } else items.forEach((el) => el.classList.add('in'));

  // Horario de Guayaquil
  const SCHEDULE = { 0: null, 1: [5, 22], 2: [5, 22], 3: [5, 22], 4: [5, 22], 5: [5, 22], 6: [8, 13] };
  const DAYS = ['domingo', 'lunes', 'martes', 'miércoles', 'jueves', 'viernes', 'sábado'];
  const TAB = { wk: [1, 2, 3, 4, 5], sa: [6], su: [0] };
  function nowEC() {
    const p = new Intl.DateTimeFormat('en-US', { timeZone: 'America/Guayaquil', weekday: 'short', hour: 'numeric', minute: 'numeric', hour12: false }).formatToParts(new Date());
    const g = (t) => p.find((x) => x.type === t).value; const wd = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'].indexOf(g('weekday'));
    return { day: wd, mins: (+g('hour') % 24) * 60 + +g('minute') };
  }
  const hh = (h) => `${h}:00`; let tab = null;
  const tabOf = (day) => (day === 0 ? 'su' : day === 6 ? 'sa' : 'wk');

  // Gráfico de horas abiertas (4:00 a 23:00) del día elegido; la hora actual se marca en blanco con borde naranja
  function drawChart() {
    const { day, mins } = nowEC(); const sample = TAB[tab][0]; const s = SCHEDULE[sample]; const isToday = TAB[tab].includes(day); const nowH = Math.floor(mins / 60);
    const box = $('#chart'); const hours = []; for (let h = 4; h <= 23; h++) hours.push(h); box.style.gridTemplateColumns = `repeat(${hours.length}, 1fr)`;
    box.innerHTML = hours.map((h, k) => { const open = !!s && h >= s[0] && h < s[1]; const now = open && isToday && h === nowH; return `<div class="h ${open ? 'open' : 'closed'} ${now ? 'now' : ''}"><i style="--k:${k}"></i><small>${h}</small></div>`; }).join('');
    box.style.marginBottom = '34px';
  }
  function setTab(t) { tab = t; $$('.tabs button').forEach((b) => b.setAttribute('aria-selected', String(b.dataset.tab === t))); drawChart(); }
  $('.tabs').addEventListener('click', (e) => { const b = e.target.closest('button'); if (b) setTab(b.dataset.tab); });

  function paint() {
    const { day, mins } = nowEC(); const today = SCHEDULE[day]; const open = !!today && mins >= today[0] * 60 && mins < today[1] * 60;
    $$('.hrow').forEach((r) => r.classList.toggle('today', r.dataset.days.split(',').map(Number).includes(day)));
    let msg, hero;
    if (open) { const left = today[1] * 60 - mins; msg = `<b>Abierto ahora</b> · cerramos a las ${hh(today[1])}${left <= 60 ? ` (en ${left} min)` : ''}.`; hero = `Abierto ahora · hasta las ${hh(today[1])}`; }
    else {
      let d = day, next = null;
      for (let i = 0; i < 8 && !next; i++) { const s = SCHEDULE[d]; if (s && (i > 0 || mins < s[0] * 60)) next = { d, h: s[0], i }; else d = (d + 1) % 7; }
      const when = next.i === 0 ? 'hoy' : next.i === 1 ? 'mañana' : `el ${DAYS[next.d]}`;
      msg = `<b>Cerrado ahora</b> · abrimos ${when} a las ${hh(next.h)}.`; hero = `Cerrado · abrimos ${when} ${hh(next.h)}`;
    }
    $('#status').innerHTML = msg; $('#live-text').textContent = hero; $('#live-dot').className = 'dot ' + (open ? 'on' : 'off');
    // Solo se redibuja el gráfico cuando cambia la hora, para no repetir su animación cada minuto
    const key = `${day}-${Math.floor(mins / 60)}`; if (tab && key !== paint.key) { paint.key = key; drawChart(); }
  }
  tab = tabOf(nowEC().day); setTab(tab); paint(); setInterval(paint, 60000);

  // Precios: se toman del panel de pagos (si el dueño los cambia, la página se actualiza sola)
  fetch('/api/public/plans', { headers: { Accept: 'application/json' } }).then((r) => (r.ok ? r.json() : null)).then((d) => {
    if (!d) return; const fmt = (c) => `${d.symbol}${(c / 100) % 1 ? (c / 100).toFixed(2) : c / 100}`;
    if (d.monthly != null) $$('[data-price=monthly]').forEach((e) => (e.textContent = fmt(d.monthly)));
    if (d.daily != null) $$('[data-price=daily]').forEach((e) => (e.textContent = fmt(d.daily)));
  }).catch(() => {});

  // Reels: se reproducen solos (en silencio) mientras se ven; un toque los pausa. Con ahorro de datos o movimiento reducido, solo si la persona los toca.
  const reels = $$('.reel'); const save = !!(navigator.connection && navigator.connection.saveData);
  const setPlay = (r, on) => { const v = $('video', r); if (on) { r.classList.add('playing'); const p = v.play(); if (p && p.catch) p.catch(() => r.classList.remove('playing')); } else { v.pause(); r.classList.remove('playing'); } };
  reels.forEach((r) => {
    const v = $('video', r), bar = $('.rbar b', r);
    v.addEventListener('timeupdate', () => { if (v.duration) bar.style.transform = `scaleX(${(v.currentTime / v.duration).toFixed(3)})`; });
    r.addEventListener('click', (e) => { if (e.target.closest('.rtag')) return; r.dataset.manual = '1'; setPlay(r, v.paused); });
  });
  if ('IntersectionObserver' in window) {
    const vo = new IntersectionObserver((es) => es.forEach((e) => {
      const r = e.target; if (calm || save) { if (!e.isIntersecting) setPlay(r, false); return; }
      if (e.isIntersecting && r.dataset.manual !== '0') { $('video', r).preload = 'auto'; setPlay(r, true); } else if (!e.isIntersecting) { setPlay(r, false); r.dataset.manual = ''; }
    }), { threshold: 0.6 });
    reels.forEach((r) => vo.observe(r));
  }
  document.addEventListener('visibilitychange', () => { if (document.hidden) reels.forEach((r) => setPlay(r, false)); });

  // Reseñas: se leen las publicadas y se envía una nueva (queda pendiente hasta que el club la apruebe)
  const stars = (n) => `${'★'.repeat(n)}<s>${'★'.repeat(5 - n)}</s>`;
  const esc = (t) => String(t).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  // Carrusel de reseñas: deslizable, con flechas, puntos y avance automático (se detiene al tocar o pasar el mouse)
  let carTimer = null;
  function initCarousel(box, n) {
    clearInterval(carTimer); box.classList.add('car'); const nav = $('#rnav'), dots = $('#rdots'), cards = $$('.rcard', box);
    nav.hidden = n < 2; if (n < 2) return;
    dots.innerHTML = cards.map((_, i) => `<button type="button" aria-label="Ir a la reseña ${i + 1}" data-i="${i}"></button>`).join('');
    const idx = () => Math.round(box.scrollLeft / box.clientWidth);
    const mark = () => { const k = idx(); $$('button', dots).forEach((b, i) => { b.classList.toggle('on', i === k); b.setAttribute('aria-current', String(i === k)); }); };
    const go = (i) => { const k = (i + n) % n; box.scrollTo({ left: k * box.clientWidth, behavior: calm ? 'auto' : 'smooth' }); };
    let raf = 0; box.addEventListener('scroll', () => { cancelAnimationFrame(raf); raf = requestAnimationFrame(mark); }, { passive: true });
    $('#rprev').onclick = () => { go(idx() - 1); pause(); }; $('#rnext').onclick = () => { go(idx() + 1); pause(); };
    dots.onclick = (e) => { const b = e.target.closest('button'); if (b) { go(+b.dataset.i); pause(); } };
    box.onkeydown = (e) => { if (e.key === 'ArrowRight') { go(idx() + 1); pause(); } if (e.key === 'ArrowLeft') { go(idx() - 1); pause(); } }; box.tabIndex = 0;
    let hold = false, until = 0; const pause = () => { until = Date.now() + 12000; };
    const wrap = $('#rcar'); ['pointerenter', 'focusin'].forEach((ev) => wrap.addEventListener(ev, () => { hold = true; })); ['pointerleave', 'focusout'].forEach((ev) => wrap.addEventListener(ev, () => { hold = false; })); ['touchstart', 'pointerdown', 'wheel'].forEach((ev) => box.addEventListener(ev, pause, { passive: true }));
    if (!calm) carTimer = setInterval(() => { if (!hold && !document.hidden && Date.now() > until) go(idx() + 1); }, 5500);
    mark(); window.addEventListener('resize', () => go(idx()), { passive: true });
  }
  function loadReviews() {
    fetch('/api/public/reviews', { headers: { Accept: 'application/json' } }).then((r) => (r.ok ? r.json() : null)).then((d) => {
      if (!d || !d.count) return;
      $('#rsum').hidden = false; $('#ravg').textContent = String(d.avg).replace('.', ','); $('#rstars').innerHTML = stars(Math.round(d.avg)); $('#rcount').textContent = `${d.count} ${d.count === 1 ? 'reseña' : 'reseñas'}`;
      const box = $('#rcards'); box.innerHTML = d.reviews.map((r) => `<article class="rcard" role="group" aria-roledescription="reseña"><span class="rstars" aria-label="${r.stars} de 5 estrellas">${stars(r.stars)}</span><p>${esc(r.body)}</p><footer><i>${esc(r.name.trim().charAt(0).toUpperCase())}</i>${esc(r.name)}<small>${esc(new Date(r.created_at.replace(' ', 'T') + 'Z').toLocaleDateString('es', { month: 'short', year: 'numeric' }))}</small></footer></article>`).join('');
      initCarousel(box, d.reviews.length);
    }).catch(() => {});
  }
  loadReviews();
  let pick = 0; const sp = $('#sp'), rmsg = $('#rmsg');
  const paintStars = (n, hover) => $$('button', sp).forEach((b) => { b.classList.toggle('on', +b.dataset.v <= (hover || n)); b.setAttribute('aria-checked', String(+b.dataset.v === n)); });
  sp.addEventListener('click', (e) => { const b = e.target.closest('button'); if (b) { pick = +b.dataset.v; paintStars(pick); } });
  sp.addEventListener('mouseover', (e) => { const b = e.target.closest('button'); if (b) paintStars(pick, +b.dataset.v); }); sp.addEventListener('mouseleave', () => paintStars(pick));
  const say = (t, k) => { rmsg.textContent = t; rmsg.className = 'rf-msg ' + (k || ''); };
  $('#rform').addEventListener('submit', async (e) => {
    e.preventDefault(); const f = e.target; const name = f.name.value.trim(), body = f.body.value.trim();
    if (!pick) return say('Elige cuántas estrellas das.', 'err'); if (name.length < 2) return say('Escribe tu nombre.', 'err'); if (body.length < 5) return say('Escribe un comentario un poco más largo.', 'err');
    const btn = $('#rsend'); btn.disabled = true; say('Enviando…');
    try {
      const r = await fetch('/api/public/reviews', { method: 'POST', headers: { 'Content-Type': 'application/json', Accept: 'application/json' }, body: JSON.stringify({ name, body, stars: pick, web: f.web.value }) });
      const d = await r.json().catch(() => ({}));
      if (!r.ok) throw new Error(d.error || 'No se pudo enviar. Intenta de nuevo.');
      f.reset(); pick = 0; paintStars(0); say('¡Gracias! Tu reseña se publicará en cuanto la revisemos.', 'ok');
    } catch (err) { say(err.message || 'No se pudo enviar. Intenta de nuevo.', 'err'); }
    btn.disabled = false;
  });

  // Botón flotante: panel para escribir por WhatsApp sin salir de la página
  const fab = $('#fab'), chat = $('#chat'), fw = $('#fabwrap'); const WA = '593969035001';
  const setChat = (open) => { chat.hidden = !open; fab.setAttribute('aria-expanded', String(open)); fab.setAttribute('aria-label', open ? 'Cerrar chat' : 'Abrir chat de WhatsApp'); if (open) setTimeout(() => $('#c-msg').focus({ preventScroll: true }), 50); };
  fab.addEventListener('click', () => setChat(chat.hidden)); $('#chat-x').addEventListener('click', () => { setChat(false); fab.focus(); });
  addEventListener('keydown', (e) => { if (e.key === 'Escape' && !chat.hidden) { setChat(false); fab.focus(); } });
  document.addEventListener('pointerdown', (e) => { if (!chat.hidden && !fw.contains(e.target)) setChat(false); });
  $('#chat-rv').addEventListener('click', () => setChat(false));
  $('#topics').addEventListener('click', (e) => { const b = e.target.closest('button'); if (!b) return; $$('#topics button').forEach((x) => x.classList.toggle('on', x === b)); const m = $('#c-msg'); if (!m.value.trim() || m.dataset.auto === '1') { m.value = b.dataset.t + '.'; m.dataset.auto = '1'; } });
  $('#c-msg').addEventListener('input', (e) => { e.target.dataset.auto = '0'; });
  $('#cform').addEventListener('submit', (e) => {
    e.preventDefault(); const n = $('#c-name').value.trim(), m = $('#c-msg').value.trim() || 'Quiero información.';
    const txt = `Hola RADICAL CLUB, ${n ? 'soy ' + n + '. ' : ''}${m}`; window.open(`https://wa.me/${WA}?text=${encodeURIComponent(txt)}`, '_blank', 'noopener');
  });
  const stTxt = () => { const t = $('#live-text').textContent; $('#chat-st').textContent = /^Abierto/.test(t) ? 'Abierto ahora' : 'Cerrado ahora'; };
  stTxt(); setInterval(stTxt, 60000);

  $('#yr').textContent = new Date().getFullYear();
})();
