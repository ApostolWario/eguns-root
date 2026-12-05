# eGUNS root

**eGUNS root permite obtener root temporal en tu dispositivo con HyperOS 4.x.**  
Basado en el proyecto PuddingRoot con soporte para POCO F8 Ultra, Redmi K90 Pro / K90 Pro Max y la serie Xiaomi 17 (Global/CN).  
*Made with ❤️ in Venezuela by [@apostolwario](https://github.com/ApostolWario) 🇻🇪*

<p align="center">
  <img src="https://raw.githubusercontent.com/ApostolWario/eguns-root/refs/heads/main/removebg.png" width="220" alt="eGUNS root logo">
</p>

<p align="center">
  <img src="[https://raw.githubusercontent.com/ApostolWario/eguns-root/refs/heads/main/Screenshot_2026-11-29-18-32-26-131_com.eguns.root.pocof8ultra.jpg](https://raw.githubusercontent.com/ApostolWario/eguns-root/refs/heads/main/Screenshot_2026-12-04-22-42-54-811_com.eguns.root.pocof8ultra.jpg)" width="240" alt="Interfaz eGUNS root">
  <img src="https://raw.githubusercontent.com/ApostolWario/eguns-root/refs/heads/main/Screenshot_2026-11-29-06-19-04-205_com.rifsxd.ksunext.jpg" width="240" alt="KernelSU Next activo">
  <img src="https://raw.githubusercontent.com/ApostolWario/eguns-root/refs/heads/main/Screenshot_2026-11-29-06-18-48-506_com.iboalali.basicrootchecker.jpg" width="240" alt="Verificación de root">
</p>

---

> **Aviso importante:** Proyecto orientado a investigación, educación y reparación de dispositivos propios. Ejecútalo únicamente en equipos de tu propiedad. Lee primero [`DISCLAIMER.md`](DISCLAIMER.md).

---

## Tabla de contenidos

1. [Descripción general](#descripción-general)
2. [Dispositivos compatibles (Global / CN)](#dispositivos-compatibles-global--cn)
3. [Características y funcionalidades](#características-y-funcionalidades)
4. [Arquitectura del sistema](#arquitectura-del-sistema)
5. [Flujo de ejecución](#flujo-de-ejecución)
6. [Tecnologías, permisos y servicios empleados](#tecnologías-permisos-y-servicios-empleados)
7. [Estructura funcional del proyecto](#estructura-funcional-del-proyecto)
8. [Requisitos previos](#requisitos-previos)
9. [Guía de uso](#guía-de-uso)
10. [Compilación (Local y GitHub Actions)](#compilación-local-y-github-actions)
11. [Créditos](#créditos)

---

## Descripción general

**eGUNS root** (`com.eguns.root.pocof8ultra`) es una aplicación Android nativa para arquitectura `arm64-v8a` que proporciona **root temporal por arranque (*boot-only*)** sin necesidad de PC, sin desbloquear el bootloader y sin modificar particiones del sistema.

La aplicación utiliza **Shizuku** en modo shell (`uid=2000`) para desplegar y ejecutar el binario nativo correspondiente a la región del firmware (**Global** o **China / CN**) y cargar en caliente el módulo del kernel (**LKM**) del gestor **KernelSU / KernelSU-Next / SukiSU / ReSukiSU** instalado mediante `ksud late-load`. Al reiniciar por completo el dispositivo, el sistema vuelve a su estado limpio original.

---

## Dispositivos compatibles (Global / CN)

Todos los modelos listados comparten el mismo kernel y offsets en sus compilaciones **Global** y **China (CN)**:

| Dispositivo | Codename | Región | Firmware de referencia | Estado |
|---|---|---|---|---|
| **POCO F8 Ultra** | `myron` | Global / CN | HyperOS 4 (`OS4.0.2.0.XPMMIXM` / kernel compatible) | Verificado en hardware |
| **Redmi K90 Pro / K90 Pro Max** | `myron` | Global / CN | HyperOS 4 (kernel compatible) | Soportado (kernel/offsets compartidos) |
| **Xiaomi 17** | `pudding` | Global / CN | HyperOS `4.0.1.0.XPCMIXM` / `4.0.3.0.XPCMIXM` / `CNXM` | Verificado en hardware |
| **Xiaomi 17 Pro** | `pandora` | Global / CN | HyperOS 4 (kernel compatible) | Soportado (kernel/offsets compartidos) |
| **Xiaomi 17 Pro Max** | `popsicle` | Global / CN | HyperOS 4 (kernel compatible) | Soportado (kernel/offsets compartidos) |
| **Xiaomi 17 Ultra** | `nezha` | Global / CN | HyperOS 4 (kernel compatible) | Soportado (kernel/offsets compartidos) |

### Perfiles de kernel soportados

| Región | Binario empaquetado | Kernel esperado |
|---|---|---|
| **Global** | `libtimer.so` | `6.12.69-android16-6-g0a1dc0413ec7-ab16271006-4k` |
| **China (CN)** | `libtimer-cn.so` | `6.12.69-android16-6-g43b5ab7e247d-abogki561813157-4k` |

> La app detecta automáticamente la región (`CNXM` frente a compilaciones globales), verifica si el kernel activo coincide con el perfil del binario y clasifica el dispositivo como **VERIFIED BUILD**, **EXPERIMENTAL** o **UNSUPPORTED** sin bloquear a la fuerza compilaciones experimentales de la misma familia en HyperOS 4.

---

## Características y funcionalidades

- **Verificación en tiempo real (`DEVICE CHECK`):**
  - Identifica el dispositivo (`Build.DEVICE` / `Build.PRODUCT`), la etiqueta del modelo y la región (`Global` o `CN`).
  - Lee la versión de HyperOS (`Build.DISPLAY`, `Build.ID`, `Build.FINGERPRINT`, `Build.VERSION.INCREMENTAL` y `ro.mi.os.version.incremental`).
  - Comprueba el kernel activo (`ro.kernel.version`, `os.version` y `/proc/version`) frente al kernel esperado por el binario, alertando en caso de `KERNEL MISMATCH`.
  - Detecta si KernelSU ya está activo mediante `/proc/modules` y comprobaciones asíncronas vía Shizuku (`su -c id`).
  - Muestra el estado de conexión y permisos de Shizuku y la lista integrada de modelos compatibles.
- **Selector inteligente de gestor Root (`ROOT MANAGER`):**
  - Detecta automáticamente gestores instalados: **KernelSU** (`me.weishu.kernelsu`), **KernelSU Next** (`com.rifsxd.ksunext`), **SukiSU Ultra** (`com.sukisu.ultra`), **ReSukiSU** (`com.resukisu.resukisu`), builds con nombre ofuscado (*spoofed*) y otros paquetes compatibles.
  - Incluye modo **Custom package** validado estrictamente con `[a-zA-Z0-9.]+` y guarda el último paquete usado en `SharedPreferences`.
- **Ejecución guiada en un toque (`ROOT THIS BOOT`):**
  - Selecciona automáticamente `libtimer.so` (Global) o `libtimer-cn.so` (CN), pasa el gestor mediante la variable de entorno `KSU_PKG` y supervisa `/data/local/tmp/timer.log` en tiempo real con un límite de 200 segundos.
  - Advierte con confirmación si ya se detectó root en el arranque actual para evitar ejecuciones duplicadas.
- **Controles de energía condicionales (visibles solo con root activo):**
  - **`SOFT REBOOT (via manager)`:** abre el gestor de KernelSU seleccionado para reiniciar el espacio de usuario manteniendo el LKM cargado.
  - **`REBOOT`:** reinicio completo del equipo mediante `svc power reboot || setprop sys.powerctl reboot` vía Shizuku.
  - **`SHUTDOWN`:** apagado completo vía `init` (`/system/bin/su -c 'setprop sys.powerctl shutdown' || /system/bin/su -c 'reboot -p'`).
- **Comprobador offline de `boot.img` (`OPEN BOOT IMAGE CHECKER`):**
  - Actividad independiente y de solo lectura (`BootimgCheckerActivity`) que abre un archivo `boot.img` mediante el *Storage Access Framework* de Android (`ACTION_OPEN_DOCUMENT`).
  - Valida la cabecera `ANDROID!`, extrae el kernel (en formato raw o comprimido con `gzip`), lee el banner `Linux version` y comprueba las dos instrucciones ARM64 `bl` requeridas (`do_timer_create` y `copy_process`) para los perfiles **Global** y **CN**, reportando **PASS** o **FAIL** sin tocar el kernel en ejecución.
- **Comprobador de actualizaciones (`CHECK FOR UPDATES`):**
  - Consulta la API pública de **GitHub Releases** (`ApostolWario/eguns-root`, incluyendo pre-releases `-beta`), compara versiones semánticamente y ofrece descarga directa del `.apk` o apertura de la página de la release.
- **Consola `RUN LOG` y notificaciones:**
  - Ventana de registro de altura fija (`220dp`) con auto-scroll automático hacia la salida más reciente, desplazamiento táctil independiente y botones **`COPY`** y **`CLEAR`**.
  - Notificaciones del sistema (`Notifier`) al finalizar con éxito o error para seguir el resultado aunque la app pase a segundo plano.

---

## Arquitectura del sistema

El siguiente diagrama detalla todas las capas, componentes activos, servicios de Android, utilidades privilegiadas y servicios externos que componen **eGUNS root**:

```mermaid
flowchart TB
    subgraph UI["Capa de Presentación (Android UI · Java 17)"]
        MA["MainActivity\n(Hero Device Status, Grid 2x2 compacto,\nRoot Manager, Run Log 170dp)"]
        BCA["BootimgCheckerActivity\n(Verificador offline de boot.img)"]
        RES["Recursos XML & Icono Adaptativo\n(Tema índigo oscuro #14122D, tarjetas glass,\niconos vectoriales, mipmap-anydpi-v26)"]
        MA --- RES
        BCA --- RES
        MA -->|"Intent explícito"| BCA
    end

    subgraph APP["Capa de Lógica de Aplicación (com.pudding)"]
        RR["RootRunner\n(Hilo de ejecución, staging,\nlectura de timer.log)"]
        UC["UpdateChecker\n(HttpURLConnection + org.json,\ncomparador semver)"]
        NT["Notifier\n(Canal eGUNS root,\nNotificationManager)"]
        SP["SharedPreferences (cfg)\n(Último gestor ksu_pkg)"]
        MA --> RR
        MA --> UC
        MA --> NT
        MA --> SP
    end

    subgraph SYS["Servicios del Sistema Android (API 31–34)"]
        PM["PackageManager\n(QUERY_ALL_PACKAGES + queries)"]
        SYSP["SystemProperties & /proc\n(ro.kernel.version, ro.mi.os.version.incremental,\n/proc/version, /proc/modules)"]
        SAF["Storage Access Framework\n(ACTION_OPEN_DOCUMENT + GZIPInputStream)"]
        CLIP["ClipboardManager & NotificationManager"]
        MA --> PM
        MA --> SYSP
        MA --> CLIP
        NT --> CLIP
        BCA --> SAF
    end

    subgraph PRIV["Capa Privilegiada y Kernel (arm64-v8a)"]
        SHIZ["Shizuku Provider\n(moe.shizuku.privileged.api\ndev.rikka.shizuku:api/provider 13.1.5)"]
        SHELL["Shell Context (u:r:shell:s0 · uid=2000)\n(/data/local/tmp/a/ptimer & timer.log)"]
        BIN["Binarios Nativos jniLibs/arm64-v8a\n(libtimer.so Global · libtimer-cn.so CN)"]
        KSU["KernelSU / KSU-Next / SukiSU / ReSukiSU\n(ksud late-load → Módulo LKM en Kernel 6.12)"]
        MA -->|"Permisos y comandos energía"| SHIZ
        RR -->|"Shizuku.newProcess (reflexión)"| SHIZ
        RR -.->|"Copia según región"| BIN
        SHIZ --> SHELL
        BIN --> SHELL
        SHELL -->|"KSU_PKG + late-load"| KSU
    end

    subgraph EXT["Servicios Externos y CI/CD"]
        GHAPI["GitHub Releases API (HTTPS)\napi.github.com/repos/ApostolWario/eguns-root/releases"]
        GHA["GitHub Actions (.github/workflows/build.yml)\nJDK 17 · Android SDK 34 · Gradle 8.9 · keystore.p12"]
        UC -->|"GET JSON (INTERNET)"| GHAPI
        GHA -->|"APK firmado eGUNS-root-apk"| GHAPI
    end
```

---

## Flujo de ejecución

```mermaid
sequenceDiagram
    actor Usuario
    participant MA as MainActivity
    participant SH as Shizuku (uid=2000)
    participant RR as RootRunner
    participant ELF as ptimer (libtimer / libtimer-cn)
    participant KSU as KernelSU LKM

    Usuario->>MA: Abre la app
    MA->>MA: Comprueba codename, HyperOS 4, kernel y gestores
    MA->>SH: Verifica binder, permiso y estado root (su -c id)
    Usuario->>MA: Selecciona gestor y pulsa ROOT THIS BOOT
    MA->>RR: Lanza hilo con paquete KSU_PKG
    RR->>SH: Copia libtimer(.so / -cn.so) a /data/local/tmp/a/ptimer
    RR->>SH: Ejecuta ptimer fake -d (con KSU_PKG)
    SH->>ELF: Inicia proceso en shell context
    loop Cada 1.5 s (máx. 200 s)
        RR->>SH: cat /data/local/tmp/timer.log
        SH-->>MA: Imprime nuevas líneas en RUN LOG (auto-scroll)
    end
    ELF->>KSU: Carga LKM (ksud late-load) y registra KSU_LOADED
    RR-->>MA: onDone(true, SUCCESS)
    MA->>Usuario: Notificación + habilita SOFT REBOOT, REBOOT y SHUTDOWN
```

---

## Tecnologías, permisos y servicios empleados

### Stack técnico

| Categoría | Tecnología / Versión |
|---|---|
| **Lenguaje principal (app)** | Java 17 (`sourceCompatibility` / `targetCompatibility = 17`) |
| **Compilación Android** | Android Gradle Plugin `8.7.0`, Gradle Wrapper `8.9`, Kotlin DSL (`.kts`) |
| **SDK Android** | `compileSdk = 34`, `targetSdk = 34`, `minSdk = 31` (Android 12+) |
| **Identificador y ABI** | `applicationId = com.eguns.root.pocof8ultra`, `namespace = com.pudding`, ABI `arm64-v8a` |
| **UI nativa** | Android Framework Views (`Activity`, `ScrollView`, `Spinner`, `AlertDialog`, `Theme.Material.NoActionBar`), sin dependencias externas de UI |
| **Integración shell privilegiado** | `dev.rikka.shizuku:api:13.1.5` y `dev.rikka.shizuku:provider:13.1.5` |
| **Red y JSON (actualizaciones)** | `java.net.HttpURLConnection` + `org.json` integrados en Android (sin librerías de terceros) |
| **Binarios nativos** | ELFs estáticos `aarch64` (`libtimer.so` y `libtimer-cn.so`) compilados desde `exploit/` con `useLegacyPackaging = true` |
| **Firma y CI/CD** | Keystore PKCS12 (`keystore.p12`) y GitHub Actions (`ubuntu-latest`, Temurin JDK 17, Android SDK 34) |

### Permisos declarados en `AndroidManifest.xml`

| Permiso | Propósito |
|---|---|
| `moe.shizuku.manager.permission.API_V23` | Comunicarse con el proveedor de Shizuku (`moe.shizuku.privileged.api`) |
| `android.permission.INTERNET` | Consultar GitHub Releases al pulsar **CHECK FOR UPDATES** |
| `android.permission.POST_NOTIFICATIONS` | Mostrar notificaciones de resultado en Android 13+ |
| `android.permission.QUERY_ALL_PACKAGES` | Detectar gestores KernelSU instalados (incluidos paquetes ofuscados/spoofed) |

---

## Estructura funcional del proyecto

```text
eguns-root/
├── app/
│   ├── build.gradle.kts                         # Configuración Android, firma release y versión desde version.txt
│   └── src/main/
│       ├── AndroidManifest.xml                  # Permisos, <queries>, ShizukuProvider y actividades
│       ├── java/com/pudding/
│       │   ├── MainActivity.java                # Pantalla principal, Device Check, Root Manager, Run Log y acciones
│       │   ├── RootRunner.java                  # Ejecución vía Shizuku y monitorización de /data/local/tmp/timer.log
│       │   ├── BootimgCheckerActivity.java      # Verificador offline de offsets en boot.img (raw / gzip)
│       │   ├── UpdateChecker.java               # Cliente HTTPS para GitHub Releases + comparación de versiones
│       │   └── Notifier.java                    # Canal y despacho de notificaciones de estado
│       ├── jniLibs/arm64-v8a/
│       │   ├── libtimer.so                      # Binario nativo para kernel Global
│       │   └── libtimer-cn.so                   # Binario nativo para kernel China (CN)
│       └── res/
│           ├── layout/                          # activity_main.xml, activity_bootimg_checker.xml
│           ├── drawable/ & drawable-nodpi/      # Estilos (#07940E, tarjetas) y foreground del icono
│           ├── mipmap-*/ & mipmap-anydpi-v26/   # Icono adaptativo (zona segura sobre fondo negro) y legacy
│           └── values/                          # strings.xml y themes.xml
├── exploit/                                     # Código fuente C, headers de offsets por dispositivo y build.sh
├── .github/workflows/build.yml                  # Pipeline de compilación release en GitHub Actions
├── version.txt                                  # Versión activa de la aplicación
├── keystore.p12                                 # Keystore de firma release para actualizaciones directas
└── DISCLAIMER.md                                # Términos de uso y descargo de responsabilidad
```

---

## Requisitos previos

1. **Dispositivo compatible** en HyperOS 4 con uno de los kernels soportados (puedes comprobar tu `boot.img` primero con **OPEN BOOT IMAGE CHECKER**).
2. **Shizuku** (`moe.shizuku.privileged.api`) activo en modo shell (se puede iniciar desde el propio teléfono mediante *Depuración inalámbrica*, sin PC) y con permiso concedido a **eGUNS root**.
3. Un **gestor de la familia KernelSU** instalado (**KernelSU**, **KernelSU-Next**, **SukiSU Ultra** o **ReSukiSU**, oficial o *spoofed*).

---

## Guía de uso

1. Inicia **Shizuku** y abre **eGUNS root**.
2. En **DEVICE CHECK**, comprueba que tu modelo, región y kernel coincidan (`✓ kernel matches payload offsets`).
3. Si aún no concediste acceso, pulsa **`REQUEST SHIZUKU ACCESS`** y acepta el permiso.
4. En **ROOT MANAGER**, elige tu gestor instalado (o selecciona **`Custom package`** e introduce el nombre de paquete si usas una compilación *spoofed*).
5. Pulsa **`ROOT THIS BOOT`** y espera entre 1 y 3 minutos siguiendo la salida en tiempo real en **`RUN LOG`**.
6. Si el proceso termina con `KSU_LOADED`, el root temporal quedará activo y aparecerán los botones **`SOFT REBOOT (via manager)`**, **`REBOOT`** y **`SHUTDOWN`**.
   - **Reintentos:** el proceso es probabilístico. Si termina con `parking` / `reclaim missed`, realiza un **reinicio completo** (o un apagado en frío de ~2 minutos) antes de volver a intentarlo. Nunca mates un proceso estacionado ni reintentes en el mismo arranque.
   - **Soft reboot vs Reboot completo:** **`SOFT REBOOT (via manager)`** abre tu gestor para reiniciar el framework conservando el módulo KernelSU activo. Un **Reboot** completo descarga el LKM y devuelve el equipo al estado sin root.
   - **Nota sobre apagado con LKM activo:** mientras el módulo temporal está cargado, un apagado convencional en HyperOS puede provocar un reinicio. Reinicia primero a un arranque limpio si necesitas apagar el equipo por completo.
7. Pulsa **`CHECK FOR UPDATES`** cuando quieras comprobar si existe una nueva release de **eGUNS root** en GitHub y descargar el APK directamente.

---

## Compilación (Local y GitHub Actions)

### Compilación local

Requiere **JDK 17** y **Android SDK** (`platforms;android-34`, `build-tools;34.0.0`):

```sh
./gradlew assembleRelease
```

El APK firmado queda en `app/build/outputs/apk/release/app-release.apk`. La versión visible (`versionName`) se lee automáticamente desde [`version.txt`](version.txt).

### GitHub Actions

El flujo [`.github/workflows/build.yml`](.github/workflows/build.yml) soporta `push` a `main`, `pull_request` y ejecución manual (`workflow_dispatch`):

1. Configura **Temurin JDK 17** e instala **Android SDK 34** + `build-tools;34.0.0`.
2. Compila `./gradlew assembleRelease` firmando con `keystore.p12` (sobrescribible mediante variables de entorno `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) y asigna `VERSION_CODE` con `github.run_number`.
3. Publica el artefacto **`eGUNS-root-apk`** y, en eventos `push`, genera la pre-release `v<version>` con `eGUNS-root-<version>.apk` adjunto.

---

## Créditos

- **Port y mantenimiento de eGUNS root:** [@apostolwario](https://github.com/ApostolWario)
- **Base de la aplicación:** PuddingRoot
- **Implementación base:** [Dream-Rainy/CVE-2026-98260](https://github.com/Dream-Rainy/CVE-2026-98260) (derivado de [YuKongA/CVE-2026-98260](https://github.com/YuKongA/CVE-2026-98260))
- **Referencia arquitectónica:** [zsw125/o3root](https://github.com/zsw125/o3root)
- **Shizuku:** [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku)

No se reclama licencia sobre el código derivado de terceros; consulta los repositorios originales.
