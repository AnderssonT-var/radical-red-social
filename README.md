# RADICAL · red social privada para tu gimnasio

PWA oscura (negro + naranja) inspirada en la estructura de una red social moderna: historias, feed, perfiles, mensajes, retos semanales,
rankings, rachas, puntos, temporadas, insignias y panel de administración. Pensada para ~200 miembros.

**Stack:** Node.js 22+ · Express · SQLite (un solo archivo) · JavaScript vanilla (sin build) · Service Worker + manifest (instalable).

---
## 1. Probarla en tu computador
```bash
npm install
RADICAL_DEMO=1 npm start        # http://localhost:3000  (carga datos de ejemplo la primera vez)
```
Cuentas demo (contraseña `radical123`): `andersson@radical.test` (dueño) · `maria@radical.test` (admin) · `gabriel@radical.test` (coach) · `diego@radical.test`, `carlos@…`, `laura@…`, `mateo@…` (miembros) · `sofia@…` (pendiente de aprobar).
Para empezar de cero: borra la carpeta `data/` y arranca **sin** `RADICAL_DEMO`.

## 2. Publicarla en Hostinger (producción)
Hostinger ofrece **Node.js Web Apps** en los planes *Business Web Hosting* y *Cloud*. Elige Node **22.x o 24.x**, tipo Express, archivo de entrada **`server.js`**.

1. **Carpeta de datos (importante).** En el Administrador de archivos crea `radical-data` y dentro `uploads`, **fuera** de la carpeta de la app.
   Hostinger reemplaza los archivos de la app en cada despliegue; la base de datos, las fotos y las copias de seguridad **deben** vivir fuera.
2. **Sube la app** (`radical-hostinger.zip`, sin `node_modules`; Hostinger instala las dependencias solo).
3. **Variables de entorno** (solo en el panel, nunca en archivos): copia `.env.example`. Obligatorias en producción:
   `NODE_ENV=production`, `APP_URL=https://tu-dominio`, `DATA_DIR`, `UPLOADS_DIR`, `OWNER_EMAIL`, `OWNER_PASSWORD` (larga, mín. 8), `OWNER_NAME`.
   La app **se niega a arrancar** si `RADICAL_DEMO=1` en producción o si `JWT_SECRET` (opcional) tiene menos de 32 caracteres.
4. **Despliega.** Al primer arranque con la base vacía se crea la cuenta del dueño con esas variables. En producción el primer registro público **ya no** se convierte en dueño.
   Comprueba `https://tu-dominio/healthz` → `{"ok":true}`.
5. **Dominio y HTTPS:** conecta tu dominio o subdominio en hPanel, instala SSL y activa la redirección a HTTPS (la app envía HSTS).
6. **Instálala:** iPhone → Safari → Compartir → *Añadir a pantalla de inicio* · Android → Chrome → *Instalar app*.

### Lista de verificación antes de abrirla a los miembros
- [ ] `healthz` responde y entras con la cuenta del dueño; cambia la contraseña por una que solo tú conozcas.
- [ ] Sin `RADICAL_DEMO`; la base está vacía (sin cuentas de ejemplo).
- [ ] Administración → Tienda → Ajustes: WhatsApp, datos de pago, destinatario de pedidos.
- [ ] (Opcional) Código de invitación en Administración → Puntos.
- [ ] (Opcional) SMTP para recuperar contraseña; sin él, el admin genera el enlace desde Usuarios.
- [ ] Descarga una copia de seguridad de prueba (Dueño → `/api/admin/backup`) y guárdala.
- [ ] Revisa los textos de **Privacidad** y **Términos** (`public/js/legal.js`) con tu asesor legal y ajústalos.

## Seguridad y operación (lo que ya incluye)
* **Sesiones:** cookie httpOnly + Secure + SameSite, contraseñas con bcrypt (coste 12, máx. 128), sesiones que se invalidan al cambiar contraseña, rol o bloquear a alguien.
* **Abuso:** límite por IP (600 peticiones/min), límite de intentos de login, registro y recuperación; tiempo constante en login; verificación de `Origin` en peticiones que modifican datos.
* **Permisos por rol** (miembro / coach / admin / dueño): un admin no puede tocar ni restablecer al dueño ni a otros admins; solo el dueño descarga copias y ve la auditoría (`/api/admin/audit`).
* **Archivos:** solo fotos/videos reales (se verifica el contenido, no solo la extensión), máx. 120 MB, y **solo se abren con sesión iniciada** (los comprobantes de pago no son públicos).
* **Privacidad de datos:** progreso corporal y entrenamientos solo visibles para el dueño de la cuenta, coach y administración; likes/comentarios/compartir respetan la visibilidad de la publicación; enlaces de recuperación guardados con hash y de un solo uso.
* **Cabeceras:** CSP estricta, HSTS, nosniff, COOP/CORP, sin `x-powered-by`.
* **Operación:** `/healthz`, copia automática diaria de la base (se conservan 14 en `DATA_DIR/backups`), cierre ordenado, registro de errores, auditoría de acciones sensibles.
* **Pruebas:** `npm test` (permisos, subidas, sesiones, límites) y `python3 test/e2e.py` (navegador real, incluye XSS).

## 3. Cómo se usa (resumen)
* **Miembros:** publican fotos/videos, historias (24 h), likes, comentarios, guardados, seguir, mensajes (con post/reto/perfil compartido), registran entrenamientos y PRs, participan en retos y suben video de evidencia.
* **Entrenador:** valida los PRs de sus alumnos. **Admin/Dueño:** aprueban usuarios y resultados, crean retos, temporadas, anuncios/promociones/eventos, configuran puntos, insignias y moderan reportes.
* **Puntos RADICAL** (configurables): asistencia, entrenamiento, PR validado, participar/completar/ganar reto, evento. **Nunca** por likes, seguidores o publicaciones.
* **Temporadas** (4–16 semanas, recomendado 8–12): al cerrar se guardan resultados y premios, el ranking vuelve a cero y se conservan insignias y trofeos.

## 4. Estructura
```
server.js          entrada (Hostinger)         server/    API (auth, social, train, game, admin, seed, init)
public/            PWA: index.html, css/, js/, sw.js, manifest.webmanifest, icons/, fonts/
```

## Tienda (prendas con pedido o reserva)

- Los miembros entran por el icono de bolsa en la barra superior (o "Tienda" en el menú lateral), eligen **modelo** (cada foto es un modelo/color) y **talla**, y envían el pedido o la reserva.
- El pedido llega **como mensaje dentro de la app** a quien definas (por defecto el dueño), con la miniatura del modelo, talla y cantidad. Además aparece en **Administración → Tienda** con estados: Nuevo → Confirmado → Entregado (o Cancelado); el miembro recibe una notificación en cada cambio.
- **WhatsApp (opcional):** en Administración → Tienda → Ajustes escribe el número con código de país (solo dígitos, ej. `593991234567`). Al terminar el pedido, el miembro verá un botón "Enviar también por WhatsApp" con el mensaje ya redactado (prenda, modelo, talla, cantidad, nombre y contacto). Si lo dejas vacío, el botón no aparece.
- Publicar prendas: Administración → Tienda → Prendas → Nueva prenda (nombre, precio, tallas, tipo Pedido/Reserva y varias fotos con el nombre de cada modelo).
- El logo está en `public/img/` (versión horizontal, apilada y solo símbolo, ya en blanco para fondo oscuro) y los iconos de instalación en `public/icons/`.

**Stock:** al crear/editar una prenda puedes poner las unidades disponibles y el límite de "stock bajo". El contador se ve verde por encima del límite y rojo cuando quedan pocas o se agota (no se puede pedir). Cada pedido descuenta unidades y cancelarlo las devuelve; los administradores reciben un aviso cuando una prenda baja del límite. Con el stock vacío, la prenda no tiene control de inventario. En Administración → Tienda → Prendas puedes subir o bajar el stock con los botones − / +.

### Biblioteca de ejercicios

Menú "Ejercicios": 1.326 ejercicios con animación, músculos principales y de apoyo, pasos y recomendación de series. Los datos viven en `server/exercises-gv.json` (se cargan solos al iniciar el servidor, sin pisar los ejercicios creados por el gimnasio) y las animaciones en `public/ejercicios/a/<id>.webp` (con miniaturas en `t/`). `server/exercises-remap.json` enlaza el catálogo anterior (217 ejercicios con fotos) con el nuevo: al iniciar, las rutinas que usaban ejercicios viejos pasan a los nuevos y el catálogo viejo se elimina. Datos: exercises-dataset de hasaneyldrm (MIT). Animaciones: © Gym visual (con licencia).

## Estados de pedido, pago y rutinas

- **Estados del pedido** (Administración → Tienda → Pedidos → "Cambiar estado"): Nuevo → Confirmado → En preparación → **Listo para recoger** → Entregado (o Cancelado). Puedes añadir un mensaje (ej. "Retíralo en recepción de 8 a 20 h"). El miembro recibe una notificación en cada cambio; con "Listo para recoger" además le llega un mensaje en la app que dice "¡Ya puedes recoger tu prenda!". En "Mis pedidos" ve una línea de progreso (Pedido, Pago, Preparando, Listo, Entregado).
- **Pago:** el miembro sube la foto del comprobante desde su pedido (después de pedir o desde "Mis pedidos"). Ve los datos de pago que escribas en Tienda → Ajustes → "Datos de pago". El admin o dueño revisa la foto y pulsa **Confirmar pago** (el pedido pasa a Confirmado) o **Rechazar** con un motivo (el miembro puede subir otro).
- **Rutinas sugeridas** (menú "Rutinas" en escritorio y tarjeta en Inicio): el miembro filtra por objetivo, nivel y días por semana, abre una rutina con sus días, ejercicios, series, repeticiones y descansos, y puede "Seguir esta rutina": en Inicio verá qué le toca hoy. "Registrar este entrenamiento" abre su registro con los ejercicios ya cargados (solo agrega el peso) y, al guardar, pasa al siguiente día. Coaches, administradores y el dueño crean y editan rutinas con el botón "Nueva".
