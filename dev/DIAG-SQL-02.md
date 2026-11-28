# DIAG-SQL-02 — Lentitud y timeout, diagnóstico sin correcciones

28/11/2026. Ventana observada aproximadamente 14:23–14:31 UTC / 09:23–09:31 America/Lima. Rama feature/frontend-angular, HEAD 57cc8ef8a5482ff770192d4d52e46eedc32534e6. Se preservan los cambios pendientes 05.3/05.4. No reinicios, cambios de configuración, migraciones, pruebas integradas ni instrucciones de modificación de datos. No commits/push.

## Conclusión y alcance de certeza

Se confirma lentitud/fallo de consultas SQL incluso fuera de JDBC/Spring: conexión .NET abierta, SELECT mínimo lento y consultas acotadas con timeout. Windows presenta poca memoria física disponible y actividad de paginación; es la hipótesis principal de contribución, no una causa raíz demostrada. No se pudo obtener el conjunto de DMV necesario para descartar bloqueos, presión interna de SQL o esperas de I/O. No se atribuye el incidente actual automáticamente al 701 histórico.

La situación de la cobranza incierta **no pudo determinarse**: falló por timeout la primera consulta del cliente. No se obtuvieron resultados de cliente/guía/cobranza/pago/aplicaciones/operación de ese intento. Esto no demuestra ausencia ni rollback. No hubo reintentos de pago.

## Infraestructura y recursos observados

| Dato | Resultado |
|---|---|
| Contenedor | lionsun-dev-sqlserver, running/healthy al principio y al final |
| Inicio actual | 28/11 14:07:49.591 UTC / 09:07:49 Lima |
| Reinicios/OOM | RestartCount=0, OOMKilled=false, memory.events oom=0/oom_kill=0 |
| Memoria cgroup | memory.max=3221225472 bytes, 3 GiB |
| Memoria Docker stats | 1.126–1.129 GiB / 3 GiB, 37.54% en primera muestra |
| memory.current | 1975123968 bytes en una muestra; incluye conceptos como caché y no equivale al working set de docker stats |
| Límite SQL declarado | MSSQL_MEMORY_LIMIT_MB=2048 en compose; log de arranque detectó 2048 MB, disponibles 365 MB. No se obtuvo max server memory efectivo de sys.configurations |
| CPU | NanoCpus=2000000000, cpu.max=200000 100000: 2 CPU. Docker reportó 47.43% y 46.65%, sin prueba de saturación sostenida |
| Throttling | nr_throttled 330→333; throttled_usec 62003208→62095232 entre muestras. Contadores acumulados, no porcentaje instantáneo |
| Presión cgroup | avg10/avg60 CPU, memoria e I/O en 0.00 durante la muestra; swap.current=0 |
| Disco SQL | df: volumen virtual 1007G, usado 4.5G, disponibles 952G, 1% usado. No confundir capacidad virtual del VHD con espacio físico del host |
| Disco Windows C | 210898989056 bytes libres (~196 GiB) de 510817251328 bytes |
| I/O Docker | Acumulado 1.46–1.47 GB leídos / 60.8–61.6 MB escritos. No es tasa ni prueba de lentitud de disco |

Un healthcheck superó 5 s a las 14:22:39–14:22:44 UTC; los siguientes terminaron correctamente. Healthy solo acredita que a veces responde SELECT 1, no que el flujo financiero funcione con normalidad.

### Windows/WSL

Windows informa 8041336 KiB visibles (~7.67 GiB); memoria libre inicial 671960 KiB (~656 MiB), muestra posterior 782 MiB disponibles. Memoria comprometida 24817881088 bytes (~23.1 GiB) sobre límite 31977041920 (~29.8 GiB), 77%. Comprometida no equivale a RAM residente.

Contadores de una muestra: PagesInputPersec=897, PageReadsPersec=135; acreditan entradas de páginas desde disco, que pueden incluir archivos mapeados y paginación, no exclusivamente pagefile. Disco C: cola actual 3, 25% DiskTime, 1033 lecturas/s, ~22.9 MB/s leídos. Los contadores formateados de latencia de disco devolvieron 0: no se interpretan como latencia real nula ni se deduce saturación sostenida de una sola muestra. CPU host 30% en muestra, 12 procesadores lógicos.

Consumo privado agregado por proceso, útil para planificar liberación de carga, no suma de RAM física: WSL 3931.5 MiB, Chrome 2234.6, IntelliJ 1741.6, Steam web helpers 1205, dos Java 1013, MySQL 617.9 y Node 526.2. No se cerró ninguno. Dentro de WSL se observaron MemTotal 3836560 KiB, MemAvailable 2436988 KiB, sin señal de presión cgroup en ese instante. Esta distinción impide afirmar que SQL agotó su memoria interna basándose solo en el host.

## Estado Spring/JDBC y tiempos

Puerto 8484: java.exe PID 20152, iniciado 27/11 16:44:45 UTC, anterior al arranque actual de SQL. PID padre 24368 es Maven spring-boot:run del proyecto; no son dos instancias de backend escuchando el mismo puerto. Angular escucha 4200, PID 31068.

GET /login de Angular: HTTP 200, 204 ms. GET /api/auth/csrf directo al backend: HTTP 200, 84 ms (14:30:51 UTC). Son rutas sin consulta financiera: demuestran capacidad de atender HTTP, no salud de la conexión a la base ni de login autenticado. No se enviaron contraseñas ni intentos de login.

La muestra de sys.dm_exec_sessions mostró diez sesiones JDBC sleeping, varias creadas hoy después del arranque SQL, y una SQLServerCEIP running. Esto acredita conexiones JDBC establecidas, no ausencia de transacciones abiertas/bloqueos; las columnas de transacciones no quedaron disponibles en la salida inicial formateada. No se repite esa consulta para obtenerlas.

Hikari Failed to validate connection/The connection is closed y HY008/QueryTimeoutException sobre INSERT cobranza son evidencia aportada por el PO. Los archivos backend disponibles en .local son del 26/11: no sirven para fechar el incidente actual del 28/11. Se solicitó al PO el bloque contemporáneo con marca temporal, sin credenciales; no se recibió durante esta toma. No se atribuye una causa a Hikari solo por ese warning. El reinicio de SQL con backend anterior hace plausible encontrar conexiones viejas, pero las sesiones nuevas y los timeouts .NET independientes impiden atribuir toda la lentitud al pool.

EjecutorOperacion fija timeout transaccional de 30 s. PagoServiceImpl toma puerta de cliente, consulta/bloquea guías y calcula distribución en backend antes de insertar cobranza. Que el timeout se manifieste en INSERT no prueba que ese INSERT sea el origen: puede quedar poco presupuesto transaccional después de trabajo/esperas anteriores. No se modificaron timeouts, aislamiento, locks ni Hikari/JVM.

## Logs SQL y correlación

- 14:07:57 UTC: detecta 2048 MB, disponibles 365 MB; es evidencia de arranque, no medición actual de agotamiento interno.
- 14:08:05 UTC: SQL listo para conexiones; recuperación de LionsunSystemV1_Dev termina hacia 14:08:07.
- 14:26:20.87 UTC: error **12412**, severidad 16, acceso a tabla interna de Query Store falló, HRESULT 0x80004005, spid59. Ese SPID corresponde a la conexión diagnóstica inicial. Ocurrió durante su fallo/cancelación: no demuestra que Query Store causara el INSERT incierto del PO.
- No se observaron 701, 17803, deadlock ni fallo de I/O en el errorlog actual consultado. Ausencia en ese archivo no descarta esperas/errores que no se registren allí.
- Errorlogs archivados .4/.5 sí contienen 701 y FAIL_PAGE_ALLOCATION del **25/11**, pools internal/default. Dumps SQLDump0001 tienen fecha del 25/11; no se abrieron dumps de memoria. Son antecedentes, no prueba del incidente del 28/11.

La hora exacta del intento del PO y su log Spring completo faltan; no se afirma correlación temporal demostrada entre su INSERT, los errores históricos o el 12412 diagnóstico. Logs SQL y marcas de contenedor se trataron como UTC, contrastados con date -u; Lima es UTC−05:00.

## SQL consultivo: intentos y límites

Script auxiliar ignorado .local/diag-sql02-read.ps1: credencial DPAPI existente solo en memoria, sin imprimir contraseñas/cookies/claves ni recibos completos. Sin pooling; Connect Timeout=5 s, CommandTimeout=5 s, LOCK_TIMEOUT=1500 ms por sesión. Solo SELECT y SET NOCOUNT/LOCK_TIMEOUT de la conexión; sin transacciones de escritura ni ajustes globales.

| Intento | Resultado |
|---|---|
| Apertura 14:25:59 UTC | 848 ms |
| SELECT mínimo DB/UTC/SPID | 682 ms, DB correcta, spid59 |
| dm_exec_requests TOP15 | Falló tras 5064 ms; excepción interna Win32Exception. No se repitió |
| dm_exec_sessions TOP20 | 2491 ms, sesiones descritas arriba |
| dm_os_waiting_tasks TOP15 | Falló tras 10019 ms y conexión cerrada; se detuvo esa conexión. No se repitió |
| Segunda conexión, prioridad al cliente | Abrió en 99 ms, sin repetir DMV fallidas |
| Cliente exacto PRUEBA UX054-REV / guía 980014 | Falló tras 10105 ms, código SQL **-2**, Win32Exception interna; no se obtuvieron filas. Se detuvo todo SQL sin repetirla |

El tiempo de pared puede superar CommandTimeout durante cancelación/espera de transporte; no se aumentó el timeout para insistir. En la primera captura se registró solo la excepción más interna y se perdió el número SQL de esas dos DMV: no se inventa su código. El capturador se ajustó para conservar la cadena de códigos y acreditó -2 en la lectura del cliente.

Quedaron **sin ejecutar**, por no existir una consulta normal fiable, las consultas preparadas de dm_os_memory_clerks, dm_os_sys_memory, dm_os_process_memory, dm_exec_query_memory_grants, dm_tran_locks, dm_os_schedulers, sys.configurations e I/O por archivo. También las consultas posteriores de cobranza/pago/aplicaciones/operaciones. No se sustituyen esos datos por conjeturas. No se lanzaron consultas pesadas ni se repitieron automáticamente las fallidas.

No se puede afirmar ni descartar cadena de bloqueo, transacción durmiente, memory grants pendientes, presión SQL interna o latencia por archivo. Estos límites son materiales para la conclusión de causa raíz.

## Cobranza de resultado incierto

Datos del PO: PRUEBA UX054-REV, 60 PEN, fecha efectiva 28/11/2026, guía 980014. Se prepararon SELECT acotados sobre cliente, venta, cobranza, pago, aplicaciones y metadata de operación. La primera lectura del cliente agotó tiempo: no se llegó a leer pago u operación.

**Resultado: desconocido.** No hay evidencia consultiva suficiente para afirmar creación, ausencia o rollback. La excepción del INSERT hace plausible un rollback por el ejecutor transaccional, pero no lo demuestra para el intento exacto. Una futura coincidencia de cliente/importe/fecha tampoco prueba identidad.

No se encontró GET de recibo por clave idempotente en controllers. Existe búsqueda interna por actor/tipo/clave en OperacionRepository y recibo_json persistido en operacion; con identificadores originales y conexión estable podría verificarse mediante SELECT parametrizado, sin revelar claves en informe. El replay por POST no es consulta de solo lectura: si no hubiera operación podría crearla, por lo que no se ejecutó. No se solicitaron claves reales por chat ni se imprimieron las existentes.

## Hipótesis por evidencia

1. **Presión de memoria/paginación del host contribuyendo a la lentitud de JVM/WSL/SQL.** Apoyada por poca RAM disponible, compromiso y actividad de páginas desde disco. Falta un contraste controlado antes/después de liberar carga; no se demuestra causalidad exclusiva.
2. **Problema de ejecución/esperas interno de SQL, incluido bloqueo o recursos.** Las consultas muy pequeñas y las DMV fallan pese a conectar. Falta la evidencia de esperas/locks/memory grants; 12412 es una señal adicional que debe investigarse sin atribuirle todavía la causa original.
3. **Conexiones JDBC obsoletas tras apagar/reiniciar SQL.** Compatible con backend del día anterior y warning Hikari; puede contribuir. No explica por sí sola los fallos de la conexión .NET nueva.
4. **Saturación CPU/throttling o I/O sostenida.** No acreditada en las muestras: CPU host 30%, Docker ~47%, presión cgroup instantánea 0.00 y sin disco lleno. Un pico anterior o espera de disco no quedan descartados.
5. **Consulta/regla específica de Cobranzas o cambios frontend.** No hay evidencia suficiente: fallan operaciones generales y SELECT ajenos al backend. No se descarta tiempo acumulado dentro de la transacción, pero no hay base para cambiar el INSERT, índices o reglas.

**Causa raíz demostrada: ninguna todavía.** Sí está demostrada la degradación SQL y la presión observada del host; distinguirlo evita corregir el componente equivocado.

## Plan propuesto, sin ejecutar

1. Obtener del PO log Spring contemporáneo y hora exacta; conservar la pestaña/borrador del intento incierto y no reenviar pagos. Mantener los identificadores originales localmente, sin publicarlos.
2. Con aprobación, reducir carga de aplicaciones no necesarias guardando trabajo, sin cerrar la pestaña del intento. Medir RAM/paginación y luego una única consulta SQL mínima acotada. No cerrar automáticamente Chrome, IntelliJ, Steam o MySQL: algunos pueden ser necesarios o contener trabajo.
3. Si SQL responde, tomar una sola captura de solicitudes/bloqueos/memoria/grants/schedulers/configuración y consultar el pago/operación exactos. Aclarar persistencia y transacciones antes de cualquier recuperación o reinicio.
4. Si SQL está sano pero JDBC no, proponer reciclado controlado del backend, con aprobación y advertencia de pérdida de sesiones HTTP en memoria. No ocultar el problema subiendo timeouts o tocando el pool sin evidencia.
5. Si sigue degradado, investigar Query Store/esperas y presupuesto de recursos de host/WSL/SQL con evidencia. Cambiar una sola variable por vez, plan de reversión y métricas comparables. No aumentar a ciegas RAM del contenedor en un host de 8 GB ni atribuirlo al 701 antiguo.
6. Reinicio de SQL/Docker, ajustes JVM/Hikari, Docker/WSL, memoria SQL, RECONFIGURE/ALTER, cambios de Query Store/esquema/índices requieren autorización específica y una propuesta separada. KILL, limpieza de cachés, migraciones y escrituras financieras no forman parte de este diagnóstico.

No se aplicó ninguna corrección. Solo se añadió este informe y el auxiliar ignorado de lectura; trabajo funcional previo conservado. Sin commits/push.
