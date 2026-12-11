// Notificaciones push reales (Web Push / VAPID). Las llaves se generan solas la primera vez y se guardan en la base de datos.
const { db, getSetting, putSetting } = require('./db');
let wp = null; try { wp = require('web-push'); } catch { console.warn('[push] web-push no está instalado: las notificaciones push quedan desactivadas'); }

let keys = null;
function vapid() {
  if (!wp) return null; if (keys) return keys;
  try {
    let k = getSetting('push.vapid'); k = k ? JSON.parse(k) : null;
    if (!k?.publicKey || !k?.privateKey) { k = wp.generateVAPIDKeys(); putSetting('push.vapid', JSON.stringify(k)); console.log('[push] llaves VAPID creadas'); }
    const base = process.env.APP_URL || 'https://radicalapparel.club';
    wp.setVapidDetails(/^https:/.test(base) ? base : 'mailto:' + (process.env.OWNER_EMAIL || 'admin@example.com'), k.publicKey, k.privateKey);
    keys = k;
  } catch (e) { console.error('[push] error de llaves:', e.message); }
  return keys;
}
const publicKey = () => vapid()?.publicKey || null;

function subscribe(userId, sub, agent = '') {
  if (!sub?.endpoint || !sub.keys?.p256dh || !sub.keys?.auth || !/^https:\/\//.test(sub.endpoint) || sub.endpoint.length > 600) return false;
  db.prepare(`INSERT INTO push_subs(user_id,endpoint,p256dh,auth,agent) VALUES(?,?,?,?,?)
    ON CONFLICT(endpoint) DO UPDATE SET user_id=excluded.user_id,p256dh=excluded.p256dh,auth=excluded.auth,agent=excluded.agent`)
    .run(userId, sub.endpoint, sub.keys.p256dh, sub.keys.auth, String(agent).slice(0, 160));
  return true;
}
const unsubscribe = (userId, endpoint) => db.prepare('DELETE FROM push_subs WHERE user_id=? AND endpoint=?').run(userId, String(endpoint || ''));
const count = (userId) => db.prepare('SELECT COUNT(*) c FROM push_subs WHERE user_id=?').get(userId).c;

const TITLES = { message: 'Mensaje nuevo', like: 'RADICAL', comment: 'Nuevo comentario', follow: 'Nuevo seguidor', alert: 'Alerta del sistema', badge: 'Nueva insignia', report: 'Nuevo reporte', pending: 'Solicitud pendiente', pago: 'Membresía' };
let stats = { sent: 0, failed: 0, removed: 0 };
// envío silencioso: nunca interrumpe la acción que originó el aviso
function send(userId, type, text, link = '') {
  if (!wp || !vapid()) return;
  let subs; try { subs = db.prepare('SELECT * FROM push_subs WHERE user_id=?').all(userId); } catch { return; }
  if (!subs.length) return;
  const unread = (() => { try { return db.prepare('SELECT COUNT(*) c FROM notifications WHERE user_id=? AND read=0').get(userId).c; } catch { return 1; } })();
  const payload = JSON.stringify({ title: TITLES[type] || 'RADICAL', body: String(text).slice(0, 140), url: link ? '/' + link : '/#/notificaciones', tag: type + ':' + (link || ''), badge: unread });
  for (const s of subs) {
    wp.sendNotification({ endpoint: s.endpoint, keys: { p256dh: s.p256dh, auth: s.auth } }, payload, { TTL: 3600 * 12, urgency: type === 'message' ? 'high' : 'normal' })
      .then(() => { stats.sent++; db.prepare("UPDATE push_subs SET last_ok=datetime('now') WHERE id=?").run(s.id); })
      .catch((e) => { stats.failed++; if (e.statusCode === 404 || e.statusCode === 410) { db.prepare('DELETE FROM push_subs WHERE id=?').run(s.id); stats.removed++; } });
  }
}
module.exports = { publicKey, subscribe, unsubscribe, send, count, stats: () => stats, enabled: () => !!wp };
