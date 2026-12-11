# RADICAL CLUB · app Android (Kotlin + Jetpack Compose)

Versión 2.0.0 · Consume la API de https://radicalapparel.club

## Abrir y compilar
1. Abre esta carpeta con Android Studio (Koala o más nuevo, JDK 17).
2. Espera a que sincronice Gradle y pulsa Run, o `./gradlew assembleDebug`.
3. El APK queda en `app/build/outputs/apk/debug/`.

## Diseño
- Menú inferior flotante en cápsula de vidrio casi transparente (desenfoque real con Haze en Android 12+; en versiones anteriores usa un velo translúcido).
- Login con cabecera curva, botón en cápsula que se transforma en indicador al entrar, splash negro.
- Tema oscuro RADICAL (naranja #FF5A1F), tipografía Inter.

## Pantallas
Inicio (historias, racha, reto activo, publicaciones), Ranking (temporada, reto, fuerza, rachas, PRs), Retos, Ejercicios (1.326 con animación), Rutinas, Entrenos, Perfil, Progreso, PRs, Insignias, Mensajes, Notificaciones, Tienda y pedidos, Encuestas, Membresía y pagos, Noticias, Guardados, Búsqueda, Ajustes y Panel del equipo.

## Pendiente
Notificaciones push, uso sin conexión y mapa muscular SVG. Para publicar en Google Play falta firmar con tu clave y generar el AAB (`./gradlew bundleRelease`).

Desarrollado por A.T.
