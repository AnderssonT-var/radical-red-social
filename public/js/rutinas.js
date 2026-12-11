// Rutinas sugeridas: qué entrenar, con días, ejercicios, series y repeticiones
import { $, $$, esc, api, state, ico, avatar, empty, toast, sheet, menuSheet, confirmBox, actions, forms, route, render, isStaff, chip } from './core.js';
import { openWorkout } from './compose.js';
import { loadEx, exFor, figBox, openExercise, pickExercise } from './ejercicios.js';

const GOALS = { fuerza: 'Fuerza', hipertrofia: 'Hipertrofia', grasa: 'Pérdida de grasa', resistencia: 'Resistencia', general: 'General' };
const LEVELS = { principiante: 'Principiante', intermedio: 'Intermedio', avanzado: 'Avanzado' };
const canEdit = () => isStaff() || state.user?.role === 'coach';
const exRow = (e, i) => { const x = exFor(e); return `<div class="ex">${x ? `<button class="ex-th" data-act="exOpen" data-id="${x.id}" aria-label="Ver cómo se hace">${figBox(x, 'sm')}</button>` : `<span class="n">${i + 1}</span>`}<div class="g"><b>${esc(e.name)}</b>${e.rest ? `<small>Descanso ${esc(e.rest)}</small>` : ''}
  ${e.drop_sets ? `<span class="dropb">🔻 ${e.drop_sets} drop set${e.drop_sets > 1 ? 's' : ''}${e.drop_note ? ' · ' + esc(e.drop_note) : ''}</span>` : ''}
  ${e.notes ? `<small class="exn">💬 ${esc(e.notes)}</small>` : ''}${e.tip ? `<small class="exn tip">💡 ${esc(e.tip)}</small>` : ''}</div><div class="sr">${e.sets} × ${esc(e.reps)}<small>series × reps</small></div></div>`; };
let redraw = null; // función que repinta la pantalla actual (detalle o "Mi rutina")
let F = { goal: '', level: '', days: '' };

route('/rutinas', async (el) => {
  const q = new URLSearchParams(Object.entries(F).filter(([, v]) => v)).toString();
  const [d, ex] = await Promise.all([api('routines' + (q ? '?' + q : '') + (canEdit() ? (q ? '&' : '?') + 'all=1' : '')), api('home/extras')]);
  const fl = (key, opts, all) => `<div class="rt-filters">${[['', all], ...Object.entries(opts)].map(([k, n]) => `<button class="pill-f ${String(F[key]) === String(k) ? 'on' : ''}" data-act="rtF" data-k="${key}" data-v="${k}">${n}</button>`).join('')}</div>`;
  const t = ex.routine;
  el.innerHTML = `<div class="page-head"><h2>Rutinas</h2><a class="btn sm ghost" href="#/ejercicios">${ico('dumbbell', 14)} Ejercicios</a>${canEdit() ? `<button class="btn sm" data-act="rtNew">${ico('plus', 14)} Nueva</button>` : ''}</div>
    <p class="muted" style="margin:-6px 0 12px">¿No sabes qué entrenar? Elige una rutina, síguela y cada día te diremos qué toca: ejercicios, series y repeticiones.</p>
    ${t ? `<div class="today-card"><small class="k">Hoy te toca · ${esc(t.title)}</small><h3>${esc(t.day)}</h3><ul>${t.exercises.slice(0, 4).map((e) => `<li>${esc(e.name)} · ${e.sets} × ${esc(e.reps)}</li>`).join('')}${t.exercises.length > 4 ? `<li class="muted">y ${t.exercises.length - 4} más…</li>` : ''}</ul>
      <div class="row gap"><a class="btn sm" href="#/rutinas/${t.id}">Ver el día completo</a></div></div>` : ''}
    ${fl('goal', GOALS, 'Todas')}${fl('level', LEVELS, 'Todos los niveles')}${fl('days', { 2: '2 días', 3: '3 días', 4: '4 días', 5: '5 días', 6: '6 días' }, 'Cualquier frecuencia')}
    ${d.items.length ? d.items.map((x) => `<a class="card rt-card" href="#/rutinas/${x.id}"><div class="row between"><b class="t">${esc(x.title)}</b>${x.following ? chip('Siguiendo', 'orange sm') : ''}${x.active ? '' : chip('Oculta', 'red sm')}</div>
      <div class="rt-meta">${chip(GOALS[x.goal] || x.goal, 'orange sm')}${chip(LEVELS[x.level] || x.level, 'sm')}</div><p>${esc(x.description)}</p>
      <div class="rt-stats"><span>${ico('calendar', 14)} ${x.days_per_week} días/semana</span><span>${ico('clock', 14)} ~${x.duration_min} min</span><span>${ico('dumbbell', 14)} ${x.exercises} ejercicios</span></div></a>`).join('') : empty('dumbbell', 'No hay rutinas con esos filtros', 'Prueba con otro objetivo o nivel')}`;
}, { name: 'routines' });
actions.rtF = (el) => { F[el.dataset.k] = el.dataset.v; render(); };

// ---------------------------------------------------------------- detalle
let R = null, dayIdx = 0;
route('/rutinas/(\\d+)', async (el, id) => { await loadEx(); R = await api('routines/' + id); dayIdx = R.following ? R.next_day : 0; redraw = () => draw(); draw(el); }, { name: 'routine' });
function draw(el = $('#view')) {
  const d = R.days[dayIdx];
  el.innerHTML = `<div class="page-head"><button class="icon-btn" data-act="back" aria-label="Volver">${ico('back', 24)}</button><h2>${esc(R.title)}</h2>${R.can_edit || R.can_assign ? `<button class="icon-btn" data-act="rtMenu" aria-label="Más">${ico('more', 22)}</button>` : ''}</div>
    ${R.personal ? `<div class="rt-meta">${chip(R.assigned_by ? 'Asignada por ' + R.assigned_by.name : 'Rutina personal', 'orange sm')}</div>` : ''}${R.note ? `<div class="coach-note">💬 ${esc(R.note)}</div>` : ''}
    <div class="rt-meta">${chip(GOALS[R.goal] || R.goal, 'orange sm')}${chip(LEVELS[R.level] || R.level, 'sm')}${R.active ? '' : chip('Oculta', 'red sm')}</div>
    <p class="muted" style="line-height:1.5">${esc(R.description)}</p>
    <div class="rt-stats" style="margin-bottom:12px"><span>${ico('calendar', 14)} ${R.days_per_week} días/semana</span><span>${ico('clock', 14)} ~${R.duration_min} min</span>${R.equipment ? `<span>${ico('dumbbell', 14)} ${esc(R.equipment)}</span>` : ''}</div>
    <div class="rt-cta" style="margin-bottom:14px">${R.following ? `<button class="btn ghost block" data-act="rtUnfollow">${R.personal ? 'Quitar como mi rutina activa' : 'Dejar de seguir esta rutina'}</button>` : `<button class="btn block lg" data-act="rtFollow">${R.personal ? 'Usar como mi rutina' : 'Seguir esta rutina'}</button>`}${!R.personal || !R.can_edit ? `<button class="btn ghost block" style="margin-top:8px" data-act="rtCopy">Copiar como mi rutina y editarla</button>` : ''}</div>
    <div class="day-tabs">${R.days.map((x, i) => `<button class="${i === dayIdx ? 'on' : ''} ${R.following && i === R.next_day ? 'next' : ''}" data-act="rtDay" data-i="${i}">${esc(x.name.split('·')[0].trim())}${R.following && i === R.next_day ? ' · hoy' : ''}</button>`).join('')}</div>
    <h3 style="margin:2px 0 0">${esc(d.name)}</h3>${d.focus ? `<small class="muted">${esc(d.focus)}</small>` : ''}
    <div class="ex-list">${d.exercises.map(exRow).join('')}</div>
    <button class="btn block lg" data-act="rtLog">${ico('check', 18)} Registrar este entrenamiento</button>
    <p class="muted center sm" style="margin-top:8px">Se abre tu registro con estos ejercicios; solo agrega el peso que usaste.</p>`;
}
actions.rtDay = (el) => { dayIdx = +el.dataset.i; (redraw || draw)(); };
actions.rtFollow = async () => { await api(`routines/${R.id}/follow`, { method: 'POST' }); R.following = true; R.next_day = 0; dayIdx = 0; toast('¡Rutina activada! Te mostraremos qué toca cada día', 'ok'); (redraw || draw)(); };
actions.rtUnfollow = async () => { await api(`routines/${R.id}/follow`, { method: 'DELETE' }); R.following = false; toast('Dejaste de seguir la rutina'); (redraw || draw)(); };
actions.rtCopy = async () => { const r = await api(`routines/${R.id}/copy`, { method: 'POST' }); toast('Copia creada: ya puedes editarla', 'ok'); location.hash = '#/rutinas/' + r.id; };
actions.rtLog = () => { const d = R.days[dayIdx]; openWorkout({ title: `${R.title} · ${d.name}`.slice(0, 60), sets: d.exercises.map((e) => ({ exercise: e.name, sets: e.sets, reps: parseInt(e.reps, 10) || 10 })), routine: R.following && dayIdx === R.next_day ? R.id : null }); };
actions.rtMenu = () => menuSheet([...(R.can_edit ? [{ label: 'Editar rutina', icon: 'edit', run: () => editor(JSON.parse(JSON.stringify(R))) }] : []), ...(R.can_edit && !R.personal ? [{ label: R.active ? 'Ocultar' : 'Mostrar', icon: R.active ? 'lock' : 'check', run: () => actions.rtToggle() }] : []),
  ...(R.can_assign && !R.personal ? [{ label: 'Asignar a un miembro', icon: 'users', run: () => assignPicker(R.id) }] : []), ...(R.can_edit ? [{ label: 'Eliminar', icon: 'trash', danger: true, run: () => actions.rtDel() }] : [])]);
const closeAll = () => { $$('.sheet-wrap').forEach((w) => w.remove()); document.body.classList.remove('noscroll'); };
actions.rtToggle = async () => { await api('routines/' + R.id, { method: 'PUT', body: { ...R, active: R.active ? '0' : '1' } }); toast(R.active ? 'Rutina oculta' : 'Rutina visible', 'ok'); R = await api('routines/' + R.id); draw(); };
actions.rtDel = async () => { if (!(await confirmBox('¿Eliminar esta rutina? Quienes la siguen dejarán de verla.', 'Eliminar', true))) return; await api('routines/' + R.id, { method: 'DELETE' }); toast('Rutina eliminada'); location.hash = R.personal ? '#/mi-rutina' : '#/rutinas'; };

// ---------------------------------------------------------------- editor (coach / admin / dueño)
let E = null;
const blankEx = () => ({ name: '', sets: 3, reps: '10', rest: '60 s', notes: '', tip: '', drop_sets: 0, drop_note: '' });
const blank = () => ({ title: '', description: '', goal: 'general', level: 'principiante', days_per_week: 3, duration_min: 60, equipment: '', days: [{ name: 'Día 1', focus: '', exercises: [blankEx()] }] });
actions.rtNew = () => editor(blank());
actions.rtNewMine = () => editor({ ...blank(), personal: true });
function editor(x, opt = {}) {
  E = x; E.__opt = opt; const s = sheet(`<form class="form" data-form="rtSave"><label>Nombre<input name="title" maxlength="80" required value="${esc(x.title)}"></label>
    <label>Descripción<textarea name="description" rows="3" maxlength="800">${esc(x.description)}</textarea></label>
    <div class="grid2"><label>Objetivo<select name="goal">${Object.entries(GOALS).map(([k, n]) => `<option value="${k}" ${x.goal === k ? 'selected' : ''}>${n}</option>`).join('')}</select></label><label>Nivel<select name="level">${Object.entries(LEVELS).map(([k, n]) => `<option value="${k}" ${x.level === k ? 'selected' : ''}>${n}</option>`).join('')}</select></label></div>
    <div class="grid2"><label>Días por semana<input name="days_per_week" type="number" min="1" max="7" value="${x.days_per_week}"></label><label>Duración (min)<input name="duration_min" type="number" min="10" max="240" value="${x.duration_min}"></label></div>
    <label>Equipo necesario<input name="equipment" maxlength="80" value="${esc(x.equipment)}" placeholder="Barra, mancuernas…"></label>
    ${opt.forUser || (x.personal && x.assigned_by) ? `<label>Mensaje para ${opt.forUser ? esc(opt.forUser.name) : 'el miembro'} (opcional)<textarea name="note" rows="2" maxlength="400" placeholder="Ej.: Prioriza la técnica y sube peso solo si completas todas las reps">${esc(x.note || '')}</textarea></label>` : ''}
    <h4 class="blk-h flat">Días y ejercicios</h4><div id="rt-days"></div>
    <button type="button" class="btn ghost block" data-act="rtAddDay">${ico('plus', 16)} Añadir día</button>
    <button class="btn block lg" type="submit">${x.id ? 'Guardar cambios' : opt.forUser ? 'Asignar rutina' : x.personal ? 'Guardar mi rutina' : 'Publicar rutina'}</button></form>`, { title: x.id ? 'Editar rutina' : opt.forUser ? 'Rutina para ' + opt.forUser.name : x.personal ? 'Crear mi rutina' : 'Nueva rutina', full: true });
  drawDays();
  s.el.addEventListener('input', (e) => { const t = e.target; const d = t.dataset; if (d.rd !== undefined) E.days[+d.d][d.rd] = t.value; else if (d.re !== undefined) E.days[+d.d].exercises[+d.e][d.re] = t.value; });
  s.el.addEventListener('change', (e) => { const t = e.target; if (t.dataset.re === 'drop_sets') E.days[+t.dataset.d].exercises[+t.dataset.e].drop_sets = +t.value; });
}
function drawDays() {
  $('#rt-days').innerHTML = E.days.map((d, i) => `<div class="rd-day"><div class="row gap"><input data-rd="name" data-d="${i}" value="${esc(d.name)}" maxlength="60" placeholder="Día ${i + 1} · Pierna" style="flex:1"><button type="button" class="icon-btn" data-act="rtDelDay" data-d="${i}" aria-label="Quitar día">${ico('trash', 18)}</button></div>
    <div class="rd-head"><span>Ejercicio</span><span>Series</span><span>Reps</span><span>Desc.</span><span></span></div>
    ${d.exercises.map((e, j) => `<div class="rd-exb"><div class="rd-ex"><input data-re="name" data-d="${i}" data-e="${j}" value="${esc(e.name)}" maxlength="70" placeholder="Sentadilla"><input data-re="sets" data-d="${i}" data-e="${j}" value="${esc(e.sets)}" inputmode="numeric" aria-label="Series"><input data-re="reps" data-d="${i}" data-e="${j}" value="${esc(e.reps)}" aria-label="Repeticiones" placeholder="8-10"><input data-re="rest" data-d="${i}" data-e="${j}" value="${esc(e.rest || '')}" aria-label="Descanso" placeholder="90 s"><button type="button" class="icon-btn" data-act="rtDelEx" data-d="${i}" data-e="${j}" aria-label="Quitar ejercicio">${ico('x', 16)}</button></div>
      <div class="rd-more"><select data-re="drop_sets" data-d="${i}" data-e="${j}" aria-label="Drop sets">${[0, 1, 2, 3, 4, 5].map((n) => `<option value="${n}" ${+e.drop_sets === n ? 'selected' : ''}>${n ? n + ' drop set' + (n > 1 ? 's' : '') : 'Sin drop set'}</option>`).join('')}</select><input data-re="drop_note" data-d="${i}" data-e="${j}" value="${esc(e.drop_note || '')}" maxlength="80" placeholder="Drop: -20% de peso"></div>
 <button type="button" class="btn sm ghost" data-act="rtPick" data-d="${i}" data-e="${j}">📚 ${e.exercise_id ? 'Cambiar ejercicio de la biblioteca' : 'Elegir de la biblioteca (con animación)'}</button>
      <input data-re="notes" data-d="${i}" data-e="${j}" value="${esc(e.notes || '')}" maxlength="200" placeholder="💬 Comentario (ej.: baja lento, 3 s)"><input data-re="tip" data-d="${i}" data-e="${j}" value="${esc(e.tip || '')}" maxlength="200" placeholder="💡 Sugerencia (ej.: agarre medio, codos cerrados)"></div>`).join('')}
    <button type="button" class="btn sm ghost" data-act="rtAddEx" data-d="${i}">${ico('plus', 14)} Ejercicio</button></div>`).join('');
}
actions.rtPick = (el) => { const d = +el.dataset.d, e = +el.dataset.e; pickExercise((x) => { const r = E.days[d].exercises[e]; r.name = x.name; r.exercise_id = x.id; drawDays(); }); };
actions.rtAddDay = () => { E.days.push({ name: `Día ${E.days.length + 1}`, focus: '', exercises: [blankEx()] }); drawDays(); };
actions.rtDelDay = (el) => { if (E.days.length > 1) { E.days.splice(+el.dataset.d, 1); drawDays(); } };
actions.rtAddEx = (el) => { E.days[+el.dataset.d].exercises.push(blankEx()); drawDays(); };
actions.rtDelEx = (el) => { const d = E.days[+el.dataset.d]; if (d.exercises.length > 1) { d.exercises.splice(+el.dataset.e, 1); drawDays(); } };
forms.rtSave = async (f) => {
  const body = { title: f.title.value, description: f.description.value, goal: f.goal.value, level: f.level.value, days_per_week: f.days_per_week.value, duration_min: f.duration_min.value, equipment: f.equipment.value, active: E.active === false ? '0' : '1', days: E.days, note: f.note?.value || '' };
  const o = E.__opt || {}; if (!E.id) { if (o.forUser) body.for_user = o.forUser.id; else if (E.personal) body.personal = '1'; }
  const r = await api(E.id ? 'routines/' + E.id : 'routines', { method: E.id ? 'PUT' : 'POST', body }); closeAll(); toast(E.id ? 'Rutina actualizada' : 'Rutina publicada', 'ok');
  if (E.id) { if (location.hash.startsWith('#/mi-rutina')) render(); else { R = await api('routines/' + E.id); (redraw || draw)(); } } else { const h = o.forUser || E.personal ? (o.forUser ? '#/mi-rutina/' + o.forUser.id : '#/mi-rutina') : '#/rutinas/' + r.id; if (location.hash === h) render(); else location.hash = h; }
};

// ================================================================ MI RUTINA (perfil)
let M = null;
const mineTitle = () => (M.user_id === state.user.id ? 'Mi rutina' : `Rutina de ${M.user?.name || 'miembro'}`);
async function loadMine(el, id) {
  await loadEx(); M = id ? await api('routines/of/' + id) : await api('routines/mine');
  R = M.active; dayIdx = R ? R.next_day : 0; redraw = () => drawMine(); drawMine(el);
}
route('/mi-rutina', (el) => loadMine(el), { name: 'myroutine' });
route('/mi-rutina/(\\d+)', (el, id) => loadMine(el, +id), { name: 'userroutine' });
function drawMine(el = $('#view')) {
  const own = M.user_id === state.user.id; const d = R?.days[dayIdx]; const who = own ? '' : esc(M.user?.name || '');
  const others = M.items.filter((x) => !R || x.id !== R.id);
  el.innerHTML = `<div class="page-head"><button class="icon-btn" data-act="back" aria-label="Volver">${ico('back', 24)}</button><h2>${esc(mineTitle())}</h2>${R && (R.can_edit) ? `<button class="icon-btn" data-act="rtMenu" aria-label="Más">${ico('more', 22)}</button>` : ''}</div>
    ${R ? `<div class="card mr-head"><b class="t">${esc(R.title)}</b><div class="rt-meta">${chip(R.assigned_by ? 'Asignada por ' + R.assigned_by.name : 'Hecha por ' + (own ? 'ti' : who), 'orange sm')}${chip(GOALS[R.goal] || R.goal, 'sm')}${chip(LEVELS[R.level] || R.level, 'sm')}</div>
      ${R.description ? `<p class="muted" style="line-height:1.5;margin:6px 0 0">${esc(R.description)}</p>` : ''}${R.note ? `<div class="coach-note">💬 ${esc(R.note)}</div>` : ''}
      <div class="rt-stats"><span>${ico('calendar', 14)} ${R.days_per_week} días/semana</span><span>${ico('clock', 14)} ~${R.duration_min} min</span>${R.equipment ? `<span>${ico('dumbbell', 14)} ${esc(R.equipment)}</span>` : ''}</div></div>
      <div class="day-tabs">${R.days.map((x, i) => `<button class="${i === dayIdx ? 'on' : ''} ${i === R.next_day ? 'next' : ''}" data-act="rtDay" data-i="${i}">${esc(x.name.split('·')[0].trim())}${own && i === R.next_day ? ' · hoy' : ''}</button>`).join('')}</div>
      <h3 style="margin:2px 0 0">${esc(d.name)}</h3>${d.focus ? `<small class="muted">${esc(d.focus)}</small>` : ''}
      <div class="ex-list">${d.exercises.map(exRow).join('')}</div>
      ${own ? `<button class="btn block lg" data-act="rtLog">${ico('check', 18)} Registrar este entrenamiento</button><p class="muted center sm" style="margin:8px 0 16px">Se abre tu registro con estos ejercicios; solo agrega el peso que usaste.</p>` : ''}`
    : `<div class="card center pad">${ico('dumbbell', 34)}<h3 style="margin:8px 0 4px">${own ? 'Aún no tienes una rutina' : `${who} no tiene rutina activa`}</h3><p class="muted">${own ? 'Crea la tuya, elige una de la biblioteca o espera a que tu coach te asigne una.' : 'Crea una para esta persona o asígnale una de la biblioteca.'}</p></div>`}
    <div class="mr-actions">${own ? `<button class="btn block ${R ? 'ghost' : ''}" data-act="rtNewMine">${ico('plus', 16)} Crear mi propia rutina</button><a class="btn block ghost" href="#/rutinas">Elegir una de la biblioteca</a>`
      : (M.can_assign ? `<button class="btn block" data-act="rtNewFor">${ico('plus', 16)} Crear rutina para ${who}</button><button class="btn block ghost" data-act="rtPickFor">Asignar una de la biblioteca</button>` : '')}</div>
    ${others.length ? `<h4 class="blk-h flat">${own ? 'Mis otras rutinas' : 'Otras rutinas'}</h4>${others.map((x) => `<div class="card rt-card"><a href="#/rutinas/${x.id}" class="row between"><b class="t">${esc(x.title)}</b>${x.assigned_by === null && x.personal ? '' : ''}</a><div class="rt-stats"><span>${ico('calendar', 14)} ${x.days} días</span><span>${ico('dumbbell', 14)} ${x.exercises} ejercicios</span>${x.assigned_by ? `<span>Asignada por ${esc(x.assigned_by.name)}</span>` : ''}</div>${own ? `<button class="btn sm ghost" style="margin-top:8px" data-act="rtUse" data-id="${x.id}">Usar como mi rutina</button>` : ''}</div>`).join('')}` : ''}`;
}
actions.rtUse = async (el) => { await api(`routines/${el.dataset.id}/follow`, { method: 'POST' }); toast('Rutina activada', 'ok'); loadMine($('#view')); };
actions.rtNewFor = () => editor({ ...blank(), personal: true }, { forUser: M.user });
async function assignPicker(rid) { // rutina de la biblioteca → elegir miembro
  const s = sheet(`<input class="search-in" id="as-q" placeholder="Buscar miembro por nombre o @usuario" autocomplete="off"><div class="people" id="as-list"></div>`, { title: 'Asignar a un miembro' });
  const list = $('#as-list', s.el); let t = null;
  const run = async () => { const q = $('#as-q', s.el).value.trim(); if (q.length < 2) { list.innerHTML = '<p class="muted center pad sm">Escribe al menos 2 letras</p>'; return; } const us = await api('users?q=' + encodeURIComponent(q)); list.innerHTML = us.map((u) => `<button class="person" data-uid="${u.id}">${avatar(u, 40)}<div class="grow"><b>${esc(u.name)}</b><small>@${esc(u.username)}</small></div></button>`).join('') || '<p class="muted center pad sm">Sin resultados</p>'; };
  $('#as-q', s.el).addEventListener('input', () => { clearTimeout(t); t = setTimeout(run, 250); }); run();
  list.addEventListener('click', async (e) => { const b = e.target.closest('[data-uid]'); if (!b) return; await api(`routines/${rid}/assign`, { method: 'POST', body: { user_id: +b.dataset.uid } }); s.close(); toast('Rutina asignada y notificada', 'ok'); });
}
actions.rtPickFor = async () => { // miembro → elegir rutina de la biblioteca
  const lib = await api('routines?all=1'); const u = M.user;
  const s = sheet(lib.items.length ? `<div class="people">${lib.items.map((x) => `<button class="person" data-rid="${x.id}"><div class="grow"><b>${esc(x.title)}</b><small>${esc(GOALS[x.goal] || x.goal)} · ${esc(LEVELS[x.level] || x.level)} · ${x.days_per_week} días</small></div></button>`).join('')}</div>` : '<p class="muted center pad">La biblioteca está vacía</p>', { title: `Asignar a ${u.name}` });
  s.el.addEventListener('click', async (e) => { const b = e.target.closest('[data-rid]'); if (!b) return; await api(`routines/${b.dataset.rid}/assign`, { method: 'POST', body: { user_id: u.id } }); s.close(); toast('Rutina asignada y notificada', 'ok'); loadMine($('#view'), u.id); });
};
