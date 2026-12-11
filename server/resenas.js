// Reseñas públicas de la página del gimnasio: cualquiera puede enviar una; se publican cuando el dueño o un admin la aprueba.
const express = require('express');
const crypto = require('crypto');
const { db } = require('./db');
const { rateLimit } = require('./security');
const { audit } = require('./common');

db.exec(`CREATE TABLE IF NOT EXISTS reviews(
  id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, stars INTEGER NOT NULL, body TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'pending', ip_hash TEXT, created_at TEXT NOT NULL DEFAULT (datetime('now')), reviewed_at TEXT);
CREATE INDEX IF NOT EXISTS idx_reviews_status ON reviews(status, id);`);

const clean = (s, n) => String(s ?? '').replace(/[\u0000-\u001f\u007f<>]/g, ' ').replace(/\s+/g, ' ').trim().slice(0, n);
const hasLink = (s) => /(https?:|www\.|\.com\b|\.ec\b|\.net\b|\.org\b|@\w+\.\w+)/i.test(s);

// ---- público
const pub = express.Router();
pub.get('/public/reviews', (req, res) => {
  const rows = db.prepare("SELECT id,name,stars,body,created_at FROM reviews WHERE status='approved' ORDER BY id DESC LIMIT 30").all();
  const agg = db.prepare("SELECT COUNT(*) n, AVG(stars) a FROM reviews WHERE status='approved'").get();
  res.set('Cache-Control', 'no-cache');
  res.json({ count: agg.n, avg: agg.n ? Math.round(agg.a * 10) / 10 : 0, reviews: rows });
});
pub.post('/public/reviews', rateLimit({ windowMs: 3600000, max: 10, message: 'Has enviado muchas reseñas. Intenta más tarde.' }), (req, res) => {
  const b = req.body || {};
  if (b.web) return res.json({ ok: true }); // campo trampa para robots
  const name = clean(b.name, 40), body = clean(b.body, 500), stars = parseInt(b.stars, 10);
  if (name.length < 2) return res.status(400).json({ error: 'Escribe tu nombre.' });
  if (!(stars >= 1 && stars <= 5)) return res.status(400).json({ error: 'Elige de 1 a 5 estrellas.' });
  if (body.length < 5) return res.status(400).json({ error: 'Escribe un comentario un poco más largo.' });
  if (hasLink(name) || hasLink(body)) return res.status(400).json({ error: 'Por favor no incluyas enlaces ni correos.' });
  const ip = crypto.createHash('sha1').update(String(req.ip)).digest('hex').slice(0, 16);
  if (db.prepare('SELECT 1 FROM reviews WHERE body=? AND name=?').get(body, name)) return res.json({ ok: true });
  db.prepare("INSERT INTO reviews(name,stars,body,ip_hash) VALUES(?,?,?,?)").run(name, stars, body, ip);
  res.json({ ok: true });
});

// ---- gestión (dueño y admins)
const r = express.Router(); const A = express.Router();
A.use((req, res, next) => (['owner', 'admin'].includes(req.user?.role) ? next() : res.status(403).json({ error: 'Sin permiso' })));
A.get('/badge', (req, res) => res.json({ pending: db.prepare("SELECT COUNT(*) c FROM reviews WHERE status='pending'").get().c }));
A.get('/', (req, res) => res.json(db.prepare("SELECT id,name,stars,body,status,created_at FROM reviews ORDER BY CASE status WHEN 'pending' THEN 0 ELSE 1 END, id DESC LIMIT 200").all()));
A.put('/:id', (req, res) => {
  const st = req.body?.status; if (!['approved', 'hidden', 'pending'].includes(st)) return res.status(400).json({ error: 'Estado no válido' });
  const x = db.prepare("UPDATE reviews SET status=?, reviewed_at=datetime('now') WHERE id=?").run(st, +req.params.id);
  if (!x.changes) return res.status(404).json({ error: 'No existe' });
  audit(req, 'review_' + st, '#' + req.params.id); res.json({ ok: true });
});
A.delete('/:id', (req, res) => { db.prepare('DELETE FROM reviews WHERE id=?').run(+req.params.id); audit(req, 'review_delete', '#' + req.params.id); res.json({ ok: true }); });
r.use('/resenas/admin', A);

module.exports = { router: r, publicRouter: pub };
