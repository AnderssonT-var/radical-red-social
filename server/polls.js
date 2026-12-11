// Encuestas: el equipo (admin/dueño) las crea; los miembros votan una o varias opciones y pueden cambiar su voto mientras estén abiertas
const express = require('express');
const { db } = require('./db');
const { isStaff, clean } = require('./common');
const L = require('./lib');
const r = express.Router();

const toSql = (v) => { const d = new Date(v); return isNaN(d) ? null : d.toISOString().replace('T', ' ').slice(0, 19); };
const isOpen = (p) => !p.closed && !p.deleted && (!p.closes_at || p.closes_at > L.nowSql());

function view(p, u) {
  const opts = db.prepare('SELECT o.id, o.text, (SELECT COUNT(*) FROM poll_votes v WHERE v.option_id=o.id) votes FROM poll_options o WHERE o.poll_id=? ORDER BY o.pos, o.id').all(p.id);
  const mine = db.prepare('SELECT option_id FROM poll_votes WHERE poll_id=? AND user_id=?').all(p.id, u.id).map((x) => x.option_id);
  const voters = db.prepare('SELECT COUNT(DISTINCT user_id) c FROM poll_votes WHERE poll_id=?').get(p.id).c;
  const open = isOpen(p), voted = mine.length > 0;
  const showResults = !open || voted || isStaff(u); // los resultados se ven tras votar, al cerrar, o si eres del equipo
  const total = opts.reduce((a, o) => a + o.votes, 0);
  return { id: p.id, question: p.question, multiple: !!p.multiple, closes_at: p.closes_at, open, mine, voters, show_results: showResults,
    options: opts.map((o) => ({ id: o.id, text: o.text, votes: showResults ? o.votes : null, pct: showResults && total ? Math.round((o.votes / total) * 100) : 0 })), created_at: p.created_at };
}

r.get('/polls', (req, res) => {
  const rows = db.prepare('SELECT * FROM polls WHERE deleted=0 ORDER BY created_at DESC, id DESC LIMIT 40').all().map((p) => view(p, req.user));
  res.json({ items: rows.sort((a, b) => (b.open - a.open)), pending: rows.filter((p) => p.open && !p.mine.length).length });
});

r.post('/polls', (req, res) => {
  if (!isStaff(req.user)) return res.status(403).json({ error: 'Solo administración puede crear encuestas' });
  const b = req.body || {}; const q = clean(b.question, 200);
  const opts = (Array.isArray(b.options) ? b.options : []).map((o) => clean(o, 80)).filter(Boolean);
  const uniq = [...new Set(opts.map((o) => o.toLowerCase()))];
  if (!q) return res.status(400).json({ error: 'Escribe la pregunta' });
  if (opts.length < 2 || uniq.length !== opts.length) return res.status(400).json({ error: 'Pon al menos 2 opciones distintas' });
  if (opts.length > 8) return res.status(400).json({ error: 'Máximo 8 opciones' });
  const closes = b.closes_at ? toSql(b.closes_at) : null;
  if (b.closes_at && (!closes || closes <= L.nowSql())) return res.status(400).json({ error: 'La fecha de cierre debe ser futura' });
  const id = db.transaction(() => {
    const pid = db.prepare('INSERT INTO polls(question,multiple,closes_at,created_by) VALUES(?,?,?,?)').run(q, b.multiple ? 1 : 0, closes, req.user.id).lastInsertRowid;
    opts.forEach((t, i) => db.prepare('INSERT INTO poll_options(poll_id,text,pos) VALUES(?,?,?)').run(pid, t, i));
    return pid;
  })();
  L.notifyAll('poll', `📊 Nueva encuesta: ${q}`, '#/encuestas', req.user.id);
  res.json({ ok: true, id });
});

r.post('/polls/:id/vote', (req, res) => {
  const p = db.prepare('SELECT * FROM polls WHERE id=? AND deleted=0').get(+req.params.id);
  if (!p) return res.status(404).json({ error: 'La encuesta no existe' });
  if (!isOpen(p)) return res.status(409).json({ error: 'Esta encuesta ya cerró' });
  let ids = [...new Set((Array.isArray(req.body?.options) ? req.body.options : [req.body?.option]).map(Number).filter(Boolean))];
  if (!ids.length) return res.status(400).json({ error: 'Elige una opción' });
  if (!p.multiple && ids.length > 1) return res.status(400).json({ error: 'Solo puedes elegir una opción' });
  const valid = new Set(db.prepare('SELECT id FROM poll_options WHERE poll_id=?').all(p.id).map((o) => o.id));
  if (!ids.every((i) => valid.has(i))) return res.status(400).json({ error: 'Opción no válida' });
  db.transaction(() => {
    db.prepare('DELETE FROM poll_votes WHERE poll_id=? AND user_id=?').run(p.id, req.user.id);
    ids.forEach((i) => db.prepare('INSERT INTO poll_votes(poll_id,option_id,user_id) VALUES(?,?,?)').run(p.id, i, req.user.id));
  })();
  res.json(view(p, req.user));
});

r.delete('/polls/:id/vote', (req, res) => { // quitar mi voto
  const p = db.prepare('SELECT * FROM polls WHERE id=? AND deleted=0').get(+req.params.id);
  if (!p) return res.status(404).json({ error: 'La encuesta no existe' });
  if (!isOpen(p)) return res.status(409).json({ error: 'Esta encuesta ya cerró' });
  db.prepare('DELETE FROM poll_votes WHERE poll_id=? AND user_id=?').run(p.id, req.user.id); res.json(view(p, req.user));
});
r.post('/polls/:id/close', (req, res) => {
  if (!isStaff(req.user)) return res.status(403).json({ error: 'Solo administración' });
  db.prepare('UPDATE polls SET closed=1 WHERE id=?').run(+req.params.id); res.json({ ok: true });
});
r.delete('/polls/:id', (req, res) => {
  if (!isStaff(req.user)) return res.status(403).json({ error: 'Solo administración' });
  db.prepare('UPDATE polls SET deleted=1 WHERE id=?').run(+req.params.id); res.json({ ok: true });
});
module.exports = r;
