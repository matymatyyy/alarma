# Vencimientos

App para Android (Kotlin + Jetpack Compose) con todo lo que tenés que pagar o renovar, ordenado por fecha, y avisos antes de que venza.

> La app de alarma que había antes en este repo quedó guardada en la rama `old-alarma`.

## Qué tiene
- **Lista ordenada por fecha** con los días que faltan y un color según lo cerca que esté: verde (más de 10 días), amarillo (4 a 10) y rojo (3 o menos, o ya vencido).
- **Resumen arriba**: cuántos vencen en los próximos 30 días, cuántos ya vencieron y cuánto suman.
- **Cargar uno**: nombre (con ideas rápidas como Monotributo, Seguro de la moto, Licencia), fecha, monto opcional, si se repite (todos los meses o todos los años), cuándo avisar y una nota.
- **Marcar pagado**: si se repite pasa solo a la próxima fecha (el 31 vuelve a ser 31 después de febrero); si no, queda en "Ya pagados". Se puede deshacer.
- **Avisos en el celu, sin internet**: unos días antes (1, 3, 7 o 15, a elección), el día anterior, el mismo día y todos los días mientras esté vencido. La notificación tiene el botón **Ya lo pagué**.
- **Historial de pagos** con lo pagado este mes y en el año.
- **Ajustes**: hora de los avisos y un aviso de prueba.

## Compilar e instalar
- Cada push arma el APK con GitHub Actions. En `main` además lo publica en **Releases**, listo para bajar desde el celu.
- En Android Studio: abrí la carpeta, dejá que sincronice Gradle y tocá **Run**, o `./gradlew assembleDebug` (queda en `app/build/outputs/apk/debug/`).

La primera vez que la abrís pide permiso para mandar notificaciones. Sin ese permiso no llegan los avisos.
