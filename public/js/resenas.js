// Panel "Reseñas" (dueño y admins): aprobar, ocultar o borrar lo que la gente escribe en la página del gimnasio.
import { esc, api, empty, toast, actions, render, chip, confirmBox } from './core.js';

const stars = (n) => `<span class="rv-stars" aria-label="${n} de 5">${'★'.repeat(n)}<s>${'★'.repeat(5 - n)}</s></span>`;
const ST = { pending: ['Por revisar', 'amber'], approved: ['Publicada', 'green'], hidden: ['Oculta', ''] };

export async function resenasAdmin(box) {
  const list = await api('resenas/admin');
  if (!list.length) { box.innerHTML = empty('star', 'Aún no hay reseñas', 'Cuando alguien escriba una desde la página del gimnasio, aparecerá aquí para que la apruebes.'); return; }
  box.innerHTML = `<p class="muted sm" style="margin:0 0 12px">Las reseñas nuevas no se publican hasta que las apruebes.</p>` + list.map((r) => `
    <div class="card pad rv-card" data-id="${r.id}">
      <div class="rv-top"><b>${esc(r.name)}</b>${stars(r.stars)}${chip(ST[r.status][0], ST[r.status][1] + ' sm')}</div>
      <p>${esc(r.body)}</p>
      <div class="rv-act">
        ${r.status !== 'approved' ? `<button class="btn sm" data-act="rvSet" data-id="${r.id}" data-st="approved">Publicar</button>` : `<button class="btn ghost sm" data-act="rvSet" data-id="${r.id}" data-st="hidden">Ocultar</button>`}
        <button class="btn ghost sm" data-act="rvDel" data-id="${r.id}">Borrar</button>
      </div>
    </div>`).join('');
}
actions.rvSet = async (el) => { await api('resenas/admin/' + el.dataset.id, { method: 'PUT', body: { status: el.dataset.st } }); toast(el.dataset.st === 'approved' ? 'Reseña publicada' : 'Reseña oculta', 'ok'); render(); };
actions.rvDel = async (el) => { if (!(await confirmBox('¿Borrar esta reseña? No se puede deshacer.', 'Borrar', true))) return; await api('resenas/admin/' + el.dataset.id, { method: 'DELETE' }); toast('Reseña borrada'); render(); };
