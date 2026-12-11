// Optimizador automático: comprime fotos al subirlas y, cada noche, limpia datos viejos y archivos sin uso para que el disco y la base no crezcan sin control.
const fs = require('fs');
const path = require('path');
const { db, getSetting, putSetting } = require('./db');
let sharp = null; try { sharp = require('sharp'); sharp.cache(false); sharp.concurrency(1); } catch { console.warn('[optimizar] sharp no disponible: solo comprimen las fotos desde el celular'); }
const UPLOADS = process.env.UPLOADS_DIR || path.join(__dirname, '..', 'uploads');
const MAX_SIDE = 1600, MIN_BYTES = 250 * 1024;

// ---- Compresión de fotos subidas (jpg/png/webp). Videos y GIF no se tocan. ----
async function squeeze(f) {
  const ext = path.extname(f.path).toLowerCase();
  if (!sharp || !['.jpg', '.jpeg', '.png', '.webp'].includes(ext)) return;
  const before = fs.statSync(f.path).size;
  const img = sharp(f.path, { failOn: 'none' }).rotate(); const meta = await sharp(f.path, { failOn: 'none' }).metadata();
  const big = Math.max(meta.width || 0, meta.height || 0) > MAX_SIDE;
  if (before < MIN_BYTES && !big) return;
  let pipe = img; if (big) pipe = pipe.resize({ width: MAX_SIDE, height: MAX_SIDE, fit: 'inside', withoutEnlargement: true });
  let outPath = f.path, buf;
  if (ext === '.png' && !meta.hasAlpha) { buf = await pipe.jpeg({ quality: 82, mozjpeg: true }).toBuffer(); outPath = f.path.replace(/\.png$/i, '.jpg'); }
  else if (ext === '.png') buf = await pipe.png({ compressionLevel: 9, palette: true, quality: 85 }).toBuffer();
  else if (ext === '.webp') buf = await pipe.webp({ quality: 80 }).toBuffer();
  else buf = await pipe.jpeg({ quality: 82, mozjpeg: true }).toBuffer();
  if (buf.length >= before && outPath === f.path) return; // no mejora
  fs.writeFileSync(outPath, buf);
  if (outPath !== f.path) { fs.unlinkSync(f.path); f.path = outPath; f.filename = path.basename(outPath); }
  f.size = buf.length; saved(before - buf.length);
}
function saved(n) { try { putSetting('opt.saved', String((+getSetting('opt.saved') || 0) + Math.max(0, n))); } catch {} }
async function optimizeUpload(req, res, next) {
  const files = [].concat(req.file || [], ...Object.values(req.files || {}).map((v) => v));
  for (const f of files) { try { await squeeze(f); } catch (e) { console.warn('[optimizar] no se pudo comprimir', e.message); } }
  next();
}

// ---- Mantenimiento ----
const run = (sql, ...a) => { try { return db.prepare(sql).run(...a).changes; } catch { return 0; } };
function referenced() { // todos los /uploads/xxx que alguna tabla menciona
  const set = new Set();
  for (const t of db.prepare("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'").all()) {
    const cols = db.prepare(`PRAGMA table_info("${t.name}")`).all().filter((c) => /TEXT|CHAR|CLOB|^$/i.test(c.type)).map((c) => c.name);
    for (const c of cols) { try { for (const r of db.prepare(`SELECT "${c}" v FROM "${t.name}" WHERE "${c}" LIKE '%/uploads/%'`).all()) for (const m of String(r.v).matchAll(/\/uploads\/([A-Za-z0-9._-]+)/g)) set.add(m[1]); } catch {} }
  }
  return set;
}
function orphans(apply) {
  let n = 0, bytes = 0; let files = []; try { files = fs.readdirSync(UPLOADS); } catch { return { n, bytes }; }
  const ref = referenced(), limit = Date.now() - 7 * 864e5;
  for (const name of files) {
    if (ref.has(name) || !/\.(jpe?g|png|webp|gif|heic|mp4|mov|webm|m4v)$/i.test(name)) continue;
    const f = path.join(UPLOADS, name); let st; try { st = fs.statSync(f); } catch { continue; }
    if (!st.isFile() || st.mtimeMs > limit) continue; // nunca toca lo reciente (podría estar subiéndose)
    n++; bytes += st.size; if (apply) try { fs.unlinkSync(f); } catch {}
  }
  return { n, bytes };
}
function maintain(manual = false) {
  const t0 = Date.now(); const out = {};
  out.notifs = run("DELETE FROM notifications WHERE (read=1 AND created_at < datetime('now','-30 days')) OR created_at < datetime('now','-90 days')");
  out.stories = run("DELETE FROM story_views WHERE story_id IN (SELECT id FROM stories WHERE created_at < datetime('now','-3 days') AND COALESCE(highlight,0)=0)");
  out.stories += run("DELETE FROM stories WHERE created_at < datetime('now','-3 days') AND COALESCE(highlight,0)=0");
  out.reset = run("DELETE FROM reset_tokens WHERE expires_at < datetime('now','-2 days') OR used=1");
  out.errors = run("DELETE FROM error_log WHERE resolved IN (1,2) AND last_at < datetime('now','-30 days')");
  run('DELETE FROM error_users WHERE error_id NOT IN (SELECT id FROM error_log)');
  out.metrics = run("DELETE FROM metrics_hourly WHERE hour < strftime('%Y-%m-%d %H', 'now','-45 days')");
  out.slow = run("DELETE FROM slow_log WHERE at < datetime('now','-14 days')");
  out.events = run("DELETE FROM sys_events WHERE at < datetime('now','-90 days')");
  out.audit = run("DELETE FROM audit_log WHERE at < datetime('now','-365 days')");
  run("DELETE FROM idem_keys WHERE at < datetime('now','-3 days')");
  out.push = run("DELETE FROM push_subs WHERE last_ok IS NULL AND created_at < datetime('now','-30 days')");
  const orph = orphans(true); out.files = orph.n; out.freedFiles = orph.bytes;
  try { db.pragma('wal_checkpoint(TRUNCATE)'); } catch {}
  try { const fl = db.prepare('PRAGMA freelist_count').get(), pc = db.prepare('PRAGMA page_count').get(); const free = Object.values(fl)[0], total = Object.values(pc)[0]; if (total && free / total > 0.15) { db.exec('VACUUM'); out.vacuum = true; } } catch (e) { out.vacuumError = e.message; }
  try { db.exec('PRAGMA optimize'); } catch {}
  out.ms = Date.now() - t0; out.at = new Date().toISOString().replace('T', ' ').slice(0, 19); out.manual = manual;
  try { putSetting('opt.last', JSON.stringify(out)); } catch {}
  console.log('[optimizar]', JSON.stringify(out));
  return out;
}
const lastRun = () => { try { return JSON.parse(getSetting('opt.last') || 'null'); } catch { return null; } };
const savedBytes = () => +getSetting('opt.saved') || 0;
function dryRun() { return orphans(false); }
let timer = null;
function start() { // una vez al día (a las ~4 a. m. hora del gimnasio) y 2 minutos después de cada arranque si pasó más de un día
  const tick = () => { const l = lastRun(); if (!l || Date.now() - Date.parse(l.at + 'Z') > 23 * 3600e3) try { maintain(); } catch (e) { console.error('[optimizar] error:', e.message); } };
  setTimeout(tick, 120000).unref(); timer = setInterval(tick, 3600e3); timer.unref();
}
module.exports = { optimizeUpload, maintain, lastRun, savedBytes, dryRun, start, hasSharp: () => !!sharp };
