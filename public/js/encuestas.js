// Encuestas: votar una o varias opciones, ver resultados; el equipo las crea y las cierra
import { $, $$, esc, api, state, ico, empty, toast, sheet, confirmBox, actions, forms, route, render, isStaff, chip, countdown, dateShort } from './core.js';

let POLLS = [];
const pollCard = (p) => {
  const showBars = p.show_results;
  return `<article class="poll card pad" data-poll="${p.id}">
    <div class="poll-top">${p.open ? chip('Abierta', 'orange sm') : chip('Cerrada', 'sm')}${p.multiple ? chip('Varias opciones', 'sm') : ''}${p.open && p.closes_at ? `<small class="muted">cierra ${esc(dateShort(p.closes_at))}</small>` : ''}</div>
    <h3 class="poll-q">${esc(p.question)}</h3>
    <div class="poll-opts" role="${p.multiple ? 'group' : 'radiogroup'}" aria-label="Opciones">${p.options.map((o) => {
      const on = p.mine.includes(o.id);
      return `<button type="button" class="poll-opt ${on ? 'on' : ''} ${showBars ? 'res' : ''}" ${p.open ? `data-act="pollVote" data-p="${p.id}" data-o="${o.id}"` : 'disabled'} aria-pressed="${on}">
        ${showBars ? `<i class="bar" style="width:${o.pct}%"></i>` : ''}<span class="lbl"><span class="mk ${p.multiple ? 'sq' : ''}">${on ? '✓' : ''}</span>${esc(o.text)}</span>${showBars ? `<b class="pc">${o.pct}%<small>${o.votes}</small></b>` : ''}</button>`;
    }).join('')}</div>
    <div class="poll-foot"><small class="muted">${p.voters} persona${p.voters === 1 ? ' votó' : 's votaron'}${p.open && p.mine.length ? ' · puedes cambiar tu voto' : ''}${p.open && !p.show_results ? ' · los resultados se ven al votar' : ''}</small>
      ${p.open && p.multiple && p.mine.length ? `<button class="link-btn" data-act="pollClear" data-p="${p.id}">Quitar mi voto</button>` : ''}
      ${isStaff() ? `<span class="poll-adm">${p.open ? `<button class="link-btn" data-act="pollClose" data-p="${p.id}">Cerrar</button>` : ''}<button class="link-btn danger-t" data-act="pollDel" data-p="${p.id}">Eliminar</button></span>` : ''}</div></article>`;
};
const paint = () => { const l = $('#poll-list'); if (l) l.innerHTML = POLLS.length ? POLLS.map(pollCard).join('') : empty('chart', 'Aún no hay encuestas', isStaff() ? 'Crea la primera con el botón “Nueva”' : 'Cuando haya una, podrás votar aquí'); };
const swap = (p) => { const i = POLLS.findIndex((x) => x.id === p.id); if (i >= 0) POLLS[i] = p; paint(); };

route('/encuestas', async (el) => {
  const d = await api('polls'); POLLS = d.items;
  el.innerHTML = `<div class="page-head"><button class="icon-btn" data-act="back" aria-label="Volver">${ico('back', 24)}</button><h2>Encuestas</h2>${isStaff() ? `<button class="btn sm" data-act="pollNew">${ico('plus', 14)} Nueva</button>` : ''}</div>
    <p class="muted" style="margin:-6px 0 12px">Da tu opinión sobre horarios, clases y novedades del gimnasio.</p><div id="poll-list"></div>`;
  paint();
}, { name: 'polls' });

actions.pollVote = async (el) => {
  const p = POLLS.find((x) => x.id === +el.dataset.p); if (!p || !p.open) return; const o = +el.dataset.o;
  let ids = p.multiple ? (p.mine.includes(o) ? p.mine.filter((x) => x !== o) : [...p.mine, o]) : [o];
  if (!ids.length) { swap(await api(`polls/${p.id}/vote`, { method: 'DELETE' })); return; }
  if (!p.multiple && p.mine[0] === o) return;
  try { swap(await api(`polls/${p.id}/vote`, { method: 'POST', body: { options: ids } })); toast('Voto guardado', 'ok'); } catch (e) { toast(e.message || 'No se pudo votar', 'err'); render(); }
};
actions.pollClear = async (el) => swap(await api(`polls/${el.dataset.p}/vote`, { method: 'DELETE' }));
actions.pollClose = async (el) => { if (!(await confirmBox('¿Cerrar la encuesta? Nadie más podrá votar.', 'Cerrar'))) return; await api(`polls/${el.dataset.p}/close`, { method: 'POST' }); toast('Encuesta cerrada'); render(); };
actions.pollDel = async (el) => { if (!(await confirmBox('¿Eliminar la encuesta y sus votos?', 'Eliminar', true))) return; await api(`polls/${el.dataset.p}`, { method: 'DELETE' }); toast('Encuesta eliminada'); render(); };
actions.pollNew = () => {
  sheet(`<form class="form" data-form="pollNew"><label>Pregunta<input name="question" maxlength="200" required placeholder="Ej.: ¿Qué horario prefieres para yoga?"></label>
    <div id="po-list">${[1, 2].map((i) => `<label>Opción ${i}<input name="opt" maxlength="80" ${i < 3 ? 'required' : ''}></label>`).join('')}</div>
    <button type="button" class="btn ghost block" data-act="pollAddOpt">${ico('plus', 14)} Agregar opción</button>
    <label class="check"><input type="checkbox" name="multiple"> Permitir elegir varias opciones</label>
    <label>Cierra el (opcional)<input type="datetime-local" name="closes_at"></label>
    <button class="btn block lg" type="submit">Publicar encuesta</button></form>`, { title: 'Nueva encuesta', full: true });
};
actions.pollAddOpt = () => { const l = $('#po-list'); const n = $$('input[name=opt]', l).length; if (n >= 8) return toast('Máximo 8 opciones'); l.insertAdjacentHTML('beforeend', `<label>Opción ${n + 1}<input name="opt" maxlength="80"></label>`); l.lastElementChild.querySelector('input').focus(); };
forms.pollNew = async (f) => {
  const options = $$('input[name=opt]', f).map((i) => i.value).filter((v) => v.trim());
  await api('polls', { method: 'POST', body: { question: f.question.value, options, multiple: f.multiple.checked, closes_at: f.closes_at.value ? new Date(f.closes_at.value).toISOString() : '' } });
  $$('.sheet-wrap').forEach((w) => w.remove()); document.body.classList.remove('noscroll'); toast('Encuesta publicada', 'ok'); render();
};
