// Gestión de pagos: membresía mensual, comprobantes, aprobación, recordatorios, resumen de ingresos.
// Montos en centavos (enteros). Fechas "YYYY-MM-DD" en la zona horaria del gimnasio.
const express = require('express');
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const { db, getSetting, putSetting } = require('./db');
const { upload, clean, audit, UPLOADS } = require('./common');
const L = require('./lib');
const r = express.Router();

// ---------------------------------------------------------------- utilidades
const cfg = () => ({
  symbol: getSetting('pay.symbol') || getSetting('store.currency') || '$',
  instructions: getSetting('pay.instructions') || getSetting('store.payment_info') || '',
  remind_days: Math.min(30, Math.max(1, parseInt(getSetting('pay.remind_days'), 10) || 5)),
  admin_review: getSetting('pay.admin_review') !== '0', // por defecto los administradores también gestionan pagos
  auto_remind: getSetting('pay.auto_remind') !== '0',
  methods: (getSetting('pay.methods') || 'Transferencia,Depósito,Efectivo,Otro').split(',').map((x) => x.trim()).filter(Boolean),
});
const cents = (v) => { const n = Math.round(parseFloat(String(v ?? '').replace(',', '.')) * 100); return Number.isFinite(n) && n >= 0 && n <= 100000000 ? n : null; };
const isDay = (s) => /^\d{4}-\d{2}-\d{2}$/.test(String(s || '')) && !isNaN(new Date(s + 'T00:00:00Z'));
const diffDays = (a, b) => Math.round((new Date(a + 'T00:00:00Z') - new Date(b + 'T00:00:00Z')) / 864e5);
function addMonths(s, n) {
  const [y, m, d] = s.split('-').map(Number); const t = new Date(Date.UTC(y, m - 1 + n, 1));
  const last = new Date(Date.UTC(t.getUTCFullYear(), t.getUTCMonth() + 1, 0)).getUTCDate();
  t.setUTCDate(Math.min(d, last)); return t.toISOString().slice(0, 10);
}
const periodEnd = (start, dur, unit) => L.addDays(unit === 'days' ? L.addDays(start, dur) : addMonths(start, dur), -1);
const rcNo = (id) => 'RC-' + String(id).padStart(6, '0');

const canManage = (u) => u.role === 'owner' || (u.role === 'admin' && cfg().admin_review);
const mgr = (req, res, next) => (canManage(req.user) ? next() : res.status(403).json({ error: 'Sin permiso' }));
const ownerOnly = (req, res, next) => (req.user.role === 'owner' ? next() : res.status(403).json({ error: 'Solo el dueño puede hacer esto' }));

// vigencia efectiva = max(fecha base manual, fin del último periodo aprobado)
function paidUntil(uid, excludeId = 0) {
  const base = db.prepare('SELECT base_until FROM pay_members WHERE user_id=?').get(uid)?.base_until || null;
  const pay = db.prepare("SELECT MAX(period_end) m FROM payments WHERE user_id=? AND status='approved' AND id<>?").get(uid, excludeId)?.m || null;
  return [base, pay].filter(Boolean).sort().pop() || null;
}
function stateOf(until, exempt, today, remind) {
  if (exempt) return { key: 'exento', left: null };
  if (!until) return { key: 'sin_pago', left: null };
  const left = diffDays(until, today);
  if (left < 0) return { key: 'vencido', left };
  if (left <= remind) return { key: 'por_vencer', left };
  return { key: 'al_dia', left };
}
const billable = (u) => u.role === 'user' && u.status === 'active';
function priceOf(pm, plan) { return pm?.custom_price_c ?? plan?.price_c ?? 0; }
function mainPlan() { return db.prepare('SELECT * FROM pay_plans WHERE active=1 ORDER BY sort, id LIMIT 1').get(); }

function memberRows() {
  const c = cfg(), today = L.todayStr();
  const users = db.prepare("SELECT id,name,username,avatar,role,status,phone,created_at FROM users WHERE role='user' AND status='active' ORDER BY name COLLATE NOCASE").all();
  const pms = Object.fromEntries(db.prepare('SELECT * FROM pay_members').all().map((x) => [x.user_id, x]));
  const plans = Object.fromEntries(db.prepare('SELECT * FROM pay_plans').all().map((x) => [x.id, x]));
  const pend = Object.fromEntries(db.prepare("SELECT user_id, COUNT(*) c FROM payments WHERE status='pending' GROUP BY user_id").all().map((x) => [x.user_id, x.c]));
  const last = Object.fromEntries(db.prepare("SELECT user_id, MAX(paid_on) d FROM payments WHERE status='approved' GROUP BY user_id").all().map((x) => [x.user_id, x.d]));
  const dflt = mainPlan();
  return users.map((u) => {
    const pm = pms[u.id]; const until = paidUntil(u.id); const st = stateOf(until, pm?.exempt, today, c.remind_days);
    const plan = plans[pm?.plan_id] || dflt;
    return { id: u.id, name: u.name, username: u.username, avatar: u.avatar, phone: u.phone || '', state: st.key, left: st.left, until, exempt: !!pm?.exempt, note: pm?.note || '',
      price_c: priceOf(pm, plan), custom: pm?.custom_price_c ?? null, plan_id: plan?.id || null, plan_name: plan?.name || '', pending: pend[u.id] || 0, last_paid: last[u.id] || null };
  });
}

function payOut(p, withUser) {
  const o = { id: p.id, no: rcNo(p.id), user_id: p.user_id, plan_name: p.plan_name, amount_c: p.amount_c, method: p.method, reference: p.reference, proof: p.proof, note: p.note, status: p.status,
    paid_on: p.paid_on, period_start: p.period_start, period_end: p.period_end, source: p.source, created_at: p.created_at, reviewed_at: p.reviewed_at, reject_reason: p.reject_reason, dur: p.dur, unit: p.unit };
  if (withUser) {
    const u = db.prepare('SELECT name,username,avatar FROM users WHERE id=?').get(p.user_id) || {};
    o.user = { id: p.user_id, name: u.name, username: u.username, avatar: u.avatar };
    o.reviewer = p.reviewed_by ? db.prepare('SELECT name FROM users WHERE id=?').get(p.reviewed_by)?.name : null;
    o.dup = (p.proof_hash && db.prepare("SELECT COUNT(*) c FROM payments WHERE proof_hash=? AND id<>? AND status IN ('pending','approved')").get(p.proof_hash, p.id).c > 0)
      || (p.reference && db.prepare("SELECT COUNT(*) c FROM payments WHERE reference=? AND id<>? AND status IN ('pending','approved')").get(p.reference, p.id).c > 0) || false;
  }
  return o;
}
const fmt = (c) => `${cfg().symbol}${(c / 100).toFixed(2)}`;
const reviewers = () => db.prepare("SELECT id FROM users WHERE status='active' AND (role='owner' OR (role='admin' AND ?))").all(cfg().admin_review ? 1 : 0).map((x) => x.id);

// ---------------------------------------------------------------- público (página del gimnasio)
const pub = express.Router();
pub.get('/public/plans', (req, res) => {
  const act = db.prepare('SELECT * FROM pay_plans WHERE active=1').all();
  const min = (a) => (a.length ? Math.min(...a.map((p) => p.price_c)) : null);
  res.set('Cache-Control', 'public, max-age=300');
  res.json({ symbol: cfg().symbol, monthly: min(act.filter((p) => p.unit === 'months' && p.dur === 1)), daily: min(act.filter((p) => p.unit === 'days' && p.dur === 1)) });
});

// ---------------------------------------------------------------- miembro
function myStatus(u) {
  const c = cfg(), today = L.todayStr(); const pm = db.prepare('SELECT * FROM pay_members WHERE user_id=?').get(u.id);
  const until = paidUntil(u.id); const st = stateOf(until, pm?.exempt, today, c.remind_days);
  const plan = (pm?.plan_id && db.prepare('SELECT * FROM pay_plans WHERE id=?').get(pm.plan_id)) || mainPlan();
  const pending = db.prepare("SELECT COUNT(*) c FROM payments WHERE user_id=? AND status='pending'").get(u.id).c;
  const rejected = db.prepare("SELECT * FROM payments WHERE user_id=? ORDER BY id DESC LIMIT 1").get(u.id);
  return { applies: u.role === 'user', state: st.key, left: st.left, until, price_c: priceOf(pm, plan), plan_id: plan?.id || null, pending,
    last_rejected: rejected && rejected.status === 'rejected' ? { reason: rejected.reject_reason, at: rejected.reviewed_at } : null };
}
r.get('/pagos/me', (req, res) => {
  const c = cfg();
  res.json({ config: { symbol: c.symbol, instructions: c.instructions, methods: c.methods, remind_days: c.remind_days }, status: myStatus(req.user),
    plans: db.prepare('SELECT id,name,price_c,dur,unit FROM pay_plans WHERE active=1 ORDER BY sort,id').all(),
    payments: db.prepare('SELECT * FROM payments WHERE user_id=? ORDER BY id DESC LIMIT 60').all(req.user.id).map((p) => payOut(p)) });
});
// resumen mínimo para el aviso del inicio
r.get('/pagos/banner', (req, res) => { const s = myStatus(req.user); res.json({ applies: s.applies, state: s.state, left: s.left, until: s.until, pending: s.pending, rejected: !!s.last_rejected && s.state !== 'al_dia' }); });

r.post('/pagos/submit', upload.single('proof'), (req, res) => {
  const f = req.file; const drop = () => f && fs.unlink(f.path, () => {});
  if (req.user.role !== 'user') { drop(); return res.status(400).json({ error: 'Tu cuenta no tiene membresía que pagar' }); }
  if (!f) return res.status(400).json({ error: 'Adjunta la foto del comprobante' });
  if (/\.(mp4|mov|webm|m4v)$/i.test(f.filename)) { drop(); return res.status(400).json({ error: 'El comprobante debe ser una imagen' }); }
  const b = req.body || {};
  const plan = db.prepare('SELECT * FROM pay_plans WHERE id=? AND active=1').get(+b.plan_id) || mainPlan();
  if (!plan) { drop(); return res.status(400).json({ error: 'No hay planes disponibles' }); }
  const pm = db.prepare('SELECT * FROM pay_members WHERE user_id=?').get(req.user.id);
  let amount = cents(b.amount);
  if (String(b.amount ?? '').trim() !== '' && (amount == null || amount <= 0)) { drop(); return res.status(400).json({ error: 'Monto no válido' }); }
  if (amount == null || amount <= 0) amount = priceOf(pm, plan);
  const paid_on = isDay(b.paid_on) && b.paid_on <= L.addDays(L.todayStr(), 1) ? b.paid_on : L.todayStr();
  const hash = crypto.createHash('sha1').update(fs.readFileSync(f.path)).digest('hex');
  if (db.prepare("SELECT 1 FROM payments WHERE proof_hash=? AND status IN ('pending','approved')").get(hash)) { drop(); return res.status(409).json({ error: 'Este comprobante ya fue enviado antes' }); }
  if (db.prepare("SELECT COUNT(*) c FROM payments WHERE user_id=? AND status='pending'").get(req.user.id).c >= 3) { drop(); return res.status(429).json({ error: 'Ya tienes comprobantes en revisión. Espera la respuesta.' }); }
  const id = db.prepare('INSERT INTO payments(user_id,plan_id,plan_name,dur,unit,amount_c,method,reference,proof,proof_hash,note,paid_on,source) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)')
    .run(req.user.id, plan.id, plan.name, plan.dur, plan.unit, amount, clean(b.method, 40), clean(b.reference, 60), '/uploads/' + f.filename, hash, clean(b.note, 300), paid_on, 'member').lastInsertRowid;
  reviewers().forEach((rid) => L.notify(rid, 'pago', `💳 ${req.user.name} envió un comprobante de ${fmt(amount)}`, '#/admin/pagos', req.user.id));
  res.json({ ok: true, id });
});
r.post('/pagos/:id/cancel', (req, res) => {
  const p = db.prepare("SELECT * FROM payments WHERE id=? AND user_id=? AND status='pending'").get(+req.params.id, req.user.id);
  if (!p) return res.status(404).json({ error: 'No encontrado' });
  db.prepare("UPDATE payments SET status='void', reviewed_at=datetime('now'), reject_reason='Cancelado por el miembro' WHERE id=?").run(p.id);
  res.json({ ok: true });
});
r.get('/pagos/receipt/:id', (req, res) => {
  const p = db.prepare('SELECT * FROM payments WHERE id=?').get(+req.params.id);
  if (!p || p.status !== 'approved' || (p.user_id !== req.user.id && !canManage(req.user))) return res.status(404).json({ error: 'Recibo no encontrado' });
  res.json({ ...payOut(p, true), symbol: cfg().symbol, gym: 'RADICAL CLUB' });
});

// ---------------------------------------------------------------- gestión
const A = express.Router(); A.use(mgr);

A.get('/badge', (req, res) => res.json({ pending: db.prepare("SELECT COUNT(*) c FROM payments WHERE status='pending'").get().c }));
A.get('/summary', (req, res) => {
  const c = cfg(), today = L.todayStr(), month = today.slice(0, 7), prev = (() => { const [y, m] = month.split('-').map(Number); return new Date(Date.UTC(y, m - 2, 1)).toISOString().slice(0, 7); })();
  const sum = (where, ...a) => db.prepare(`SELECT COALESCE(SUM(amount_c),0) s, COUNT(*) n FROM payments WHERE status='approved' AND ${where}`).get(...a);
  const rows = memberRows(); const bill = rows.filter((x) => !x.exempt);
  const by = (k) => bill.filter((x) => x.state === k);
  const expected = bill.reduce((s, x) => s + x.price_c, 0);
  const owed = bill.filter((x) => ['vencido', 'sin_pago', 'por_vencer'].includes(x.state)).reduce((s, x) => s + x.price_c, 0);
  const months = []; for (let i = 11; i >= 0; i--) { const [y, m] = month.split('-').map(Number); const k = new Date(Date.UTC(y, m - 1 - i, 1)).toISOString().slice(0, 7); months.push({ m: k, total_c: sum('substr(paid_on,1,7)=?', k).s, n: sum('substr(paid_on,1,7)=?', k).n }); }
  const paidThisMonth = db.prepare("SELECT COUNT(DISTINCT user_id) c FROM payments WHERE status='approved' AND substr(paid_on,1,7)=?").get(month).c;
  res.json({ symbol: c.symbol, today, month, income_month: sum('substr(paid_on,1,7)=?', month), income_prev: sum('substr(paid_on,1,7)=?', prev), income_year: sum('substr(paid_on,1,4)=?', month.slice(0, 4)), income_total: sum('1=1'),
    expected_c: expected, owed_c: owed, collection: bill.length ? Math.round(paidThisMonth / bill.length * 100) : 0, paid_this_month: paidThisMonth,
    counts: { total: rows.length, al_dia: by('al_dia').length, por_vencer: by('por_vencer').length, vencido: by('vencido').length, sin_pago: by('sin_pago').length, exento: rows.length - bill.length },
    pending: db.prepare("SELECT COUNT(*) c FROM payments WHERE status='pending'").get().c, months,
    methods: db.prepare("SELECT COALESCE(NULLIF(method,''),'Sin indicar') method, SUM(amount_c) total_c, COUNT(*) n FROM payments WHERE status='approved' AND substr(paid_on,1,7)=? GROUP BY 1 ORDER BY 2 DESC").all(month),
    plans: db.prepare("SELECT COALESCE(NULLIF(plan_name,''),'Manual') plan, SUM(amount_c) total_c, COUNT(*) n FROM payments WHERE status='approved' AND substr(paid_on,1,7)=? GROUP BY 1 ORDER BY 2 DESC").all(month),
    upcoming: by('por_vencer').sort((a, b) => a.left - b.left).slice(0, 8), overdue: bill.filter((x) => x.state === 'vencido').sort((a, b) => a.left - b.left).slice(0, 8) });
});

A.get('/members', (req, res) => {
  const f = String(req.query.filter || ''), q = String(req.query.q || '').toLowerCase().trim();
  let rows = memberRows();
  if (f === 'revision') rows = rows.filter((x) => x.pending); else if (f) rows = rows.filter((x) => x.state === f);
  if (q) rows = rows.filter((x) => (x.name + ' ' + x.username).toLowerCase().includes(q));
  const order = { vencido: 0, sin_pago: 1, por_vencer: 2, al_dia: 3, exento: 4 };
  rows.sort((a, b) => order[a.state] - order[b.state] || (a.left ?? 0) - (b.left ?? 0));
  res.json({ items: rows, symbol: cfg().symbol });
});

A.get('/payments', (req, res) => {
  const where = [], args = []; const s = String(req.query.status || '');
  if (['pending', 'approved', 'rejected', 'void'].includes(s)) { where.push('p.status=?'); args.push(s); }
  if (+req.query.user) { where.push('p.user_id=?'); args.push(+req.query.user); }
  if (isDay(req.query.from)) { where.push('p.paid_on>=?'); args.push(req.query.from); }
  if (isDay(req.query.to)) { where.push('p.paid_on<=?'); args.push(req.query.to); }
  const q = String(req.query.q || '').trim(); if (q) { where.push('(u.name LIKE ? OR u.username LIKE ? OR p.reference LIKE ?)'); args.push(`%${q}%`, `%${q}%`, `%${q}%`); }
  const rows = db.prepare(`SELECT p.* FROM payments p JOIN users u ON u.id=p.user_id ${where.length ? 'WHERE ' + where.join(' AND ') : ''} ORDER BY ${s === 'pending' ? 'p.id ASC' : 'p.id DESC'} LIMIT 300`).all(...args);
  res.json({ items: rows.map((p) => payOut(p, true)), symbol: cfg().symbol });
});

// calcula el periodo que cubriría un pago (extiende si aún hay vigencia)
function planPeriod(uid, paid_on, dur, unit, excludeId, startOverride) {
  const until = paidUntil(uid, excludeId); let start;
  if (startOverride) start = startOverride; else start = until && L.addDays(until, 1) > paid_on ? L.addDays(until, 1) : paid_on;
  return { start, end: periodEnd(start, dur, unit) };
}
A.post('/payments/:id/approve', (req, res) => {
  const p = db.prepare("SELECT * FROM payments WHERE id=? AND status='pending'").get(+req.params.id);
  if (!p) return res.status(404).json({ error: 'El comprobante ya fue revisado' });
  const b = req.body || {}; let amount = cents(b.amount); if (amount == null || amount <= 0) amount = p.amount_c;
  let { plan_name, dur, unit, plan_id } = p;
  if (+b.plan_id && +b.plan_id !== p.plan_id) { const pl = db.prepare('SELECT * FROM pay_plans WHERE id=?').get(+b.plan_id); if (pl) ({ name: plan_name, dur, unit, id: plan_id } = pl); }
  const { start, end } = planPeriod(p.user_id, p.paid_on || L.todayStr(), dur, unit, p.id, isDay(b.start) ? b.start : null);
  db.prepare("UPDATE payments SET status='approved', amount_c=?, plan_id=?, plan_name=?, dur=?, unit=?, period_start=?, period_end=?, reviewed_by=?, reviewed_at=datetime('now'), reject_reason='' WHERE id=?")
    .run(amount, plan_id, plan_name, dur, unit, start, end, req.user.id, p.id);
  audit(req, 'pago.aprobar', p.id);
  L.notify(p.user_id, 'pago', `✅ Pago aprobado (${fmt(amount)}). Tu membresía está activa hasta el ${end}.`, '#/membresia', req.user.id);
  res.json({ ok: true, period_start: start, period_end: end });
});
A.post('/payments/:id/reject', (req, res) => {
  const p = db.prepare("SELECT * FROM payments WHERE id=? AND status='pending'").get(+req.params.id);
  if (!p) return res.status(404).json({ error: 'El comprobante ya fue revisado' });
  const reason = clean((req.body || {}).reason, 200) || 'Comprobante no válido';
  db.prepare("UPDATE payments SET status='rejected', reject_reason=?, reviewed_by=?, reviewed_at=datetime('now') WHERE id=?").run(reason, req.user.id, p.id);
  audit(req, 'pago.rechazar', p.id);
  L.notify(p.user_id, 'pago', `❌ Tu comprobante fue rechazado: ${reason}. Vuelve a enviarlo desde Mi membresía.`, '#/membresia', req.user.id);
  res.json({ ok: true });
});
A.post('/payments/:id/void', ownerOnly, (req, res) => {
  const p = db.prepare("SELECT * FROM payments WHERE id=? AND status='approved'").get(+req.params.id);
  if (!p) return res.status(404).json({ error: 'No encontrado' });
  db.prepare("UPDATE payments SET status='void', reviewed_by=?, reviewed_at=datetime('now'), reject_reason=? WHERE id=?").run(req.user.id, clean((req.body || {}).reason, 200) || 'Anulado por el dueño', p.id);
  audit(req, 'pago.anular', p.id); res.json({ ok: true });
});
// pago registrado a mano (efectivo en recepción, etc.): queda aprobado
A.post('/manual', (req, res) => {
  const b = req.body || {}; const u = db.prepare("SELECT * FROM users WHERE id=? AND role='user'").get(+b.user_id);
  if (!u) return res.status(404).json({ error: 'Miembro no encontrado' });
  const plan = db.prepare('SELECT * FROM pay_plans WHERE id=?').get(+b.plan_id) || mainPlan(); if (!plan) return res.status(400).json({ error: 'No hay planes' });
  const pm = db.prepare('SELECT * FROM pay_members WHERE user_id=?').get(u.id);
  let amount = cents(b.amount); if (amount == null || amount <= 0) amount = priceOf(pm, plan);
  const paid_on = isDay(b.paid_on) ? b.paid_on : L.todayStr();
  const { start, end } = planPeriod(u.id, paid_on, plan.dur, plan.unit, 0, isDay(b.start) ? b.start : null);
  const id = db.prepare("INSERT INTO payments(user_id,plan_id,plan_name,dur,unit,amount_c,method,reference,note,status,paid_on,period_start,period_end,source,reviewed_by,reviewed_at) VALUES(?,?,?,?,?,?,?,?,?,'approved',?,?,?,'manual',?,datetime('now'))")
    .run(u.id, plan.id, plan.name, plan.dur, plan.unit, amount, clean(b.method, 40) || 'Efectivo', clean(b.reference, 60), clean(b.note, 300), paid_on, start, end, req.user.id).lastInsertRowid;
  audit(req, 'pago.manual', id);
  L.notify(u.id, 'pago', `✅ Registramos tu pago de ${fmt(amount)}. Membresía activa hasta el ${end}.`, '#/membresia', req.user.id);
  res.json({ ok: true, id, period_end: end });
});
A.post('/members/:uid', (req, res) => {
  const uid = +req.params.uid; const u = db.prepare("SELECT id FROM users WHERE id=? AND role='user'").get(uid); if (!u) return res.status(404).json({ error: 'Miembro no encontrado' });
  const b = req.body || {}; const cur = db.prepare('SELECT * FROM pay_members WHERE user_id=?').get(uid) || { user_id: uid, base_until: null, custom_price_c: null, exempt: 0, note: '', plan_id: null };
  if ('custom_price' in b) cur.custom_price_c = String(b.custom_price).trim() === '' ? null : cents(b.custom_price);
  if ('exempt' in b) cur.exempt = b.exempt ? 1 : 0;
  if ('note' in b) cur.note = clean(b.note, 300);
  if ('plan_id' in b) cur.plan_id = db.prepare('SELECT id FROM pay_plans WHERE id=?').get(+b.plan_id)?.id || null;
  if ('until' in b) { if (b.until === '' || b.until === null) cur.base_until = null; else if (isDay(b.until)) cur.base_until = b.until; else return res.status(400).json({ error: 'Fecha no válida' }); }
  db.prepare('INSERT INTO pay_members(user_id,base_until,custom_price_c,exempt,note,plan_id) VALUES(?,?,?,?,?,?) ON CONFLICT(user_id) DO UPDATE SET base_until=excluded.base_until, custom_price_c=excluded.custom_price_c, exempt=excluded.exempt, note=excluded.note, plan_id=excluded.plan_id')
    .run(uid, cur.base_until, cur.custom_price_c, cur.exempt, cur.note, cur.plan_id);
  audit(req, 'pago.miembro', uid); res.json({ ok: true });
});
// asigna una fecha de vencimiento a los miembros que aún no tienen ninguna (para arrancar el sistema con socios existentes)
A.post('/init', (req, res) => {
  const until = (req.body || {}).until; if (!isDay(until)) return res.status(400).json({ error: 'Indica una fecha válida' });
  let n = 0;
  memberRows().filter((x) => !x.until && !x.exempt && !x.pending).forEach((x) => {
    db.prepare('INSERT INTO pay_members(user_id,base_until) VALUES(?,?) ON CONFLICT(user_id) DO UPDATE SET base_until=excluded.base_until').run(x.id, until); n++;
  });
  audit(req, 'pago.init', until); res.json({ ok: true, n });
});
function remindText(row) {
  const price = fmt(row.price_c);
  if (row.state === 'vencido') return `⏰ Tu membresía venció el ${row.until}. Renueva (${price}) y sube tu comprobante en Mi membresía.`;
  if (row.state === 'sin_pago') return `⏰ Aún no registras el pago de tu membresía (${price}). Súbelo en Mi membresía.`;
  return row.left === 0 ? `⏰ Tu membresía vence hoy. Renueva (${price}) y sube tu comprobante.` : `⏰ Tu membresía vence en ${row.left} día${row.left === 1 ? '' : 's'} (${row.until}). Renueva (${price}) y sube tu comprobante.`;
}
A.post('/remind', (req, res) => {
  const b = req.body || {}; let rows = memberRows();
  if (+b.user_id) rows = rows.filter((x) => x.id === +b.user_id);
  else if (['vencido', 'por_vencer', 'sin_pago'].includes(b.segment)) rows = rows.filter((x) => x.state === b.segment);
  else return res.status(400).json({ error: 'Indica a quién recordar' });
  rows = rows.filter((x) => !x.exempt && ['vencido', 'por_vencer', 'sin_pago'].includes(x.state));
  rows.forEach((x) => L.notify(x.id, 'pago', remindText(x), '#/membresia', req.user.id));
  audit(req, 'pago.recordar', b.user_id || b.segment); res.json({ ok: true, n: rows.length });
});

// planes y ajustes (solo dueño)
A.get('/plans', (req, res) => res.json({ items: db.prepare('SELECT * FROM pay_plans ORDER BY sort,id').all() }));
A.post('/plans', ownerOnly, (req, res) => {
  const b = req.body || {}; const name = clean(b.name, 40), price = cents(b.price), dur = Math.min(120, Math.max(1, parseInt(b.dur, 10) || 1)), unit = b.unit === 'days' ? 'days' : 'months';
  if (!name || price == null) return res.status(400).json({ error: 'Nombre y precio válidos' });
  const sort = (db.prepare('SELECT MAX(sort) m FROM pay_plans').get().m || 0) + 1;
  if (+b.id) { db.prepare('UPDATE pay_plans SET name=?, price_c=?, dur=?, unit=?, active=? WHERE id=?').run(name, price, dur, unit, b.active === false || b.active === 0 ? 0 : 1, +b.id); }
  else db.prepare('INSERT INTO pay_plans(name,price_c,dur,unit,sort) VALUES(?,?,?,?,?)').run(name, price, dur, unit, sort);
  audit(req, 'pago.plan', name); res.json({ ok: true });
});
A.delete('/plans/:id', ownerOnly, (req, res) => {
  const id = +req.params.id; if (db.prepare('SELECT COUNT(*) c FROM pay_plans WHERE active=1 AND id<>?').get(id).c < 1) return res.status(400).json({ error: 'Debe quedar al menos un plan activo' });
  db.prepare('UPDATE pay_plans SET active=0 WHERE id=?').run(id); res.json({ ok: true });
});
A.get('/settings', ownerOnly, (req, res) => res.json(cfg()));
A.put('/settings', ownerOnly, (req, res) => {
  const b = req.body || {};
  if ('symbol' in b) putSetting('pay.symbol', clean(b.symbol, 5) || '$');
  if ('instructions' in b) putSetting('pay.instructions', clean(b.instructions, 1200));
  if ('remind_days' in b) putSetting('pay.remind_days', Math.min(30, Math.max(1, parseInt(b.remind_days, 10) || 5)));
  if ('admin_review' in b) putSetting('pay.admin_review', b.admin_review ? '1' : '0');
  if ('auto_remind' in b) putSetting('pay.auto_remind', b.auto_remind ? '1' : '0');
  if ('methods' in b) putSetting('pay.methods', clean(b.methods, 200));
  audit(req, 'pago.ajustes'); res.json(cfg());
});
A.get('/export.csv', (req, res) => {
  const q = (v) => `"${String(v ?? '').replace(/"/g, '""')}"`; const sym = cfg().symbol;
  const rows = db.prepare("SELECT p.*, u.name FROM payments p JOIN users u ON u.id=p.user_id WHERE p.status='approved' ORDER BY p.paid_on DESC, p.id DESC").all();
  const out = ['Recibo,Miembro,Fecha de pago,Plan,Monto,Método,Referencia,Desde,Hasta,Origen'].concat(rows.map((p) => [rcNo(p.id), p.name, p.paid_on, p.plan_name, (p.amount_c / 100).toFixed(2), p.method, p.reference, p.period_start, p.period_end, p.source].map(q).join(',')));
  res.set({ 'Content-Type': 'text/csv; charset=utf-8', 'Content-Disposition': `attachment; filename="pagos-${L.todayStr()}.csv"` }).send('﻿' + out.join('\n') + `\n"Moneda: ${sym}"\n`);
});
r.use('/pagos/admin', A);

// ---------------------------------------------------------------- recordatorios automáticos
function runReminders(force) {
  if (!cfg().auto_remind) return 0;
  const hour = +new Date().toLocaleString('en-GB', { timeZone: process.env.TZ_GYM || 'America/Guayaquil', hour: '2-digit', hour12: false });
  if (!force && (hour < 8 || hour > 20)) return 0; // no avisar de madrugada
  let n = 0;
  for (const x of memberRows()) {
    if (x.exempt || !x.until || x.pending || !['por_vencer', 'vencido'].includes(x.state)) continue;
    const l = x.left; const kind = l < 0 ? (l <= -14 ? 'o14' : l <= -7 ? 'o7' : 'o1') : l === 0 ? 'd0' : l <= 2 ? 'd2' : 'pre';
    if (db.prepare('SELECT 1 FROM pay_reminders WHERE user_id=? AND due=? AND kind=?').get(x.id, x.until, kind)) continue;
    db.prepare('INSERT OR IGNORE INTO pay_reminders(user_id,due,kind) VALUES(?,?,?)').run(x.id, x.until, kind);
    L.notify(x.id, 'pago', remindText(x), '#/membresia'); n++;
  }
  // resumen diario para quienes gestionan los pagos: vencidos, por vencer y comprobantes pendientes
  const rows = memberRows().filter((x) => !x.exempt);
  const over = rows.filter((x) => x.state === 'vencido').length, soon = rows.filter((x) => x.state === 'por_vencer').length, none = rows.filter((x) => x.state === 'sin_pago').length;
  const pend = db.prepare("SELECT COUNT(*) c FROM payments WHERE status='pending'").get().c;
  if (over + soon + none + pend > 0) {
    const day = L.todayStr(); const bits = [];
    if (over) bits.push(`${over} vencido${over === 1 ? '' : 's'}`); if (soon) bits.push(`${soon} por vencer`); if (none) bits.push(`${none} sin pago`); if (pend) bits.push(`${pend} comprobante${pend === 1 ? '' : 's'} por revisar`);
    for (const rid of reviewers()) {
      if (db.prepare("SELECT 1 FROM pay_reminders WHERE user_id=? AND due=? AND kind='adm'").get(rid, day)) continue;
      db.prepare("INSERT OR IGNORE INTO pay_reminders(user_id,due,kind) VALUES(?,?,'adm')").run(rid, day);
      L.notify(rid, 'pago', `💳 Pagos de hoy: ${bits.join(' · ')}`, '#/admin/pagos'); n++;
    }
  }
  db.prepare("DELETE FROM pay_reminders WHERE at < datetime('now','-400 days')").run();
  return n;
}
let timer;
function start() { timer = setInterval(() => { try { runReminders(); } catch (e) { console.error('[pagos]', e.message); } }, 60 * 60 * 1000); timer.unref(); setTimeout(() => { try { runReminders(); } catch {} }, 20000).unref(); }

module.exports = { router: r, publicRouter: pub, start, runReminders, paidUntil, addMonths, periodEnd };
