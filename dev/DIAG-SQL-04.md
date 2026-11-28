# DIAG-SQL-04 — Diagnóstico externo de SQL Server

28/11/2026. Inspección de logs, procesos y contadores, sin consultas SQL. Se preservan cambios 05.3/05.4 y diagnósticos previos. No reinicios, cierres, ajustes, limpiezas, modificaciones de datos, commits ni push. No se consulta la cobranza incierta.

## Hallazgo principal y certeza

El estado cambió respecto del contexto inicial: contenedor **running/unhealthy**, mismo inicio 14:07:49.591 UTC, RestartCount=0, OOMKilled=false. La primera captura tenía 32 healthchecks fallidos consecutivos; la última 59. Las últimas comprobaciones de salud excedían 5 s. El evento Docker de transición a unhealthy es epoch 1795876987: **14:43:07 UTC / 09:43:07 Lima**.

El errorlog actual ya contiene **FAIL_PAGE_ALLOCATION, error 701 y error 17803 del 28/11**, no solo antecedentes del 25/11. Esto confirma fallos de asignación de memoria dentro del motor y al establecer conexiones en esta ventana. No demuestra aún qué originó esa condición ni que el INSERT anterior fuera causado por el mismo episodio.

## Línea temporal

| UTC | Lima | Evento y fuente |
|---|---|---|
| 14:07:49.591 | 09:07:49 | Inicio actual del contenedor, docker inspect |
| 14:08:05–14:08:07 | 09:08:05–09:08:07 | Disponible para conexiones y recuperación terminada, errorlog |
| 14:26:20.87 | 09:26:20 | Error 12412 al acceder a tabla interna de Query Store, spid59 diagnóstico previo |
| 14:40:43 | 09:40:43 | DIAG-SQL-03: apertura de conexión de 27,5 s; consulta mínima posterior termina en timeout. No se repite aquí |
| 14:43:07 | 09:43:07 | Docker cambia a unhealthy |
| 14:45:32.54 | 09:45:32 | Failed allocate pages: FAIL_PAGE_ALLOCATION 1, spid48s |
| 14:45:34.59 | 09:45:34 | Error 701, severity 17, state 123; memoria insuficiente en resource pool default |
| 14:45:34.91 | 09:45:34 | Error 17803, severity 20, state 15; fallo de asignación al establecer conexión, cerrada por SQL |
| 14:47:33.38 | 09:47:33 | Nuevo 701 del pool default |
| 14:47:34.94 | 09:47:34 | Otro FAIL_PAGE_ALLOCATION y reporte automático de memoria MSR-10 |

Se contrastó UTC del contenedor y marcas Z/epoch de Docker. Windows muestra horas locales; se normaliza a Lima UTC−05:00. El log Spring contemporáneo con hora exacta del warning Hikari y del INSERT no está disponible en archivos locales revisados: los archivos backend accesibles son del 26/11. Los errores Hikari/QueryTimeoutException son evidencia aportada por el PO; su correlación temporal exacta sigue pendiente. El 12412 del spid diagnóstico no se declara causa raíz del INSERT.

## Recursos: host, WSL y contenedor

### Windows, muestra 14:46:43 UTC

- Memoria visible: 8041336 KiB (~7.67 GiB), disponibles 819 MiB según contador, física libre 730172 KiB según otra fuente de la captura. Son métricas distintas, no contradicción ni suma.
- Comprometida: 22916636672 bytes (~21.34 GiB) sobre límite 31977041920 (~29.78 GiB). No equivale a RAM residente.
- PagesInputPersec=132 y PageReadsPersec=23: hay actividad de entrada de páginas desde disco, menor en esta muestra que en DIAG-03 (3233/585). No demuestra saturación sostenida ni que todas provengan del pagefile.
- CPU host 40% sobre 12 procesadores lógicos; disco C cola 0, 1% DiskTime, ~1 MB/s de lecturas. No se acredita un cuello de I/O sostenido en esta instantánea.
- Consumo privado agregado, no memoria residente: WSL 3925 MiB, Chrome 2176, IntelliJ 1725, dos Java 1013, MySQL 618, Node 526. Permanecen candidatos para revisar carga, no procesos detenidos por Codex. Los dos Java fueron identificados en DIAG-02 como backend y Maven padre, no dos backends.

### Docker Desktop / WSL2

- Docker engine responde a inspect/stats/info/events; kernel 6.18.33.2-microsoft-standard-WSL2, 12 CPU visibles y memoria total 3928637440 bytes (~3.66 GiB).
- wsl --list --verbose y --status: docker-desktop Running, versión 2. Solo consultas de estado; no se inicia otra distribución ni se reinicia WSL.
- Linux /proc/meminfo: total 3836560 KiB; disponible 2410464 KiB (~2.30 GiB), swap total 1 GiB con ~196 KiB usados en la instantánea. Committed_AS=3168300 KiB y CommitLimit=2966856 KiB; overcommit_memory=1. No se interpreta esa relación como un límite estricto agotado ni como causa demostrada.
- PSI de memoria/I/O del huésped y del cgroup: promedios instantáneos en 0.00. CPU del huésped some avg10=0.03, avg60=0.05; no evidencia de saturación sostenida. No descarta picos previos o presión del host Windows.

### Contenedor / proceso SQL

- Memory=3221225472 bytes (3 GiB), MemorySwap=6442450944, NanoCpus=2000000000 y cpu.max=200000/100000 (2 CPU). Sin modificar límites. memorySwap es configuración conjunta, no swap efectivamente consumida.
- Docker stats: 1.148 GiB / 3 GiB, CPU 61.47%, 226 PIDs/tareas. No prueba agotamiento del límite duro.
- memory.current=1964724224 bytes (~1.83 GiB) incluye caché/contabilidad distinta de docker stats; memory.swap.current=0. memory.events low/high/max/oom/oom_kill todos 0.
- Linux sqlservr PID 13 está vivo, estado Sl, RSS 798608 KiB (~780 MiB), VSZ 5633500 KiB, CPU 54.7% acumulada desde su inicio, no un muestreo de CPU instantáneo. launch_sqlservr y el proceso auxiliar continúan activos.
- Throttled_usec=84325948 y nr_throttled=537 son acumulados desde arranque. No se atribuye la incidencia a esos totales ni se cambia la cuota.

## Memoria del motor según el errorlog existente

El reporte automático MSR-10 de 14:47:34–14:47:35 UTC incluye:

- Available Physical Memory: 179 MB; Available Paging File: 179 MB.
- System physical memory low: **false**; Process physical memory low: **true**; Process virtual memory low: false.
- Target Committed del Memory Manager: ~154.50 MB; Current Committed: ~154.98 MB; Last OOM Factor: EscapeTimeout.
- Pool default: Total Target ~146.77 MB, Total Limit ~263.16 MB. Son valores de ese reporte, no lectura actual de max server memory.
- El mismo reporte indica Working Set de 4 GB, mientras Linux RSS y Docker muestran otros valores. Esa divergencia de medición no se reconcilió; no se afirma que el proceso realmente ocupe 4 GB físicos ni que violara el cgroup.

La señal de memoria baja del proceso y los errores son evidencia interna más fuerte que inferir falta de memoria solo por Windows. No se confunden la RAM física del host, el total de WSL, el límite cgroup de 3 GiB, MSSQL_MEMORY_LIMIT_MB=2048 declarado en compose o el presupuesto dinámico de pools SQL. No se consultó max server memory ni ningún DMV.

Microsoft describe [701](https://learn.microsoft.com/en-us/sql/relational-databases/errors-events/mssqlserver-701-database-engine-error) como fallo de asignación para ejecutar consultas y distingue causas externas, internas y límites de carga. [17803](https://learn.microsoft.com/en-us/sql/relational-databases/errors-events/mssqlserver-17803-database-engine-error) identifica fallo de asignación durante establecimiento de conexión. Esas descripciones apoyan el diagnóstico de mecanismo, no identifican por sí solas el origen en este entorno.

## Scheduler, I/O y eventos externos

En los segmentos existentes de logs revisados no aparecieron non-yielding scheduler, scheduler warnings, deadlocks, resource semaphore explícito, I/O stalled ni errores de lectura/escritura. Ausencia en ese material no los descarta: no se dispone de DMV, trazas de espera o decodificación XEL.

Consulta acotada de eventos Windows System desde 08:55 local para IDs 7/11/51/55/129/153/157/2004/2019/2020: sin coincidencias. No se encontraron canales Lxss/WSL/Hyper-V-Compute disponibles con los nombres buscados. No implica inexistencia de todos los eventos Windows ni se crean/habilitan canales.

Se leyeron hasta 350 líneas de tres logs existentes de Docker Desktop/monitor buscando falta de memoria, I/O, disco, WSL, fatal/panic: sin coincidencias. No se reactivó logging ni se asumió que esos archivos cubran todos los subsistemas. Los eventos Docker filtrados aportaron transición a unhealthy, sin eventos restart/die/oom en la ventana consultada.

Los eventos y ps muestran sqlcmd de healthcheck: son las comprobaciones SELECT 1 **preexistentes y automáticas** del contenedor. Codex solo leyó sus eventos/estado y no ejecutó sqlcmd ni SQL. No se deshabilitaron porque eso alteraría configuración. No se consultó ni modificó la cobranza de 60.

## Hipótesis ordenadas y límites

1. **Confirmado:** motor en fallo de asignación de memoria de proceso/pool, ahora también impide nuevas conexiones y acompaña estado unhealthy. Es el mecanismo inmediato observado, no diagnóstico definitivo de la causa inicial del INSERT.
2. **Hipótesis principal:** interacción entre presupuesto/contabilidad de memoria del proceso SQL y entorno virtualizado/cgroup, posiblemente influida por presión del host. Compatible con process physical memory low y presupuestos reducidos, pero sin OOM del cgroup y con memoria disponible en el huésped. No se demuestra un bug de SQL, una fuga, una configuración concreta incorrecta ni que aumentar RAM lo resuelva.
3. **Contribuyente posible:** presión de Windows y paginación; el host sigue con poca memoria disponible. No explica automáticamente toda la discrepancia de métricas del motor.
4. **Conexiones Hikari antiguas:** pueden añadir fallos después de la caída/reanudación de SQL; no son una explicación suficiente para los 701/17803 del motor. Reiniciar Spring solo no corrige ese mecanismo.
5. **CPU/scheduler, disco o bloqueos:** no demostrados por esta captura externa. No se intentaron consultas para descartarlos ni se interpreta healthy/unhealthy como evidencia de locks.

Se omiten perf/strace/ptrace, stacks adjuntos, nuevos dumps, DBCC, lectura de minidumps binarios y análisis SQL de XEL por riesgo/coste y por la prohibición de SQL. Los dumps previos SQLDump0001 datan del 25/11; no se alteran ni se eliminan logs.

## Reinicio: evaluación, no ejecución

**Es justificable proponer un reinicio controlado para recuperar disponibilidad**, dado el fallo repetido actual y la pérdida de salud. No sería una corrección de causa raíz y puede recaer si persiste la condición de memoria. Conviene conservar esta evidencia y confirmar un margen razonable del host antes de autorizarlo.

Orden propuesto por menor alcance:

1. Solo contenedor SQL del proyecto, mediante autorización separada y procedimiento controlado que conserve el volumen. No usar down -v, borrar contenedor/volumen ni cambiar recursos. Se pierden conexiones y estado volátil (incluidos locks y evidencia de espera); las transacciones abiertas pueden revertirse durante cierre/recuperación. Las confirmadas deberían persistir en el volumen bajo las garantías de recuperación del motor; no se garantiza el resultado del pago incierto sin consultarlo después.
2. Esperar recuperación y verificar salud con el procedimiento que el PO autorice entonces. **Este diagnóstico no ejecuta esas consultas.** Después, identificar consultivamente operación/pago antes de permitir nuevos intentos financieros.
3. Solo si SQL vuelve a funcionar y Spring sigue con conexiones inválidas, considerar reinicio separado del backend. Pierde sesiones HTTP en memoria, puede dejar solicitudes interrumpidas y requerir login. Conservar previamente la información local del intento sin compartir claves por chat. No reiniciar frontend/navegador ni cerrar la pestaña como primera acción.
4. Docker Desktop o WSL solo si hay evidencia de fallo de su plataforma o no se recupera el contenedor; afecta más componentes y distribuciones. No está justificado como primera intervención por los datos actuales.

## Cobranza incierta y preservación

Permanece **desconocida** la persistencia del intento de 60 PEN, PRUEBA UX054-REV, guía 980014. No se consultó durante DIAG-04. Mantener abierta la pestaña del intento; no reenviar POST, cambiar clave, registrar pago equivalente ni interpretar un reinicio como prueba de rollback. La clave local no garantiza que el pago exista y su pérdida no lo deshace. Después de cualquier recuperación autorizada, comprobar registros/operación exactos con lectura antes de decidir una recuperación contractual explícita.

Sin correcciones aplicadas, cierres, reinicios, consultas SQL, escrituras financieras, commits ni push. Se añade únicamente este informe.
