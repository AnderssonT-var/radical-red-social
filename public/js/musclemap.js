// Mapa muscular interactivo (frente/espalda, hombre/mujer). Siluetas: react-native-body-highlighter © 2022 ELABBASSI Hicham (MIT)
import { BODY } from './bodypaths.js';
import { esc } from './core.js';

export const MUSCLE_ES = { chest: 'Pecho', shoulders: 'Hombros', biceps: 'Bíceps', triceps: 'Tríceps', forearms: 'Antebrazos', abdominals: 'Abdomen', quadriceps: 'Cuádriceps', hamstrings: 'Isquiotibiales', glutes: 'Glúteos', calves: 'Pantorrillas', lats: 'Dorsales', 'middle back': 'Espalda media', 'lower back': 'Espalda baja', traps: 'Trapecios', adductors: 'Aductores', abductors: 'Abductores', neck: 'Cuello' };
export const muscleName = (m) => MUSCLE_ES[m] || m;
const REGION = { chest: 'chest', deltoids: 'shoulders', biceps: 'biceps', triceps: 'triceps', forearm: 'forearms', abs: 'abdominals', obliques: 'abdominals', lats: 'lats', midback: 'middle back', 'lower-back': 'lower back', trapezius: 'traps', gluteal: 'glutes', quadriceps: 'quadriceps', hamstring: 'hamstrings', adductors: 'adductors', calves: 'calves', neck: 'neck' };
const ALSO = { gluteal: ['abductors'] };
const musclesOf = (r) => [REGION[r], ...(ALSO[r] || [])].filter(Boolean);
const KEY = 'radical.mm.body';
export const getBody = () => { try { return localStorage.getItem(KEY) === 'f' ? 'f' : 'm'; } catch { return 'm'; } };
export const setBody = (v) => { try { localStorage.setItem(KEY, v); } catch {} };

/** HTML del mapa. primary/secondary: músculos a pintar; selected: músculo elegido (modo selector: data-mm en cada región). */
export function muscleMap({ primary = [], secondary = [], selected = '', body = getBody(), height = 230, interactive = false } = {}) {
  const tone = {};
  secondary.forEach((m) => { tone[m] = 'sec'; });
  primary.forEach((m) => { tone[m] = 'pri'; });
  if (selected) tone[selected] = 'pri';
  const rank = { pri: 2, sec: 1 };
  const fig = (side) => {
    const v = BODY[body][side]; const [, , w, h] = v.vb.split(' ').map(Number);
    const regions = Object.entries(v.regions).map(([r, ds]) => {
      const ms = musclesOf(r); const main = ms[0];
      const t = ms.map((m) => tone[m]).filter(Boolean).sort((a, b) => rank[b] - rank[a])[0] || '';
      const sel = selected && ms.includes(selected);
      const cls = `mm-r ${t} ${main ? 'mm-m' : 'mm-neutral'} ${sel ? 'sel' : ''} ${selected && !sel ? 'dim' : ''}`;
      const at = main && interactive ? ` data-act="exMu" data-v="${esc(main)}" role="button" tabindex="0" aria-label="${esc(muscleName(main))}"` : '';
      return `<g class="${cls}"${at}>${main ? `<title>${esc(muscleName(main))}</title>` : ''}${ds.map((d) => `<path d="${d}"/>`).join('')}</g>`;
    }).join('');
    return `<figure class="mm-fig"><svg viewBox="${v.vb}" style="height:${height}px;width:${(height * w) / h}px" ${interactive ? '' : 'aria-hidden="true"'}><path d="${v.outline}" class="mm-outline"/>${v.base.map((d) => `<path d="${d}" class="mm-base"/>`).join('')}${regions}</svg><figcaption>${side === 'front' ? 'Frente' : 'Espalda'}</figcaption></figure>`;
  };
  return `<div class="mm" data-body="${body}"><div class="mm-figs">${fig('front')}${fig('back')}</div></div>`;
}
export const bodyToggle = (body = getBody()) => `<div class="seg mm-toggle">${[['m', 'Hombre'], ['f', 'Mujer']].map(([k, n]) => `<button type="button" class="${body === k ? 'on' : ''}" data-act="mmBody" data-v="${k}">${n}</button>`).join('')}</div>`;

/** Contenedor repintable (conmutador hombre/mujer + mapa). */
export const mapBox = (o) => `<div class="mm-wrap" data-o="${esc(JSON.stringify(o))}">${mapInner(o)}</div>`;
const mapInner = (o) => bodyToggle() + muscleMap({ ...o, body: getBody() });
export function repaintMaps(root = document) { root.querySelectorAll('.mm-wrap').forEach((b) => { try { b.innerHTML = mapInner(JSON.parse(b.dataset.o)); } catch {} }); }
export function setMapOpts(box, o) { box.dataset.o = JSON.stringify(o); box.innerHTML = mapInner(o); }
