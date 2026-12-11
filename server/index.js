const fs = require('fs');
const path = require('path');
// Modo demostración: con RADICAL_DEMO=1 y sin base de datos, la primera vez se cargan usuarios, publicaciones, retos y rankings de ejemplo.
const DATA = process.env.DATA_DIR || path.join(__dirname, '..', 'data');
if (process.env.RADICAL_DEMO === '1' && !fs.existsSync(path.join(DATA, 'radical.db'))) {
  console.log('[RADICAL] Cargando datos de demostración…');
  require('child_process').execFileSync(process.execPath, [path.join(__dirname, 'seed.js')], { stdio: 'inherit', env: process.env });
}
const IS_PROD = process.env.NODE_ENV === 'production';
if (IS_PROD) {
  const miss = ['DATA_DIR', 'UPLOADS_DIR', 'APP_URL'].filter((k) => !process.env[k]);
  if (miss.length) console.warn('[RADICAL] ⚠ Faltan variables recomendadas en producción: ' + miss.join(', ') + '. Sin DATA_DIR/UPLOADS_DIR los datos pueden perderse al volver a desplegar.');
  if (process.env.RADICAL_DEMO === '1') { console.error('[RADICAL] ✖ RADICAL_DEMO=1 no está permitido en producción (cuentas de ejemplo con contraseña pública). Quita esa variable.'); process.exit(1); }
  if (process.env.JWT_SECRET && process.env.JWT_SECRET.length < 32) { console.error('[RADICAL] ✖ JWT_SECRET debe tener al menos 32 caracteres.'); process.exit(1); }
}
const express = require('express');
const cookieParser = require('cookie-parser');
const compression = require('compression');
const C = require('./common');
const { rateLimit, sameOrigin } = require('./security');
const social = require('./social');
const train = require('./train');
const game = require('./game');
const admin = require('./admin');
const backup = require('./backup');
const init = require('./init');
const boot = init.bootstrap();
if (IS_PROD && boot === 'none' && !C.db.prepare('SELECT 1 FROM users LIMIT 1').get() && process.env.ALLOW_FIRST_OWNER !== '1')
  console.warn('[RADICAL] ⚠ No hay cuenta de dueño. Define OWNER_EMAIL y OWNER_PASSWORD (mín. 8 caracteres) y reinicia.');
init.ensureSeason(); init.markCreator();

const pagos = require('./pagos');
const resenas = require('./resenas');
const app = express();
app.set('trust proxy', 1);
app.disable('x-powered-by');
// Comprobación de salud (monitoreo): no requiere sesión
app.get('/healthz', (req, res) => { try { C.db.prepare('SELECT 1').get(); res.json({ ok: true, uptime: Math.round(process.uptime()) }); } catch { res.status(503).json({ ok: false }); } });
app.use(compression());
app.use((req, res, next) => {
  const h = { 'X-Content-Type-Options': 'nosniff', 'Referrer-Policy': 'same-origin', 'X-Frame-Options': 'SAMEORIGIN', 'Permissions-Policy': 'camera=(), microphone=(), geolocation=()',
    'Cross-Origin-Opener-Policy': 'same-origin', 'Cross-Origin-Resource-Policy': 'same-origin',
    'Content-Security-Policy': "default-src 'self'; img-src 'self' data: blob:; media-src 'self' blob:; style-src 'self' 'unsafe-inline'; script-src 'self'; connect-src 'self'; font-src 'self'; manifest-src 'self'; worker-src 'self'; frame-ancestors 'self'; base-uri 'self'; form-action 'self'; object-src 'none'" };
  if (IS_PROD) h['Strict-Transport-Security'] = 'max-age=31536000; includeSubDomains';
  if (req.path === '/') h['Content-Security-Policy'] = h['Content-Security-Policy'].replace("frame-ancestors", "frame-src https://maps.google.com https://www.google.com; frame-ancestors");
  res.set(h); next();
});
app.use(require('./monitor').track);
app.use(express.json({ limit: '1mb' }));
app.use(cookieParser());

// Archivos subidos: solo para miembros con sesión (incluye comprobantes de pago). Cache privada.
app.use('/uploads', (req, res, next) => (C.sessionUser(req) ? next() : res.status(401).end()),
  express.static(C.UPLOADS, { maxAge: '30d', immutable: true, fallthrough: true, dotfiles: 'deny', index: false, setHeaders: (res) => res.set({ 'Content-Disposition': 'inline', 'Cache-Control': 'private, max-age=2592000, immutable' }) }));

// API: social.js incluye rutas públicas (login/registro) y luego exige sesión + cuenta aprobada
const api = express.Router();
api.use(rateLimit({ windowMs: 60000, max: 2400 })); // por IP (el wifi del gimnasio comparte una sola IP pública)
api.use(sameOrigin);
// Envíos hechos sin internet: la clave X-Idem evita duplicados si el teléfono reintenta algo que sí llegó
api.use((req, res, next) => {
  const k = req.headers['x-idem']; if (req.method !== 'POST' || !k || !/^[\w-]{8,64}$/.test(k)) return next();
  const { db } = C;
  if (db.prepare('SELECT 1 FROM idem_keys WHERE k=?').get(k)) return res.json({ ok: true, duplicate: true });
  res.on('finish', () => { if (res.statusCode < 400) try { db.prepare('INSERT OR IGNORE INTO idem_keys(k) VALUES(?)').run(k); } catch {} });
  next();
});
api.use(pagos.publicRouter);
api.use(resenas.publicRouter);
api.use(social);
const errlog = require('./monitor');
api.use(errlog.router);
api.use(train);
api.use(game.router);
api.use(require('./store'));
api.use(require('./routines'));
api.use(require('./exercises'));
api.use(require('./polls'));
api.use(pagos.router);
api.use(resenas.router);
api.use('/admin', admin);
api.use((req, res) => res.status(404).json({ error: 'Ruta no encontrada' }));
app.use('/api', api);

// Página pública del gimnasio en "/" y la app en "/app" (las apps ya instaladas abren "/?source=pwa" y siguen entrando a la app)
const PUB = path.join(__dirname, '..', 'public');
app.get('/', (req, res, next) => (req.query.source === 'pwa' ? next() : res.set('Cache-Control', 'no-cache').sendFile(path.join(PUB, 'landing.html'))));
app.get(['/', '/app'], (req, res) => res.set('Cache-Control', 'no-cache').sendFile(path.join(PUB, 'index.html')));

// Frontend estático (PWA)
app.use(express.static(PUB, { index: false,
  setHeaders: (res, p) => {
    if (/(sw\.js|manifest\.webmanifest|index\.html)$/.test(p)) res.set('Cache-Control', 'no-cache');
  },
}));
app.use((req, res) => res.sendFile(path.join(__dirname, '..', 'public', 'index.html')));

// Errores (p.ej. archivo demasiado grande)
app.use((err, req, res, next) => {
  console.error('[error]', err.message);
  if (err.code !== 'BAD_TYPE' && err.code !== 'LIMIT_FILE_SIZE' && err.type !== 'entity.parse.failed' && (err.status || 500) >= 500) errlog.log({ source: 'servidor', message: err.message, stack: err.stack, path: req.originalUrl.split('?')[0], method: req.method, status: 500, userId: req.user?.id, agent: req.get('user-agent') });
  if (err.code === 'BAD_TYPE') return res.status(400).json({ error: 'Formato no admitido: sube una foto JPG, PNG o WEBP (o un video MP4/MOV)' });
  if (err.type === 'entity.parse.failed' || err.status === 400) return res.status(400).json({ error: 'Datos no válidos' });
  const msg = err.code === 'LIMIT_FILE_SIZE' ? 'El archivo es demasiado grande (máx. 120 MB)' : 'Ocurrió un error en el servidor';
  res.status(err.code === 'LIMIT_FILE_SIZE' ? 413 : 500).json({ error: msg });
});

const PORT = process.env.PORT || 3000;
const server = app.listen(PORT, () => console.log(`RADICAL escuchando en http://localhost:${PORT}`));
game.periodic(); setInterval(game.periodic, 10 * 60 * 1000).unref();
backup.start();
errlog.start(); require('./optimize').start(); pagos.start();
function shutdown(sig) { console.log(`[RADICAL] ${sig}: cerrando…`); errlog.stop('Cierre ordenado (' + sig + ')'); server.close(() => { try { C.db.close(); } catch {} process.exit(0); }); setTimeout(() => process.exit(0), 8000).unref(); }
['SIGTERM', 'SIGINT'].forEach((s) => process.on(s, () => shutdown(s)));
process.on('unhandledRejection', (e) => { console.error('[unhandledRejection]', e); errlog.log({ source: 'servidor', message: 'Promesa rechazada: ' + (e && e.message || e), stack: e && e.stack, level: 'critical' }); });
process.on('uncaughtException', (e) => { console.error('[uncaughtException]', e); errlog.log({ source: 'servidor', message: 'Excepción: ' + (e && e.message || e), stack: e && e.stack, level: 'critical' }); errlog.event('caída', String(e && e.message || e)); });
