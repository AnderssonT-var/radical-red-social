// Seguridad transversal: límite de peticiones por IP, verificación de origen (CSRF), cabeceras y registro.
const buckets = new Map();
function rateLimit({ windowMs = 60000, max = 300, key = (req) => req.ip, message = 'Demasiadas peticiones. Espera un momento.' } = {}) {
  setInterval(() => { const now = Date.now(); for (const [k, v] of buckets) if (v.reset < now) buckets.delete(k); }, 60000).unref();
  const id = Math.random().toString(36).slice(2);
  return (req, res, next) => {
    const k = id + '|' + key(req); const now = Date.now(); let b = buckets.get(k);
    if (!b || b.reset < now) { b = { n: 0, reset: now + windowMs }; buckets.set(k, b); }
    if (++b.n > max) { res.set('Retry-After', Math.ceil((b.reset - now) / 1000)); return res.status(429).json({ error: message }); }
    next();
  };
}
// Bloquea peticiones que cambian datos y vienen de otro sitio web (defensa extra a SameSite)
function sameOrigin(req, res, next) {
  if (['GET', 'HEAD', 'OPTIONS'].includes(req.method)) return next();
  const o = req.get('origin'); if (!o) return next();
  let host; try { host = new URL(o).host; } catch { return res.status(403).json({ error: 'Origen no permitido' }); }
  const allowed = new Set([req.get('host')]);
  if (process.env.APP_URL) try { allowed.add(new URL(process.env.APP_URL).host); } catch {}
  if (!allowed.has(host)) return res.status(403).json({ error: 'Origen no permitido' });
  next();
}
module.exports = { rateLimit, sameOrigin };
