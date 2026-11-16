# F5-CREDITO / C2 — Historial y reversión compatibles con crédito

Base: auditoria-lionsun, HEAD 6ea94c3441097c8cb41794bfc8d2d894ff0ef339;
árbol inicial limpio. Sin commit/push. Estado vigente: CORREGIDO Y VERIFICADO
mediante carrera y regresión dirigidas; pendiente de revisión del responsable.
Las secciones de diagnóstico conservan estados y errores históricos; el cierre
vigente se detalla al final. No se declaran resueltos los incidentes históricos Hikari.

## Comportamiento y contratos

GET /api/cobranzas/{cobranzaId} y GET /api/clientes/{clienteId}/cobranzas
conservan cabecera, pago, estado, reversión y campos originales de aplicaciones.
Se permite aplicaciones=[] para un pago legítimamente disponible. Se conserva la
cardinalidad actual de un pago por cobranza; no se habilitan pagos mixtos.

Cada aplicación añade origen (INICIAL si su operación coincide con la cobranza,
POSTERIOR en otro caso), secuencia, actorId, tipoOperacion, registradoEn UTC,
importeNeto y compensaciones. Cada compensación identifica compensacionId,
operacionId, actorId, fechaEfectiva, registradoEn e importe original positivo.
Origen POSTERIOR no presume una operación de crédito inexistente: tipoOperacion
informa el tipo realmente persistido. Las fechas/actor de aplicaciones posteriores
proceden de su propia operación, nunca de la cabecera original.

Orden de aplicaciones por pago: instante técnico de operación ASC, operación ID ASC,
secuencia ASC, aplicación ID ASC. Compensaciones: instante, operación ID e ID ASC.
La paginación y el orden de cabeceras no cambian. No se paginan/truncan hijos.

POST /api/admin/pagos/{pagoId}/reversion conserva entrada {motivo}, Basic, CSRF,
ADMINISTRADOR, Idempotency-Key, códigos HTTP y recibo versión 1. Actor autenticado;
fecha efectiva de servidor en Lima, instante técnico UTC. El monto revertido sigue
siendo el monto original COMPLETO. El detalle contiene solo compensaciones nuevas,
por importes netos positivos. Sin aplicaciones netas: detalle aplicaciones=[].

| Modalidad | Efecto |
|---|---|
| Completamente aplicado histórico | Compensa originales íntegros, como antes |
| Parcialmente aplicado con disponible | Compensa solo aplicado neto e invalida el disponible |
| Totalmente disponible | Registra reversión/auditoría sin compensaciones |
| Crédito reutilizado parcial/totalmente | Neutraliza netos de todas las operaciones del pago, reabre sus guías |

No genera otro pago, devolución bancaria o crédito adicional. No modifica pagos
hermanos. Suma de compensaciones nuevas puede ser menor que montoRevertido.
Aplicaciones ya totalmente compensadas no reciben otra compensación de cero.
Las parcialmente compensadas reciben únicamente original menos compensaciones.

## Integridad, atomicidad y locks

Se reutiliza la validación de C1 antes/después de revertir, y en historial no vacío:
montos positivos y exactos, cada aplicación no sobrecompensada, neto por pago no
superior al monto vigente, disponible no negativo, mismo cliente para netos vigentes
y revertido con todas sus aplicaciones neutralizadas. No se ocultan inconsistencias.
La validación de C1 abarca todos los pagos del cliente, no solo el pago consultado.

EjecutorOperacion, tipo/huella de REVERTIR_PAGO y replay permanecen intactos.
Descubrimiento escalar del cliente sin lock previo de pago; puerta X; revalidación;
guías distintas por ID ASC; locks exclusivos/versionado antes de insertar hijos.
Se leen compensaciones en lote y calculan netos bajo esa misma puerta. La comprobación
de C1 retoma S del cliente que ya está protegido por X; no introduce otra puerta.
Se verifican saldos finales por guía y neutralización del pago antes del commit.
Reversión, compensaciones, versiones, auditoría y recibo comparten transacción.

Historial conserva puerta S y readOnly. Usa consultas en lote de aplicaciones y
compensaciones. En páginas no vacías añade dos consultas de validación C1 y una de
compensaciones: 8 consultas de negocio por página y 9 por detalle, sin N+1.
El costo de validar todos los pagos y las limitaciones de volumen de C1 permanecen.
No cambia SNAPSHOT de deudores, aislamiento global, timeouts ni escrituras de cobranza.

## Compatibilidad

No se modifican pago/aplicaciones originales, recibos ni huellas históricas.
Los campos antiguos del historial conservan su significado; ampliación aditiva en
aplicaciones. Replay sigue devolviendo el recibo almacenado sin reconstruirlo.
La ausencia de aplicaciones deja de ser inconsistencia por sí sola; debe existir
un pago válido y su disponible debe conciliar. C1 y estado de cuenta reutilizan los
netos existentes. No se crean migraciones ni cambia V1–V8.

## Verificación

Primera ejecución: compilación main/tests correcta, 11 unitarias aprobadas
(CreditoConsultaTest 5, EstadoCuentaTest 3, HistorialCobranzaTest 3), sin fallos,
errores u omitidos. IT: 6 métodos, 3 aprobados y 3 fallidos, cero errores/omitidos.
Maven 14 min 44 s; clase IT 778.0 s; BUILD FAILURE.

| Método IT | Resultado inicial | Segundos |
|---|---|---:|
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | Aprobado | 6.337 |
| historialCobranzasContratoYLotes | Aprobado | 41.943 |
| reversionCompletaContratosYSaldos | Aprobado | 396.056 |
| reversionRollbackYRestricciones | Falló: 201 esperado, 500 por timeout | 162.347 |
| reversionCreditoModalidadesEHistorial | Falló antes del escenario, alta cliente 500 | 37.207 |
| reversionCreditoCarreraEInconsistencia | Falló antes del escenario, alta cliente 500 | 49.133 |

Se registraron HY008/QueryTimeoutException en actualización de versión, agregados
de C1 y altas de cliente (operación/historial), además de errores CHECK esperados
de inyección. La advertencia Hikari indica delta de housekeeper 4 min 51 s; no
demuestra causa. Una captura de hilo mostró main esperando HTTP en el método de
rollback, y un hilo servidor esperando JDBC en descubrimiento escalar del cliente.
SQL Server reportó 71.70% CPU y 1.152 GiB/3 GiB en una observación: no prueba causalidad.
La consulta diagnóstica SQL posterior encontró el contenedor ya cerrado, sin DMV
válida para determinar bloqueadores. No se atribuyen los fallos automáticamente a
infraestructura ni se prueba una regresión financiera por esos datos.

Segunda ejecución limitada a verificaciones pendientes y bootstrap, en nueva base
efímera, sin cambiar código ni timeouts: 11 unitarias aprobadas; 4 IT, 3 aprobados
y 1 fallido, sin errores/omitidos. BUILD FAILURE; Maven 23 min 59 s.

| Método IT | Resultado posterior | Segundos |
|---|---|---:|
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | Aprobado | 5.806 |
| reversionRollbackYRestricciones | Aprobado | 1010.121 |
| reversionCreditoModalidadesEHistorial | Aprobado | 159.152 |
| reversionCreditoCarreraEInconsistencia | Falló: [201,409] esperado, [500,500] real | 98.408 |

La carrera alcanzó el escenario nuevo tras rechazar sobreaplicación y restaurar el
fixture. Los dos POST dieron HY008/QueryTimeoutException: uno al bloquear guía con
UPDLOCK/HOLDLOCK/ROWLOCK y otro en puerta X del cliente. No hay grafo de deadlock ni
captura de recursos que demuestre un ciclo o la causa del timeout. El monitor guardó
twoDistinctSessionsBlocked=true y una observación de sesiones 71/74 con
SLEEP_BUFFERPOOL_HELPLW y blocking_session_id=0; no identifica por sí sola qué
petición usaba cada sesión ni explica todo el intervalo. El test no
se debilita ni se repite de nuevo para buscar verde. Queda SIN VERIFICAR la carrera
con aplicaciones posteriores y, por tanto, el cierre de C2.

Las cuatro modalidades nuevas y sus consultas/replay/auditoría sí aprobaron, junto
con rollback inyectado. En conjunto hay 5 métodos IT distintos aprobados (incluido
bootstrap) y uno todavía fallido; no contar repeticiones como nuevos casos.
El historial histórico confirmó 8 consultas por página y 9 por detalle en la primera
ejecución. La segunda registró otra advertencia de housekeeper delta 16 min 22 s.
Una captura posterior mostró main esperando JDBC en la actualización del fixture
del caso concurrente. Estos datos no prueban causalidad ni justifican cambiar
aislamiento, timeouts o locks. El intento de localizar el contenedor para consultar
esperas encontró los recursos ya cerrados. Sin nuevos cambios de producción entre
ejecuciones. La suite histórica completa, smoke y benchmark se omiten por alcance.

Antes de cerrar: capturar esperas SQL y tiempos por etapa durante la carrera,
identificar qué retiene el lock de guía y cuánto presupuesto transaccional consume
cada petición; distinguir bloqueo, costo de consulta y pausas de ejecución antes de
proponer correcciones. No se certifica una causa de infraestructura ni una regresión
financiera específica con las evidencias actuales.
No se repiten los casos de historial y reversión histórica ya aprobados.

Evidencias ignoradas en target: credito-c2-verificacion.log, credito-c2-primera.xml,
credito-c2-threads.txt, credito-c2-pendientes-threads.txt, credito-c2-pendientes.log
y credito-c2-final.xml; el monitor HTTP existente también
añade capturas fechadas a f41-sql-waits.txt (archivo histórico acumulado, no atribuir
su contenido anterior a C2).

Comando dirigido: Java 21 explícito; Maven Wrapper -o -B -ntp -Pintegration
-Dtest=HistorialCobranzaTest,CreditoConsultaTest,EstadoCuentaTest y verify. Selección
-Dit.test=LionsunSystemV1ApplicationIT# con los seis métodos de la primera tabla,
separados por +; segunda ejecución con los cuatro métodos de la segunda tabla.
No se modificaron assertions ni timeouts. git diff --check correcto; 7 fuentes/tests
modificados y este informe nuevo, sin staging ni commit/push. Procesos de pruebas
y contenedor cerrados por su ciclo de vida.
Java 21 explícito, Wrapper offline, un SQL Server efímero Testcontainers,
ContainerOnlyDriver, V1–V8 y JPA validate. No bases persistentes ni suite completa.

Fixtures C2 modelan aplicaciones posteriores bajo tipos de operación ya admitidos
por el esquema y exponen el tipo real. No habilitan APPLICAR_CREDITO ni rutas C3/C4.
Pruebas: cuatro escenarios nuevos (disponible, parcial, crédito reutilizado parcial
y totalmente), compensaciones previas incluso una aplicación con neto cero,
orígenes/actores/orden, otros pagos intactos, C1/estado de cuenta, replay y doble
reversión; carrera de dos reversiones con aplicación posterior y rechazo atómico
de sobreaplicación. Se mantienen casos históricos de permisos/recibos y rollback
por fallo intermedio de compensación, auditoría o recibo.

## Archivos

Modificados: AplicacionPagoRepository, CompensacionAplicacionRepository,
AplicacionConsultaResponse, CobranzaConsultaServiceImpl, ReversionPagoServiceImpl,
HistorialCobranzaTest y LionsunSystemV1ApplicationIT. Creado este informe.
Sin traslados ni eliminaciones.

## Riesgos y dependencias

Persisten las observaciones históricas Hikari/timeouts, sin atribuir causa ni
declararlas resueltas por una ejecución posterior. Puerta X serializa la cuenta;
consultar todas las aplicaciones/compensaciones y validar todos los pagos cuesta
tiempo/memoria proporcional a la cuenta. Sin benchmark o ausencia universal de deadlocks.
No se soporta reasignación de guías a otro cliente en este incremento.

C3 sigue pendiente: no se aceptan excedentes de nuevas cobranzas. C4 sigue pendiente:
no existe consumo de crédito por HTTP, ni nueva operación/migración para ello.
No frontend, cambio de seguridad, nuevas rutas financieras, commit o push.

## Diagnóstico posterior autorizado — caso concurrente aislado

Se conservan los ocho archivos pendientes y HEAD. Esta investigación modifica solo
LionsunSystemV1ApplicationIT y este informe; ningún cambio productivo adicional.

### Etapa 1, sin pruebas

Método exacto: reversionCreditoCarreraEInconsistencia. Dos POST administrativos al
mismo pago, claves c2-race-a/c2-race-b, mismo motivo, clientes HTTP/cookies independientes.
Cada POST usa su propio EjecutorOperacion con TransactionTemplate y timeout 30 s.
Reserva operación y después descubre cliente, toma puerta X, valida pago/netos,
bloquea guías ordenadas y ejecuta efectos. No hay transacción Spring exterior del
test; el fixture sí retiene una conexión JDBC independiente con transacción manual
y X del cliente hasta su rollback. No pertenece al pool Hikari de la aplicación.

Stacks completos previos: target/credito-c2-pendientes.log, exec-5 desde línea 583
(SQLServerException -> QueryTimeoutException en lock de guía UPDLOCK/HOLDLOCK/ROWLOCK)
y exec-6 desde línea 760 (misma cadena en XLOCK/HOLDLOCK/ROWLOCK de cliente).
Ambos registraron ErrorCode=0, SQLState HY008, query timed out. Eso demuestra
cancelación por timeout JDBC; no identifica por sí solo SQL lock timeout 1222.
No se encontró evidencia 1205/grafo de deadlock ni agotamiento de Hikari del tipo
Connection is not available. Housekeeper delta no equivale a agotamiento del pool.

exec-5 alcanzó la guía, por lo que había adquirido primero la puerta X; no había
identificadores de clave/SPID que permitan atribuirlo a c2-race-a o b. exec-6 quedó
en puerta del cliente. El SQL que falla no demuestra qué sesión retenía la guía.

Defecto demostrado de observabilidad del fixture anterior: competing cuenta
LCK de TODO el servidor en sys.dm_os_waiting_tasks, sin filtrar base, puerta o
sesiones de esas peticiones. Además, observed se actualiza en otra consulta ANTES
de detectar ambos bloqueados; puede estar desfasado. Por tanto, la señal anterior
no demuestra que las dos peticiones esperaban realmente al SPID del fixture.
Esto NO demuestra todavía la causa de los dos HTTP 500.

### Instrumentación y verificación autorizada

Solo este caso usa ahora un helper específico, sin cambiar competing para otras
pruebas. Registra clave, SPID transaccional, hilo, instante/nanotiempo y entrada/salida
de reserva de operación, puerta X y lock de guía mediante advisors exclusivamente
de prueba. La puerta manual se libera al observar las DOS sesiones propias en la
misma base bloqueadas por el SPID exacto del fixture. Se mantienen 20 s de observación
y límite 30 s de respuesta, sin aumentarlos. Tras liberación captura bloqueador,
wait_type y wait_resource de ambas solicitudes y system_health antes del cierre.
Hipótesis concreta a observar: retención artificial del fixture consume presupuesto
de la transacción antes de procesar la reversión; no se da por demostrada.

La prueba prepara su bootstrap si faltan usuarios para poder seleccionar solo ese
método; no se ejecuta otro método JUnit. Conserva [201,409], saldos/compensaciones,
ausencia de efectos parciales de la operación perdedora y añade replay de la ganadora.
No cambia cálculo, locks productivos, timeouts, reintentos ni mapeos HTTP.

Primer intento sandbox: wrapper no inició por permisos. Selección Maven inicial
fuera de sandbox: compiló, pero Surefire falló por no haber unitarias seleccionadas
(26.275 s), antes de ejecutar pruebas o contenedores. Un segundo intento con flags
para ausencia de unitarias también fue rechazado por la configuración explícita del
POM (37.348 s); tampoco ejecutó pruebas ni contenedores. Se invocan finalmente los
objetivos test-compile failsafe:integration-test failsafe:verify directamente, sin
Surefire ni cambiar el POM; la selección Failsafe sigue siendo un solo método.
Única ejecución real de integración: BUILD FAILURE, 1 método, 1 fallo, cero errores
u omitidos; ninguna unitaria ejecutada. Maven 3 min 16 s; clase IT 155.2 s; método
76.167 s (incluye bootstrap de fixture). Compilación correcta. Comando definitivo:
Maven Wrapper -o -B -ntp -Pintegration
-Dit.test=LionsunSystemV1ApplicationIT#reversionCreditoCarreraEInconsistencia
test-compile failsafe:integration-test failsafe:verify, con JAVA_HOME de Java 21.

Fallo distinto y ANTERIOR a la carrera: ownCsrf (línea 883) esperaba GET CSRF 200
y recibió 401, llamado desde el helper diagnóstico (línea 2103). No se adquirió
la puerta manual, no se enviaron los dos POST y no se generó c2-carrera-eventos.txt.
Por tanto NO hay resultado nuevo [201,409] ni identificación de ganador/SPID.

Evidencia 16:52:30–16:52:33 del log: Failed to validate connection (The connection
is closed), SQLState 08S01, Connection is not available, request timed out after
53588ms; total=2, active=0, idle=2, waiting=0. Confirma indisponibilidad de conexión
válida durante la preparación/autenticación, no saturación demostrada por uso de
todas las conexiones. El 401 no demuestra contraseña incorrecta. No se demuestra
por qué se cerraron conexiones ni que esta incidencia explique los 500 anteriores.
No se cambia maxLifetime, pool, seguridad, timeouts o lógica financiera por ello.

Conclusión: corregida únicamente la atribución de sesiones en la observabilidad
del test. Causa raíz de los HTTP 500 históricos aún incierta; ningún defecto
financiero productivo demostrado/corregido. El caso concurrente sigue SIN VERIFICAR.
No se vuelve a ejecutar ni se amplía la selección conforme a la condición del
responsable. Para continuar hace falta diagnosticar disponibilidad de conexiones
del entorno efímero y después obtener la traza de la carrera; no se inicia ahora.

Evidencia nueva ignorada en target: c2-carrera-diagnostico.log (selección sin pruebas),
c2-carrera-observada.log (segundo rechazo de Surefire), c2-carrera-aislada.log y
c2-carrera-aislada.xml (único método ejecutado). Se conserva la evidencia previa.
Contenedor y contexto se cerraron por su ciclo de vida; cambios pendientes intactos,
sin staging, commit ni push. No se repitieron pruebas unitarias o generales.

## Salud SQL Server / Testcontainers / Hikari — comprobación posterior

Solo se actualiza este informe. Se conservan íntegros los otros siete archivos
pendientes, sin modificar producción, seguridad ni fixtures financieros.

### Inspección sin ejecutar pruebas

IsolatedSqlServer usa SQL Server 2022 CU20 Developer, contenedor nuevo sin reuse,
un intento y startup timeout 3 min. Límites existentes: 3 GiB de contenedor,
sin swap adicional, 2 CPU y MSSQL_MEMORY_LIMIT_MB=2048. Puerto efímero ligado a
127.0.0.1, encrypt=true y trustServerCertificate=true. Sin cambios de esos límites.
La URL autorizada deriva únicamente del contenedor propio y base aleatoria;
ContainerOnlyDriver rechaza destinos no autorizados o contenedores no activos.

La clase financiera es PER_CLASS: mismo contenedor, contexto y pool entre métodos.
Antes de la clase crea base nueva y contexto; AfterAll cierra primero contexto/pool,
revoca capability y después cierra contenedor. Hay un reinicio explícito del contexto
en secondBootPreservesUsersAndDoesNotRecreateTables, pero ese método NO fue seleccionado
en la carrera fallida. No se encontró cierre explícito prematuro en su recorrido.
El pool máximo es 3, sin overrides de lifetime, keepalive o tiempos de adquisición.
El default connectionTimeout es 30 s, validationTimeout 5 s, maxLifetime 30 min.

El log previo muestra la misma conexión física ID73 añadida a las 16:50:56 y reportada
cerrada a las 16:52:30. Spring comienza shutdown a las 16:52:35, DESPUÉS del fallo:
el cierre normal de contexto no explica temporalmente ese primer síntoma.
La excepción 08S01/adquisición Hikari es evidencia de indisponibilidad de conexión
válida, no de un reinicio de SQL Server demostrado. Los contenedores anteriores ya
fueron eliminados: no se dispone de inspect, errorlog del motor ni OOM counters de
esas ejecuciones para probar terminación, reinicio o pérdida de red específica.
Los avisos prelogin durante arranque no se equiparan al fallo posterior del pool.

Inspección actual Docker: ningún SQL Server activo/retenido ni proceso Maven de
integración; dos contenedores ajenos detenidos desde hace meses, sin tocarlos.
Windows reportó TotalVisibleMemorySize=8041336 KiB y FreePhysicalMemory=491500 KiB
(aprox. 7.7 GiB totales, 480 MiB libres). Es una observación de presión de memoria,
no demostración de causalidad sobre los timeouts o conexiones cerradas anteriores.

### Comprobación mínima efímera, sin pruebas financieras

Se ejecutó una utilidad Java 21 temporal en target/SaludSqlC2.java, con classpath ya
resuelto, sin Maven, JUnit, Spring, Flyway ni HTTP. Reutilizó IsolatedSqlServer y
ContainerOnlyDriver existentes. Creó solo una base aleatoria vacía en el contenedor
propio, sin migraciones; verificó DB_NAME para cada conexión. Pool con máximo 3 y
defaults originales, sin aumentar tiempos ni recursos. SELECT con timeout local
5 s e isValid(2) acotan la comprobación, sin cambiar configuración del proyecto.

Resultado: salida 0, SALUD OK. Inicio incluyendo preparación Testcontainers 29.801 s;
JDBC directo SELECT 1 aprobado. Tres conexiones simultáneas consultaron DB_NAME,
@@SPID y sqlserver_start_time. Se devolvieron y tomaron de nuevo en tres ciclos
separados por 5 s. SPIDs físicos [59,60,80] idénticos en todos los ciclos; active=3
durante uso y active=0/idle=3 al devolver. La ventana de reutilización fue de unos
10.3 s, no un ensayo prolongado. El log previo al arranque del pool muestra minIdle=-1
como default aún sin normalizar; después el pool inicializó tres conexiones ociosas.

sqlserver_start_time permaneció 2026-11-16 22:32:15.12 UTC. Inspect antes del cierre:
running=true, oomKilled=false, restartCount=0. memory.events: oom=0, oom_kill=0,
max=0; memory.current=1984389120 bytes en la captura. cpu.stat registró throttling
(82 períodos, 9278439 us) bajo la cuota configurada: no prueba que esa cuota causara
los fallos anteriores. Los logs capturados del motor/contenedor muestran arranque y
recuperación; no se observó reinicio o pérdida JDBC en esta ventana. Pool y contenedor
cerrados después de capturar evidencia. No se retuvo ninguna base persistente.
Antes de declarar listo el contenedor, el motor registró un login sa fallido
18456/state 7 a las 22:32:20.20 UTC, con error al evaluar contraseña, y el cliente
emitió advertencias prelogin. Después de readiness (22:32:21) las conexiones directas
y del pool autenticaron correctamente. No se atribuye ese evento de arranque al
fallo 08S01 posterior de otra ejecución ni se modifica autenticación por él.

Evidencias ignoradas: target/salud-c2-ejecucion.log, salud-c2-resumen.txt,
salud-c2-sql.log, salud-c2-contenedor.log, salud-c2-recursos.txt y utilidad temporal.
No se incorpora esa utilidad al repositorio ni se modifican los tests existentes.

### Diagnóstico y siguiente comprobación recomendada

Salud básica confirmada SOLO para esta ejecución corta. No se demuestra inestabilidad
permanente de SQL/JDBC/Hikari, pero tampoco estabilidad suficiente para certificar
la carrera financiera: no se reprodujo la ventana de aproximadamente 90 s, Spring,
autenticación, transacciones ni carga donde se perdió la conexión anterior.

No hay causa raíz demostrada que justifique cambiar pool, maxLifetime, recursos,
autenticación o código financiero. Recomendación mínima: conservar configuración y
recoger logs/inspect/OOM/uptime/eventos Docker ANTES de destruir el siguiente entorno
en el que ocurra el síntoma. Próxima comprobación útil, separada y autorizada:
mantener el mismo ensayo JDBC/Hikari durante la ventana del fallo previo, con
marcas de tiempo de préstamo/validación, uptime SQL y salud del host/VM correlacionados;
después añadir contexto Spring mínimo sin operaciones financieras si no reproduce.
No se ejecuta esa extensión ni se repite C2 ahora. Causa de los 500/08S01 anteriores
permanece incierta, sin atribución automática a Docker, Windows, memoria o red.

## Verificación conjunta autorizada — UNA carrera con conexiones observadas

Estado: REQUIERE CORRECCIÓN / C2 NO LISTO PARA CIERRE. Esta ejecución sí aporta
un deadlock 1205 confirmado; las secciones anteriores describen evidencia histórica
que no lo contenía. No demuestra que los fallos históricos HY008/08S01 tengan la
misma causa. Sin cambios de producción, seguridad, reglas, timeouts o reintentos.

Solo se amplió instrumentación de prueba y este informe: A/B y claves diferenciadas,
operación/hilo/SPID, callbacks de COMMIT/ROLLBACK, SQLState/código de excepciones,
Hikari active/idle/waiting/total muestreados cada 250 ms sin tomar conexiones, y
capturas de contenedor, errorlog SQL y cgroup al inicio y en finally, incluso con
fallo de preparación. No se imprimen contraseñas, Authorization o tokens CSRF.
Se añadieron assertions finales de una reversión/auditoría y pool devuelto, pero
NO fueron alcanzadas por el error del observador que se describe abajo.

Comando único Java 21 + Wrapper offline, perfil integration, selección
LionsunSystemV1ApplicationIT#reversionCreditoCarreraEInconsistencia, objetivos
test-compile failsafe:integration-test failsafe:verify. No unitarias ni otros métodos
JUnit. Bootstrap es preparación interna del mismo método. BUILD FAILURE; Maven
2 min 00 s; clase IT 99.38 s; 1 método, 0 fallos de assertion, 1 error, 0 omitidos.
No se repite la prueba tras el error.

### Hechos observados (UTC 16/11/2026)

| Petición/etapa | Evidencia |
|---|---|
| Preparación A/B | CSRF 200 a las 22:54:18.823 / 22:54:19.507; ambas autenticaciones operativas |
| Fixture | SPID 68, puerta retenida 22:54:19.528; rollback completo 22:54:32.030 |
| A | c2-race-a, hilo exec-1, SPID 59, operación 6; inicia puerta 22:54:20.364 |
| B | c2-race-b, hilo exec-2, SPID 66, operación 7; inicia puerta 22:54:20.364 |
| A adquiere puerta | 22:54:32.032, inmediatamente después del rollback del fixture |
| B pierde | 22:54:34.714: SQLState 40001, código SQL Server 1205, víctima de deadlock en la puerta del cliente |
| B termina | ROLLBACK 22:54:34.719; HTTP 500 22:54:34.731 |
| A guía | Entrada/salida lockById 22:54:35.873/.894; relectura 35.967/.973 |
| A termina | COMMIT 22:54:42.821; HTTP 201 22:54:42.826 |

Resultado HTTP realmente observado: A=201 y B=500, no [201,409]. El 500 B es
causado por deadlock confirmado, no un conflicto de negocio de doble reversión.
No se transforma en 409 ni se agrega reintento. El SPID 59 adquirió primero puerta;
el SPID 66 fue víctima mientras esperaba allí. No se dispone del grafo necesario
para identificar los otros recursos/participantes exactos del ciclo.

También falló el observador del fixture, no una assertion financiera: línea 2171
en sys.dm_exec_requests (conteo filtrado de bloqueados por SPID 68), SQLTimeoutException
HY008, código 0. Finalmente liberó la puerta y propagó el error al método. No se
registró la señal de dos sesiones propias bloqueadas. El camino de captura de
system_health estaba después de ese punto y no se ejecutó; c2-carrera-deadlocks.xml
no existe. Los errorlogs del motor capturados no contienen un grafo alternativo.
La espera artificial duró aproximadamente 12.5 s; no prueba por sí sola la causa
del deadlock. El fallo del observador es adicional al 1205 real de B.

### Conexiones y recursos

Hikari comenzó con active=0/idle=3/waiting=0/total=3. Durante ambas transacciones:
active=2/idle=1/waiting=0; después del rollback B: active=1/idle=2/waiting=0.
No hay evidencia en este log de Connection is not available, conexión cerrada,
08S01 o agotamiento del pool. No se alcanzó la assertion final active=0 porque
el observador lanzó excepción y detuvo el monitor; por tanto no se certifica aquí
esa condición final en pool abierto. El cierre normal de Hikari quedó registrado.

Contenedor ce4874afdaf6eb976a24d437fc0f902e29549f9f9c4ad181471015752e312c42:
running=true, oom=false y reinicios=0 tanto al inicio como al final; contexto activo
y pool sin cerrar al capturar. memory.events sin OOM o max; memory.current final
2000121856 bytes. cpu.stat registró throttling, sin demostrar causalidad. Arranque
registró un 18456/state 7 previo a readiness, pero autenticaciones posteriores A/B
aprobaron. Después se cerraron contexto y pool por su ciclo normal.

### Límites y siguiente acción

Callbacks muestran una transacción confirmada y una revertida; la reserva de B
pertenecía a la transacción revertida. No se ejecutaron las assertions finales de
reversión única, compensaciones, saldos, crédito ni replay: no se certifica la
conciliación persistida solo a partir del callback COMMIT. La base efímera se destruyó.

El 1205 demuestra un problema de concurrencia en esta ejecución que debe investigarse;
no permite atribuirlo todavía exclusivamente al fixture o a una consulta productiva.
Para la siguiente revisión: garantizar captura del grafo system_health en finally
independientemente del timeout del observador y correlacionarlo con los SPID 59/66
y sus recursos. Revisar especialmente las lecturas efectuadas por A entre adquirir
cliente y bloquear guía; no modificar locks/consultas financieras sin identificar
el ciclo. Ninguna nueva ejecución o corrección productiva se inicia aquí.
El problema histórico de Hikari permanece abierto; este ensayo no lo resuelve.

Evidencias ignoradas: target/c2-conexiones-carrera.log, c2-conexiones-carrera.xml,
c2-carrera-eventos.txt, c2-conexiones-contenedor-inicio/fin.log,
c2-conexiones-sql-inicio/fin.log y c2-conexiones-recursos-inicio/fin.txt.
Se conservan ocho archivos pendientes de C2, sin staging, commit o push.

## Grafo recuperado — ciclo exacto del 1205 identificado

Resultado de esta investigación: DEADLOCK IDENTIFICADO. C2 sigue NO LISTO PARA
CIERRE; no se aplicó ninguna corrección productiva ni se repitió la ejecución.

### Recuperación y captura

El contenedor de la carrera anterior ya no existía y los logs conservados no
contenían su grafo. El XML de deudores es de otra investigación y no se usa para
atribuir este ciclo. Se conservó la traza previa en target/c2-1205-previo-eventos.txt.

Cambios exclusivamente de instrumentación: conexión observadora independiente en
autocommit, DB_ID obtenido antes de la transacción del fixture y filtros por ID
numérico; el fixture conserva su conexión y puerta X hasta rollback. Las DMV ya no
se consultan desde la conexión que retiene esa puerta. No se aumentan timeouts.
Se creó lionsun_c2_deadlock solo en el SQL Server efímero propio, con único evento
xml_deadlock_report y destino ring_buffer. Es una sesión XE temporal, no migración
ni parámetro global. finally intenta guardar esa sesión y system_health antes del
cierre del contenedor, independientemente del resultado del test.

Única ejecución autorizada: Java 21, Wrapper offline y Failsafe directo, solo
reversionCreditoCarreraEInconsistencia. Compilación aprobada; sin unitarias, clase
completa ni otros métodos JUnit. BUILD FAILURE: 1 método, 1 fallo, 0 errores/omitidos.
Maven 2 min 32 s; clase IT 131.9 s; método 40.486 s.

El test falló en la assertion de sincronización ambos=false, antes de comprobar
[201,409] y de conciliar los datos. Aun así se observaron ambos HTTP y el deadlock
y se recuperó el grafo desde finally. La captura posterior del mapa de particiones
agotó su timeout de 3 s; ambos XML YA estaban escritos. Por tanto el error de
captura parcial no impidió identificar objetos e índices, incluidos en el grafo.
No se afirma haber ejecutado STOP/DROP de la sesión después de ese timeout; el
contenedor propio fue destruido por su ciclo de vida, sin estado persistente.

### Evidencia SQL Server

Evento de la sesión dedicada: 2026-11-16T23:05:09.105Z; base efímera
lionsun_f1_4ef9a5eb53b04c9e8186805de4256190, dbid=5.

| Solicitud | Proceso / transacción | Retiene | Espera |
|---|---|---|---|
| A, c2-race-a, operación 7, SPID 66 | processacf44b468; xactid/ownerId 23682 | X en dbo.cliente.pk_cliente | S en dbo.operacion.ix_operacion_registro, propiedad de B |
| B, c2-race-b, operación 6, SPID 71 | processada6e4108; xactid/ownerId 23704 | X en dbo.operacion.ix_operacion_registro | X en dbo.cliente.pk_cliente, propiedad de A |

Ambas transacciones READ_COMMITTED (2), trancount=1. Víctima A/SPID 66, confirmada
por victim-list del grafo. En esta ejecución los roles A/B se invirtieron respecto
de la carrera anterior: no reutilizar la identificación SPID/ganador de otro run.

Recursos KEY del grafo:

- operacion.ix_operacion_registro: HOBT 72057594046382080, hash d1dcd1f0fdba;
  owner B X, waiter A S.
- cliente.pk_cliente: HOBT 72057594046054400, hash 8194443284a0;
  owner A X, waiter B X.

El inputbuf de A contiene la sentencia de AplicacionPagoRepository.consultarPorPagos:
SELECT de aplicacion_pago JOIN operacion ON operacion.id=aplicacion.operacion_id,
JOIN venta, filtro por pago_id, ORDER BY pago, operacion.registrado_en,
operacion.id, secuencia e ID. La reversión la invoca después de adquirir puerta X
y antes de bloquear guías. Los campos de actor/tipo/instante se añadieron para el
historial en C2 y la reversión está reutilizando esa consulta ampliada.

El inputbuf de B es SELECT * FROM dbo.cliente WITH (XLOCK,HOLDLOCK,ROWLOCK)
WHERE id=@P0: ClienteRepository.bloquearCuentaCobro, desde la misma reversión.
B ya había reservado operación 6 mediante EjecutorOperacion.saveAndFlush; no había
alcanzado efectos financieros. Esa reserva conserva X en su entrada del índice
ix_operacion_registro dentro de la transacción que aún espera al cliente.

### Orden efectivo y atribución causal

Traza UTC: fixture SPID 73 retuvo puerta a las 23:04:47.436 y la liberó a
23:05:07.558. A adquirió cliente a 07.561. A las 07.692, la DMV independiente
registró explícitamente 66 -> 71 LCK_M_S sobre operacion y 71 -> 66 LCK_M_X sobre
cliente. El motor resolvió el ciclo a 09.105. A hizo ROLLBACK y respondió 500;
B obtuvo cliente, bloqueó guía, hizo COMMIT y respondió 201.

El grafo tiene SOLO dos procesos: SPID 66 y 71. No incluye fixture SPID 73 ni
observador SPID 74. El fixture influyó en el solapamiento temporal, pero no retiene
recursos en el ciclo capturado. El observador ahora en autocommit tampoco integra
ese ciclo. Su assertion de dos sesiones bloqueadas no se satisfizo: es una limitación
adicional de sincronización del test, no la explicación del deadlock SQL.

Se mantuvo el orden de puertas cliente -> guías. El problema es la lectura adicional
de operacion DESPUÉS de cliente X, cuando otra transacción ya reservó una operación
y espera ese cliente. La consulta compartida con historial necesita S sobre una
clave que conserva B. El grafo demuestra esa dependencia física; no se capturó el
plan completo y no se asegura que escanee todo el índice ni cuál operador lo hizo.

Conclusión causal: ciclo en sentencias productivas de C2 (lectura ampliada de
aplicaciones + reserva atómica anterior a puerta), reproducido mediante el fixture.
No es agotamiento Hikari, un simple timeout o un conflicto de negocio. No se demuestra
que el 08S01 o todos los HY008 históricos tengan este mismo origen.

### Corrección mínima recomendada, NO aplicada

Separar las lecturas financieras del comando de las proyecciones de historial:
la reversión necesita identidad, pago/guía e importe de aplicaciones y totales de
compensaciones, no actor/instante/tipo de operaciones históricas. Usar consultas
financieras sin JOIN a operacion para esas lecturas y conservar el enriquecimiento
de metadatos para historial. Revisar también consultarPorPagos de compensaciones,
que tiene el mismo JOIN y se reutiliza en el comando; quitar solo el primer JOIN
podría trasladar el ciclo a esa consulta posterior.

Conservar EjecutorOperacion, reserva idempotente atómica, puerta X, guías ordenadas,
versionado, validación C1, auditoría/recibo y rollback. No proponer NOLOCK, reintentos,
timeouts mayores, cambio de índices/migraciones o conversión de 1205 a 409 como
sustituto de eliminar la dependencia identificada. No se ejecuta esta propuesta
bajo la autorización actual. El historial bajo puerta S también merece revisar
esta clase de lectura de operacion antes de declarar segura la separación completa.

Tras aprobación de una corrección: prueba dirigida de la carrera con captura XE,
replay y conciliación por pago/guía/cliente; comprobar la sincronización por sesiones
y cerrar independientemente su assertion. Añadir regresión dirigida de historial
solo si cambia su consulta. No se necesita la suite histórica completa.

### Estado financiero y recursos

Se observaron A ROLLBACK y B COMMIT; no se ejecutaron assertions finales de unicidad,
compensaciones, crédito, saldos o replay. La conciliación financiera sigue PENDIENTE.
Hikari observó active=2/idle=1/waiting=0 durante la carrera y active=1/idle=2 tras
rollback; no se alcanzó comprobación final de devolución. Contenedor final running,
sin OOM ni reinicio, contexto activo antes de cierre normal. No se resuelve la
incidencia histórica de conexiones por este resultado.

Evidencias ignoradas: target/c2-grafo-lionsun_c2_deadlock.xml (14297 bytes),
c2-grafo-system_health.xml (105418 bytes), c2-grafo-ejecucion.log,
c2-grafo-resultado.xml y c2-carrera-eventos.txt. Los logs de contenedor/SQL/cgroup
de esta ejecución están en c2-conexiones-*-inicio/fin. No se incorporan a Git.
Solo se modificaron instrumentación e informe en esta investigación; se preservan
los ocho archivos pendientes, HEAD 6ea94c3441097c8cb41794bfc8d2d894ff0ef339,
sin staging, commit o push. No comienza C3/C4.

## Corrección mínima aprobada — separación de lecturas financieras

Estado actual: REQUIERE CORRECCIÓN de la verificación. La dependencia productiva
identificada está retirada y la carrera devolvió 201/409 sin 1205, pero el método
no aprobó por timeout de su observador. No se declara C2 cerrado ni se repite la prueba.

### Implementación

AplicacionPagoRepository.financierasPorPago recupera solo ID de aplicación, guía,
importe y fecha, filtrando por pago y ordenando por referencias escalares de operación,
secuencia e ID. No hace JOIN a Operacion ni lee sus metadatos. El orden histórico
de un pago con una sola operación conserva secuencia e ID. Las sumas de netos no
dependen del orden de lectura.

CompensacionAplicacionRepository.compensadoPorPago obtiene SUM(monto) agrupado por
aplicación del pago, sin JOIN a Operacion. ReversionPagoServiceImpl utiliza ambas
consultas financieras; no invoca consultarPorPagos de aplicaciones/compensaciones,
ni directa ni indirectamente mediante los cálculos C1/guías existentes. Estas otras
validaciones usan agregados financieros sin Operacion. Se conserva pago original,
validación de netos, puerta X, guías ordenadas, versionado, auditoría, huella y replay.

CobranzaConsultaServiceImpl sigue usando consultarPorPagos enriquecido en ambos
repositories. No cambian sus campos actor/origen/instantes ni el contrato HTTP.
No se alteran EjecutorOperacion, reservas atómicas, transacciones, manejo HTTP,
seguridad, timeouts, índices, migraciones, registro de cobranzas o SNAPSHOT.
Sin NOLOCK, READ_UNCOMMITTED, reintentos ni cambio de aislamiento.

Se preservaron los grafos causales previos en target/c2-ciclo-confirmado.xml y
c2-ciclo-confirmado-system-health.xml antes de la nueva captura; no confundirlos
con los targets XE vacíos de esta ejecución posterior a la corrección.

### Primera verificación, exclusivamente la carrera

Java 21 explícito; Wrapper offline, perfil integration y Failsafe directo con
selección reversionCreditoCarreraEInconsistencia. Compilación main/test aprobada.
Una ejecución: BUILD FAILURE, 1 método, 0 fallos de assertion, 1 error, 0 omitidos.
Maven 2 min 14 s; método 40.155 s. No unitarias ni otras integraciones ejecutadas.

| Solicitud | Sesión | Resultado |
|---|---|---|
| B / c2-race-b | SPID 67 | Adquirió puerta después del fixture; COMMIT y HTTP 201 |
| A / c2-race-a | SPID 69 | Adquirió puerta después de B; ROLLBACK y HTTP 409 |

CSRF 200 para ambas. Hikari active=2/idle=1/waiting=0 durante el solapamiento,
sin evidencia de conexiones cerradas o agotamiento. B terminó 23:25:26.942Z y A
23:25:26.973Z. No se registró SQL 1205/40001. XE dedicada: totalEventsProcessed=0,
eventCount=0, droppedCount=0, truncated=0; system_health también sin deadlocks.
Es evidencia favorable para la eliminación del ciclo confirmado en esta ejecución,
no demostración de ausencia universal de deadlocks ni resolución histórica de Hikari.

El error del método proviene del observador, línea 2200: COUNT filtrado sobre
sys.dm_exec_requests, SQLTimeoutException HY008/código 0, no de las solicitudes de
reversión. Se ejecutó rollback del fixture; al salir del helper esperó terminar los
HTTP y propagó su excepción. La captura de finally guardó ambos targets XE, pero
después agotó el timeout del mapa de particiones. El contenedor seguía running,
sin OOM/reinicio, contexto activo antes del cierre normal.

### Integridad pendiente y detención

Se observaron un COMMIT y un ROLLBACK, pero no se alcanzaron assertions posteriores
de una reversión, compensaciones únicas, saldos, crédito, replay, ausencia de efectos
parciales o pool devuelto. No se certifican esas condiciones solo por observar HTTP
201/409. No apareció otro ciclo diferente que requiera una nueva solución financiera.

Conforme a la instrucción del responsable se detiene la verificación: no se repite
la carrera y NO se ejecutan las demás pruebas dirigidas de C2, condicionadas a que
el método concurrente apruebe. Siguiente paso necesario: diagnosticar/corregir el
observador sin debilitar su comprobación de solapamiento ni aumentar timeouts;
después, con autorización, completar la conciliación y las regresiones dirigidas.

Evidencias ignoradas: target/c2-correccion-carrera.log, c2-correccion-carrera.xml,
c2-carrera-eventos.txt y targets c2-grafo-lionsun_c2_deadlock.xml/system_health.xml.
No se agregan logs o temporales a Git. Ocho archivos pendientes conservados,
HEAD 6ea94c3441097c8cb41794bfc8d2d894ff0ef339; sin staging, commit o push.
git diff --check correcto. V1–V8, cobranzas y SNAPSHOT intactos. No comienza C3/C4.

## Corrección del observador y conciliación final autorizadas

Esta etapa solo modifica el test de integración y este informe; producción conserva
la separación de consultas financieras aprobada en la etapa anterior.

Causa demostrada del fallo del fixture: el COUNT sobre sys.dm_exec_requests, línea
2200 anterior, agotaba su timeout de 3 s. Se ejecutaba síncronamente mientras el
hilo principal retenía la puerta X artificial, y su excepción HY008 se propagaba
antes de evaluar HTTP/finanzas. La conexión observadora era externa a Hikari y en
autocommit: no se demostró que retuviera locks financieros ni agotara el pool.
No se aisló la causa interna de la demora de esa DMV; no se inventa una atribución
a recursos. El defecto corregido es usar esa telemetría como condición obligatoria
para liberar el fixture y completar las assertions funcionales.

Sin consultas DMV durante la carrera: un CountDownLatch(2) exige que ambas solicitudes
lleguen al punto anterior al lock con transacciones activas, reservas efectuadas y
SPIDs distintos. El fixture aún retiene X; se exige que ninguna respuesta haya
terminado antes de liberarlo. Límite 20 s sin aumento. Después se exige HTTP dentro
de los 30 s originales. No se ignoran errores HTTP, SQL o financieros. La barrera
demuestra solapamiento transaccional en el servicio, no dos waits físicos de SQL:
esa antigua comprobación DMV NO se declara aprobada ni indispensable para esta
assertion de concurrencia. La captura XE se conserva en finally y se rechaza un
xml_deadlock_report si se captura. Errores opcionales del mapa de recursos no
impiden la conciliación. No hay cambios de timeouts o parámetros globales.

### Carrera: aprobada en UNA ejecución

BUILD SUCCESS; 1 método IT, cero fallos/errores/omitidos, sin unitarias ni otros
métodos JUnit. Maven 1 min 55 s; método 22.193 s. Comando Java 21, Wrapper offline,
perfil integration, selección exacta reversionCreditoCarreraEInconsistencia,
objetivos test-compile failsafe:integration-test failsafe:verify.

Resultado A=409/ROLLBACK, B=201/COMMIT. Se ejecutaron y aprobaron las assertions:

- Una sola operación de carrera persistida y una sola reversión del pago.
- Una compensación por S/30.00, sin duplicación; aplicaciones netas del pago = 0.
- Crédito disponible = 0; deuda de guía reabierta = S/100.00.
- Una auditoría; reserva/efectos de la operación rechazada ausentes.
- Replay de la ganadora idéntico al recibo, sin repetir compensaciones.
- Hikari active=0 y threadsAwaitingConnection=0 al concluir verificaciones.

XE dedicada y system_health capturados sin deadlocks, junto al mapa de recursos.
No se observó el ciclo 1205 anterior en esta ejecución; no equivale a garantía
universal. Capturas conservadas como target/c2-conciliacion-xe.xml,
c2-conciliacion-eventos.txt, c2-observador-corregido.log y c2-observador-corregido.xml.
No se repitió la carrera.

### Regresión dirigida posterior

Ejecutada solo tras aprobar la carrera: 11 unitarias (CreditoConsultaTest 5,
EstadoCuentaTest 3, HistorialCobranzaTest 3) aprobadas. Integraciones seleccionadas:
bootstrap, historialCobranzasContratoYLotes, reversionCompletaContratosYSaldos,
reversionRollbackYRestricciones y reversionCreditoModalidadesEHistorial.
Regresión final: BUILD SUCCESS, 11 unitarias y 5 métodos IT aprobados, cero fallos,
errores u omitidos; Maven 4 min 21 s, clase IT 230.8 s. No es suite histórica.

| Método IT de regresión | Segundos |
|---|---:|
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | 3.685 |
| historialCobranzasContratoYLotes | 25.310 |
| reversionCompletaContratosYSaldos | 70.190 |
| reversionRollbackYRestricciones | 21.464 |
| reversionCreditoModalidadesEHistorial | 60.038 |

En total: 11 unitarias y 6 métodos IT distintos aprobados, incluida la carrera
aislada y el bootstrap de regresión. No se repitió la carrera. La regresión confirmó
historial enriquecido/orden y consultas por lote, recibos y replay históricos,
permisos/CSRF, rollback ante fallos en compensación/auditoría/recibo y las modalidades
disponible/parcial/crédito reutilizado con netos previos. Las assertions históricas
no se debilitaron y no se cambiaron cálculos financieros en esta etapa.

Comando de regresión: Wrapper -o -B -ntp -Pintegration
-Dtest=HistorialCobranzaTest,CreditoConsultaTest,EstadoCuentaTest
-Dit.test=LionsunSystemV1ApplicationIT# seguido de los cinco métodos de la tabla
separados por +, objetivo verify. Evidencias: target/c2-regresion-dirigida.log y
c2-regresion-dirigida.xml, además de las capturas de carrera ya indicadas.

No se encontró 1205, HY008, starvation Hikari ni conexiones invalidadas en el log
de esta regresión; CHECK 547 deliberados y avisos prelogin se conservaron. Esto no
certifica ausencia universal de fallos intermitentes. Docker ps vacío y sin procesos
Maven/Failsafe al cierre. Git: auditoria-lionsun, HEAD 6ea94c3 conservado; siete
archivos fuente/test modificados y este informe nuevo, sin staging, commit o push.
git diff --check correcto. Sin cambios V1–V8, cobranzas, seguridad o SNAPSHOT; sin
secretos/logs/temporales incorporados. No se inicia C3/C4. Listo para revisión final.

Las observaciones anteriores Hikari, conexiones cerradas y pausas de ejecución
permanecen documentadas; la carrera aprobada no demuestra su resolución causal.
