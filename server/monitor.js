// Monitor del sistema (solo rol "admin"): errores del servidor y de la app, rendimiento, salud del servidor, eventos y alertas.
const express = require('express');
const crypto = require('crypto');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { db } = require('./db');
const { rateLimit } = require('./security');
const L = require('./lib');
const C = require('./common');

const MAX_ROWS = 500, SLOW_MS = 1500, STARTED = Date.now();
const cut = (s, n) => String(s ?? '').slice(0, n);
// quita datos sensibles (correos, tokens largos, parámetros de la URL)
const scrub = (s) => String(s ?? '').replace(/[\w.+-]+@[\w-]+\.[\w.]+/g, '[correo]').replace(/\b[A-Za-z0-9_-]{32,}\b/g, '[token]').replace(/\?[^\s)'"]+/g, '?…');
const hourKey = (d = new Date()) => d.toISOString().slice(0, 13).replace('T', ' ') + ':00';

// ---------------------------------------------------------------- eventos y alertas
function event(type, detail = '') { try { db.prepare('INSERT INTO sys_events(type,detail) VALUES(?,?)').run(type, cut(detail, 300)); db.prepare('DELETE FROM sys_events WHERE id IN (SELECT id FROM sys_events ORDER BY id DESC LIMIT -1 OFFSET 300)').run(); } catch {} }
const lastAlert = {};
function alert(kind, text, level = 'warn') { // máx. 1 aviso por tipo cada hora; llega como notificación a los admins
  const now = Date.now(); if (lastAlert[kind] && now - lastAlert[kind] < 3600e3) return; lastAlert[kind] = now;
  event(level === 'crit' ? 'alerta crítica' : 'alerta', text);
  try { db.prepare("SELECT id FROM users WHERE role IN ('admin','owner') AND status='active'").all().forEach((u) => L.notify(u.id, 'alert', `⚠️ Monitor: ${text}`, '#/admin/errores')); } catch {}
}

// ---------------------------------------------------------------- errores
function log({ source, message, stack = '', path: p = '', method = '', status = null, userId = null, agent = '', level = 'error' }) {
  try {
    message = cut(scrub(message), 300); stack = cut(scrub(stack), 3000); p = cut(scrub(p), 200);
    const fp = crypto.createHash('sha1').update([source, message, p.replace(/\d+/g, '#'), stack.split('\n')[1] || ''].join('|')).digest('hex');
    const ex = db.prepare('SELECT id FROM error_log WHERE fp=? AND resolved=0').get(fp);
    hourAdd({ errs: 1 });
    if (ex) { db.prepare("UPDATE error_log SET count=count+1, last_at=datetime('now') WHERE id=?").run(ex.id); if (userId) db.prepare('INSERT OR IGNORE INTO error_users(error_id,user_id) VALUES(?,?)').run(ex.id, userId); return; }
    const regress = db.prepare('SELECT 1 FROM error_log WHERE fp=? AND resolved=1 LIMIT 1').get(fp) ? 1 : 0;
    const id = db.prepare('INSERT INTO error_log(fp,source,message,stack,path,method,status,user_id,agent,level,regression) VALUES(?,?,?,?,?,?,?,?,?,?,?)').run(fp, source, message, stack, p, method, status, userId, cut(agent, 160), level, regress).lastInsertRowid;
    if (userId) db.prepare('INSERT OR IGNORE INTO error_users(error_id,user_id) VALUES(?,?)').run(id, userId);
    db.prepare('DELETE FROM error_log WHERE id IN (SELECT id FROM error_log ORDER BY last_at DESC LIMIT -1 OFFSET ?)').run(MAX_ROWS);
    if (level !== 'warn') alert('nuevo-error', `${regress ? 'Error que volvió a aparecer' : 'Nuevo error'} (${source}): ${message.slice(0, 80)}`, level === 'critical' ? 'crit' : 'warn');
  } catch { /* el monitor nunca debe tumbar la app */ }
}

// ---------------------------------------------------------------- tráfico y rendimiento (en memoria + resumen por hora en la base)
const pending = new Map(); // hora -> deltas aún no guardadas
function hourAdd(d) { const k = hourKey(); const o = pending.get(k) || { req: 0, e4: 0, e5: 0, ms_sum: 0, ms_max: 0, slow: 0, errs: 0 }; for (const [a, b] of Object.entries(d)) o[a] = a === 'ms_max' ? Math.max(o[a], b) : o[a] + b; pending.set(k, o); }
const routes = new Map(); // "GET /api/feed" -> { n, e4, e5, sum, max, lat[] }
const minute = []; // últimos 60 minutos: { t, n, e5 }
const active = new Map(); // userId -> última actividad
const normRoute = (req) => req.method + ' ' + (req.baseUrl + (req.route ? req.route.path : req.path)).replace(/\/\d+/g, '/:id').replace(/\/[a-f0-9]{16,}/g, '/:token').slice(0, 80);
function track(req, res, next) {
  if (!req.path.startsWith('/api/')) return next(); // solo la API (no archivos estáticos)
  const t0 = process.hrtime.bigint();
  res.on('finish', () => {
    try {
      const ms = Number(process.hrtime.bigint() - t0) / 1e6; const st = res.statusCode;
      const key = req.method + ' ' + (req.route && req.baseUrl !== undefined ? (req.baseUrl + req.route.path) : req.path).replace(/\/\d+/g, '/:id').replace(/\/[a-f0-9]{16,}/g, '/:token').slice(0, 80);
      if (/\/admin\/monitor/.test(key)) return; // el propio monitor no cuenta
      let r = routes.get(key); if (!r) { if (routes.size > 400) return; r = { n: 0, e4: 0, e5: 0, sum: 0, max: 0, lat: [] }; routes.set(key, r); }
      r.n++; r.sum += ms; r.max = Math.max(r.max, ms); if (st >= 500) r.e5++; else if (st >= 400 && st !== 401) r.e4++;
      r.lat.push(ms); if (r.lat.length > 200) r.lat.shift();
      const m = Math.floor(Date.now() / 60000); let b = minute[minute.length - 1]; if (!b || b.t !== m) { b = { t: m, n: 0, e5: 0 }; minute.push(b); if (minute.length > 60) minute.shift(); }
      b.n++; if (st >= 500) b.e5++;
      hourAdd({ req: 1, e4: st >= 400 && st < 500 && st !== 401 ? 1 : 0, e5: st >= 500 ? 1 : 0, ms_sum: ms, ms_max: ms, slow: ms > SLOW_MS ? 1 : 0 });
      if (req.user) active.set(req.user.id, Date.now());
      if (ms > SLOW_MS) { db.prepare('INSERT INTO slow_log(route,ms,status,user_id) VALUES(?,?,?,?)').run(key, Math.round(ms), st, req.user?.id || null); db.prepare('DELETE FROM slow_log WHERE id IN (SELECT id FROM slow_log ORDER BY id DESC LIMIT -1 OFFSET 200)').run(); }
    } catch {}
  });
  next();
}
function flush() {
  try {
    const up = db.prepare(`INSERT INTO metrics_hourly(hour,req,e4,e5,ms_sum,ms_max,slow,errs) VALUES(@hour,@req,@e4,@e5,@ms_sum,@ms_max,@slow,@errs)
      ON CONFLICT(hour) DO UPDATE SET req=req+@req,e4=e4+@e4,e5=e5+@e5,ms_sum=ms_sum+@ms_sum,ms_max=MAX(ms_max,@ms_max),slow=slow+@slow,errs=errs+@errs`);
    db.transaction(() => { for (const [hour, o] of pending) up.run({ hour, ...o }); })(); pending.clear();
    db.prepare("DELETE FROM metrics_hourly WHERE hour < datetime('now','-14 days')").run();
  } catch {}
}

// ---------------------------------------------------------------- salud del servidor (muestras cada 5 s)
const samples = []; let lastCpu = process.cpuUsage(), lastT = Date.now(), cpuPct = 0, lagPeak = 0;
function sample() {
  const expected = Date.now() + 5000; const t = setTimeout(() => {}, 0); clearTimeout(t);
  const t0 = Date.now(); setImmediate(() => {
    const lag = Math.max(0, Date.now() - t0); // retraso del ciclo de eventos
    const now = Date.now(), cu = process.cpuUsage(lastCpu); cpuPct = Math.min(100, ((cu.user + cu.system) / 1000) / Math.max(1, now - lastT) * 100); lastCpu = process.cpuUsage(); lastT = now;
    const mem = process.memoryUsage(); samples.push({ t: now, lag, rss: mem.rss, heap: mem.heapUsed, cpu: cpuPct }); if (samples.length > 120) samples.shift();
    lagPeak = Math.max(lagPeak, lag);
  });
}
const DATA_DIR = process.env.DATA_DIR || path.join(__dirname, '..', 'data');
let cache = { at: 0 };
function dirSize(d) { let t = 0; try { for (const f of fs.readdirSync(d, { withFileTypes: true })) { const p = path.join(d, f.name); try { t += f.isDirectory() ? dirSize(p) : fs.statSync(p).size; } catch {} } } catch {} return t; }
function disk() {
  if (Date.now() - cache.at < 10 * 60e3) return cache;
  const out = { at: Date.now() };
  try { const s = fs.statfsSync(DATA_DIR); out.free = s.bavail * s.bsize; out.total = s.blocks * s.bsize; } catch {}
  try { out.db = fs.statSync(path.join(DATA_DIR, 'radical.db')).size; } catch {}
  out.uploads = dirSize(C.UPLOADS);
  try { const b = path.join(DATA_DIR, 'backups'); const fl = fs.readdirSync(b).map((n) => ({ n, m: fs.statSync(path.join(b, n)).mtimeMs })).sort((a, c) => c.m - a.m); out.backups = fl.length; out.lastBackup = fl[0] ? new Date(fl[0].m).toISOString() : null; } catch { out.backups = 0; out.lastBackup = null; }
  cache = out; return out;
}
function checks() { // revisa umbrales y avisa a los admins
  const last5 = minute.filter((b) => b.t >= Math.floor(Date.now() / 60000) - 5); const e5 = last5.reduce((a, b) => a + b.e5, 0), n = last5.reduce((a, b) => a + b.n, 0);
  if (e5 >= 5 && e5 / Math.max(1, n) > 0.05) alert('errores-5xx', `${e5} errores del servidor en los últimos 5 minutos`, 'crit');
  const lag = samples.slice(-12); if (lag.length > 6 && lag.reduce((a, b) => a + b.lag, 0) / lag.length > 300) alert('lag', 'El servidor está lento (alta latencia interna)');
  const rss = process.memoryUsage().rss; if (rss > 700 * 1024 * 1024) alert('memoria', `Uso de memoria alto (${Math.round(rss / 1048576)} MB)`);
  const d = disk(); if (d.total && d.free / d.total < 0.1) alert('disco', `Poco espacio en disco (${Math.round(d.free / 1048576)} MB libres)`, 'crit');
  if (d.lastBackup === null && Date.now() - STARTED > 3600e3 && d.backups === 0) alert('respaldo', 'No hay copias de seguridad automáticas guardadas');
}
function start() {
  event('inicio', `Servidor iniciado · Node ${process.version} · pid ${process.pid}`);
  setInterval(sample, 5000).unref(); setInterval(flush, 30000).unref(); setInterval(checks, 60000).unref();
  sample();
}
function stop(why) { event('cierre', why); flush(); }

// ---------------------------------------------------------------- API (solo rol admin)
const r = express.Router();
r.post('/client-error', rateLimit({ windowMs: 60000, max: 30, message: 'Demasiados reportes' }), (req, res) => {
  const b = req.body || {};
  log({ source: 'app', message: b.message || 'Error sin mensaje', stack: b.stack, path: b.page, userId: req.user?.id, agent: req.get('user-agent'), level: b.level === 'warn' ? 'warn' : 'error' });
  res.json({ ok: true });
});
const adminOnly = (req, res, next) => (['admin', 'owner'].includes(req.user.role) ? next() : res.status(403).json({ error: 'Solo el dueño y los administradores pueden ver el monitor' }));
const q1 = (sql, ...a) => db.prepare(sql).get(...a);
const pct = (arr, p) => { if (!arr.length) return 0; const s = [...arr].sort((a, b) => a - b); return s[Math.min(s.length - 1, Math.floor(s.length * p))]; };

r.get('/admin/monitor/overview', adminOnly, (req, res) => {
  flush();
  const mem = process.memoryUsage(), d = disk(), recent = samples.slice(-12);
  const hours = db.prepare("SELECT * FROM metrics_hourly WHERE hour >= datetime('now','-24 hours') ORDER BY hour").all();
  const tot = hours.reduce((a, h) => ({ req: a.req + h.req, e4: a.e4 + h.e4, e5: a.e5 + h.e5, ms: a.ms + h.ms_sum, slow: a.slow + h.slow }), { req: 0, e4: 0, e5: 0, ms: 0, slow: 0 });
  const last5 = minute.filter((b) => b.t >= Math.floor(Date.now() / 60000) - 4);
  const rpm = Math.round(last5.reduce((a, b) => a + b.n, 0) / 5);
  const openErr = q1('SELECT COUNT(*) c FROM error_log WHERE resolved=0').c, crit = q1("SELECT COUNT(*) c FROM error_log WHERE resolved=0 AND level='critical'").c;
  const err24 = q1("SELECT COALESCE(SUM(count),0) c FROM error_log WHERE last_at > datetime('now','-24 hours')").c;
  const lagAvg = recent.length ? recent.reduce((a, b) => a + b.lag, 0) / recent.length : 0;
  const rate5 = tot.req ? tot.e5 / tot.req : 0;
  const issues = [];
  if (crit) issues.push({ lv: 'crit', t: `${crit} error${crit > 1 ? 'es críticos' : ' crítico'} sin resolver` });
  if (rate5 > 0.02) issues.push({ lv: 'crit', t: `${(rate5 * 100).toFixed(1)}% de las peticiones de 24 h fallaron en el servidor` });
  if (lagAvg > 200) issues.push({ lv: 'warn', t: 'El servidor responde lento (alta latencia interna)' });
  if (d.total && d.free / d.total < 0.1) issues.push({ lv: 'crit', t: 'Poco espacio en disco' });
  if (mem.rss > 600 * 1048576) issues.push({ lv: 'warn', t: 'Uso de memoria alto' });
  if (!d.backups) issues.push({ lv: 'warn', t: 'Aún no hay copias de seguridad automáticas' });
  if (openErr && !crit) issues.push({ lv: 'info', t: `${openErr} error${openErr > 1 ? 'es' : ''} abierto${openErr > 1 ? 's' : ''} por revisar` });
  const status = issues.some((i) => i.lv === 'crit') ? 'crit' : issues.some((i) => i.lv === 'warn') ? 'warn' : 'ok';
  const restarts7 = q1("SELECT COUNT(*) c FROM sys_events WHERE type='inicio' AND at > datetime('now','-7 days')").c;
  res.json({ status, issues, uptime: Math.round((Date.now() - STARTED) / 1000), node: process.version, pid: process.pid, host: os.hostname().slice(0, 24),
    server: { rss: mem.rss, heap: mem.heapUsed, heapTotal: mem.heapTotal, cpu: Math.round(cpuPct), load: os.loadavg().map((x) => +x.toFixed(2)), cores: os.cpus().length, lagAvg: Math.round(lagAvg), lagPeak, totalmem: os.totalmem(), freemem: os.freemem() },
    disk: { free: d.free, total: d.total, db: d.db, uploads: d.uploads, backups: d.backups, lastBackup: d.lastBackup },
    traffic: { rpm, req24: tot.req, e4: tot.e4, e5: tot.e5, avgMs: tot.req ? Math.round(tot.ms / tot.req) : 0, slow: tot.slow, activeNow: [...active.values()].filter((t) => t > Date.now() - 5 * 60e3).length,
      members: q1("SELECT COUNT(*) c FROM users WHERE status='active'").c },
    errors: { open: openErr, critical: crit, last24: err24, regressions: q1('SELECT COUNT(*) c FROM error_log WHERE resolved=0 AND regression=1').c },
    restarts7, chart: hours.map((h) => ({ hour: h.hour, req: h.req, e5: h.e5, e4: h.e4, errs: h.errs, avg: h.req ? Math.round(h.ms_sum / h.req) : 0 })),
    spark: samples.slice(-60).map((s) => ({ lag: s.lag, rss: Math.round(s.rss / 1048576) })) });
});

r.get('/admin/monitor/errors', adminOnly, (req, res) => {
  const st = { open: 0, resolved: 1, ignored: 2 }[req.query.status] ?? 0; const w = ['e.resolved=?']; const a = [st];
  if (['servidor', 'app'].includes(req.query.source)) { w.push('e.source=?'); a.push(req.query.source); }
  if (['critical', 'error', 'warn'].includes(req.query.level)) { w.push('e.level=?'); a.push(req.query.level); }
  if (req.query.q) { w.push('(e.message LIKE ? OR e.path LIKE ?)'); a.push(`%${cut(req.query.q, 60)}%`, `%${cut(req.query.q, 60)}%`); }
  const items = db.prepare(`SELECT e.*, u.name user_name, (SELECT COUNT(*) FROM error_users x WHERE x.error_id=e.id) users FROM error_log e LEFT JOIN users u ON u.id=e.user_id WHERE ${w.join(' AND ')} ORDER BY CASE e.level WHEN 'critical' THEN 0 WHEN 'error' THEN 1 ELSE 2 END, e.last_at DESC LIMIT 200`).all(...a);
  res.json({ items, counts: { open: q1('SELECT COUNT(*) c FROM error_log WHERE resolved=0').c, resolved: q1('SELECT COUNT(*) c FROM error_log WHERE resolved=1').c, ignored: q1('SELECT COUNT(*) c FROM error_log WHERE resolved=2').c } });
});
r.post('/admin/monitor/errors/:id/status', adminOnly, (req, res) => { const v = { open: 0, resolved: 1, ignored: 2 }[req.body?.status]; if (v === undefined) return res.status(400).json({ error: 'Estado no válido' }); db.prepare('UPDATE error_log SET resolved=? WHERE id=?').run(v, +req.params.id); res.json({ ok: true }); });
r.delete('/admin/monitor/errors', adminOnly, (req, res) => { db.prepare('DELETE FROM error_log WHERE resolved IN (1,2)').run(); res.json({ ok: true }); });

r.get('/admin/monitor/perf', adminOnly, (req, res) => {
  const rows = [...routes.entries()].map(([k, v]) => ({ route: k, n: v.n, e4: v.e4, e5: v.e5, avg: Math.round(v.sum / v.n), p95: Math.round(pct(v.lat, 0.95)), max: Math.round(v.max) }));
  res.json({ since: new Date(STARTED).toISOString(), top: rows.sort((a, b) => b.n - a.n).slice(0, 25), slowest: [...rows].sort((a, b) => b.p95 - a.p95).slice(0, 10), failing: rows.filter((x) => x.e5 || x.e4).sort((a, b) => (b.e5 * 10 + b.e4) - (a.e5 * 10 + a.e4)).slice(0, 10),
    slow: db.prepare('SELECT s.*, u.name user_name FROM slow_log s LEFT JOIN users u ON u.id=s.user_id ORDER BY s.id DESC LIMIT 30').all(), slow_ms: SLOW_MS });
});
r.get('/admin/monitor/events', adminOnly, (req, res) => res.json({ items: db.prepare('SELECT * FROM sys_events ORDER BY id DESC LIMIT 80').all() }));
r.get('/admin/monitor/optimizer', adminOnly, (req, res) => { const O = require('./optimize'); res.json({ last: O.lastRun(), savedBytes: O.savedBytes(), sharp: O.hasSharp(), orphans: O.dryRun(), push: { enabled: require('./push').enabled(), devices: db.prepare('SELECT COUNT(*) c FROM push_subs').get().c, users: db.prepare('SELECT COUNT(DISTINCT user_id) c FROM push_subs').get().c, ...require('./push').stats() } }); });
r.post('/admin/monitor/optimize', adminOnly, (req, res) => { try { res.json(require('./optimize').maintain(true)); } catch (e) { res.status(500).json({ error: e.message }); } });
r.post('/admin/monitor/dbcheck', adminOnly, (req, res) => { // revisión de integridad de la base de datos
  try { const t0 = Date.now(); const rows = db.prepare('PRAGMA quick_check').all().map((x) => Object.values(x)[0]); const ok = rows.length === 1 && rows[0] === 'ok'; event(ok ? 'revisión base de datos' : 'alerta', ok ? 'Revisión de integridad: correcta' : 'Revisión de integridad: ' + rows.slice(0, 3).join('; ')); res.json({ ok, result: rows.slice(0, 5), ms: Date.now() - t0 }); }
  catch (e) { res.status(500).json({ error: 'No se pudo revisar la base de datos' }); }
});
module.exports = { router: r, log, track, start, stop, event };
