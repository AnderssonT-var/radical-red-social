// Resumen de SOLO LECTURA para el Panel de Tovel (panel.tovelsoftware.com).
// No cambia nada: solo hace consultas SELECT. Pide la clave del panel en la cabecera X-Panel-Clave;
// aquí solo vive su huella SHA-256 (server/panel-tovel.json, o la variable PANEL_TOVEL_HASH).
// Sin huella configurada, la ruta responde 403 siempre.
// Contrato: { ok, sistema, version, fecha, avisos, cifras[], listas[] }.
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const { db } = require('./db');

const VERSION = (() => { try { return require('../package.json').version; } catch { return ''; } })();
const HUELLA = (() => {
  const env = String(process.env.PANEL_TOVEL_HASH || '').trim().toLowerCase();
  if (/^[a-f0-9]{64}$/.test(env)) return env;
  try {
    const v = String(JSON.parse(fs.readFileSync(path.join(__dirname, 'panel-tovel.json'), 'utf8')).sha256 || '').toLowerCase();
    return /^[a-f0-9]{64}$/.test(v) ? v : '';
  } catch { return ''; }
})();

function permitido(req) {
  const clave = String(req.headers['x-panel-clave'] || '');
  if (!HUELLA || clave.length < 32 || clave.length > 200) return false;
  return crypto.timingSafeEqual(crypto.createHash('sha256').update(clave).digest(), Buffer.from(HUELLA, 'hex'));
}

const txt = (v, n = 150) => String(v ?? '').replace(/\s+/g, ' ').trim().slice(0, n);
const usd = (centavos) => '$' + ((+centavos || 0) / 100).toFixed(2).replace('.', ',');
// La base guarda las fechas en UTC ("AAAA-MM-DD HH:MM:SS"); se muestran en hora de Ecuador.
const fmt = new Intl.DateTimeFormat('es-EC', { timeZone: 'America/Guayaquil', day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit', hour12: false });
const hora = (utc) => { if (!utc) return ''; const d = new Date(String(utc).replace(' ', 'T') + (/[zZ]|[+-]\d\d:?\d\d$/.test(String(utc)) ? '' : 'Z')); return Number.isNaN(+d) ? '' : fmt.format(d).replace(',', ''); };
// Cada consulta va protegida: si una tabla aún no existe, esa cifra simplemente no sale.
const uno = (sql, ...p) => { try { const r = db.prepare(sql).get(...p); return r ? Object.values(r)[0] : null; } catch { return null; } };
const filas = (sql, ...p) => { try { return db.prepare(sql).all(...p); } catch { return []; } };

module.exports = function panelTovel(req, res) {
  res.set({ 'Cache-Control': 'no-store', 'X-Robots-Tag': 'noindex, nofollow' });
  if (!permitido(req)) return res.status(403).json({ ok: false });
  try {
    const activos = +uno("SELECT COUNT(*) FROM users WHERE status='active'") || 0;
    const porAprobar = +uno("SELECT COUNT(*) FROM users WHERE status='pending'") || 0;
    const pagosPend = uno("SELECT COUNT(*) FROM payments WHERE status='pending'");
    const cobradoMes = uno("SELECT COALESCE(SUM(amount_c),0) FROM payments WHERE status='approved' AND COALESCE(reviewed_at, created_at) >= datetime('now','start of month')");
    const pedidos = uno("SELECT COUNT(*) FROM orders WHERE status='nuevo'");
    const reportes = uno("SELECT COUNT(*) FROM reports WHERE status='open'");
    const resenas = uno("SELECT COUNT(*) FROM reviews WHERE status='pending'");
    const errAbiertos = uno('SELECT COUNT(*) FROM error_log WHERE resolved=0');
    const err24 = uno("SELECT COUNT(*) FROM error_log WHERE resolved=0 AND last_at >= datetime('now','-1 day')");
    const posts7 = uno("SELECT COUNT(*) FROM posts WHERE created_at >= datetime('now','-7 days')");
    const entrenos7 = uno("SELECT COUNT(*) FROM workouts WHERE created_at >= datetime('now','-7 days')");

    // Las cuatro primeras son las que el panel muestra en la tarjeta del sistema.
    const cifras = [
      { t: 'Miembros activos', v: String(activos), s: `${porAprobar} por aprobar`, tono: porAprobar ? 'aviso' : '' },
    ];
    if (pagosPend !== null) cifras.push({ t: 'Pagos por revisar', v: String(+pagosPend), s: `${usd(cobradoMes)} aprobados este mes`, tono: +pagosPend ? 'aviso' : '' });
    if (errAbiertos !== null) cifras.push({ t: 'Errores sin resolver', v: String(+errAbiertos), s: `${+err24 || 0} en las últimas 24 h`, tono: +err24 ? 'mal' : +errAbiertos ? 'aviso' : 'ok' });
    if (pedidos !== null) cifras.push({ t: 'Pedidos nuevos', v: String(+pedidos), s: 'de la tienda RADICAL APPAREL', tono: +pedidos ? 'aviso' : '' });
    if (reportes !== null) cifras.push({ t: 'Reportes abiertos', v: String(+reportes), s: 'contenido denunciado por miembros', tono: +reportes ? 'aviso' : '' });
    if (resenas !== null) cifras.push({ t: 'Reseñas por revisar', v: String(+resenas), s: 'de la página del gimnasio', tono: +resenas ? 'aviso' : '' });
    if (posts7 !== null) cifras.push({ t: 'Publicaciones (7 días)', v: String(+posts7), s: entrenos7 !== null ? `${+entrenos7} entrenamientos registrados` : 'en la red', tono: '' });

    const listas = [];
    if (errAbiertos !== null) listas.push({ titulo: 'Errores sin resolver', vacio: 'Sin errores abiertos.',
      filas: filas('SELECT source, message, count, level, regression, last_at FROM error_log WHERE resolved=0 ORDER BY last_at DESC LIMIT 8').map((x) => ({
        a: txt(x.message), b: `${txt(x.source, 20)} · ${+x.count || 1} vez(es)${x.regression ? ' · volvió a aparecer' : ''}`, c: hora(x.last_at), tono: x.level === 'warn' ? 'aviso' : 'mal' })) });
    listas.push({ titulo: 'Miembros por aprobar', vacio: 'Nadie en espera.',
      filas: filas("SELECT name, created_at FROM users WHERE status='pending' ORDER BY id DESC LIMIT 8").map((u) => ({ a: txt(u.name, 80), b: 'esperando aprobación', c: hora(u.created_at), tono: 'aviso' })) });
    if (pagosPend !== null) listas.push({ titulo: 'Pagos por revisar', vacio: 'Sin comprobantes pendientes.',
      filas: filas("SELECT p.plan_name, p.amount_c, p.created_at, u.name FROM payments p LEFT JOIN users u ON u.id = p.user_id WHERE p.status='pending' ORDER BY p.id DESC LIMIT 8").map((p) => ({
        a: txt(p.name || 'Miembro', 80), b: `${txt(p.plan_name || 'Mensualidad', 40)} · ${usd(p.amount_c)}`, c: hora(p.created_at), tono: 'aviso' })) });
    if (pedidos !== null) listas.push({ titulo: 'Pedidos nuevos de la tienda', vacio: 'Sin pedidos por atender.',
      filas: filas("SELECT o.product_name, o.size, o.qty, o.kind, o.created_at, u.name FROM orders o LEFT JOIN users u ON u.id = o.user_id WHERE o.status='nuevo' ORDER BY o.id DESC LIMIT 8").map((o) => ({
        a: `${txt(o.product_name, 80)}${o.size ? ' · talla ' + txt(o.size, 10) : ''} × ${+o.qty || 1}`, b: `${txt(o.name || 'Miembro', 60)} · ${txt(o.kind, 12)}`, c: hora(o.created_at), tono: 'aviso' })) });
    listas.push({ titulo: 'Eventos del sistema', vacio: 'Sin eventos.',
      filas: filas('SELECT at, type, detail FROM sys_events ORDER BY id DESC LIMIT 8').map((e) => ({ a: txt(e.detail || e.type), b: txt(e.type, 30), c: hora(e.at), tono: /crít/i.test(e.type) ? 'mal' : /alerta/i.test(e.type) ? 'aviso' : '' })) });

    res.json({ ok: true, sistema: 'radical', version: VERSION, fecha: new Date().toISOString(),
      avisos: porAprobar + (+pagosPend || 0) + (+pedidos || 0) + (+reportes || 0) + (+resenas || 0) + (+err24 || 0), cifras, listas });
  } catch {
    res.status(503).json({ ok: false, error: 'sin datos' });
  }
};
