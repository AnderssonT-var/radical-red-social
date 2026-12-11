// Biblioteca de ejercicios: 217 ejercicios con fotos (inicio/final), mapa muscular por músculo, filtros y selector para rutinas.
// Datos: Free Exercise DB (dominio público). Siluetas del mapa: react-native-body-highlighter (MIT).
import { $, $$, esc, api, state, ico, empty, toast, sheet, confirmBox, actions, forms, route, render, isStaff, chip } from './core.js';
import { mapBox, muscleName, repaintMaps, setBody, getBody } from './musclemap.js';

export const MUSCLE = { pecho: 'Pecho', espalda: 'Espalda', hombros: 'Hombros', biceps: 'Bíceps', triceps: 'Tríceps', antebrazos: 'Antebrazos', abdomen: 'Abdomen', gluteos: 'Glúteos', cuadriceps: 'Cuádriceps', isquios: 'Isquiotibiales', pantorrillas: 'Pantorrillas', cardio: 'Cardio', cuerpo: 'Cuerpo completo', estiramiento: 'Estiramiento' };
const LEVEL = { principiante: 'Principiante', intermedio: 'Intermedio', avanzado: 'Avanzado' };
const norm = (s) => String(s || '').toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '').trim();
let EX = null, BYID = {}, BYNAME = {};
export async function loadEx(force) {
  if (EX && !force) return EX;
  const d = await api('exercises'); EX = d.items; BYID = {}; BYNAME = {};
  for (const e of EX) { BYID[e.id] = e; BYNAME[norm(e.name)] = e; }
  return EX;
}
export const exById = (id) => BYID[id] || null;
export const exByName = (n) => BYNAME[norm(n)] || null;
export const exFor = (row) => (row.exercise_id && BYID[row.exercise_id]) || BYNAME[norm(row.name)] || null;
const photo = (ex, n) => `/ejercicios/${ex.img}-${n}.webp`;
/** miniatura (foto de inicio, o el grupo muscular si el ejercicio no tiene foto) */
export const figBox = (ex, cls = '') => `<div class="fig ${cls}">${ex.images ? `<img src="${photo(ex, 0)}" alt="" loading="lazy" decoding="async">` : `<span class="fig-nophoto">${esc(MUSCLE[ex.muscle] || '')}</span>`}</div>`;
const canEdit = () => isStaff() || state.user?.role === 'coach';
const sub = (e) => [MUSCLE[e.muscle] || e.muscle, e.equipment].filter(Boolean).join(' · ');

// ---------------------------------------------------------------- filtros
let F = { q: '', g: '', eq: '', lv: '', mu: '', map: false, mine: false };
const match = (e, f = F) => (!f.g || e.muscle === f.g) && (!f.eq || e.equipment === f.eq) && (!f.lv || e.level === f.lv) && (!f.mu || e.primary.includes(f.mu)) && (!f.mine || e.custom)
  && (!f.q || norm([e.name, MUSCLE[e.muscle], e.equipment, ...e.primary.map(muscleName)].join(' ')).includes(norm(f.q)));
const hasFilters = () => F.g || F.eq || F.lv || F.mu || F.mine || F.q;

route('/ejercicios', async (el) => {
  await loadEx();
  el.innerHTML = `<div class="page-head"><button class="icon-btn" data-act="back" aria-label="Volver">${ico('back', 24)}</button><h2>Ejercicios</h2>${canEdit() ? `<button class="btn sm" data-act="exNew">${ico('plus', 14)} Nuevo</button>` : ''}</div>
    <p class="muted" style="margin:-6px 0 10px">${EX.length} ejercicios con fotos: mira cómo se hace y qué músculo trabaja.</p>
    <input class="search-in" id="ex-q" placeholder="Buscar por nombre, músculo o equipo…" value="${esc(F.q)}" autocomplete="off">
    <div id="ex-body"></div>`;
  $('#ex-q').addEventListener('input', (e) => { F.q = e.target.value; body(); });
  body();
}, { name: 'exercises' });

function body() {
  const eqs = [...new Set(EX.map((e) => e.equipment).filter(Boolean))].sort((a, b) => a.localeCompare(b, 'es'));
  const gc = {}; for (const e of EX) if (match(e, { ...F, g: '' })) gc[e.muscle] = (gc[e.muscle] || 0) + 1;
  const allG = Object.values(gc).reduce((a, b) => a + b, 0);
  const L = EX.filter((e) => match(e));
  const mc = {}; for (const e of EX) if (match(e, { ...F, mu: '' })) for (const m of e.primary) mc[m] = (mc[m] || 0) + 1;
  $('#ex-body').innerHTML = `<div class="rt-filters"><button class="pill-f ${F.map ? 'on' : ''}" data-act="exMap">${ico('dumbbell', 14)} Por músculo</button>${[['', 'Todos', allG], ...Object.entries(MUSCLE).filter(([k]) => gc[k]).map(([k, n]) => [k, n, gc[k]])].map(([k, n, c]) => `<button class="pill-f ${F.g === k ? 'on' : ''}" data-act="exM" data-v="${k}">${n} <small>${c}</small></button>`).join('')}</div>
    ${F.map ? `<div class="mm-picker card pad"><div class="mm-pick-head"><b>Toca un músculo</b></div>${mapBox({ selected: F.mu, interactive: true, height: 250 })}<p class="mm-caption muted center" id="mm-cap">${F.mu ? `<b>${esc(muscleName(F.mu))}</b> · ${mc[F.mu] || 0} ejercicios` : 'Elige un músculo para ver sus ejercicios'}</p></div>` : ''}
    <div class="ex-filters"><select id="ex-eq" aria-label="Equipo"><option value="">Todo el equipo</option>${eqs.map((x) => `<option value="${esc(x)}" ${F.eq === x ? 'selected' : ''}>${esc(x)}</option>`).join('')}</select>
      <div class="seg">${[['', 'Todos'], ...Object.entries(LEVEL)].map(([k, n]) => `<button class="${F.lv === k ? 'on' : ''}" data-act="exL" data-v="${k}">${n}</button>`).join('')}</div></div>
    <div class="ex-chips">${F.mu ? `<button class="chip-x" data-act="exMu" data-v="${esc(F.mu)}">${esc(muscleName(F.mu))} ✕</button>` : ''}${canEdit() ? `<button class="pill-f ${F.mine ? 'on' : ''}" data-act="exMine">Solo del gimnasio</button>` : ''}${hasFilters() ? `<button class="link-btn" data-act="exClear">Limpiar filtros</button>` : ''}<span class="muted sm grow right">${L.length} ejercicio${L.length === 1 ? '' : 's'}</span></div>
    <div class="ex-grid">${L.length ? L.map((e) => `<button class="ex-card" data-act="exOpen" data-id="${e.id}">${figBox(e)}<b>${esc(e.name)}</b><small>${esc(sub(e))}</small></button>`).join('') : empty('dumbbell', 'Sin resultados', 'Prueba con otro nombre o limpia los filtros')}</div>`;
  $('#ex-eq').addEventListener('change', (e) => { F.eq = e.target.value; body(); });
}
actions.exM = (el) => { F.g = el.dataset.v; body(); };
actions.exL = (el) => { F.lv = el.dataset.v; body(); };
actions.exMap = () => { F.map = !F.map; if (!F.map) F.mu = ''; body(); };
actions.exMu = (el) => { F.mu = F.mu === el.dataset.v ? '' : el.dataset.v; F.map = true; body(); };
actions.exMine = () => { F.mine = !F.mine; body(); };
actions.exClear = () => { F = { q: '', g: '', eq: '', lv: '', mu: '', map: F.map, mine: false }; const q = $('#ex-q'); if (q) q.value = ''; body(); };
actions.mmBody = (el) => { setBody(el.dataset.v); repaintMaps(); };

// ---------------------------------------------------------------- detalle (fotos animadas + mapa)
export async function openExercise(id) {
  await loadEx(); const ex = BYID[id]; if (!ex) return;
  const two = ex.images > 1;
  const pri = ex.primary.length ? ex.primary : [], sec = ex.secondary.filter((m) => !pri.includes(m));
  sheet(`${ex.images ? `<div class="ex-frames ${two ? 'flip' : ''}" id="ex-frames"><img src="${photo(ex, 0)}" alt="Inicio: ${esc(ex.name)}">${two ? `<img class="b" src="${photo(ex, 1)}" alt="Final: ${esc(ex.name)}">` : ''}</div>${two ? `<div class="seg ex-pose"><button class="on" data-act="exPose" data-v="auto">Animación</button><button data-act="exPose" data-v="a">Inicio</button><button data-act="exPose" data-v="b">Final</button></div>` : ''}` : ''}
    <div class="rt-meta" style="margin:10px 0 6px">${chip(MUSCLE[ex.muscle] || ex.muscle, 'orange sm')}${ex.equipment ? chip(ex.equipment, 'sm') : ''}${chip(LEVEL[ex.level] || ex.level, 'sm')}${ex.type ? chip(ex.type, 'sm') : ''}${ex.custom ? chip('Del gimnasio', 'sm') : ''}</div>
    ${pri.length || sec.length ? `<div class="ex-map">${mapBox({ primary: pri, secondary: sec, height: 210 })}<p class="muted sm center"><span class="dot-o"></span> Principal: <b>${esc(pri.map(muscleName).join(', ') || '—')}</b>${sec.length ? ` · <span class="dot-o soft"></span> Apoyo: ${esc(sec.map(muscleName).join(', '))}` : ''}</p></div>` : ''}
    ${ex.hint ? `<p class="muted sm" style="margin:8px 0 0">Sugerido: ${esc(ex.hint)}</p>` : ''}
    ${ex.steps.length ? `<h4 class="blk-h flat">Cómo se hace</h4><ol class="ex-steps">${ex.steps.map((t) => `<li>${esc(t)}</li>`).join('')}</ol>` : ''}
    ${ex.tip ? `<div class="coach-note">💡 ${esc(ex.tip)}</div>` : ''}
    ${canEdit() && (isStaff() || ex.custom) ? `<button class="btn ghost block danger-t" style="margin-top:10px" data-act="exDel" data-id="${ex.id}">Quitar de la biblioteca</button>` : ''}`, { title: ex.name, full: true });
}
actions.exOpen = (el) => openExercise(+el.dataset.id);
actions.exPose = (el) => {
  const f = $('#ex-frames'); if (!f) return; const v = el.dataset.v;
  f.classList.toggle('flip', v === 'auto'); f.classList.toggle('show-b', v === 'b');
  $$('.ex-pose button').forEach((b) => b.classList.toggle('on', b === el));
};
actions.exDel = async (el) => {
  if (!(await confirmBox('¿Quitar este ejercicio de la biblioteca? Las rutinas que ya lo usan conservarán el nombre.', 'Quitar', true))) return;
  await api('exercises/' + el.dataset.id, { method: 'DELETE' }); $$('.sheet-wrap').forEach((w) => w.remove()); document.body.classList.remove('noscroll'); toast('Ejercicio quitado'); await loadEx(true); render();
};

// ---------------------------------------------------------------- crear ejercicio propio del gimnasio
actions.exNew = async () => {
  await loadEx();
  sheet(`<form class="form" data-form="exNew"><label>Nombre<input name="name" maxlength="70" required placeholder="Ej.: Press Arnold"></label>
    <div class="grid2"><label>Grupo muscular<select name="muscle">${Object.entries(MUSCLE).map(([k, n]) => `<option value="${k}">${n}</option>`).join('')}</select></label>
    <label>Nivel<select name="level">${Object.entries(LEVEL).map(([k, n]) => `<option value="${k}">${n}</option>`).join('')}</select></label></div>
    <label>Equipo<input name="equipment" maxlength="40" placeholder="Mancuernas, barra, máquina…"></label>
    <label>Pasos (uno por línea)<textarea name="steps" rows="4" maxlength="1200" placeholder="Posición inicial…&#10;Movimiento…&#10;Cómo terminar…"></textarea></label>
    <label>Consejo (opcional)<input name="tip" maxlength="200"></label>
    <button class="btn block lg" type="submit">Agregar a la biblioteca</button></form>`, { title: 'Nuevo ejercicio', full: true });
};
forms.exNew = async (f) => {
  await api('exercises', { method: 'POST', body: { name: f.name.value, muscle: f.muscle.value, level: f.level.value, equipment: f.equipment.value, steps: f.steps.value, tip: f.tip.value } });
  $$('.sheet-wrap').forEach((w) => w.remove()); document.body.classList.remove('noscroll'); toast('Ejercicio agregado', 'ok'); await loadEx(true); render();
};

// ---------------------------------------------------------------- selector para el editor de rutinas
export async function pickExercise(onPick) {
  await loadEx(); let q = '', m = '';
  const s = sheet(`<input class="search-in" id="pk-q" placeholder="Buscar ejercicio…" autocomplete="off"><div class="rt-filters" id="pk-m"></div><div id="pk-list" class="pk-list"></div>`, { title: 'Biblioteca de ejercicios', full: true });
  const draw = () => {
    $('#pk-m', s.el).innerHTML = [['', 'Todos'], ...Object.entries(MUSCLE)].map(([k, n]) => `<button type="button" class="pill-f ${m === k ? 'on' : ''}" data-m="${k}">${n}</button>`).join('');
    const L = EX.filter((e) => (!m || e.muscle === m) && (!q || norm([e.name, e.equipment, ...e.primary.map(muscleName)].join(' ')).includes(norm(q)))).slice(0, 80);
    $('#pk-list', s.el).innerHTML = L.length ? L.map((e) => `<button type="button" class="pk-row" data-id="${e.id}">${figBox(e, 'sm')}<div class="grow"><b>${esc(e.name)}</b><small class="muted block">${esc(sub(e))}</small></div></button>`).join('') : '<p class="muted center pad">Sin resultados</p>';
  };
  draw();
  $('#pk-q', s.el).addEventListener('input', (e) => { q = e.target.value; draw(); });
  s.el.addEventListener('click', (e) => {
    const mb = e.target.closest('[data-m]'); if (mb) { m = mb.dataset.m; draw(); return; }
    const r = e.target.closest('[data-id]'); if (r) { s.close(); onPick(BYID[+r.dataset.id]); }
  });
}
