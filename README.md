# ToustTape (Navidrome APK)

Proyecto mínimo en Android que envuelve tu servidor **Navidrome** y compila el `.apk` automáticamente usando **GitHub Actions**.

## Cómo generar tu `.apk`

1. En GitHub, ve a la pestaña **Actions** → **Build ToustTape APK**.
2. Haz clic en **Run workflow**, escribe la URL de tu Navidrome (ej. `https://musica.tudominio.com`) y pulsa **Run workflow**.
3. Cuando termine (1–2 minutos), entra en la ejecución y descarga el artefacto **ToustTape-APK** (contiene `ToustTape.apk`).

## Consejo para Android

Después de instalar el APK, ve a **Ajustes → Apps → ToustTape → Batería → Sin restricciones** para que Android no pause la música al apagar la pantalla.
