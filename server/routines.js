// Rutinas sugeridas: planes de entrenamiento por objetivo/nivel con días, ejercicios, series y repeticiones
const express = require('express');
const { db } = require('./db');
const { coachOrStaff, isStaff, lite, clean, num } = require('./common');
const L = require('./lib');
const r = express.Router();

const GOALS = ['fuerza', 'hipertrofia', 'grasa', 'resistencia', 'general'];
const LEVELS = ['principiante', 'intermedio', 'avanzado'];
const canEdit = (u) => isStaff(u) || u.role === 'coach';
const MAX_PERSONAL = 12;
// biblioteca (owner_id nulo) visible si está activa; personal solo para su dueño y el equipo (coach/admin/dueño)
const canSee = (x, u) => x.owner_id ? (x.owner_id === u.id || canEdit(u)) : (x.active || canEdit(u));
// el miembro edita solo lo que creó él mismo; lo asignado por el equipo lo edita el equipo
const canWrite = (x, u) => x.owner_id ? (canEdit(u) || (x.owner_id === u.id && (!x.assigned_by || x.assigned_by === u.id))) : (isStaff(u) || (u.role === 'coach' && x.created_by === u.id));

function summary(x) {
  const days = db.prepare('SELECT COUNT(*) c FROM routine_days WHERE routine_id=?').get(x.id).c;
  const exs = db.prepare('SELECT COUNT(*) c FROM routine_exercises WHERE day_id IN (SELECT id FROM routine_days WHERE routine_id=?)').get(x.id).c;
  return { id: x.id, title: x.title, description: x.description, goal: x.goal, level: x.level, days_per_week: x.days_per_week, duration_min: x.duration_min, equipment: x.equipment,
    active: !!x.active, days, exercises: exs, author: lite(db.prepare('SELECT * FROM users WHERE id=?').get(x.created_by)),
    personal: !!x.owner_id, owner_id: x.owner_id || null, note: x.note || '', assigned_by: x.assigned_by ? lite(db.prepare('SELECT * FROM users WHERE id=?').get(x.assigned_by)) : null };
}
function full(x, uid) {
  const days = db.prepare('SELECT * FROM routine_days WHERE routine_id=? ORDER BY pos').all(x.id).map((d) => ({ id: d.id, name: d.name, focus: d.focus,
    exercises: db.prepare('SELECT name,sets,reps,rest,notes,tip,drop_sets,drop_note,exercise_id FROM routine_exercises WHERE day_id=? ORDER BY pos').all(d.id) }));
  const me = db.prepare('SELECT * FROM user_routine WHERE user_id=? AND routine_id=?').get(uid, x.id);
  return { ...summary(x), days, following: !!me, next_day: me ? Math.min(me.next_day, Math.max(0, days.length - 1)) : null };
}

r.get('/routines', (req, res) => {
  const all = canEdit(req.user) && req.query.all === '1';
  const rows = db.prepare(`SELECT * FROM routines WHERE deleted=0 AND owner_id IS NULL ${all ? '' : 'AND active=1'} ORDER BY id DESC`).all()
    .filter((x) => (!GOALS.includes(req.query.goal) || x.goal === req.query.goal) && (!LEVELS.includes(req.query.level) || x.level === req.query.level) && (!+req.query.days || x.days_per_week === +req.query.days));
  const mine = db.prepare('SELECT * FROM user_routine WHERE user_id=?').get(req.user.id);
  res.json({ following: mine?.routine_id || null, items: rows.map((x) => ({ ...summary(x), following: mine?.routine_id === x.id })) });
});
// "Mi rutina": la rutina activa y todas las rutinas personales (propias o asignadas) de un miembro
function mineOf(uid, viewer) {
  const rows = db.prepare('SELECT * FROM routines WHERE deleted=0 AND owner_id=? ORDER BY id DESC').all(uid);
  const ur = db.prepare('SELECT * FROM user_routine WHERE user_id=?').get(uid);
  const act = ur ? db.prepare('SELECT * FROM routines WHERE id=? AND deleted=0').get(ur.routine_id) : null;
  const ok = act && (act.owner_id ? (act.owner_id === uid) : true) && canSee(act, viewer);
  const f = ok ? full(act, uid) : null; if (f) { f.can_edit = canWrite(act, viewer); f.can_assign = canEdit(viewer); f.following = true; f.next_day = Math.min(ur.next_day, Math.max(0, f.days.length - 1)); }
  return { user_id: uid, active: f, items: rows.map((x) => ({ ...summary(x), following: ur?.routine_id === x.id })), can_assign: canEdit(viewer), can_create: viewer.id === uid || canEdit(viewer) };
}
r.get('/routines/mine', (req, res) => res.json(mineOf(req.user.id, req.user)));
r.get('/routines/of/:uid', (req, res) => {
  const uid = +req.params.uid; if (uid !== req.user.id && !canEdit(req.user)) return res.status(403).json({ error: 'Sin permiso' });
  const u = db.prepare('SELECT * FROM users WHERE id=?').get(uid); if (!u) return res.status(404).json({ error: 'No encontrado' });
  res.json({ ...mineOf(uid, req.user), user: lite(u) });
});
r.get('/routines/:id', (req, res) => {
  const x = db.prepare('SELECT * FROM routines WHERE id=? AND deleted=0').get(+req.params.id);
  if (!x || !canSee(x, req.user)) return res.status(404).json({ error: 'Rutina no encontrada' });
  res.json({ ...full(x, req.user.id), can_edit: canWrite(x, req.user), can_assign: canEdit(req.user) });
});
r.post('/routines/:id/follow', (req, res) => {
  const x = db.prepare('SELECT * FROM routines WHERE id=? AND deleted=0').get(+req.params.id); if (!x || (x.owner_id ? x.owner_id !== req.user.id : !x.active)) return res.status(404).json({ error: 'Rutina no encontrada' });
  db.prepare('INSERT INTO user_routine(user_id,routine_id,next_day) VALUES(?,?,0) ON CONFLICT(user_id) DO UPDATE SET routine_id=excluded.routine_id, next_day=0, started_at=datetime(\'now\')').run(req.user.id, x.id);
  res.json({ ok: true });
});
r.delete('/routines/:id/follow', (req, res) => { db.prepare('DELETE FROM user_routine WHERE user_id=? AND routine_id=?').run(req.user.id, +req.params.id); res.json({ ok: true }); });
r.post('/routines/:id/advance', (req, res) => { // el miembro terminó el día que le tocaba: pasa al siguiente
  const me = db.prepare('SELECT * FROM user_routine WHERE user_id=? AND routine_id=?').get(req.user.id, +req.params.id); if (!me) return res.json({ ok: true });
  const n = db.prepare('SELECT COUNT(*) c FROM routine_days WHERE routine_id=?').get(me.routine_id).c || 1;
  db.prepare('UPDATE user_routine SET next_day=? WHERE user_id=?').run((me.next_day + 1) % n, req.user.id); res.json({ ok: true });
});

// ---------- Gestión (coach, administrador y dueño)
function save(req, id, opt = {}) {
  const b = req.body || {};
  const title = clean(b.title, 80); if (!title) return 'Escribe el nombre de la rutina';
  const days = (Array.isArray(b.days) ? b.days : []).slice(0, 14).map((d, i) => ({ name: clean(d.name, 60) || `Día ${i + 1}`, focus: clean(d.focus, 60),
    exercises: (Array.isArray(d.exercises) ? d.exercises : []).slice(0, 30).map((e) => ({ name: clean(e.name, 70), sets: Math.min(20, Math.max(1, Math.round(num(e.sets, 3)))), reps: clean(e.reps, 20) || '10', rest: clean(e.rest, 20), notes: clean(e.notes, 200), tip: clean(e.tip, 200), drop_sets: Math.min(5, Math.max(0, Math.round(num(e.drop_sets, 0)))), drop_note: clean(e.drop_note, 80), exercise_id: +e.exercise_id || null })).filter((e) => e.name) }))
    .filter((d) => d.exercises.length);
  if (!days.length) return 'Agrega al menos un día con ejercicios';
  const f = { goal: GOALS.includes(b.goal) ? b.goal : 'general', level: LEVELS.includes(b.level) ? b.level : 'principiante', dpw: Math.min(7, Math.max(1, Math.round(num(b.days_per_week, days.length)))),
    dur: Math.min(240, Math.max(10, Math.round(num(b.duration_min, 60)))), active: b.active === false || b.active === '0' ? 0 : 1 };
  db.transaction(() => {
    let rid = id;
    if (rid) {
      db.prepare('UPDATE routines SET title=?,description=?,goal=?,level=?,days_per_week=?,duration_min=?,equipment=?,active=?,note=? WHERE id=?').run(title, clean(b.description, 800), f.goal, f.level, f.dpw, f.dur, clean(b.equipment, 80), f.active, clean(b.note, 400), rid);
      db.prepare('DELETE FROM routine_exercises WHERE day_id IN (SELECT id FROM routine_days WHERE routine_id=?)').run(rid); db.prepare('DELETE FROM routine_days WHERE routine_id=?').run(rid);
    } else rid = db.prepare('INSERT INTO routines(title,description,goal,level,days_per_week,duration_min,equipment,active,created_by,owner_id,assigned_by,note) VALUES(?,?,?,?,?,?,?,?,?,?,?,?)').run(title, clean(b.description, 800), f.goal, f.level, f.dpw, f.dur, clean(b.equipment, 80), f.active, req.user.id, opt.owner || null, opt.assignedBy || null, clean(b.note, 400)).lastInsertRowid;
    days.forEach((d, i) => {
      const did = db.prepare('INSERT INTO routine_days(routine_id,pos,name,focus) VALUES(?,?,?,?)').run(rid, i, d.name, d.focus).lastInsertRowid;
      d.exercises.forEach((e, j) => db.prepare('INSERT INTO routine_exercises(day_id,pos,name,sets,reps,rest,notes,tip,drop_sets,drop_note,exercise_id) VALUES(?,?,?,?,?,?,?,?,?,?,?)').run(did, j, e.name, e.sets, e.reps, e.rest, e.notes, e.tip, e.drop_sets, e.drop_note, e.exercise_id && db.prepare('SELECT 1 FROM exercises WHERE id=?').get(e.exercise_id) ? e.exercise_id : null));
    });
    save.last = rid;
  })();
  return null;
}
const activate = (uid, rid) => db.prepare("INSERT INTO user_routine(user_id,routine_id,next_day) VALUES(?,?,0) ON CONFLICT(user_id) DO UPDATE SET routine_id=excluded.routine_id, next_day=0, started_at=datetime('now')").run(uid, rid);
r.post('/routines', (req, res) => {
  const b = req.body || {}; const forUser = +b.for_user || 0;
  let opt = {};
  if (forUser) { // el equipo diseña una rutina para un miembro
    if (!canEdit(req.user)) return res.status(403).json({ error: 'Solo coach, administrador o dueño pueden asignar rutinas' });
    const u = db.prepare("SELECT id FROM users WHERE id=? AND status='active'").get(forUser); if (!u) return res.status(404).json({ error: 'Miembro no encontrado' });
    opt = { owner: u.id, assignedBy: req.user.id };
  } else if (b.personal === true || b.personal === '1' || !canEdit(req.user)) { // rutina propia del miembro
    if (db.prepare('SELECT COUNT(*) c FROM routines WHERE owner_id=? AND deleted=0').get(req.user.id).c >= MAX_PERSONAL) return res.status(400).json({ error: `Máximo ${MAX_PERSONAL} rutinas personales` });
    opt = { owner: req.user.id };
  } else if (!canEdit(req.user)) return res.status(403).json({ error: 'Sin permiso' });
  const err = save(req, null, opt); if (err) return res.status(400).json({ error: err });
  const id = save.last;
  if (opt.owner) { activate(opt.owner, id); if (opt.assignedBy) { L.notify(opt.owner, 'routine', `🏋️ ${req.user.name} te asignó una rutina: ${clean(b.title, 80)}`, `#/mi-rutina`, req.user.id); } }
  res.json({ ok: true, id });
});
// asignar una rutina de la biblioteca a un miembro (se copia para poder ajustarla a esa persona)
r.post('/routines/:id/assign', coachOrStaff, (req, res) => {
  const x = db.prepare('SELECT * FROM routines WHERE id=? AND deleted=0').get(+req.params.id); if (!x) return res.status(404).json({ error: 'No encontrada' });
  const u = db.prepare("SELECT id FROM users WHERE id=? AND status='active'").get(+req.body?.user_id); if (!u) return res.status(404).json({ error: 'Miembro no encontrado' });
  const f = full(x, 0);
  req.body = { ...x, ...f, days: f.days, for_user: u.id, note: clean(req.body?.note, 400) || x.note || '', title: x.title };
  const err = save(req, null, { owner: u.id, assignedBy: req.user.id }); if (err) return res.status(400).json({ error: err });
  activate(u.id, save.last); L.notify(u.id, 'routine', `🏋️ ${req.user.name} te asignó una rutina: ${x.title}`, '#/mi-rutina', req.user.id);
  res.json({ ok: true, id: save.last });
});
// copiar una rutina (de la biblioteca o asignada) como propia para editarla
r.post('/routines/:id/copy', (req, res) => {
  const x = db.prepare('SELECT * FROM routines WHERE id=? AND deleted=0').get(+req.params.id); if (!x || !canSee(x, req.user)) return res.status(404).json({ error: 'No encontrada' });
  if (db.prepare('SELECT COUNT(*) c FROM routines WHERE owner_id=? AND deleted=0').get(req.user.id).c >= MAX_PERSONAL) return res.status(400).json({ error: `Máximo ${MAX_PERSONAL} rutinas personales` });
  const f = full(x, req.user.id); req.body = { ...f, title: (x.title + ' (mi copia)').slice(0, 80), note: '' };
  const err = save(req, null, { owner: req.user.id }); if (err) return res.status(400).json({ error: err });
  activate(req.user.id, save.last); res.json({ ok: true, id: save.last });
});
r.put('/routines/:id', (req, res) => {
  const x = db.prepare('SELECT * FROM routines WHERE id=? AND deleted=0').get(+req.params.id); if (!x) return res.status(404).json({ error: 'No encontrada' });
  if (!canWrite(x, req.user)) return res.status(403).json({ error: 'No puedes editar esta rutina' });
  const err = save(req, x.id); err ? res.status(400).json({ error: err }) : res.json({ ok: true, id: x.id });
  if (!err && x.owner_id && x.owner_id !== req.user.id) L.notify(x.owner_id, 'routine', `🏋️ ${req.user.name} actualizó tu rutina: ${x.title}`, '#/mi-rutina', req.user.id);
});
r.delete('/routines/:id', (req, res) => {
  const x = db.prepare('SELECT * FROM routines WHERE id=? AND deleted=0').get(+req.params.id); if (!x) return res.status(404).json({ error: 'No encontrada' });
  if (!canWrite(x, req.user)) return res.status(403).json({ error: 'No puedes eliminar esta rutina' });
  db.prepare('UPDATE routines SET deleted=1 WHERE id=?').run(x.id); db.prepare('DELETE FROM user_routine WHERE routine_id=?').run(x.id); res.json({ ok: true });
});

module.exports = r;
