// Notificaciones push reales: aviso en el celular aunque la app esté cerrada
import { $, api, state, ico, toast, actions } from './core.js';

const supported = () => 'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window;
const standalone = () => matchMedia('(display-mode: standalone)').matches || navigator.standalone === true;
const isIOS = () => /iphone|ipad|ipod/i.test(navigator.userAgent);
const b64 = (s) => { const p = '='.repeat((4 - s.length % 4) % 4), r = atob((s + p).replace(/-/g, '+').replace(/_/g, '/')); return Uint8Array.from([...r].map((c) => c.charCodeAt(0))); };
const lsGet = (k) => { try { return localStorage.getItem(k); } catch { return null; } };
const lsSet = (k, v) => { try { localStorage.setItem(k, v); } catch {} };

// 'on' | 'off' | 'denied' | 'install' (iPhone sin instalar) | 'unsupported'
export function pushMode() {
  if (isIOS() && !standalone()) return 'install';
  if (!supported()) return 'unsupported';
  if (Notification.permission === 'denied') return 'denied';
  return Notification.permission === 'granted' && lsGet('pushOn') === state.user?.id + '' ? 'on' : 'off';
}
async function subscription() { const reg = await navigator.serviceWorker.ready; return reg.pushManager.getSubscription(); }

export async function enablePush() {
  if (!supported()) throw new Error('Este navegador no permite notificaciones');
  const perm = await Notification.requestPermission();
  if (perm !== 'granted') throw new Error('Permiso de notificaciones rechazado');
  const { key } = await api('push/key'); if (!key) throw new Error('Las notificaciones no están disponibles en el servidor');
  const reg = await navigator.serviceWorker.ready;
  let sub = await reg.pushManager.getSubscription();
  if (!sub) sub = await reg.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: b64(key) });
  await api('push/subscribe', { method: 'POST', body: { subscription: sub.toJSON() } });
  lsSet('pushOn', state.user.id + '');
}
export async function disablePush() {
  try { const sub = await subscription(); if (sub) { await api('push/unsubscribe', { method: 'POST', body: { endpoint: sub.endpoint } }).catch(() => {}); await sub.unsubscribe(); } } catch {}
  lsSet('pushOn', '');
}
// al iniciar sesión: si este dispositivo ya dio permiso, se vuelve a registrar para la cuenta actual
export async function syncPush() {
  try {
    if (!supported() || Notification.permission !== 'granted' || !state.user || state.user.status !== 'active') return;
    const sub = await subscription(); if (!sub) { lsSet('pushOn', ''); return; }
    await api('push/subscribe', { method: 'POST', body: { subscription: sub.toJSON() } }); lsSet('pushOn', state.user.id + '');
  } catch {}
}

// Tarjeta para invitar a activar los avisos (inicio y notificaciones)
export function pushCard(force = false) {
  const m = pushMode();
  if (m === 'on' || m === 'unsupported') return '';
  if (!force && lsGet('pushLater') && Date.now() - +lsGet('pushLater') < 7 * 864e5) return '';
  if (m === 'install') return `<div class="push-card">${ico('bell', 22)}<span><b>Recibe avisos en tu iPhone</b><small>Toca Compartir → “Añadir a pantalla de inicio” y abre RADICAL desde ahí para activar las notificaciones.</small></span></div>`;
  if (m === 'denied') return force ? `<div class="push-card">${ico('bell', 22)}<span><b>Las notificaciones están bloqueadas</b><small>Actívalas en los ajustes del navegador o del teléfono para este sitio.</small></span></div>` : '';
  return `<div class="push-card" id="push-card">${ico('bell', 22)}<span><b>Activa las notificaciones</b><small>Te avisamos de mensajes, comentarios y retos aunque no tengas la app abierta.</small></span><button class="btn sm" data-act="pushOn">Activar</button>${force ? '' : '<button class="icon-btn" data-act="pushLater" aria-label="Ahora no">✕</button>'}</div>`;
}
actions.pushOn = async () => { try { await enablePush(); $('#push-card')?.remove(); toast('Notificaciones activadas ✅', 'ok'); api('push/test', { method: 'POST' }).catch(() => {}); } catch (e) { toast(e.message || 'No se pudo activar'); } };
actions.pushOff = async () => { await disablePush(); toast('Notificaciones desactivadas'); };
actions.pushLater = () => { lsSet('pushLater', Date.now() + ''); $('#push-card')?.remove(); };
