# F5-CREDITO / C3 — Cobranzas con excedentes

Base: auditoria-lionsun, HEAD 1b91570f406f75060bed688465528d8a128c661f,
árbol inicial limpio. Sin commit/push.

Estado vigente: IMPLEMENTADO Y VERIFICADO mediante pruebas dirigidas;
APTO PARA COMMIT, pendiente de revisión del responsable. Sin commit/push.
Las secciones anteriores de diagnóstico conservan fallos y estados históricos;
el cierre vigente y sus límites se detallan al final.

## Reglas y contratos

POST /api/cobranzas conserva ruta, HTTP 201, Basic, CSRF, roles y actor autenticado.
Modalidad omitida sigue siendo GUIA, exige guiaId, igual que GUIA explícito.
GUIA aplica primero al saldo seleccionado, después al resto por entrega ASC/ID ASC.
Una guía saldada válida no crea aplicación cero: se continúa por FIFO.
FIFO aplica hasta agotar dinero o deuda. El sobrante permanece en el pago original.
Sin deuda hay una cobranza, un pago y ninguna aplicación. No se consume crédito previo.
MANUAL mantiene suma exacta, selección explícita y recibo versión 3.

Ejemplos de aceptación preparados en integración: guías de 100/100/100,
seleccionada de entrega más reciente, pago250: aplica100/100/50 en prioridad
GUIA/FIFO, deuda50, crédito0. Seleccionada ya saldada, pago70.25: aplica50
a la restante y conserva20.25. FIFO deuda100/pago150.01 conserva50.01.
Pago25.15 sin guías conserva25.15; una guía posterior y otro pago10 no consumen
ese crédito anterior.

## Recibos e idempotencia

GUIA sin excedente conserva versión1. FIFO íntegramente aplicado conserva versión2,
incluyendo su lista histórica de varias aplicaciones. MANUAL conserva versión3.
GUIA con excedente y FIFO con remanente o cero aplicaciones usan versión4:

- versionContrato=4, operacionId, cobranzaId, pagoId, codigoPago.
- monto (total recibido), metodoPago, fechaPago, fechaAplicacion.
- modoDistribucion efectivo GUIA/FIFO; omisión sigue equivalendo a GUIA.
- aplicaciones: aplicacionId, guiaId, importeAplicado, saldoPendiente.
- importeTotalAplicado, creditoGenerado (solo este ingreso, no total del cliente).
- actorId y registradoEn UTC de operación.

El recibo se persiste como evidencia inicial y no cambia por reversión o consumo
posterior. EjecutorOperacion y huellas canónicas se conservan sin cambios:
replay retorna el JSON almacenado antes de ejecutar nuevamente los efectos.
No se reescriben recibos antiguos ni se crean operaciones de consumo de crédito.

## Integridad, concurrencia e integración C1/C2

Puerta X del cliente antes de obtener saldos. GUIA consulta pertenencia escalar
y bloquea las guías por ID ASC antes de distribuir por prioridad financiera;
FIFO reutiliza el bloqueo existente. FORCE_INCREMENT de destinos por ID ASC
antes de insertar hijos. Ninguna aplicación cero, negativa o superior al saldo;
suma aplicada <= pago; remanente derivado exacto BigDecimal con dos decimales.
Operación, pago, aplicaciones, auditoría y recibo conservan transacción única.
No se añaden joins de historial al camino de escritura.

C1 calcula disponible desde monto original y aplicaciones netas. C2 ya permite
historial vacío y neutraliza netos al revertir. Se preparan verificaciones HTTP
de crédito, movimientos, estado de cuenta, historial y deudores, y reversión con
remanente y sin aplicaciones. SNAPSHOT productivo no cambia; su habilitación en
pruebas se limita a la base aleatoria propia del contenedor.

## Verificación

Java21 explícito, Maven Wrapper offline. Compilación main/tests correcta.
11 unitarias aprobadas (CreditoConsultaTest5, EstadoCuentaTest3,
HistorialCobranzaTest3), cero fallos/errores/omitidas; Maven29.356s.
Primer comando tuvo error de sintaxis PowerShell antes de ejecutar Maven;
el wrapper tampoco inició en sandbox; ejecución posterior autorizada fuera.

Integración dirigida terminada: BUILD FAILURE, 6 métodos, 3 aprobados y 3 fallidos,
cero errores/omitidos. Maven7min44s; clase447.276s. No se certifica C3.

| Método | Resultado | Segundos |
|---|---|---:|
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | Aprobado | 3.562 |
| cobranzaSimpleAtomica | Aprobado | 49.985 |
| manualRespetaSeleccionEIdempotencia | Aprobado | 70.815 |
| manualRollbackCompleto | Falló preparando guía: HTTP500 | 64.906 |
| cobranzaCreditoC3DistribucionYConsultas | Falló preparando guía: HTTP500 | 153.801 |
| cobranzaCreditoC3Carrera | Falló preparando cliente: HTTP500 | 50.995 |

No se alcanzó ningún ejemplo de distribución C3 ni la carrera de dos solicitudes.
No hay resultado concurrente201/201 comprobado. C1/C2 con nuevos excedentes,
recibo4, FIFO exacto/sobrante, desempates y replay histórico versión2 permanecen
sin verificar. Cobranza simple sí comprobó recibo1, replay, seguridad, precisión,
rollback por aplicación/auditoría/recibo y cobros de deuda a inactivo. MANUAL
comprobó selección, recibo3 y replay sin cambio funcional.

Se observaron HY008/QueryTimeoutException al insertar venta en la preparación,
conexión Hikari cerrada y erroresCHECK547 deliberados. No se demuestra causa
de infraestructura ni regresión financiera. Captura target/c3-hilos.txt:
main espera JDBC en la consulta diagnóstica del helper customer durante alta de
guía de manualRollbackCompleto; servidor dentro del ejecutor de alta de guía.
Una observación SQLServer19.45%CPU y1.023GiB/3GiB no prueba causalidad.
La segunda captura llegó después de terminar JVM: no such process; no se
interrumpió el proceso. La ejecución cerró por su ciclo normal.
No se repite integración después del fallo del método concurrente, aunque haya
fallado antes de alcanzar la carrera. No se cambian timeouts ni assertions para
evitar esos fallos.

Log ignorado: target/c3-integracion.log; unitarias: target/c3-unitarias.log.
Se seleccionan bootstrap, cobranzaSimpleAtomica, manualRespetaSeleccionEIdempotencia,
manualRollbackCompleto, cobranzaCreditoC3DistribucionYConsultas y cobranzaCreditoC3Carrera.
No suite histórica completa. La prueba adicional de rollback sin aplicaciones
y las adaptaciones de carreras históricas se escribieron después de compilar la
ejecución dirigida: requieren compilación/verificación posterior; no están
cubiertas por el resultado de compilación inicial. La expectativa antigua de
rechazo FIFO sin saldo para inactivo queda pendiente junto con la política.

Comando: Java21 explícito, Wrapper -o -B -ntp -Pintegration, -Dit.test con los seis
métodos indicados separados por +; objetivos test-compile failsafe:integration-test
failsafe:verify. XML conservado en target/c3-integracion.xml.

## Pendientes y límites

Política aprobada: un inactivo con deuda puede pagar parcial, exacto o con excedente.
Si no hay deuda elegible y el pago sería íntegramente crédito, solo el
ADMINISTRADOR autenticado puede registrarlo; VENDEDOR recibe403, sin efectos.
No hay bandera de autorización HTTP ni solicitudes de aprobación.
La comprobación se realiza tras adquirir puerta X y calcular la distribución
vigente, antes de crear cobranza/pago. El replay se resuelve antes de los efectos.
No cambia la prohibición de crear nuevas guías para inactivos.

Las observaciones históricas Hikari, conexiones cerradas y timeouts se conservan
sin causa completamente demostrada. No se alteran pool, timeouts ni aislamiento.
Bloquear todas las guías del cliente en GUIA amplía trabajo respecto al cobro
directo anterior; no se certifica rendimiento para cuentas grandes.

Sin migraciones, cambios de entidades, C4, anulaciones, correcciones con pagos,
Angular o bases persistentes. Archivos: PagoServiceImpl e integración modificados;
ReciboCobranzaCreditoResponse y este informe nuevos. Sin traslados/eliminaciones.

Revisión final: git diff --check correcto (solo avisosLF/CRLF), rama y HEAD
originales conservados, dos modificados y dos nuevos sin staging/commit/push.
Sin cambiosV1–V8, esquema, seguridad o estrategiaSNAPSHOT. Evidencias y temporales
permanecen ignorados en target; no se incorporan secretos. Docker ps vacío y sin
procesos Maven/Surefire/Failsafe al cierre. Detenido para revisión y decisión.

## Continuación autorizada: política de inactivos y verificación por etapas

Se conservan los cuatro archivos pendientes y HEAD. Primero se revisaron el log,
XML y captura de hilos de la ejecución anterior. El primer fallo no esperado fue
HY008/QueryTimeoutException en INSERT de venta, preparando las dos guías de
manualRollbackCompleto; no fue una cobranza C3. Los siguientes fueron INSERT de
ajuste preparando C3 e INSERT de cliente preparando la carrera.

Los fixtures usan HTTP y no tienen transacción Spring exterior. La preparación
referida no retiene conexiones manuales; las comprobaciones SQL usan try-with-resources.
Las transacciones productivas siguen siendo las de EjecutorOperacion. No se
encontró evidencia suficiente para atribuir la causa a fixture, SQLServer o
código productivo; no se cambian bloqueos, transacciones, pool o configuración.

Regla localizada en registrarAutomatico: después de calcular destinos bajo X,
cliente inactivo + distribución vacía requiere ROLE_ADMINISTRADOR de la
autenticación. Si hay deuda aplicada, ambos roles conservan el permiso incluso
con excedente. MANUAL no cambia. Expectativa FIFO histórica sin saldo/inactivo
adaptada de409 a403 por la regla expresamente aprobada.

Compilación main/tests BUILD SUCCESS, Java21 y Wrapper offline,28.401s.
Wrapper sandbox no inició; primera solicitud de ejecución fuera del sandbox
terminó en error del host de herramientas, sin evidencia de ejecución Maven;
se comprobó log/ausencia de otro Maven antes de ejecutar la compilación efectiva.

Preparación mínima: cobranzaCreditoC3Preparacion, único método JUnit, bootstrap
propio, cliente y guías850010/850011 iguales al fixture que falló. BUILD SUCCESS,
1 aprobado, cero fallos/errores/omitidos; Maven1min16s. Comprueba saldos100/100,
ausencia de transacción del test, autoCommit de conexión diagnóstica, cero
transacciones abiertas en otras sesiones de la base, activeConnections=0 y
threadsAwaitingConnection=0. No cambió producción para obtener ese resultado.
No se reprodujo el timeout: no demuestra corrección causal ni ausencia de
interferencias entre métodos. Evidencias: target/c3-preparacion.log,
c3-preparacion.xml y c3-preparacion-etapas.txt.

Etapa de distribución: BUILD SUCCESS, 11 unitarias aprobadas (5 crédito,
3 estado de cuenta,3 historial),2 métodosIT aprobados (bootstrap y
cobranzaCreditoC3DistribucionYConsultas), cero fallos/errores/omitidos.
Compilación main/tests correcta. Maven24min15s incluye una pausa observada:
un sleep de herramienta solicitado por20s devolvió1336.36s y Hikari registró
housekeeper delta22min37s. Bootstrap1332.474s; escenario C3 completo45.909s.
No hubo timeout de consulta en esa ejecución. La coincidencia temporal es una
observación; no identifica la causa de los fallos anteriores. La lectura de
eventos de energía de Windows no devolvió evidencia utilizable.

Esta etapa comprobó los ejemplos250→100/100/50,70.25→50+20.25,
150.01→100+50.01 y25.15 íntegramente disponible, recibo4, crédito anterior
intacto, prioridadGUIA/FIFO con desempateID, guía saldada, historial sin
aplicaciones, consultasC1, movimientos, estado de cuenta y deudores; reversión
de pago con remanente y replay exacto después de revertir. Evidencias:
target/c3-distribucion.log y c3-distribucion.xml.

### Última etapa y estado final de esta continuación

Recompilación de todas las adaptaciones correcta. Se ejecutaron bootstrap,
FIFO histórico, MANUAL histórico, carrera C3, rollback sin aplicaciones e
inactivos, con failsafe.skipAfterFailureCount=1 para detener al primer fallo.
BUILD FAILURE;6 métodos seleccionados,3 aprobados,1 fallido,2 omitidos,
cero errores; Maven2min53s, clase151.6s.

| Método | Resultado | Segundos |
|---|---|---:|
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | Aprobado | 3.633 |
| fifoDistribuyeYRevierteAtomicamente | Aprobado | 46.678 |
| manualRespetaSeleccionEIdempotencia | Aprobado | 40.272 |
| cobranzaCreditoC3Carrera | Falló:201/500 | 15.889 |
| cobranzaCreditoC3RollbackSinAplicaciones | Omitido por primer fallo | 0 |
| cobranzaCreditoC3Inactivos | Omitido por primer fallo | 0 |

El nuevo500 tiene una causa concreta distinta de los JDBC históricos: la
instrumentación de la carrera lanzó IllegalStateException("No llegaron ambos
comandos a la puerta") tras agotar10s de CountDownLatch. La barrera se ubicaba
en el repository, dentro de la transacción y después de reservar operación;
imponía esperar avance mutuo entre transacciones. No hay HY008/1205 en este
log; no se atribuye a Hikari ni se demuestra por qué la otra solicitud tardó
en alcanzar ese punto. El resultado201/500 no verifica concurrencia financiera.

Corrección localizada del fixture: sincronizar ambas llamadas registrar en el
proxy de PagoService, antes de entrar en la implementación/ejecutor y antes
de cualquier transacción SQL. Se conserva el límite10s, los asserts201/201,
sumas financieras, replay, y la segunda modalidad inactivo201/403. No cambia
código productivo, lock o transacción para corregir este defecto de prueba.
Esta última corrección del fixture NO se recompiló ni ejecutó: se detiene
tras el fallo concurrente, sin repetir pruebas largas ni buscar una ejecución verde.

Evidencias conservadas: target/c3-restantes.log,c3-restantes.xml,
c3-carrera-false.txt (A201/B500). La carrera inactiva no fue alcanzada. Las
assertions de sumas/replay de la carrera tampoco se alcanzaron tras fallar los
códigosHTTP. No se certifica estado financiero concurrente por el recibo ganador.

FIFO histórico aprobó distribución por antigüedad/desempate, exacto, recibo2 y
replay; rollback por fallo en segunda aplicación/auditoría/recibo. También aprobó
403 para vendedor con inactivo ya sin deuda, y crédito íntegro para activo sin
guías. MANUAL aprobó otra vez su contrato3 y replay sin cambio funcional.

Balance de esta continuación:11 unitarias y5 métodosIT distintos aprobados
(preparación,bootstrap,distribuciónC3,FIFO,MANUAL); no contar repeticiones.
Una carrera fallida y dos casos omitidos. Política administrativa sin deuda,
inactivos con excedente y carrera de autorización quedan pendientes de
verificación dedicada. Rollback/reversión sin aplicaciones quedan pendientes;
la reversión con remanente y consultasC1/C2 sí aprobaron en distribución.

Estado final: REQUIERE CORRECCIÓN / verificación pendiente. Política de negocio
incorporada; no falta decisión del propietario. No se declara resuelta la causa
de los HTTP500/JDBC originales. No se cambian configuraciones globales o
timeouts. Los cuatro archivosC3 se conservan; sin commit/push ni nuevas fases.
Revisión final de continuación: diff --check correcto, HEAD original y rama
auditoria-lionsun; dos modificados y dos nuevos. Docker ps vacío, sin procesos
Maven/Surefire/Failsafe. Sin cambios de migraciones, seguridad o SNAPSHOT.

## Diagnóstico autorizado del replay403 — única ejecución instrumentada

Solo test e informe modificados en este paso; producción financiera y seguridad
intactas. Instrumentación temporal del CsrfFilter del contexto de prueba:
delegación al handler original, comparación del token resuelto (incluida la
decodificación del handler XOR) con el contexto, y clasificación del rechazo.
Los handlers originales se restauran en finally. No se registran tokens,
cookies, Authorization o contraseñas; solo booleanos y clases de excepción.
El advisor del servicio marca también presencia de CobranzaController.registrar
en el stack. Un listener de prueba registra eventos de autorización denegada.

Ejecución única: Java21 explícito, Wrapper offline, test-compile y Failsafe
seleccionando únicamente cobranzaCreditoC3Carrera, bootstrap interno, SQLServer
efímero. Compilación correcta. BUILD FAILURE;1 método,1 fallo,0 errores/omitidos;
Maven2min18s, método23.712s. Evidencias seguras:
target/c3-replay-observado.log,c3-replay-observado.xml y
c3-replay-diagnostico.txt. Este último contiene:

```text
servicio=true controlador=true
servicio=true controlador=true
header=true cookie=false contextoCoincide=false
origen=CSRF excepcion=MissingCsrfTokenException controlador=false servicio=false
replayHttp=403 pagos=2
```

Causa demostrada del403: falta la cookie CSRF en el replay; CsrfFilter rechaza
antes de llegar al controlador/servicio. No fue rechazo financiero o de rol.
El encabezado reutilizado no bastaba para el contexto actual. No se capturaron
valores ni el historial completo de Set-Cookie: no se atribuye con esa evidencia
la eliminación de la cookie a una petición concreta. Cada contendiente utiliza
CookieManager propio; las consultas generales usan otro cliente. Identidad,
clave y JSON originales se conservaban en el HttpRequest reutilizado.

Carrera activa201/201; assertions aprobadas: aplicado100,2pagos, crédito200,
saldo0, barrera fuera de transacción. Tras el403 permanecían2pagos.
Falló igualdad exacta del recibo de replay. No se alcanzaron las assertions
posteriores de auditoría/pool ni la carrera inactiva.

Corrección mínima posterior en el fixture: antes del replay llamar
ownCsrf(httpReplay,original), que obtiene token/cookie vigentes con el mismo
clienteHTTP y Basic; conserva URI, método, Idempotency-Key y BodyPublisher.
Solo reemplaza encabezadoCSRF y permite al CookieManager enviar su cookie actual.
No cambia huella, idempotencia ni seguridad productiva. La corrección NO se
recompiló ni ejecutó: se respeta la detención tras el fallo y no se repite.

Estado sigue REQUIERE CORRECCIÓN/verificación pendiente. Próximo paso mínimo:
compilar y verificar solo la carrera con replay renovado, previa revisión.
Inactivos y rollback siguen para pasos posteriores. Se conservan las observaciones
históricas Hikari/JDBC sin causa completamente demostrada; este403 tiene causa
CSRF independiente y demostrada.

## Verificación del replay CSRF corregido — PRUEBA APROBADA

Se conservan rama auditoria-lionsun y HEAD1b91570. En este paso solo se ajustan
assertions del fixture y este informe; producción financiera/seguridad intactas.
Se ejecutó una sola vez cobranzaCreditoC3Carrera, con bootstrap interno y las
dos variantes ya contenidas en ese método. Java21, Wrapper offline,
test-compile failsafe:integration-test failsafe:verify, SQLServer efímero.
Compilación correcta; BUILD SUCCESS,1 método,0 fallos/errores/omitidos.
Maven2min30s; clase120.8s; método32.977s. Sin nuevas unitarias u otras integraciones.

El403 anterior se debía a MissingCsrfTokenException: encabezado presente sin
cookie. Ahora ownCsrf usa el mismo clienteHTTP antes del replay y reemplaza
el encabezado obsoleto. Se comprueban misma identidad sin imprimir Authorization,
misma clave y mismo BodyPublisher. No basta con obtener el token: el diagnóstico
en servidor confirmó, en ambos replays, header=true,cookie=true y
contextoCoincide=true; alcanzaron controlador y servicio y dieronHTTP201.

Assertions aprobadas del caso activo:

- Cobranzas201/201,2pagos persistidos, aplicado100, crédito200, saldo0.
- Replay201 con recibo idéntico, siguen2pagos y aplicado100;2auditorías.
- Barrera sin transacción activa; pool activeConnections=0 y threadsAwaitingConnection=0.

La variante inactiva del mismo método aprobó201/403:1pago, aplicado100,
crédito50 y saldo0. Replay201 idéntico, sigue1pago y1auditoría; la operación
perdedora no existe. Pool sin conexiones prestadas ni solicitantes en espera.
No se observaron1205/deadlock victim, HY008 o avisos de starvation/conexiones
invalidadas en este log. No equivale a garantía universal ni resuelve las
observaciones históricas Hikari/JDBC, que permanecen sin causa demostrada.

Evidencias ignoradas: target/c3-replay-corregido.log,c3-replay-corregido.xml y
c3-replay-diagnostico.txt; las carreras registran también resultados separados
en c3-carrera-false.txt y c3-carrera-true.txt. Sin tokens ni credenciales.

C3 no se declara cerrado todavía. Pendientes: pruebas dedicadas
cobranzaCreditoC3Inactivos (parcial/exacto/excedente,ADMIN sin deuda y rechazo
VENDEDOR sin efectos) y cobranzaCreditoC3RollbackSinAplicaciones (fallos antes
de commit, reintento y reversión sin aplicaciones). No se ejecutan ahora.
Las comprobaciones anteriores de distribución/recibos/C1/C2 se conservan;
no se repiten métodos que no cambiaron.

Revisión final: git diff --check correcto, cuatro archivosC3 pendientes,
sin commit/push, migraciones, SNAPSHOT ni cambios de seguridad productiva.
Contenedor efímero y procesos Maven/Failsafe cerrados. Detenido para revisión.

## Cierre final autorizado de C3 — APTO PARA COMMIT

Ejecutados exclusivamente cobranzaCreditoC3RollbackSinAplicaciones e
cobranzaCreditoC3Inactivos; no se repitieron carrera, unitarias o suite histórica.
Java21 explícito, Wrapper offline, un SQLServer efímero Testcontainers, V1–V8
y ddl-auto=validate. Compilación main/tests correcta; BUILD SUCCESS,
2 métodos aprobados,0 fallos/errores/omitidos. Maven2min11s, clase99.93s.
Rollback12.596s; inactivos30.306s. Evidencias ignoradas:
target/c3-cierre-dedicadas.log y c3-cierre-dedicadas.xml.

### Política de inactivos comprobada

Con deuda100, pago parcial30 deja70; otro pago100 aplica70 y genera30 de crédito.
Sin deuda, VENDEDOR recibe403 tanto en GUIA como FIFO: ninguna fila adicional
en operación/cobranza/pago/aplicación/auditoría y crédito permanece30.
ADMINISTRADOR registra10 íntegramente disponibles y el crédito pasa a40.
Con otro inactivo, pago exacto100 conserva recibo1 y deja saldo0.
Inactivo sin guías: vendedor403, administrador201 y crédito5.
Nuevas guías rechazadas409 para ambos roles. Replay de la cobranza autorizada
con deuda conserva recibo exacto aunque después ya no quede deuda.

El control sigue después de puerta X y cálculo de distribución, con rol de
autenticación. La carrera previamente aprobada201/403 confirma que el segundo
vendedor no puede aprovechar un saldo previo ya cancelado. No se crea sistema
de solicitudes ni parámetroHTTP para eludir la autorización.

### Atomicidad comprobada

Se añaden CHECK temporales exclusivamente al fixture efímero para fallar en
auditoría y al guardar el recibo de operación, después de crear el pago sin
aplicaciones. Cada HTTP500 esperado deja intactos los conteos de todas las
tablas financieras/operación/auditoría y conserva exactamente el crédito anterior.
Al retirar cada CHECK, la misma clave permite201 sin aplicaciones: no quedó
operación confirmada ni clave reservada tras el rollback. La reversión C2 de uno
de estos pagos también devuelve201 sin aplicaciones. Ambas pruebas terminan con
activeConnections=0 y threadsAwaitingConnection=0.

### Revisión del alcance y compatibilidad

Revisados los cuatro archivos pendientes. PagoServiceImpl distribuye solo dinero
nuevo por GUIA→FIFO o FIFO y deja remanente en el pago original. No tabla/columna
editable de crédito ni consumo de pagos anteriores. MANUAL conserva selección,
suma exacta y recibo3. Casos representables conservan recibos1/2; los nuevos
resultados usan4 sin reescribir recibos o huellas históricos.

La evidencia dirigida anterior comprobó distribución, desempates, remanentes,
pagos sin deuda, precisión, seguridad, replay y rollback de aplicaciones; MANUAL
histórico y recibos1/2/3; C1/estado de cuenta/movimientos, historialC2, reversión
con remanente y deudores. La carrera y replay renovado ya aprobaron y no se
repiten aquí porque solo se añadieron assertions a los dos métodos pendientes.
La compatibilidad se limita a esas verificaciones dirigidas: no suite histórica
completa, benchmark o garantía universal de ausencia de deadlocks.

No se modificaron migraciones V1–V8, entidades, seguridad global, ejecutor de
operaciones, huellas ni estrategiaSNAPSHOT. Sin bases persistentes, C4, Angular,
anulaciones o correcciones financieras adicionales. En este último paso solo
se reforzaron assertions de crédito y pool del test y se actualizó este informe.

Riesgos conservados: incidentes históricos Hikari/JDBC sin causa completamente
demostrada; mayor trabajo de bloqueo por cuenta en GUIA y ausencia de benchmark
para cuentas grandes. En esta última ejecución solo aparecen los CHECK547
deliberados y advertencias prelogin; no1205/HY008/starvation/conexiones inválidas
observados. Los errores antiguos no se borran ni se atribuyen automáticamente
a infraestructura. Los defectos de fixture (barrera y CSRF del replay) sí tienen
correcciones verificadas. No quedan verificaciones esenciales pendientes del
alcance dirigido aprobado para C3.

Git final: auditoria-lionsun, HEAD1b91570f406f75060bed688465528d8a128c661f.
Dos modificados (servicio y test), dos nuevos (recibo4 e informe), sin staging,
commit/push. git diff --check correcto. Sin secretos/temporales incorporados;
logs/XML permanecen ignorados en target. Contenedores y procesos de prueba
cerrados. Implementación detenida para revisión del responsable.
