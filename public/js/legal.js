// Páginas legales: Privacidad y Términos (públicas, accesibles con o sin sesión)
import { route, esc, state } from './core.js';

const PRIV = [
  ['Quién es responsable', 'RADICAL CLUB es una comunidad privada de un gimnasio. La administración del gimnasio es la responsable de tus datos y quien decide cómo se usan. Puedes contactarla directamente en el gimnasio o por mensaje interno.'],
  ['Qué datos guardamos', 'Los que tú nos das: nombre, usuario, correo, contraseña (almacenada cifrada, nunca en texto), teléfono, género, edad, peso, objetivos, fotos y videos que publicas, entrenamientos, récords, mensajes, pedidos de la tienda y comprobantes de pago. También registramos datos técnicos mínimos para la seguridad (fecha de último ingreso y dirección IP en acciones de administración).'],
  ['Para qué los usamos', 'Para que funcione tu cuenta y la comunidad: perfil, publicaciones, rankings, retos, rachas, mensajes, notificaciones, tienda y gestión de pagos y pedidos. No vendemos tus datos ni los usamos para publicidad de terceros.'],
  ['Quién puede ver qué', 'Solo miembros aprobados ven la comunidad. Tu perfil, publicaciones y ranking son visibles para otros miembros según la visibilidad que elijas. Tus mensajes son privados entre quienes participan. Tu correo y teléfono solo los ven tú y la administración. Los comprobantes de pago solo los ve la administración. Las fotos y videos solo se pueden abrir con una sesión iniciada.'],
  ['Con quién se comparten', 'Con nadie fuera del gimnasio, salvo que la ley lo exija. Si usas el botón de WhatsApp de la tienda, el mensaje se envía por WhatsApp bajo sus propias condiciones.'],
  ['Seguridad', 'Usamos conexión cifrada (HTTPS), contraseñas protegidas con hash, sesiones que se pueden cerrar, controles de acceso por rol y copias de seguridad periódicas. Ningún sistema es infalible: usa una contraseña única y no la compartas.'],
  ['Tus derechos', 'Puedes pedir acceder, corregir o eliminar tus datos, o cerrar tu cuenta, escribiendo a la administración del gimnasio. Puedes editar tu perfil y borrar tus publicaciones desde la app en cualquier momento.'],
  ['Conservación', 'Guardamos tus datos mientras tu cuenta esté activa. Si pides eliminarla, borramos o anonimizamos tus datos personales, salvo lo que debamos conservar por obligación legal (por ejemplo, registros de pedidos).'],
  ['Menores de edad', 'La app está pensada para personas de 14 años o más. Si eres menor de edad, tu madre, padre o tutor debe autorizar tu uso.'],
  ['Cambios', 'Si cambiamos esta política te lo avisaremos en la app. Última actualización: octubre de 2026.'],
];
const TERMS = [
  ['Aceptación', 'Al crear una cuenta aceptas estos términos y la Política de privacidad. Tu acceso debe ser aprobado por la administración del gimnasio, que puede rechazarlo o retirarlo.'],
  ['Tu cuenta', 'Eres responsable de tu contraseña y de lo que se haga con tu cuenta. Debes dar datos verdaderos. Una cuenta es personal e intransferible.'],
  ['Conducta', 'Trata a todos con respeto. No se permite acosar, discriminar, publicar contenido sexual, violento, ilegal o engañoso, ni suplantar a otras personas. Los resultados de retos y récords deben ser reales: la administración puede pedir pruebas, rechazar resultados y retirar puntos.'],
  ['Tu contenido', 'Lo que publicas es tuyo, pero nos autorizas a mostrarlo dentro de RADICAL CLUB a los miembros que corresponda. Publica solo fotos y videos en los que tengas derecho a aparecer y de personas que den su consentimiento.'],
  ['Moderación', 'La administración puede ocultar contenido, bloquear cuentas o expulsar a quien incumpla estas reglas. Puedes reportar contenido desde cada publicación o perfil.'],
  ['Salud y entrenamiento', 'Las rutinas, rankings y retos son orientativos y no sustituyen la guía de un profesional. Entrena dentro de tus límites y consulta a tu médico si tienes dudas. Participas bajo tu propia responsabilidad.'],
  ['Tienda', 'Los pedidos y reservas dependen de la disponibilidad de stock. El pedido se considera confirmado cuando la administración lo confirma. El pago se valida con el comprobante que subes. Los precios y condiciones pueden cambiar.'],
  ['Puntos, premios y temporadas', 'Los puntos, rachas y premios los define la administración y pueden cambiar entre temporadas. Los premios no son canjeables por dinero salvo que el reto lo indique.'],
  ['Disponibilidad', 'Hacemos lo posible por que la app funcione siempre, pero puede haber interrupciones por mantenimiento. El servicio se ofrece “tal cual”.'],
  ['Cambios', 'Podemos actualizar estos términos; si los cambios son importantes te lo avisaremos. Última actualización: octubre de 2026.'],
];
const page = (title, items) => `<div class="legal"><a class="link" href="#/${state.user ? '' : 'login'}">← Volver</a><h1>${esc(title)}</h1>
  ${items.map(([h, t], i) => `<h3>${i + 1}. ${esc(h)}</h3><p>${esc(t)}</p>`).join('')}
  <p class="muted sm">Datos de ejercicios: exercises-dataset de hasaneyldrm (licencia MIT). Animaciones de ejercicios: © Gym visual (con licencia). Siluetas del mapa muscular: react-native-body-highlighter © 2022 ELABBASSI Hicham (licencia MIT).</p>
  <p class="muted sm">Desarrollado por A.T.</p>
  <p class="muted sm">${title === 'Política de privacidad' ? '<a class="link" href="#/legal/terminos">Ver términos de uso</a>' : '<a class="link" href="#/legal/privacidad">Ver política de privacidad</a>'}</p></div>`;
route('/legal/privacidad', async (el) => { el.innerHTML = page('Política de privacidad', PRIV); document.title = 'Privacidad · RADICAL CLUB'; }, { name: 'legal', skeleton: false });
route('/legal/terminos', async (el) => { el.innerHTML = page('Términos de uso', TERMS); document.title = 'Términos · RADICAL CLUB'; }, { name: 'legal', skeleton: false });
