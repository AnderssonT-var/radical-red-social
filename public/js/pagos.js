// Pagos: "Mi membresía" para el miembro y el panel "Pagos" del dueño (resumen, comprobantes, miembros, historial, planes y ajustes)
import { $, $$, esc, api, postForm, state, ico, avatar, empty, toast, sheet, confirmBox, actions, forms, route, render, chip, dateShort, num } from './core.js';
import { shrink } from './compose.js';

const closeAll = () => { $$('.sheet-wrap').forEach((w) => w.remove()); document.body.classList.remove('noscroll'); };
let SYM = '$';
const money = (c) => `${SYM}${(Number(c || 0) / 100).toFixed(2)}`;
const val = (c) => (c == null ? '' : (c / 100).toFixed(2));
const fdate = (s) => { if (!s) return '—'; const d = new Date(s + 'T00:00:00'); return d.toLocaleDateString('es', { day: 'numeric', month: 'short', year: 'numeric' }); };
const today = () => new Date().toLocaleDateString('en-CA');
const ST = { al_dia: ['Al día', 'green'], por_vencer: ['Por vencer', 'amber'], vencido: ['Vencido', 'red'], sin_pago: ['Sin pago', 'red'], exento: ['Exento', ''] };
const stChip = (k, sm = true) => chip(ST[k][0], `${ST[k][1]} ${sm ? 'sm' : ''}`);
const PS = { pending: ['En revisión', 'amber'], approved: ['Aprobado', 'green'], rejected: ['Rechazado', 'red'], void: ['Anulado', ''] };
const planLbl = (p) => `${esc(p.name)} · ${money(p.price_c)} / ${p.dur === 1 ? (p.unit === 'days' ? 'día' : 'mes') : `${p.dur} ${p.unit === 'days' ? 'días' : 'meses'}`}`;
const leftTxt = (s) => (s.left == null ? '' : s.left < 0 ? `venció hace ${-s.left} día${s.left === -1 ? '' : 's'}` : s.left === 0 ? 'vence hoy' : `quedan ${s.left} día${s.left === 1 ? '' : 's'}`);
const statusSheet = (el) => sheet(`<div class="card pad">${el}</div>`);

// ================================================================= Miembro: Mi membresía
let ME = null;
route('/membresia', async (el) => {
  ME = await api('pagos/me'); SYM = ME.config.symbol; const s = ME.status;
  const tone = { al_dia: 'green', por_vencer: 'amber', vencido: 'red', sin_pago: 'red', exento: '' }[s.state];
  el.innerHTML = `<div class="page-head"><button class="icon-btn" data-act="back" aria-label="Volver">${ico('back', 24)}</button><h2>Mi membresía</h2></div>
  ${!s.applies ? empty('wallet', 'Tu cuenta no tiene membresía', 'El pago mensual aplica a los miembros del gimnasio') : `
  <section class="card pad pay-hero ${tone}"><div class="row between">${stChip(s.state, false)}<b class="pay-price">${money(s.price_c)}</b></div>
    <h3 style="margin:10px 0 2px">${s.state === 'exento' ? 'Membresía sin costo' : s.until ? `${s.state === 'vencido' ? 'Venció el' : 'Vigente hasta el'} ${fdate(s.until)}` : 'Aún no registras un pago'}</h3>
    <small class="muted">${s.state === 'exento' ? 'No necesitas pagar.' : s.until ? esc(leftTxt(s)) : 'Sube tu comprobante para activar tu membresía.'}</small>
    ${s.pending ? `<p class="pay-note">${ico('clock', 14)} Tienes ${s.pending} comprobante${s.pending > 1 ? 's' : ''} en revisión</p>` : ''}
    ${s.last_rejected && !s.pending && s.state !== 'al_dia' ? `<p class="pay-note red">${ico('x', 14)} Tu último comprobante fue rechazado: ${esc(s.last_rejected.reason)}</p>` : ''}
  </section>
  ${s.state === 'exento' ? '' : `<section class="card pad"><h4 class="blk-h flat">Cómo pagar</h4>${ME.config.instructions ? `<p class="pay-ins">${esc(ME.config.instructions).replace(/\n/g, '<br>')}</p>` : '<p class="muted">Pregunta en recepción cómo realizar tu pago.</p>'}
    <button class="btn block lg" data-act="payUpload">${ico('camera', 18)} Subir comprobante</button></section>`}
  <h4 class="blk-h">Historial</h4>
  <div id="pay-hist">${ME.payments.length ? ME.payments.map(histRow).join('') : empty('wallet', 'Sin pagos todavía')}</div>`}`;
}, { name: 'membresia' });

const histRow = (p) => `<div class="card pad pay-row"><div class="row between"><b>${money(p.amount_c)}</b>${chip(PS[p.status][0], PS[p.status][1] + ' sm')}</div>
  <small class="muted">${esc(p.plan_name || 'Pago')} · ${esc(p.method || '—')} · ${fdate(p.paid_on)}${p.status === 'approved' ? ` · cubre ${fdate(p.period_start)} → ${fdate(p.period_end)}` : ''}</small>
  ${p.status === 'rejected' && p.reject_reason ? `<small class="red-t">${esc(p.reject_reason)}</small>` : ''}
  <div class="row" style="gap:12px;margin-top:6px">${p.proof ? `<a class="link-btn" href="${esc(p.proof)}" target="_blank" rel="noopener">Ver comprobante</a>` : ''}
    ${p.status === 'approved' ? `<button class="link-btn" data-act="payReceipt" data-id="${p.id}">Recibo ${esc(p.no)}</button>` : ''}
    ${p.status === 'pending' ? `<button class="link-btn danger-t" data-act="payCancel" data-id="${p.id}">Cancelar</button>` : ''}</div></div>`;

actions.payUpload = () => {
  const pl = ME.plans; const cur = ME.status.plan_id || pl[0]?.id;
  sheet(`<form class="form" data-form="paySubmit">
    ${pl.length > 1 ? `<label>Plan<select name="plan_id">${pl.map((p) => `<option value="${p.id}" ${p.id === cur ? 'selected' : ''}>${planLbl(p)}</option>`).join('')}</select></label>` : `<input type="hidden" name="plan_id" value="${pl[0]?.id || ''}">`}
    <label>Monto pagado (${esc(SYM)})<input name="amount" inputmode="decimal" value="${val(ME.status.price_c)}" required></label>
    <label>Método<select name="method">${ME.config.methods.map((m) => `<option>${esc(m)}</option>`).join('')}</select></label>
    <label>Fecha del pago<input type="date" name="paid_on" value="${today()}" max="${today()}" required></label>
    <label>N.º de referencia (opcional)<input name="reference" maxlength="60"></label>
    <label>Foto del comprobante<input type="file" name="proof" accept="image/*" required></label>
    <label>Nota (opcional)<input name="note" maxlength="300"></label>
    <button class="btn block lg" type="submit">Enviar comprobante</button></form>`, { title: 'Subir comprobante', full: true });
};
forms.paySubmit = async (f) => {
  const file = f.proof.files[0]; if (!file) { toast('Elige la foto del comprobante'); return; }
  const g = await shrink(file, 1600); const fd = new FormData();
  ['plan_id', 'amount', 'method', 'paid_on', 'reference', 'note'].forEach((k) => fd.append(k, f[k].value)); fd.append('proof', g, g.name);
  await postForm('pagos/submit', fd); closeAll(); toast('Comprobante enviado. Te avisaremos al revisarlo', 'ok'); render();
};
actions.payCancel = async (el) => { if (!(await confirmBox('¿Cancelar este comprobante?', 'Cancelar', true))) return; await api(`pagos/${el.dataset.id}/cancel`, { method: 'POST' }); render(); };
actions.payReceipt = async (el) => {
  const r = await api(`pagos/receipt/${el.dataset.id}`); SYM = r.symbol;
  const s = sheet(`<div class="receipt" id="rc-print"><h3>${esc(r.gym)}</h3><small class="muted">Recibo ${esc(r.no)}</small>
    <dl><dt>Miembro</dt><dd>${esc(r.user.name)}</dd><dt>Concepto</dt><dd>${esc(r.plan_name || 'Membresía')}</dd><dt>Monto</dt><dd><b>${money(r.amount_c)}</b></dd><dt>Método</dt><dd>${esc(r.method || '—')}${r.reference ? ' · ' + esc(r.reference) : ''}</dd>
    <dt>Fecha de pago</dt><dd>${fdate(r.paid_on)}</dd><dt>Periodo cubierto</dt><dd>${fdate(r.period_start)} → ${fdate(r.period_end)}</dd></dl>
    <button class="btn block ghost" data-act="payPrint">Imprimir / guardar PDF</button></div>`, { title: 'Recibo de pago' });
};
actions.payPrint = () => { const w = window.open('', '_blank'); if (!w) return; w.document.write(`<title>Recibo</title><body style="font-family:sans-serif;padding:24px;max-width:420px">${$('#rc-print').innerHTML.replace(/<button[\s\S]*?<\/button>/, '')}</body>`); w.document.close(); w.print(); };

// ---- aviso en el inicio
export async function payBanner() {
  try {
    const b = await api('pagos/banner'); if (!b.applies || b.state === 'al_dia' || b.state === 'exento') return '';
    const msg = b.pending ? ['Comprobante en revisión', 'Te avisaremos cuando lo aprueben'] : b.state === 'por_vencer' ? [b.left === 0 ? 'Tu membresía vence hoy' : `Tu membresía vence en ${b.left} día${b.left === 1 ? '' : 's'}`, 'Toca para renovar y subir tu comprobante'] : b.state === 'vencido' ? ['Tu membresía está vencida', 'Toca para renovar y subir tu comprobante'] : ['Falta registrar tu pago', 'Toca para subir tu comprobante'];
    payGate(b);
    return `<a class="poll-banner pay-banner ${b.state === 'por_vencer' ? 'amber' : b.pending ? '' : 'red'}" href="#/membresia">${ico('wallet', 20)}<span><b>${msg[0]}</b><small>${msg[1]}</small></span>${ico('chevR', 18)}</a>`;
  } catch { return ''; }
}

// aviso destacado (una vez al día) cuando la membresía ya terminó o vence hoy/mañana
function payGate(b) {
  try {
    const hot = b.state === 'vencido' || b.state === 'sin_pago' || (b.state === 'por_vencer' && b.left <= 1);
    if (!hot || b.pending) return;
    const key = 'pay-gate-' + new Date().toLocaleDateString('en-CA'); if (localStorage.getItem(key)) return; localStorage.setItem(key, '1');
    const title = b.state === 'vencido' ? 'Tu membresía terminó' : b.state === 'sin_pago' ? 'Activa tu membresía' : b.left === 0 ? 'Tu membresía vence hoy' : 'Tu membresía vence mañana';
    const sub = b.state === 'vencido' ? `Venció el ${fdate(b.until)}. Renueva para seguir entrenando y participando en los retos.` : b.state === 'sin_pago' ? 'Aún no registras tu pago. Sube tu comprobante para activar tu cuenta.' : `Vigente hasta el ${fdate(b.until)}. Renueva a tiempo para no perder tu racha.`;
    setTimeout(() => {
      const sh = sheet(`<div class="order-ok"><span class="ok-ic" style="background:${b.state === 'por_vencer' ? 'var(--amber)' : 'var(--red)'}">${ico('wallet', 30)}</span><h3>${title}</h3><p class="muted">${esc(sub)}</p>
        <a class="btn block lg" href="#/membresia" data-close>${ico('camera', 18)} Renovar y subir comprobante</a><button class="btn block ghost" data-close>Más tarde</button></div>`, { title: '' });
      sh.el.addEventListener('click', (e) => { if (e.target.closest('[data-close]')) sh.close(); });
    }, 900);
  } catch {}
}

// ================================================================= Panel del dueño
let P = { tab: 'resumen', filter: '', q: '', pstatus: 'approved' };
const TABS = [['resumen', 'Resumen'], ['revisar', 'Por revisar'], ['miembros', 'Miembros'], ['pagos', 'Pagos'], ['planes', 'Planes y ajustes']];
const isOwner = () => state.user.role === 'owner';
export async function pagosAdmin(box) {
  const tabs = isOwner() ? TABS : TABS.slice(0, 4); if (!tabs.some((t) => t[0] === P.tab)) P.tab = 'resumen';
  box.innerHTML = `<div class="seg" id="pay-tabs">${tabs.map(([k, n]) => `<button class="${P.tab === k ? 'on' : ''}" data-act="payTab" data-v="${k}">${n}</button>`).join('')}</div><div id="pay-body"></div>`;
  const b = $('#pay-body');
  try { await ({ resumen: tSummary, revisar: tQueue, miembros: tMembers, pagos: tPayments, planes: tPlans }[P.tab])(b); } catch (e) { b.innerHTML = empty('flag', 'No se pudo cargar', e.message); }
}
actions.payTab = (el) => { P.tab = el.dataset.v; render(); };
const bar = (v, max) => `<i style="width:${max ? Math.max(2, v / max * 100) : 0}%"></i>`;
const kp = (i, v, l, tone = '') => `<div class="kpi ${tone}">${ico(i, 18)}<b>${v}</b><small>${l}</small></div>`;
const mini = (m) => `<a class="pay-mini" data-act="payMember" data-id="${m.id}">${avatar(m, 34)}<span><b>${esc(m.name)}</b><small>${esc(leftTxt(m))} · ${fdate(m.until)}</small></span><b>${money(m.price_c)}</b></a>`;

async function tSummary(b) {
  const d = await api('pagos/admin/summary'); SYM = d.symbol; const c = d.counts;
  const delta = d.income_prev.s ? Math.round((d.income_month.s - d.income_prev.s) / d.income_prev.s * 100) : null; const mx = Math.max(1, ...d.months.map((x) => x.total_c));
  const mn = (k) => new Date(k + '-15').toLocaleDateString('es', { month: 'short' });
  b.innerHTML = `<div class="kpis">${kp('wallet', money(d.income_month.s), `Ingresos del mes${delta != null ? ` · ${delta >= 0 ? '+' : ''}${delta}% vs anterior` : ''}`, 'hot')}${kp('chart', money(d.income_year.s), 'Ingresos del año')}${kp('clock', money(d.owed_c), 'Por cobrar (vencidos y por vencer)')}${kp('users', `${d.collection}%`, `Cobranza del mes · ${d.paid_this_month}/${c.total - c.exento}`)}</div>
  <div class="kpis">${[['al_dia', 'Al día', c.al_dia], ['por_vencer', 'Por vencer', c.por_vencer], ['vencido', 'Vencidos', c.vencido], ['sin_pago', 'Sin pago', c.sin_pago]].map(([k, n, v]) => `<a class="kpi" data-act="payGo" data-f="${k}">${stChip(k)}<b>${v}</b><small>${n}</small></a>`).join('')}</div>
  ${d.pending ? `<a class="poll-banner" data-act="payTab" data-v="revisar">${ico('clock', 20)}<span><b>${d.pending} comprobante${d.pending > 1 ? 's' : ''} por revisar</b><small>Toca para aprobar o rechazar</small></span>${ico('chevR', 18)}</a>` : ''}
  <section class="card pad"><h4 class="blk-h flat">Ingresos por mes</h4><div class="bars">${d.months.map((x) => `<div class="bar-col"><div class="bar-g"><i class="b1" style="height:${x.total_c / mx * 100}%" title="${money(x.total_c)}"></i></div><small>${mn(x.m)}</small></div>`).join('')}</div>
    <small class="muted">Total histórico: ${money(d.income_total.s)} · Ingreso mensual esperado si todos pagan: ${money(d.expected_c)}</small></section>
  <section class="card pad"><div class="row between"><h4 class="blk-h flat">Por vencer · ${c.por_vencer}</h4><span><button class="link-btn" data-act="payGo" data-f="por_vencer">Ver todos</button> <button class="link-btn" data-act="payRemindSeg" data-s="por_vencer">Recordar a todos</button></span></div>${d.upcoming.length ? d.upcoming.map(mini).join('') : '<p class="muted">Nadie por vencer 🎉</p>'}</section>
  <section class="card pad"><div class="row between"><h4 class="blk-h flat">Vencidos · ${c.vencido}</h4><span><button class="link-btn" data-act="payGo" data-f="vencido">Ver todos</button> <button class="link-btn" data-act="payRemindSeg" data-s="vencido">Recordar a todos</button></span></div>${d.overdue.length ? d.overdue.map(mini).join('') : '<p class="muted">Sin vencidos</p>'}</section>
  <section class="card pad"><h4 class="blk-h flat">Este mes por método</h4>${d.methods.length ? d.methods.map((m) => `<div class="pay-bar"><span>${esc(m.method)}</span><div class="bar-h">${bar(m.total_c, d.income_month.s)}</div><b>${money(m.total_c)}</b></div>`).join('') : '<p class="muted">Sin ingresos este mes</p>'}
    ${d.plans.length > 1 ? `<h4 class="blk-h flat" style="margin-top:12px">Por plan</h4>${d.plans.map((m) => `<div class="pay-bar"><span>${esc(m.plan)}</span><div class="bar-h">${bar(m.total_c, d.income_month.s)}</div><b>${money(m.total_c)}</b></div>`).join('')}` : ''}</section>
  <div class="row" style="gap:8px;flex-wrap:wrap"><button class="btn sm" data-act="payManual">${ico('plus', 14)} Registrar pago</button><button class="btn sm ghost" data-act="payInit">Inicializar miembros</button><a class="btn sm ghost" href="/api/pagos/admin/export.csv">Exportar CSV</a></div>`;
}
actions.payGo = (el) => { P.tab = 'miembros'; P.filter = el.dataset.f; render(); };
actions.payRemindSeg = async (el) => { if (!(await confirmBox('¿Enviar recordatorio a todo este grupo?', 'Enviar'))) return; const r = await api('pagos/admin/remind', { method: 'POST', body: { segment: el.dataset.s } }); toast(`Recordatorio enviado a ${r.n}`, 'ok'); };

// ---- cola de comprobantes
const payCard = (p, queue) => `<article class="card pad pay-row ${p.dup ? 'dup' : ''}"><div class="row between"><div class="row" style="gap:10px">${avatar(p.user, 36)}<span><b>${esc(p.user.name)}</b><small class="muted" style="display:block">${fdate(p.paid_on)} · ${esc(p.method || '—')}${p.reference ? ' · ref ' + esc(p.reference) : ''}</small></span></div><b>${money(p.amount_c)}</b></div>
  ${p.dup ? `<p class="pay-note red">${ico('flag', 14)} Posible duplicado: otro pago comparte referencia o imagen</p>` : ''}
  <small class="muted">${esc(p.plan_name || '')}${p.status === 'approved' ? ` · ${p.no} · cubre ${fdate(p.period_start)} → ${fdate(p.period_end)}${p.source === 'manual' ? ' · manual' : ''}` : ''}${p.note ? ' · “' + esc(p.note) + '”' : ''}${p.reject_reason && p.status !== 'approved' ? ' · ' + esc(p.reject_reason) : ''}</small>
  ${p.proof ? `<a href="${esc(p.proof)}" target="_blank" rel="noopener"><img class="pay-proof" src="${esc(p.proof)}" alt="Comprobante" loading="lazy"></a>` : ''}
  <div class="row" style="gap:8px;margin-top:8px;flex-wrap:wrap">${queue ? `<button class="btn sm" data-act="payApprove" data-id="${p.id}">Aprobar</button><button class="btn sm ghost" data-act="payReject" data-id="${p.id}">Rechazar</button>`
    : `${chip(PS[p.status][0], PS[p.status][1] + ' sm')}${p.status === 'approved' ? `<button class="link-btn" data-act="payReceipt" data-id="${p.id}">Recibo</button>${isOwner() ? `<button class="link-btn danger-t" data-act="payVoid" data-id="${p.id}">Anular</button>` : ''}` : ''}`}</div></article>`;
let QUEUE = [];
async function tQueue(b) {
  const d = await api('pagos/admin/payments?status=pending'); SYM = d.symbol; QUEUE = d.items;
  b.innerHTML = QUEUE.length ? QUEUE.map((p) => payCard(p, true)).join('') : empty('check', 'Todo revisado', 'No hay comprobantes pendientes');
}
actions.payApprove = async (el) => {
  const p = QUEUE.find((x) => x.id === +el.dataset.id); if (!p) return;
  const pl = (await api('pagos/admin/plans')).items.filter((x) => x.active);
  sheet(`<form class="form" data-form="payApprove" data-id="${p.id}"><p class="muted">${esc(p.user.name)} · ${fdate(p.paid_on)} · ${esc(p.method || '—')}</p>
    <label>Monto confirmado (${esc(SYM)})<input name="amount" inputmode="decimal" value="${val(p.amount_c)}" required></label>
    <label>Plan<select name="plan_id">${pl.map((x) => `<option value="${x.id}" ${x.name === p.plan_name ? 'selected' : ''}>${planLbl(x)}</option>`).join('')}</select></label>
    <label>Inicio del periodo (opcional, por defecto continúa su vigencia)<input type="date" name="start"></label>
    <button class="btn block lg" type="submit">Aprobar pago</button></form>`, { title: 'Aprobar comprobante' });
};
forms.payApprove = async (f) => { const r = await api(`pagos/admin/payments/${f.dataset.id}/approve`, { method: 'POST', body: { amount: f.amount.value, plan_id: f.plan_id.value, start: f.start.value } }); closeAll(); toast(`Aprobado · vigente hasta ${fdate(r.period_end)}`, 'ok'); render(); };
actions.payReject = (el) => sheet(`<form class="form" data-form="payReject" data-id="${el.dataset.id}"><label>Motivo (se lo enviamos al miembro)<input name="reason" maxlength="200" value="Comprobante ilegible" required></label><button class="btn block lg danger" type="submit">Rechazar</button></form>`, { title: 'Rechazar comprobante' });
forms.payReject = async (f) => { await api(`pagos/admin/payments/${f.dataset.id}/reject`, { method: 'POST', body: { reason: f.reason.value } }); closeAll(); toast('Rechazado'); render(); };
actions.payVoid = async (el) => { if (!(await confirmBox('¿Anular este pago? La vigencia del miembro se recalcula.', 'Anular', true))) return; await api(`pagos/admin/payments/${el.dataset.id}/void`, { method: 'POST', body: {} }); toast('Pago anulado'); render(); };

// ---- miembros
let MEM = [];
async function tMembers(b) {
  b.innerHTML = `<input class="search-in" id="pay-q" placeholder="Buscar miembro" value="${esc(P.q)}" style="margin-bottom:6px">
  <div class="seg">${[['', 'Todos'], ['al_dia', 'Al día'], ['por_vencer', 'Por vencer'], ['vencido', 'Vencidos'], ['sin_pago', 'Sin pago'], ['revision', 'En revisión'], ['exento', 'Exentos']].map(([k, n]) => `<button class="${P.filter === k ? 'on' : ''}" data-act="payFilter" data-v="${k}">${n}</button>`).join('')}</div><div id="pay-mem"></div>`;
  $('#pay-q').addEventListener('input', (e) => { P.q = e.target.value; clearTimeout(tMembers.t); tMembers.t = setTimeout(loadMem, 250); });
  await loadMem();
}
async function loadMem() {
  const d = await api(`pagos/admin/members?filter=${P.filter}&q=${encodeURIComponent(P.q)}`); SYM = d.symbol; MEM = d.items; const box = $('#pay-mem'); if (!box) return;
  box.innerHTML = MEM.length ? MEM.map((m) => `<a class="card pad pay-mem" data-act="payMember" data-id="${m.id}">${avatar(m, 40)}<span><b>${esc(m.name)}</b><small class="muted">${m.state === 'exento' ? 'Exento' : m.until ? `${esc(leftTxt(m))} · hasta ${fdate(m.until)}` : 'Sin pagos registrados'} · ${money(m.price_c)}${m.custom != null ? ' (especial)' : ''}</small></span><span class="pay-side">${stChip(m.state)}${m.pending ? chip('Revisar', 'orange sm') : ''}</span></a>`).join('') : empty('users', 'Sin resultados');
}
actions.payFilter = (el) => { P.filter = el.dataset.v; render(); };
actions.payMember = async (el) => {
  const id = +el.dataset.id; let m = MEM.find((x) => x.id === id);
  if (!m) m = (await api(`pagos/admin/members?q=`)).items.find((x) => x.id === id); if (!m) return;
  const h = (await api(`pagos/admin/payments?user=${id}`)).items;
  sheet(`<div class="row" style="gap:12px">${avatar(m, 48)}<div><b>${esc(m.name)}</b><div>${stChip(m.state)} <small class="muted">${m.until ? `hasta ${fdate(m.until)}` : ''}</small></div></div></div>
  <form class="form" data-form="payMemberSave" data-id="${id}" style="margin-top:10px">
    <label>Precio especial (${esc(SYM)}; vacío = precio del plan)<input name="custom_price" inputmode="decimal" value="${val(m.custom)}" placeholder="${val(m.price_c)}"></label>
    <label>Vigente hasta (ajuste manual)<input type="date" name="until" value="${m.until && !h.some((p) => p.status === 'approved') ? m.until : m.until || ''}"></label>
    <label class="check"><input type="checkbox" name="exempt" ${m.exempt ? 'checked' : ''}> Exento de pago (becado, personal, etc.)</label>
    <label>Nota interna<input name="note" maxlength="300" value="${esc(m.note)}"></label>
    <button class="btn block" type="submit">Guardar</button></form>
  <div class="row" style="gap:8px;margin:10px 0;flex-wrap:wrap"><button class="btn sm" data-act="payManual" data-id="${id}">${ico('plus', 14)} Registrar pago</button>${m.state !== 'al_dia' && m.state !== 'exento' ? `<button class="btn sm ghost" data-act="payRemind1" data-id="${id}">Enviar recordatorio</button>` : ''}${m.phone ? `<a class="btn sm ghost" href="https://wa.me/${esc(m.phone.replace(/\D/g, ''))}" target="_blank" rel="noopener">WhatsApp</a>` : ''}</div>
  <h4 class="blk-h flat">Historial</h4>${h.length ? h.map((p) => payCard(p, false)).join('') : '<p class="muted">Sin pagos</p>'}`, { title: 'Membresía', full: true });
};
forms.payMemberSave = async (f) => { await api(`pagos/admin/members/${f.dataset.id}`, { method: 'POST', body: { custom_price: f.custom_price.value, until: f.until.value, exempt: f.exempt.checked, note: f.note.value } }); closeAll(); toast('Guardado', 'ok'); render(); };
actions.payRemind1 = async (el) => { const r = await api('pagos/admin/remind', { method: 'POST', body: { user_id: +el.dataset.id } }); toast(r.n ? 'Recordatorio enviado' : 'No aplica a este miembro', r.n ? 'ok' : ''); };

actions.payManual = async (el) => {
  const uid = +el.dataset.id || 0; const [pl, mem] = await Promise.all([api('pagos/admin/plans'), uid ? Promise.resolve(null) : api('pagos/admin/members')]);
  const plans = pl.items.filter((x) => x.active); const ms = ME?.config?.methods || ['Efectivo', 'Transferencia', 'Depósito', 'Otro'];
  sheet(`<form class="form" data-form="payManual">${uid ? `<input type="hidden" name="user_id" value="${uid}">` : `<label>Miembro<select name="user_id" required>${mem.items.map((m) => `<option value="${m.id}">${esc(m.name)}</option>`).join('')}</select></label>`}
    <label>Plan<select name="plan_id">${plans.map((x) => `<option value="${x.id}">${planLbl(x)}</option>`).join('')}</select></label>
    <label>Monto (${esc(SYM)}; vacío = precio del miembro)<input name="amount" inputmode="decimal"></label>
    <label>Método<select name="method">${['Efectivo', 'Transferencia', 'Depósito', 'Otro'].map((m) => `<option>${m}</option>`).join('')}</select></label>
    <label>Fecha del pago<input type="date" name="paid_on" value="${today()}" required></label>
    <label>Referencia (opcional)<input name="reference" maxlength="60"></label>
    <button class="btn block lg" type="submit">Registrar y aprobar</button></form>`, { title: 'Registrar pago', full: true });
};
forms.payManual = async (f) => { const r = await api('pagos/admin/manual', { method: 'POST', body: { user_id: f.user_id.value, plan_id: f.plan_id.value, amount: f.amount.value, method: f.method.value, paid_on: f.paid_on.value, reference: f.reference.value } }); closeAll(); toast(`Pago registrado · hasta ${fdate(r.period_end)}`, 'ok'); render(); };
actions.payInit = () => sheet(`<form class="form" data-form="payInit"><p class="muted">Para arrancar con socios que ya existen: asigna una misma fecha de vencimiento a todos los que aún no tienen ninguna. Luego pueden ajustarse uno a uno.</p>
  <label>Vigentes hasta<input type="date" name="until" required></label><button class="btn block lg" type="submit">Aplicar</button></form>`, { title: 'Inicializar miembros' });
forms.payInit = async (f) => { const r = await api('pagos/admin/init', { method: 'POST', body: { until: f.until.value } }); closeAll(); toast(`${r.n} miembros inicializados`, 'ok'); render(); };

// ---- historial de pagos
async function tPayments(b) {
  const d = await api(`pagos/admin/payments?status=${P.pstatus}&q=${encodeURIComponent(P.q)}`); SYM = d.symbol;
  const tot = d.items.filter((p) => p.status === 'approved').reduce((s, p) => s + p.amount_c, 0);
  b.innerHTML = `<div class="seg">${[['approved', 'Aprobados'], ['pending', 'En revisión'], ['rejected', 'Rechazados'], ['void', 'Anulados'], ['', 'Todos']].map(([k, n]) => `<button class="${P.pstatus === k ? 'on' : ''}" data-act="payPS" data-v="${k}">${n}</button>`).join('')}</div>
  ${P.pstatus === 'approved' && d.items.length ? `<p class="muted">${d.items.length} pagos · ${money(tot)}</p>` : ''}${d.items.length ? d.items.map((p) => payCard(p, p.status === 'pending')).join('') : empty('wallet', 'Sin pagos')}
  <a class="btn sm ghost" href="/api/pagos/admin/export.csv">Exportar CSV</a>`;
  QUEUE = d.items;
}
actions.payPS = (el) => { P.pstatus = el.dataset.v; render(); };

// ---- planes y ajustes (dueño)
async function tPlans(b) {
  const [pl, st] = await Promise.all([api('pagos/admin/plans'), api('pagos/admin/settings')]); SYM = st.symbol;
  b.innerHTML = `<section class="card pad"><div class="row between"><h4 class="blk-h flat">Planes y precios</h4><button class="btn sm" data-act="payPlan">${ico('plus', 14)} Nuevo</button></div>
    ${pl.items.map((p) => `<div class="pay-plan ${p.active ? '' : 'off'}"><span><b>${esc(p.name)}</b><small class="muted">${money(p.price_c)} · ${p.dur} ${p.unit === 'days' ? 'día(s)' : 'mes(es)'}${p.active ? '' : ' · inactivo'}</small></span><button class="link-btn" data-act="payPlan" data-id="${p.id}">Editar</button></div>`).join('')}
    <small class="muted">El precio nuevo aplica a pagos futuros; los ya aprobados no cambian. Un miembro puede tener precio especial desde su ficha.</small></section>
  <form class="card pad form" data-form="paySettings"><h4 class="blk-h flat">Ajustes</h4>
    <label>Símbolo de moneda<input name="symbol" maxlength="5" value="${esc(st.symbol)}"></label>
    <label>Instrucciones de pago (cuenta, banco, titular…)<textarea name="instructions" rows="4" maxlength="1200">${esc(st.instructions)}</textarea></label>
    <label>Métodos de pago (separados por coma)<input name="methods" maxlength="200" value="${esc(st.methods.join(', '))}"></label>
    <label>Avisar “por vencer” desde (días antes)<input name="remind_days" type="number" min="1" max="30" value="${st.remind_days}"></label>
    <label class="check"><input type="checkbox" name="auto_remind" ${st.auto_remind ? 'checked' : ''}> Enviar recordatorios automáticos a los miembros</label>
    <label class="check"><input type="checkbox" name="admin_review" ${st.admin_review ? 'checked' : ''}> Permitir que los administradores revisen y aprueben pagos</label>
    <button class="btn block" type="submit">Guardar ajustes</button></form>`;
}
forms.paySettings = async (f) => { await api('pagos/admin/settings', { method: 'PUT', body: { symbol: f.symbol.value, instructions: f.instructions.value, methods: f.methods.value, remind_days: f.remind_days.value, auto_remind: f.auto_remind.checked, admin_review: f.admin_review.checked } }); toast('Ajustes guardados', 'ok'); render(); };
actions.payPlan = async (el) => {
  const id = +el.dataset.id; const p = id ? (await api('pagos/admin/plans')).items.find((x) => x.id === id) : { name: '', price_c: null, dur: 1, unit: 'months', active: 1 };
  sheet(`<form class="form" data-form="payPlan" data-id="${id || ''}"><label>Nombre<input name="name" maxlength="40" required value="${esc(p.name)}" placeholder="Mensual"></label>
    <label>Precio (${esc(SYM)})<input name="price" inputmode="decimal" required value="${val(p.price_c)}"></label>
    <div class="row" style="gap:8px"><label style="flex:1">Duración<input name="dur" type="number" min="1" max="120" value="${p.dur}" required></label><label style="flex:1">Unidad<select name="unit"><option value="months" ${p.unit === 'months' ? 'selected' : ''}>Meses</option><option value="days" ${p.unit === 'days' ? 'selected' : ''}>Días</option></select></label></div>
    ${id ? `<label class="check"><input type="checkbox" name="active" ${p.active ? 'checked' : ''}> Activo (visible para los miembros)</label>` : ''}
    <button class="btn block lg" type="submit">Guardar plan</button></form>`, { title: id ? 'Editar plan' : 'Nuevo plan' });
};
forms.payPlan = async (f) => { await api('pagos/admin/plans', { method: 'POST', body: { id: +f.dataset.id || undefined, name: f.name.value, price: f.price.value, dur: f.dur.value, unit: f.unit.value, active: f.active ? f.active.checked : true } }); closeAll(); toast('Plan guardado', 'ok'); render(); };
