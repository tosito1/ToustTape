# ToustTape (Navidrome Native Android Client)

App nativa de Android para tu servidor **Navidrome** (API Subsonic/OpenSubsonic) con **Media3 / ExoPlayer** y compilación automática de `.apk` en **GitHub Actions**.

## Funciones (v2.0)

* **Interfaz nativa oscura** con acento dorado tostado (`#F5A623`).
* **Inicio:** carruseles de álbumes *Escuchado recientemente*, *Añadidos hace poco* y lista *Mix rápido para ti*.
* **Buscar:** búsqueda en tiempo real de álbumes y canciones.
* **Álbumes y Playlists:** cuadrícula de biblioteca completa y detalle con botón *Reproducir*.
* **Reproductor real en segundo plano (`MediaSessionService`):** mini-reproductor flotante, vista a pantalla completa con barra de progreso, aleatorio, repetir y notificación con carátula en la pantalla de bloqueo.
* **Login nativo:** guarda servidor, usuario y contraseña de forma local (usa autenticación segura por token + salt MD5).

## Cómo generar tu `.apk`

1. En GitHub, ve a **Actions** → **Build ToustTape APK**.
2. Pulsa **Run workflow** (o haz push a `main`).
3. Descarga el artefacto **ToustTape-APK** (`ToustTape.apk`).
