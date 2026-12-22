# Alarma

App de alarma para Android (Kotlin + Jetpack Compose) pensada para no quedarte dormido.

## Qué tiene
- Todas las alarmas que quieras: hora, días (L a D, con atajos "Lun a vie", "Finde", "Todos" o "Una sola vez"), nombre, tono del sistema o una canción del celu, volumen, subida gradual, vibración.
- Suena en **pantalla completa como una llamada**, aunque el celu esté bloqueado. Botones grandes: **Ya me levanté** y **Posponer**.
- **Si no la apagás, vuelve a sonar** cada N minutos (5, 10, lo que elijas) hasta un máximo configurable o sin límite.
- **Cuentas para apagarla** (opcional): tenés que resolver 1 a 5 cuentas antes de cortarla.
- **Control de despierto** (opcional): unos minutos después de apagarla vuelve a sonar una vez para confirmar que no te dormiste de nuevo.
- Saltar la próxima, duplicar, eliminar.
- Sube el volumen de alarmas del teléfono al máximo mientras suena y lo deja como estaba (se puede apagar en Ajustes).
- Sobrevive a reinicios, cambios de hora y actualizaciones.
- **Dos widgets de inicio**:
  - *Alarma de mañana*: tocás la hora y queda activada para el día siguiente; con − y + la movés de a 15 minutos. La hora base se configura en Ajustes.
  - *Próxima alarma*: muestra cuándo suena la próxima y tiene botón **Saltar**.

## Compilar e instalar
1. Abrí la carpeta `alarma-app` en Android Studio (Ladybug 2024.2 o más nuevo) y dejá que sincronice Gradle.
2. Conectá el celu con la depuración USB activada y tocá **Run**. O generá el APK con *Build → Build APK(s)* (queda en `app/build/outputs/apk/debug/`).
3. Desde la terminal también sirve: `./gradlew assembleDebug`.

Si lo subís a un repo de GitHub, el workflow `.github/workflows/build.yml` arma el APK solo (como en Rocola) y lo deja como artefacto.

## Permisos (la primera vez)
Al abrir la app aparece una tarjeta roja con lo que falte. Tocá **Activar** en cada uno:
- **Notificaciones**: sin esto no se ve la alarma.
- **Alarmas a horario exacto** (Android 12): para que suene en el minuto justo. En Android 13+ ya viene dado.
- **Pantalla completa** (Android 14+): para que aparezca como llamada con el celu bloqueado.
- **Sin límite de batería**: para que el sistema no la frene de noche.

**En Xiaomi / Redmi / POCO** además: Información de la app → *Inicio automático* activado, *Ahorro de batería* → *Sin restricciones*, y en *Otros permisos* → *Mostrar en pantalla de bloqueo* y *Mostrar ventanas emergentes en segundo plano*.

Después de configurar, usá **Probar** en una alarma para ver la pantalla completa y escuchar el tono.

## Estructura
- `data/`: alarmas (Room) y ajustes (DataStore).
- `alarm/`: programación con `AlarmManager.setAlarmClock`, receptores, servicio que hace sonar y notificaciones.
- `ui/`: pantallas en Compose (lista, edición, ajustes, pantalla de alarma).
- `widget/`: widgets con Glance.
