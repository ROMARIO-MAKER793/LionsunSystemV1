# REC-SQL-01 — Recuperación controlada del contenedor SQL

28/11/2026. Única intervención de servicio autorizada y ejecutada: `docker restart --timeout 60 cc258b32cf9c502f78e810a5743850b47e7616359f498c9d93a0e2053626ff76`. Sin recreación, eliminación, cambios de imagen/recursos/configuración, reinicio de Docker/WSL/Windows/Spring, migraciones ni instrucciones de modificación de datos comerciales. No POST financieros ni claves nuevas. Sin commits/push. Cambios funcionales pendientes 05.3/05.4 conservados.

## Verificación previa y evidencia

- Nombre: lionsun-dev-sqlserver.
- ID completo: cc258b32cf9c502f78e810a5743850b47e7616359f498c9d93a0e2053626ff76.
- Compose project/service: lionsun-dev / sqlserver.
- Imagen: mcr.microsoft.com/mssql/server:2022-CU20-ubuntu-22.04; ImageId sha256:7c29dfbac885ad7519e219c7fe4aee0e67283e21a10e9c252d13b0fbde1866f8.
- Recursos: 3221225472 bytes (3 GiB), NanoCpus 2000000000 (2 CPU).
- Volumen local persistente: lionsun_dev_sqlserver_data, creado 24/11/2026 22:32:13 UTC, etiquetas del proyecto verificadas.
- Source/Mountpoint: /var/lib/docker/volumes/lionsun_dev_sqlserver_data/_data.
- Destination: /var/opt/mssql, montaje tipo volume, RW=true.

Al iniciar esta recuperación ya estaba **exited/unhealthy**, exitCode=235, FinishedAt=15:01:43.931 UTC, OOMKilled=false. No se atribuye el código de salida a una causa concreta sin más evidencia. Docker Desktop respondía; no había otro SQL Server activo. No fue Codex quien detuvo el contenedor durante REC-01.

Por estar detenido, no fue posible listar archivos internos mediante docker exec antes de reiniciar. La persistencia sí se confirmó con el montaje nominal, ubicación y existencia/etiquetas del volumen. El reinicio opera sobre ese mismo ID y no elimina ni recrea contenedor/volumen. Después se verificaron archivos y base ONLINE.

Se guardaron, en .local ignorado por Git, rec-sql01-previo.json con metadata segura y rec-sql01-errores-previos.txt con 36 líneas relevantes de logs previos (701/17803/FAIL_PAGE_ALLOCATION/12412). Los originales se conservaron. No se guardaron credenciales, claves idempotentes reales ni cookies. DIAG-SQL-04 conserva también la evidencia narrativa anterior.

## Reinicio y recuperación

Comando autorizado retornó exit 0 y el mismo ID. Inicio nuevo: **15:04:14.145 UTC / 10:04:14 Lima**. Comprobaciones posteriores acreditan mismo ID, ImageId, nombre/ubicación/fecha de creación del volumen y límites; binding conservado 127.0.0.1:11433 → 1433/tcp.

Log de arranque:

- 15:04:29.58 UTC: listo para conexiones.
- 15:04:30 UTC: errores 18456, estado 38, al intentar abrir LionsunSystemV1_Dev antes de terminar su recuperación. Son fallos transitorios de esa fase; no se clasifican como contraseña incorrecta ni como desaparición de la base.
- 15:04:31.30 UTC: comienza apertura de LionsunSystemV1_Dev; 123 transacciones rolled forward, 0 rolled back en recuperación.
- 15:04:32.32 UTC: Recovery is complete.

Esas cifras generales de recuperación no identifican ni prueban el resultado del intento financiero incierto.

Los archivos LionsunSystemV1_Dev.mdf y LionsunSystemV1_Dev_log.ldf permanecen en /var/opt/mssql/data, ambos de 8 MiB según ls. SELECT confirmó DB_NAME=LionsunSystemV1_Dev y estado **ONLINE**. No se creó ni restauró base alguna.

## Mediciones consultivas posteriores

Una conexión .NET sin pooling, usando la credencial DPAPI existente en memoria. Connect Timeout=5 s, CommandTimeout=3 s y LOCK_TIMEOUT=1000 ms de sesión; ninguna consulta se repite automáticamente. Se detiene ante fallo o consulta >1500 ms. Solo SELECT y ajustes locales de NOCOUNT/LOCK_TIMEOUT, sin cambios globales.

Captura de 15:07:15 UTC / 10:07:15 Lima:

| Medición | Tiempo |
|---|---:|
| Abrir conexión | 183 ms |
| SELECT mínimo/base ONLINE | 42 ms |
| Cliente exacto | 77 ms |
| Cobranzas/pagos del cliente | 39 ms |
| Aplicaciones relacionadas | 20 ms |
| Guía y saldo | 32 ms |
| Crédito disponible | 11 ms |
| Operaciones enlazadas | 11 ms |
| Sesiones JDBC | 23 ms |

Contrasta con DIAG-03: abrir conexión 27499 ms y consulta mínima fallida con -2 tras 8149 ms. Se recuperó la disponibilidad durante esta ventana; no es una prueba de carga ni de estabilidad prolongada.

Muestra docker stats de 15:08:51 UTC: **868.9 MiB / 3 GiB (28.29%), CPU 1.86%**. Última revisión 15:11:59 UTC / 10:11:59 Lima: running/healthy, FailingStreak=0. No reaparecieron 701, 17803 ni FAIL_PAGE_ALLOCATION en los logs posteriores revisados. La ventana observada es de aproximadamente ocho minutos desde el arranque; no acredita solución definitiva.

## Cobranza de resultado incierto

Se consultó exclusivamente el caso autorizado:

| Evidencia a las 15:07:15 UTC | Resultado |
|---|---|
| Cliente PRUEBA UX054-REV | ID 1007, activo |
| Cobranzas/pagos para ese cliente | Sin filas |
| Aplicaciones de los pagos de ese cliente | Sin filas |
| Guía 980014 | ID 1009, cliente 1007, sin operación de anulación |
| Obligación vigente | S/ 100.00 |
| Aplicado neto | S/ 0.00 |
| Saldo guía | S/ 100.00 |
| Crédito disponible del cliente | S/ 0.00 |
| Operaciones enlazadas a cobranzas de ese cliente | Sin filas |

Los saldos se leyeron mediante agregaciones decimales acotadas, respetando signos de AjusteRepository y netos/compensaciones/reversiones de PagoRepository. No se ejecutaron servicios de escritura ni simulaciones persistentes.

**Estado observado: no aparece pago confirmado de S/ 60 ni otra cobranza para ese cliente en esta captura.** Es compatible con que el intento no se confirmara, pero no se declara identificado el intento exacto o demostrado su rollback. No se dispone de clave/operación original para correlación inequívoca. La consulta de operaciones enlazadas no descarta por sí sola una operación sin cabecera enlazada. No se imprimieron ni consultaron claves reales ni recibos completos; no se reenviaron POST, no se crearon claves ni se registró/revirtió dinero.

## Spring Boot y GET

No se reinició Spring Boot. Se observaron diez sesiones JDBC nuevas creadas a las 15:04:35–36 UTC, con peticiones posteriores al arranque SQL y open_transaction_count=0 en la captura. Evidencia de que el backend volvió a establecer conexiones, no validación de todos sus casos de uso.

GET sin credenciales, 15:07:59 UTC:

- Angular /login: HTTP 200, 228 ms.
- Backend /api/auth/csrf: HTTP 200, 138 ms; token no impreso.
- Backend /api/auth/me: HTTP 401, 26 ms, esperado sin cookie de sesión.
- Proxy /api/clientes/1007/cobranzas?page=0&size=20: HTTP 401, 36 ms, esperado sin autenticación.

Los 401 anónimos no son evidencia de fallo JDBC. Las rutas públicas no demuestran ejecución de una consulta financiera mediante Spring. Se pidió al PO comprobar Clientes/Cobranzas en otra pestaña con su sesión, conservando abierto el formulario incierto y sin enviar pagos; esa validación autenticada queda pendiente de su respuesta. No se pidieron cookies/contraseñas, no se hizo login POST ni se reutilizó una sesión real mediante scripts. No hay evidencia actual suficiente para justificar reiniciar también el backend; si persisten warnings Hikari o errores de consultas autenticadas, se documentan y se pide autorización separada antes de reiniciarlo.

## Riesgos y recomendación

La causa raíz de los fallos de memoria anteriores sigue abierta. El reinicio eliminó estado volátil y puede recuperar disponibilidad sin corregir presupuesto/contabilidad/presión del host que causó el fallo. No se cambian RAM, CPU, max server memory, Docker/WSL, Hikari o JVM basándose solo en esta mejoría.

Continuar primero con comprobaciones GET de interfaz y observación de logs/latencia, sin pruebas de carga. Mantener el formulario incierto abierto mientras se decide la recuperación y no generar un pago equivalente con otra clave. Un replay del POST puede crear el pago si no existe: no es una consulta de solo lectura y no está autorizado en REC-01. Para reanudar una prueba financiera se requiere una decisión explícita del PO después de revisar estado e identificadores del intento.

No cerrar pestaña ni reiniciar backend/navegador como parte automática de esta recuperación. Si reaparecen 701/17803 o latencias graves, detener escrituras y reportar antes de otra intervención. SQL está disponible en la ventana medida; **no se declara resuelta la causa raíz**.
