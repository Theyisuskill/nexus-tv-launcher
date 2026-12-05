# NEXUS — launcher futurista para Google TV

Un launcher para Android TV / Google TV hecho desde cero: un mundo de neón renderizado en tiempo real por la GPU,
un carrusel 3D de apps y telemetría del sistema en vivo. Sin anuncios, sin recomendaciones y **sin permiso de
Internet**: no puede descargar nada.

![NEXUS en un Siragon 2K](docs/screenshot.png)

*A futuristic, ad-free home screen for Google TV: live GPU shader world, 3D app carousel, real-time system telemetry.
45 KB APK, no Internet permission, plain Android framework (no AndroidX, no Gradle).*

## Qué tiene

- **Mundo en tiempo real (GLSL)**: piso de neón infinito hacia un portal holográfico con anillos que giran, montañas,
  estrellas y reflejo en el piso. Se renderiza a 640×360 y lo escala el compositor: ~30 fps y ~6 ms por cuadro en
  una Mali-G31.
- **Todo reacciona a la app enfocada**: el mundo, el reloj, la telemetría y los botones toman el color dominante del
  banner de la app, con un pulso del portal en cada cambio.
- **Carrusel 3D**: perspectiva, reflejos, marco de neón con una luz que recorre el borde y brillo que respira; zoom al
  abrir una app.
- **Telemetría real** leída por la app: RAM, Wi-Fi (dBm, Mbps, banda), tráfico de red con gráfica, GPU y fps,
  almacenamiento, estado térmico y tiempo encendido.
- **Secuencia de arranque** tipo terminal con los datos reales del equipo (solo en arranque en frío).
- **Funciones nativas**: menú de **Entradas** (HDMI/sintonizador con su estado y cambio de fuente), Ajustes, Wi-Fi,
  info de la app (o mantener OK sobre una app).

## Controles

| Botón | Acción |
|---|---|
| ◀ ▶ | Recorrer apps (mantener = avance rápido) |
| OK | Abrir app · mantener OK = info de la app |
| ▼ / ▲ | Barra de accesos (Entradas, Ajustes, Red, Info) / volver al carrusel |
| Atrás | Cierra el panel abierto; en el inicio no hace nada |

## Cómo se convierte en la pantalla de inicio

En Google TV el launcher de Google (`launcherx`) no se deja reemplazar sin riesgos (Wi-Fi y configuración inicial
dependen de él). NEXUS lo deja instalado y usa un servicio de accesibilidad, **NEXUS Inicio**, que solo escucha cambios
de ventana: cuando aparece el inicio de Google TV (botón Inicio, al despertar, al salir de una app), abre NEXUS encima.

El servicio **no filtra teclas** (`capabilities=0`), así que el volumen sostenido del control sigue funcionando, y no
lee el contenido de las ventanas. El mecanismo está adaptado de `stock_home_redirect` de
[CleanYourTV](https://github.com/Gathin23/cleanyourtv) (MIT).

## Instalar

```bash
adb connect <ip-del-tv>:5555
adb install -r nexus.apk
# activar el servicio de inicio (sustituye la lista de servicios de accesibilidad: guarda la anterior)
adb shell settings get secure enabled_accessibility_services
adb shell settings put secure enabled_accessibility_services dev.nexus.tvhome/dev.nexus.tvhome.HomeRedirectService
adb shell settings put secure accessibility_enabled 1
```

Deshacer: `adb shell settings put secure enabled_accessibility_services <valor anterior>` y `adb uninstall dev.nexus.tvhome`.

Probado en: Siragon 2K Smart TV (KTC *mountbaker*, Realtek RTD2841A, Mali-G31, 1,5 GB RAM), Google TV sobre Android 14.

## Compilar

No usa Gradle: `aapt2` → `javac` → `d8` → `apksigner` dentro de un contenedor con JDK 17 y el SDK 34.

```bash
docker build -t nexus-android-build tools/
tools/build.sh            # -> out/nexus.apk
```

La llave de firma se crea la primera vez en `~/.local/share/nexus-tv/` (cámbiala con `NEXUS_KS_DIR`) y nunca va al repo.

## Estructura

| Archivo | Qué hace |
|---|---|
| `NeonRenderer.java` | Shader GLSL del mundo, color animado, medición de fps |
| `CarouselView.java` | Carrusel 3D (Camera + Matrix), reflejos, color dominante |
| `HudView.java` | Telemetría en vivo |
| `ClockView.java`, `ChipBar.java`, `ListPanel.java`, `BootView.java` | Reloj, barra, panel de entradas, arranque |
| `MainActivity.java` | Composición, control remoto, apps, entradas de TV |
| `HomeRedirectService.java`, `ProbeActivity.java` | Redirección del inicio de Google TV |

## Licencia

MIT.
