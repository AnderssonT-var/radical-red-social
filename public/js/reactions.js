// Reacciones de gimnasio: toque = 🔥, mantener presionado (o pasar el mouse) = elegir reacción
import { $, $$, esc, api, ico, num, actions, sheet, avatar } from './core.js';

export const RX = { fire: ['🔥', 'Fuego'], muscle: ['💪', 'Fuerza'], trophy: ['🏆', 'Campeón'], bolt: ['⚡', 'Energía'], gorilla: ['🦍', 'Bestia'], beast: ['😤', 'Sin excusas'] };
const em = (k) => RX[k]?.[0] || RX.fire[0];

export const likeBtn = (p) => `<button class="pa like ${p.my_reaction ? 'on' : ''}" data-act="like" data-id="${p.id}" data-r="${esc(p.my_reaction || '')}" aria-label="Reaccionar" aria-haspopup="true">${p.my_reaction ? `<span class="rx">${em(p.my_reaction)}</span>` : ico('heart', 26)}</button>`;
export function rxSummary(p) {
  const e = Object.entries(p.reactions || {}).sort((a, b) => b[1] - a[1]); const total = e.reduce((s, [, c]) => s + c, 0);
  if (!total) return '<span class="rxs-empty">Sé el primero en reaccionar 🔥</span>';
  return `<button class="rxs" data-act="rxWho" data-id="${p.id}" aria-label="Ver quién reaccionó"><span class="rxe">${e.slice(0, 3).map(([k]) => em(k)).join('')}</span> <b class="lc">${num(total)}</b> ${total === 1 ? 'reacción' : 'reacciones'}</button>`;
}

function setBtn(btn, k) { btn.dataset.r = k; btn.classList.toggle('on', !!k); btn.innerHTML = k ? `<span class="rx pop">${em(k)}</span>` : ico('heart', 26); }
function burst(btn, key) {
  const r = btn.getBoundingClientRect();
  for (let i = 0; i < 9; i++) {
    const s = document.createElement('i'); s.className = 'rburst'; s.textContent = em(key);
    s.style.cssText = `left:${r.left + r.width / 2}px;top:${r.top + r.height / 2}px;--dx:${(Math.random() - .5) * 170}px;--dy:${-80 - Math.random() * 130}px;--rot:${(Math.random() - .5) * 100}deg;--s:${.6 + Math.random() * .9}`;
    document.body.appendChild(s); setTimeout(() => s.remove(), 1000);
  }
}
async function react(btn, key) {
  const card = btn.closest('.post'); const prev = btn.dataset.r || ''; const next = prev === key ? '' : key;
  setBtn(btn, next); if (next) { burst(btn, key); navigator.vibrate?.(15); }
  try {
    const r = await api(`posts/${btn.dataset.id}/like`, { method: 'POST', body: { reaction: key } });
    setBtn(btn, r.reaction); if (card) $$('.post-likes', card).forEach((n) => (n.innerHTML = rxSummary({ id: btn.dataset.id, reactions: r.reactions })));
  } catch (e) { setBtn(btn, prev); throw e; }
}
actions.like = (el) => react(el, el.dataset.r || 'fire');
actions.rxWho = async (el) => {
  const list = await api(`posts/${el.dataset.id}/reactions`);
  sheet(list.length ? `<div class="list-card">${list.map((u) => `<a class="urow" href="#/u/${u.id}" data-sheet-close>${avatar(u, 44)}<div class="grow"><b>${esc(u.name)}</b><small class="muted block">@${esc(u.username)}</small></div><span class="rxbig">${em(u.reaction)}</span></a>`).join('')}</div>` : '<p class="muted center pad">Aún no hay reacciones</p>', { title: 'Reacciones' });
};

// ---- selector flotante
let picker = null, pickBtn = null, holdT = null, hoverT = null, closeT = null, suppress = 0, startXY = null;
const closePicker = () => { clearTimeout(closeT); clearTimeout(hoverT); picker?.remove(); picker = null; };
const schedClose = (ms = 450) => { clearTimeout(closeT); closeT = setTimeout(closePicker, ms); };
function openPicker(btn) {
  closePicker(); pickBtn = btn;
  const d = document.createElement('div'); d.className = 'rpick'; d.setAttribute('role', 'menu');
  d.innerHTML = Object.entries(RX).map(([k, [e, l]], i) => `<button type="button" role="menuitem" data-rx="${k}" style="--i:${i}" aria-label="${l}"><span>${e}</span><small>${l}</small></button>`).join('');
  document.body.appendChild(d);
  const r = btn.getBoundingClientRect(); d.style.left = Math.max(8, Math.min(innerWidth - d.offsetWidth - 8, r.left - 8)) + 'px'; d.style.top = Math.max(8, r.top - d.offsetHeight - 10) + 'px';
  picker = d; navigator.vibrate?.(12);
  d.addEventListener('pointerenter', () => clearTimeout(closeT)); d.addEventListener('pointerleave', (e) => e.pointerType === 'mouse' && schedClose());
  d.addEventListener('click', (e) => { const b = e.target.closest('[data-rx]'); if (!b) return; e.stopPropagation(); react(pickBtn, b.dataset.rx).catch(() => {}); closePicker(); });
}
document.addEventListener('pointerdown', (e) => {
  const b = e.target.closest?.('.pa.like');
  if (!b) { if (picker && !picker.contains(e.target)) closePicker(); return; }
  if (e.pointerType === 'mouse') return;
  startXY = [e.clientX, e.clientY]; clearTimeout(holdT);
  holdT = setTimeout(() => { suppress = Date.now(); openPicker(b); }, 380);
});
['pointerup', 'pointercancel'].forEach((t) => document.addEventListener(t, () => clearTimeout(holdT)));
document.addEventListener('pointermove', (e) => { if (startXY && Math.hypot(e.clientX - startXY[0], e.clientY - startXY[1]) > 12) clearTimeout(holdT); });
document.addEventListener('contextmenu', (e) => { if (e.target.closest?.('.pa.like, .rpick')) e.preventDefault(); });
document.addEventListener('click', (e) => { if (Date.now() - suppress < 700 && e.target.closest?.('.pa.like')) { e.stopImmediatePropagation(); e.preventDefault(); } }, true);
// escritorio: pasar el mouse sobre el botón abre el selector
document.addEventListener('mouseover', (e) => { const b = e.target.closest?.('.pa.like'); if (!b || (picker && pickBtn === b)) { clearTimeout(closeT); return; } clearTimeout(hoverT); hoverT = setTimeout(() => openPicker(b), 350); });
document.addEventListener('mouseout', (e) => { const b = e.target.closest?.('.pa.like'); if (!b || b.contains(e.relatedTarget)) return; clearTimeout(hoverT); if (picker) schedClose(); });
document.addEventListener('keydown', (e) => { if (e.key === 'Escape') closePicker(); });
window.addEventListener('hashchange', closePicker);
