// Biblioteca de ejercicios: catálogo precargado (1.326 con animación y músculos) + ejercicios propios del gimnasio
const express = require('express');
const { db } = require('./db');
const { coachOrStaff, isStaff, clean } = require('./common');
const r = express.Router();
const MUSCLES = ['pecho', 'espalda', 'hombros', 'biceps', 'triceps', 'antebrazos', 'abdomen', 'gluteos', 'cuadriceps', 'isquios', 'pantorrillas', 'cardio', 'cuerpo', 'estiramiento'];
const LEVELS = ['principiante', 'intermedio', 'avanzado'];
const J = (x, d) => { try { return JSON.parse(x); } catch { return d; } };
// músculo principal de la base de datos según el grupo (para ejercicios propios)
const GROUP_PRIM = { pecho: ['chest'], espalda: ['lats'], hombros: ['shoulders'], biceps: ['biceps'], triceps: ['triceps'], antebrazos: ['forearms'], abdomen: ['abdominals'], gluteos: ['glutes'], cuadriceps: ['quadriceps'], isquios: ['hamstrings'], pantorrillas: ['calves'], cardio: [], cuerpo: [], estiramiento: [] };

// precarga/actualiza el catálogo base (1.326 ejercicios con animación) en cada arranque; los propios del gimnasio no se tocan.
// Datos: exercises-dataset de hasaneyldrm (MIT), nombres y pasos en español. Animaciones: © Gym visual (con licencia), en public/ejercicios/a|t/<id>.webp.
// La misma biblioteca que usa VYTRAFIT (tools/exercises/build.py en fitcoach-pro).
(function seed() {
  const DATA = require('./exercises-gv.json');
  const REMAP = require('./exercises-remap.json'); // id de la biblioteca antigua (Free Exercise DB, clave fx-N) -> id nuevo (clave gv-<id>)
  const up = db.prepare(`INSERT INTO exercises(key,name,muscle,secondary,equipment,level,view,pose_a,pose_b,props,steps,tip,custom,images,prim,sec2,etype,hint) VALUES(?,?,?,'[]',?,?,'side','{}',NULL,'[]',?,?,0,?,?,?,?,?)
    ON CONFLICT(key) DO UPDATE SET name=excluded.name,muscle=excluded.muscle,equipment=excluded.equipment,level=excluded.level,steps=excluded.steps,tip=excluded.tip,images=excluded.images,prim=excluded.prim,sec2=excluded.sec2,etype=excluded.etype,hint=excluded.hint,active=1 WHERE exercises.custom=0`);
  db.transaction(() => {
    for (const e of DATA) up.run(e.key, e.name, e.muscle, e.equipment || '', e.level, JSON.stringify(e.steps), e.tip, e.images, JSON.stringify(e.primary), JSON.stringify(e.secondary), e.type || '', e.hint || '');
    // migración: las rutinas que apuntaban a un ejercicio de la biblioteca antigua pasan al equivalente nuevo
    const idOf = db.prepare('SELECT id FROM exercises WHERE key=?'), relink = db.prepare('UPDATE routine_exercises SET exercise_id=? WHERE exercise_id=?');
    for (const o of db.prepare("SELECT id,key FROM exercises WHERE custom=0 AND key LIKE 'fx-%'").all()) {
      const to = REMAP[o.key.slice(3)] && idOf.get('gv-' + REMAP[o.key.slice(3)]);
      if (to) relink.run(to.id, o.id);
    }
    // se borra la biblioteca antigua (fotos de Free Exercise DB e ilustraciones anteriores); los ejercicios propios del gimnasio se conservan
    db.prepare("DELETE FROM exercises WHERE custom=0 AND key NOT LIKE 'gv-%'").run();
    // enlaces que quedaron sin ejercicio: la rutina conserva el nombre y se vuelve a enlazar por nombre
    db.prepare('UPDATE routine_exercises SET exercise_id=NULL WHERE exercise_id IS NOT NULL AND exercise_id NOT IN (SELECT id FROM exercises)').run();
  })();
})();

const out = (x) => ({ id: x.id, name: x.name, muscle: x.muscle, equipment: x.equipment, level: x.level, type: x.etype || '', images: x.images || 0, img: x.key.startsWith('gv-') ? +x.key.slice(3) : 0, primary: J(x.prim, []), secondary: J(x.sec2, []), steps: J(x.steps, []), tip: x.tip, hint: x.hint || '', custom: !!x.custom });

r.get('/exercises', (req, res) => { res.set('Cache-Control', 'private, max-age=60'); res.json({ muscles: MUSCLES, items: db.prepare('SELECT * FROM exercises WHERE active=1 ORDER BY name COLLATE NOCASE').all().map(out) }); });
r.post('/exercises', coachOrStaff, (req, res) => {
  const b = req.body || {}; const name = clean(b.name, 70); if (!name) return res.status(400).json({ error: 'Escribe el nombre del ejercicio' });
  const muscle = MUSCLES.includes(b.muscle) ? b.muscle : 'cuerpo';
  const key = 'c-' + Date.now().toString(36) + Math.random().toString(36).slice(2, 5);
  const steps = (Array.isArray(b.steps) ? b.steps : String(b.steps || '').split('\n')).map((s) => clean(s, 200)).filter(Boolean).slice(0, 8);
  const id = db.prepare('INSERT INTO exercises(key,name,muscle,secondary,equipment,level,steps,tip,custom,created_by,prim,sec2) VALUES(?,?,?,?,?,?,?,?,1,?,?,\'[]\')')
    .run(key, name, muscle, '[]', clean(b.equipment, 40), LEVELS.includes(b.level) ? b.level : 'principiante', JSON.stringify(steps), clean(b.tip, 200), req.user.id, JSON.stringify(GROUP_PRIM[muscle] || [])).lastInsertRowid;
  res.json({ ok: true, id });
});
r.delete('/exercises/:id', coachOrStaff, (req, res) => {
  const x = db.prepare('SELECT * FROM exercises WHERE id=?').get(+req.params.id); if (!x) return res.status(404).json({ error: 'No encontrado' });
  if (!isStaff(req.user) && x.created_by !== req.user.id) return res.status(403).json({ error: 'Solo puedes eliminar los que creaste' });
  db.prepare('UPDATE exercises SET active=0 WHERE id=?').run(x.id); res.json({ ok: true });
});
module.exports = r;
