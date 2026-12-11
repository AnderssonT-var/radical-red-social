// Modo sin internet: guarda en el teléfono lo último que viste y los registros hechos sin conexión, y los sube solos al volver la señal.
let dbp = null;
function open() {
  if (dbp) return dbp;
  dbp = new Promise((ok, fail) => {
    try {
      const r = indexedDB.open('radical-offline', 1);
      r.onupgradeneeded = () => { const d = r.result; d.createObjectStore('cache'); d.createObjectStore('queue', { keyPath: 'id', autoIncrement: true }); };
      r.onsuccess = () => ok(r.result); r.onerror = () => fail(r.error);
    } catch (e) { fail(e); }
  }).catch(() => null);
  return dbp;
}
const tx = async (store, mode, fn) => { const d = await open(); if (!d) return undefined; return new Promise((ok) => { try { const t = d.transaction(store, mode); const s = t.objectStore(store); const r = fn(s); t.oncomplete = () => ok(r && 'result' in r ? r.result : undefined); t.onerror = t.onabort = () => ok(undefined); } catch { ok(undefined); } }); };

// ---- datos guardados (lo último que viste) ----
export const cachePut = (key, data) => tx('cache', 'readwrite', (s) => s.put({ at: Date.now(), data }, key));
export const cacheGet = (key) => tx('cache', 'readonly', (s) => s.get(key));
export async function cacheClear() { await tx('cache', 'readwrite', (s) => s.clear()); }
export async function cacheTrim(max = 220) {
  const d = await open(); if (!d) return;
  const keys = await tx('cache', 'readonly', (s) => s.getAllKeys()); if (!keys || keys.length <= max) return;
  const all = await Promise.all(keys.map(async (k) => [k, (await cacheGet(k))?.at || 0])); all.sort((a, b) => a[1] - b[1]);
  await tx('cache', 'readwrite', (s) => { all.slice(0, all.length - max).forEach(([k]) => s.delete(k)); });
}

// ---- cola de envíos pendientes ----
export const qAdd = (item) => tx('queue', 'readwrite', (s) => s.add(item));
export const qList = async () => (await tx('queue', 'readonly', (s) => s.getAll())) || [];
export const qDel = (id) => tx('queue', 'readwrite', (s) => s.delete(id));
export const qCount = async (uid) => (await qList()).filter((i) => i.uid === uid).length;
export const formToItems = (fd) => [...fd.entries()];
export const itemsToForm = (arr) => { const fd = new FormData(); arr.forEach(([k, v]) => fd.append(k, v)); return fd; };
export async function cacheFind(suffix) { // busca una copia guardada por sufijo (compatibilidad con versiones anteriores)
  const keys = await tx('cache', 'readonly', (s) => s.getAllKeys()); const k = (keys || []).find((x) => String(x).endsWith(suffix)); return k ? cacheGet(k) : undefined;
}
