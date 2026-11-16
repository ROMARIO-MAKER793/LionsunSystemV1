# Listado general de deudores

Base: auditoria-lionsun, HEAD 381343a63b64559e01fd3271c402a1393aaccc20;
árbol inicial limpio. Sin commit ni push, sin migraciones.
Estado actual: verificación dirigida aprobada, pendiente de revisión del responsable.
El timeout de sincronización anterior no se reprodujo y su causa sigue sin demostrarse.
Sin commit/push de cierre. El diagnóstico SERIALIZABLE y las ejecuciones fallidas
son antecedentes; consultar «Revisión posterior de la señal» para el estado reciente.

## Contrato

GET /api/clientes/deudores?page=0&size=20, VENDEDOR/ADMINISTRADOR activos con Basic
y autorización de servicio. CSRF de escrituras intacto; GET no requiere token.
page >=0, size 1..100; inválidos 400. Respuesta content/page/size/hasNext;
cada cliente incluye clienteId, nombre, activo, deudaPendienteTotal y
cantidadGuiasPendientes. Clientes activos e inactivos con deuda estrictamente positiva.
Sin guías, liquidados, conjunto vacío o página fuera de rango: no aparecen filas.
Deuda DESC e ID ASC; offset long calculado después de agregar y ordenar, size+1
para hasNext. Sin COUNT total ni llamadas por cliente al estado de cuenta.

## Cálculo y validación

Vigente = INICIAL + CORRECCION_CARGO - CORRECCION_ABONO.
Aplicado neto = originales - compensaciones. Pendiente = vigente - neto.
Deuda del cliente = suma de pendientes; cantidad = guías con pendiente >0.
Una consulta nativa con CTEs: ajustes por guía; compensaciones por aplicación;
aplicaciones netas por guía; saldos; integridad global; deudas por cliente; página.
Sin multiplicación de originales por joins entre colecciones. Agregados se convierten
a decimal(37,2) antes de restar para conservar escala 2 en SQL Server; salida BigDecimal
exacta en centavos, sin redondeo. Ausencia legítima de aplicaciones/compensaciones es0;
no se sustituye un ajuste inicial ausente por dinero ficticio.

Se verifica un INICIAL exacto por guía, vigente positivo, ninguna aplicación
sobrecompensada, neto no negativo y pendiente no negativo en TODAS las guías.
Un indicador de integridad se devuelve aun con página vacía; cualquier inconsistencia
produce 500 genérico. No se filtran clientes inválidos para ocultarlos.
La consulta retorna una fila de metadatos para vacío; esa fila no integra el DTO.

## Aislamiento y límites

SERIALIZABLE y readOnly solo en DeudoresConsultaServiceImpl.listar. Si una llamada
interna intenta unirse a una transacción exterior de aislamiento más débil, se rechaza
antes del SQL. Spring/JPA es responsable de preparar/restaurar el aislamiento.
La prueba confirmó nivel SERIALIZABLE (4) en la transacción de lectura, pero falló
antes de alcanzar la comprobación de reutilización de las tres conexiones del pool.
La restauración del aislamiento queda SIN VERIFICAR en esta entrega.
Agregación, validación y página comparten transacción. No se configura RCSI/SNAPSHOT,
aislamiento global, timeouts o reintentos adicionales.

SERIALIZABLE proporciona resultado serializable, no una fecha de snapshot al inicio.
Los bloqueos se retienen hasta el final; el plan decide su orden físico. Hay riesgo
de contención/escalamiento y deadlocks con escritores. Si se demuestra un problema
relevante, detener implementación y solicitar decisión antes de cambiar estrategia.
El trabajo SQL crece con todos los movimientos, aunque la página devuelva pocas filas;
CTEs no garantizan materialización ni una única exploración física. Páginas diferentes
pueden desplazarse cuando cambian las deudas entre peticiones.

## Verificación

Java 21.0.8 explícito (JBR), Maven Wrapper offline. Primera ejecución: compilación
correcta, 3 unitarias, 2 aprobadas y 1 error del fixture (Mockito devolvía clienteId=0
por defecto; la fila SQL de página vacía representa ese campo con null). Se corrigió
el mock, sin debilitar assertions. Duración Maven 1 min 17 s; integración no iniciada.

Segunda ejecución: 3 unitarias aprobadas, 0 fallos/errores/omitidas (8.285 s JUnit).
Integración: 5 métodos, 2 aprobados, 3 fallidos, 0 errores/omitidos; BUILD FAILURE.
Maven 4 min 24 s; clase IT 188.5 s. SQL Server 2022 CU20 Testcontainers, base efímera
protegida por ContainerOnlyDriver, V1–V8 y JPA validate. No bases persistentes,
sin contenedores SQL simultáneos ni Maven concurrente.

| Método | Resultado | Segundos |
|---|---|---:|
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | Aprobado | 4.703 |
| deudoresContratoYCalculos | Falló | 45.362 |
| deudoresIntegridadFueraDePagina | Aprobado | 13.092 |
| deudoresConcurrenciaYAislamiento | Falló | 11.482 |
| deudoresEscritorAntesDeLectura | Falló | 11.861 |

El contrato avanzó por seguridad, vacío, activos/inactivos, liquidación, orden inicial,
Directo/FIFO/MANUAL y reversión, pero falló al crear otra guía para el cliente que
el propio fixture había desactivado: 409 esperado por las reglas existentes; el
fixture debe reorganizarse. No se completaron empates, corrección ni medición de
consultas: NO se declaran aprobados ni se certifica la consulta única mediante métricas.
La prueba de integridad aprobó errores globales con INICIAL ausente, sobrecompensación
y saldo negativo incluso fuera de página y con página vacía, y recuperación tras restaurar datos.

La prueba lector-primero confirmó aislamiento SERIALIZABLE, pero no observó la espera
SQL exigida contra su sesión; requiere investigar el resultado del escritor y los
locks efectivos antes de certificar coordinación. No completó todos los comandos ni
la comprobación posterior del pool. No atribuir ese fallo a recursos sin evidencia.

Evidencia determinante: deudoresEscritorAntesDeLectura pausa un POST de cobranza real
justo después de adquirir la puerta X del cliente (advisor exclusivamente de prueba).
Lanza el GET global, observa la espera SQL contra la sesión del escritor y lo libera.
El POST retorna 201; el GET retorna 409 en lugar de 200. A las 08:09:28.226 -05:00,
target/deudores-second.log registra ErrorCode 1205, SQLState 40001, sesión 69 elegida
víctima de deadlock. Es un conflicto de concurrencia demostrado, no una hipótesis
de memoria/Hikari. Sin grafo de deadlock capturado, el ciclo exacto de recursos aún
no está probado; el orden de acceso del plan agregado es una hipótesis a investigar.

Se detiene el trabajo conforme a la condición del responsable. No se aumentaron
timeouts, no se añadieron reintentos, no se cambiaron aislamiento global ni RCSI/SNAPSHOT.
Los tests y las assertions fallidas se conservan. No se repite suite histórica completa
ni se certifica rendimiento productivo. Hubo avisos prelogin/Mockito; las observaciones
históricas Hikari/timeouts no se consideran explicadas por este nuevo deadlock.

Evidencias ignoradas: target/deudores.log, deudores-second.log, deudores-failed.xml,
Surefire/Failsafe. Comando final: Maven Wrapper -o -B -ntp -Pintegration,
-Dtest=DeudoresConsultaTest, -Dit.test=LionsunSystemV1ApplicationIT# con bootstrap y
los cuatro métodos deudores de la tabla, objetivo verify. Sin procesos Maven/Failsafe
ni contenedores al cierre. git diff --check correcto; HEAD original intacto.

## Decisión necesaria

### Diagnóstico posterior autorizado

Se preservan los cambios del listado y el HEAD original. En esta sesión solo se
modificaron fixtures/instrumentación de pruebas y este informe; no producción,
aislamiento, reglas financieras ni migraciones.

Captura nueva en SQL Server efímero: target/deudores-deadlocks.xml, obtenido del
ring_buffer de system_health antes de cerrar el contenedor. Evento UTC
2026-11-15T13:23:26.462Z. Ahora existe evidencia del ciclo:

| Proceso | Retiene | Espera |
|---|---|---|
| GET, SPID 70, SERIALIZABLE, víctima process759593468 | RangeS-S en dbo.aplicacion_pago.pk_aplicacion, HOBT 72057594047758336 | S en dbo.cliente.pk_cliente, HOBT 72057594046054400 |
| POST, SPID 69, READ_COMMITTED, process7595a7088 | X en la clave del cliente | RangeI-N en el rango de pk_aplicacion para INSERT |

El escritor adquiere cliente X antes de insertar la aplicación; el agregado ya
retuvo el rango de aplicaciones cuando intenta leer ese cliente. El grafo demuestra
el ciclo de espera, no toda la secuencia física de todas las CTEs. No demuestra
escalamiento a tabla; los recursos del ciclo son KEY y rangos de índice. No atribuirlo
a Hikari o memoria. Serializable agrega protección de rangos que compite con INSERT,
no solo bloqueos compartidos sobre las filas ya existentes.

La primera ejecución diagnóstica duró 4 min 39 s: 3 unitarias aprobadas; 4 IT,
2 aprobadas (bootstrap y contrato corregido), 1 error (fixture CSRF), 1 fallo
(deadlock real). Clase IT 221.408 s según XML.
Evidencias: target/deudores-diagnostico.log, deudores-diagnostico-first.xml,
deudores-reader-diagnostic.txt y deudores-hobts.txt, además del grafo.

Fixture de cliente: se reactiva para dar de alta la guía y se vuelve a desactivar
antes de consultar/corregir, respetando la regla de alta activa. Contrato, empates,
corrección y medición de una consulta para size=1/100 aprobaron en esa ejecución.

El fixture lector-primero preconstruía tres requests alternando usuarios. La captura
demostró que el primer POST ya había terminado 403; no había un escritor esperando.
Se renueva CSRF con ownCsrf justo antes de cada envío. No se elimina ni relaja
esperarBloqueo, la igualdad de lecturas ni el código de éxito esperado.
Verificación dirigida del fixture CSRF: BUILD SUCCESS, 3 unitarias y 2 IT
(bootstrap 5.137 s, deudoresConcurrenciaYAislamiento 20.788 s), sin fallos,
errores ni omitidos. Maven 3 min 34 s, clase IT 109.558 s. Evidencias:
target/deudores-reader-fixed.log y deudores-reader-fixed.xml.
Con token válido se observó bloqueo SQL del pago, corrección y reversión reales;
la lectura repetida fue idéntica y los tres escritores confirmaron al terminarla.
La assertion original de bloqueo era correcta: el defecto estaba en el fixture HTTP.
Las tres conexiones del pool, ocupadas simultáneamente después de las lecturas,
reportaron READ_COMMITTED (2) en sys.dm_exec_sessions y en getTransactionIsolation.
Esto confirma restauración tras éxito en ese flujo; la restauración específicamente
tras ser víctima 1205 no fue medida dinámicamente y queda como prueba futura.
El diagnóstico termina con contenedores y procesos Maven/Failsafe cerrados,
git diff --check correcto, sin commit/push, cambios originales preservados.

Referencias técnicas: [bloqueos/rangos SQL Server](https://learn.microsoft.com/en-us/sql/relational-databases/sql-server-transaction-locking-and-row-versioning-guide?view=sql-server-ver15),
[snapshot](https://learn.microsoft.com/en-us/sql/connect/ado-net/sql/snapshot-isolation-sql-server?view=sql-server-ver17).
Mecanismo de preparación/restauración contrastado en fuentes locales de Spring ORM
7.0.7 (versión del classpath guardado en XML): HibernateJpaDialect y DataSourceUtils.

409 proviene de ManejadorErroresCliente: captura ConcurrencyFailureException junto
con DataIntegrityViolationException y recomienda reintentar con clave. Propuesta
pendiente: clasificar específicamente SQL 1205 en GET como 503 temporal, cuerpo
genérico sin SQL ni referencias a Idempotency-Key; mantener separados conflictos
de versión/integridad y no agregar reintento automático para ocultar este deadlock.
No se modificó el manejador.

Spring HibernateJpaDialect prepara la conexión para el aislamiento solicitado,
conserva previousIsolationLevel y llama DataSourceUtils.resetConnectionAfterTransaction
al limpiar. Esa es la garantía prevista por la infraestructura, no por readOnly.
La verificación real del estado de todas las conexiones, éxito/error/rollback, sigue
siendo necesaria. No se cambia la configuración base del pool.

Comparación pendiente de autorización:

- A: SERIALIZABLE más adquisición previa cliente→guías y protección de rangos.
  Reutiliza el protocolo financiero y evita habilitar versionado, pero obliga a
  coordinar todas las cuentas antes del agregado; costo global, más consultas,
  esperas, rangos y posible escalamiento. ORDER BY no prueba orden físico de locks.
- B: SNAPSHOT local de solo lectura con ALLOW_SNAPSHOT_ISOLATION, primero en base
  efímera autorizada. Evita este ciclo lector/escritor basado en S/rangos de datos,
  conserva un corte consistente y no exige RCSI global. Requiere habilitación por
  base, costo de versiones y manejo JDBC específico: el enum Isolation de Spring
  no tiene SNAPSHOT. Establecer/restaurar aislamiento debe probarse explícitamente;
  no basta sustituir la anotación por REPEATABLE_READ.

Recomiendo evaluar B en un experimento separado para esta lectura global, sin
cambiar escrituras. Si se exige mantener la configuración actual de base, evaluar
A aceptando su contención más amplia. Ninguna alternativa se implementó.
Pruebas futuras: el ciclo escritor-primero capturado, lector-primero con POST válido,
pagos/reversiones/correcciones e inserciones concurrentes, integridad fuera de página,
montos/orden, aislamiento de todas las conexiones tras éxito y fallo y consultas/costo.

La investigación del grafo ya está autorizada y realizada; antes de aplicar una
nueva estrategia, se requiere otra aprobación. Una alternativa es mantener SERIALIZABLE y adquirir puertas de clientes y
guías explícitamente antes de agregar, protegiendo también rangos/nuevas filas:
incrementa consultas, bloqueo y costo global; no basta ORDER BY para afirmar orden
físico. Otra es evaluar SNAPSHOT local, que requeriría habilitación explícita de base
y pruebas separadas. Ninguna alternativa se implementó. También siguen pendientes
la corrección del fixture y la verificación de restauración del pool.

## Evaluación controlada de SNAPSHOT — autorización posterior

Resultado: APTO técnicamente para proponer adopción local, pendiente de aprobación
definitiva. No implica cierre del endpoint: su implementación de producción sigue
en SERIALIZABLE y mantiene el problema ya demostrado. En esta evaluación solo se
añadió código de prueba y esta sección; no se modificaron servicio, SQL agregado,
controladores, migraciones, escrituras ni configuración global de aplicación.

### Configuración y alcance real

Única base alterada: lionsun_f1_bb239e396dbb4077ac377da5555f317a, generada en el
contenedor SQL Server 2022 CU20 de esta ejecución. Antes del ALTER se comprobaron:
contenedor propio ejecutándose, formato de nombre aleatorio, DB_NAME igual al nombre
real esperado, Connection.getCatalog igual, conexión ContainerOnlyDriver autorizada,
autocommit y snapshot_isolation_state=0/is_read_committed_snapshot_on=0.
Se ejecutó exclusivamente ALTER DATABASE [esa_base] SET ALLOW_SNAPSHOT_ISOLATION ON.
Se verificó después snapshot_isolation_state=1 y RCSI=0. No bases persistentes,
configuración SNAPSHOT fuera del contenedor ni migraciones permanentes.

Se usó el JpaTransactionManager existente con una TransactionDefinition de prueba:
readOnly=true, aislamiento JDBC SQL Server 4096, sin transacción exterior admitida.
Spring HibernateJpaDialect 7.0.7 prepara aislamiento antes de iniciar la transacción
y preserva/restaura el nivel anterior mediante DataSourceUtils. No se usa un SET
aislado posterior al primer acceso a datos. SQL Server confirmó nivel 5 (SNAPSHOT)
y Spring registró 4096 antes de la consulta financiera. No nuevas dependencias.
DefaultTransactionDefinition/TransactionTemplate no aceptan 4096 mediante su setter;
la evaluación implementa directamente TransactionDefinition, sin modificar Spring.

La lectura evaluada llama exactamente ClienteRepository.deudores (misma CTE).
La evaluación valida el indicador global y transforma resultados en DTO de prueba;
NO pasa por el servicio HTTP, cuyo guard exige SERIALIZABLE. Por tanto, esto demuestra
viabilidad del mecanismo y del SQL, no integración definitiva del endpoint SNAPSHOT
ni una nueva certificación HTTP de seguridad. No se usó NOLOCK ni lectura sucia.

### Evidencias dirigidas

BUILD SUCCESS con Java 21.0.8 explícito, Maven Wrapper offline. 3 unitarias existentes
DeudoresConsultaTest y 5 métodos IT, cero fallos/errores/omitidos. Maven 2 min 56 s;
clase IT 136.615 s. Las pruebas nuevas son cuatro; bootstrap se repite.

| Método IT | Segundos |
|---|---:|
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | 4.430 |
| snapshotHabilitacionYContrato | 10.972 |
| snapshotLecturaAntesDeEscritores | 16.475 |
| snapshotEscritorAntesDeLectura | 6.193 |
| snapshotIntegridadYRestauracionTrasError | 6.197 |

Contrato SQL: vacío, activos/inactivos, montos exactos, empates por ID, límite/offset
y página fuera de rango. La extracción size+1 es la misma; el montaje HTTP hasNext
queda para la adopción definitiva. La consulta mantiene validaciones de INICIAL,
vigente/neto/pendiente; INICIAL ausente y sobrecompensación fuera de página, incluso
con página vacía, siguen provocando error seguro, sin ocultar clientes inválidos.

Cobro previo confirmado: el primer snapshot incluye el pago original; lecturas nuevas
después de cada comando ven los saldos confirmados esperados: 170 tras FIFO, 200
tras corrección monetaria y 210 tras reversión completa. Lectura previa al escritor:
el snapshot permanece abierto, confirma el comando HTTP real y la misma consulta
repetida produce DTOs idénticos. Se prueba pago, corrección y reversión sin envolver
las escrituras en la transacción de lectura ni alterar su protocolo.

Escritor-primero: el POST mantiene X en cliente mediante el mismo advisor de prueba
del diagnóstico; comienza la lectura SNAPSHOT y obtiene el estado confirmado anterior,
se libera el escritor, POST confirma 201 dentro de la vida del snapshot, la relectura
sigue idéntica y la nueva transacción ve deuda 90. No aparece el ciclo RangeS-S / X
demostrado bajo SERIALIZABLE. Esto no demuestra ausencia universal de deadlocks.

### Pool, rollback y excepciones

Tras éxito, rollbackOnly explícito, excepción deliberada después de leer y error de
integridad global, se ocupan simultáneamente las tres conexiones Hikari y se verifica
en cada una: getTransactionIsolation=READ_COMMITTED (2) y sys.dm_exec_sessions=2.
Se ejecutan después operaciones HTTP normales con éxito. No se observó contaminación
SNAPSHOT en esos caminos. No equivale a certificar todos los fallos posibles de red,
inicio de transacción o cierre de conexión; éstos no se simularon aquí.

### Adopción futura y riesgos

Para adoptar se requiere autorización separada: soporte técnico local que suministre
TransactionDefinition SNAPSHOT al gestor actual, rechazo de transacción exterior,
commit/rollback y restauración a cargo de Spring, integración del servicio de deudores
con el mapeo/validación existentes y reemplazo exclusivamente de su aislamiento.
No tocar cobros/correcciones/reversiones. Probar endpoint, autorización y hasNext
con esa integración. Habilitar ALLOW_SNAPSHOT_ISOLATION por procedimiento operativo
explícito en cada destino aprobado; no activar automáticamente en arranque ni Flyway.
Si la opción no está habilitada, fallar sin fallback silencioso a lectura más débil.
Requiere SQL Server/driver compatibles y permisos operativos para habilitar la opción;
RCSI puede permanecer desactivado. No se necesitan dependencias nuevas para lo probado.

Versionado conserva versiones mientras lectores antiguos las necesitan: vigilar
almacén de versiones/tempdb y, según ADR, su almacenamiento persistente, espacio,
I/O y duración de lectores. No se midió capacidad ni crecimiento bajo carga sostenida;
estas duraciones de tests no son benchmark. SNAPSHOT evita bloqueos S de datos en
estas lecturas, no todos los bloqueos de metadatos ni deadlocks de otras operaciones.
Contención, Hikari y timeouts históricos siguen abiertos, sin causalidad atribuida.

Evidencias ignoradas: target/deudores-snapshot.log y deudores-snapshot-final.xml,
Surefire/Failsafe. Sin SQL 1205, HY008, TransactionTimedOutException ni avisos Hikari
de starvation/validación encontrados en este log; prelogin durante arranque y avisos
Mockito presentes. Un único SQL Server por vez, contenedor/base destruidos al cierre,
sin procesos Maven/Failsafe. V1–V8 intactas; HEAD original y cambios pendientes
conservados, sin commit/push, git diff --check correcto. No se ejecutó suite histórica.

## Archivos y pendientes

Creados: ClienteDeudorResponse, PaginaDeudoresResponse, DeudoresConsultaService/Impl,
DeudoresConsultaTest y este informe. Modificados: ClienteRepository, ClienteController,
LionsunSystemV1Application y LionsunSystemV1ApplicationIT. Sin traslados/eliminaciones.
V1–V8 y escrituras financieras intactas. No créditos, reportes avanzados ni frontend.
Las observaciones previas de contención, Hikari y timeouts permanecen abiertas,
sin causa atribuida ni cambios de parámetros para ocultarlas.

## Integración definitiva autorizada — verificación no favorable

Base real de esta sesión: auditoria-lionsun, HEAD
9813de74215927e4f51ce39439b2f8a5d7225f8c (WIP previamente autorizado y publicado).
El HEAD 381343a del mensaje era anterior a ese guardado; se preservó el WIP sin
reset ni pérdida de contenido. La autorización de commit/push era condicional:
NO se ejecutaron porque falta una verificación esencial.

DeudoresConsultaServiceImpl ahora inicia explícitamente una TransactionDefinition
readOnly SNAPSHOT (4096) mediante el PlatformTransactionManager existente, antes del
SQL agregado. Rechaza cualquier transacción exterior; no cambia el aislamiento de
otras rutas. Consulta, integridad global y construcción de página están dentro de
esa transacción; commit/rollback y limpieza de conexión mediante Spring/JPA.
La CTE, DTOs, Basic, autorización por servicio y reglas financieras están intactos.
Los fallos transitorios de acceso/inicio y SQL 3951/3952/1205 se traducen localmente
a 503 con mensaje seguro, sin Idempotency-Key. No se modificó ManejadorErroresCliente
ni handlers financieros. Integridad inválida sigue produciendo 500. No hay fallback.

La prueba de falta de configuración recibió SQL 3952 y verificó HTTP 503, ausencia
de información SQL/Idempotency-Key en respuesta y READ_COMMITTED en las tres
conexiones reutilizadas. Solo después habilitó SNAPSHOT, con verificación del nombre
real de base efímera lionsun_f1_9b0228b0c90f4e489e79a734b90a27f2 y RCSI=0.
No ALTER en bases persistentes ni cambios V1–V8; habilitación operativa explícita
de ALLOW_SNAPSHOT_ISOLATION sigue siendo obligatoria por entorno aprobado.

Una ejecución inicial se interrumpió sin contabilizarla como integración aprobada:
ya había compilado una expectativa SERIALIZABLE antigua mientras se adaptaban las
pruebas a SNAPSHOT. Se comprobó cierre de procesos/contenedor antes de la siguiente.
La antigua expectativa lector-bloquea-escritor se sustituyó por rechazo de transacción
exterior; el caso escritor-primero ahora exige que GET termine 200 con deuda anterior
100 antes de liberar el cobro, seguido de POST 201 y lectura coherente. La nueva
prueba HTTP lector-primero conserva cobertura explícita de pago/corrección/reversión.
No se debilitaron assertions para aceptar saldos inválidos o conflictos financieros.

Ejecución final dirigida: Java 21 explícito, Maven Wrapper offline, SQL Server 2022
CU20 efímero, V1–V8 y JPA validate. 3 unitarias aprobadas (DeudoresConsultaTest).
Integración: 8 métodos, 7 aprobados, 1 fallo, 0 errores/omitidos. BUILD FAILURE,
Maven 7 min 55 s; clase IT 405.157 s.

| Método | Resultado | Segundos |
|---|---|---:|
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | Aprobado | 5.665 |
| deudoresSnapshotObligatorio | Aprobado | 6.445 |
| deudoresContratoYCalculos | Aprobado | 79.748 |
| deudoresIntegridadFueraDePagina | Aprobado | 32.084 |
| deudoresConcurrenciaYAislamiento | Aprobado | 3.173 |
| deudoresEscritorAntesDeLectura | Aprobado | 46.678 |
| snapshotIntegridadYRestauracionTrasError | Aprobado | 49.064 |
| deudoresSnapshotHttpConcurrente | Falló | 47.017 |

El fallo fue assertTrue(leido.await(10,SECONDS)): el GET asíncrono no notificó
«consulta ejecutada» dentro del límite de la prueba. No se capturó su estado/respuesta
en ese instante ni la iteración exacta; no demuestra regresión monetaria, deadlock ni
causa de infraestructura. No se modifican timeouts ni se repite para buscar verde.
Quedan SIN COMPLETAR el conjunto HTTP lector-primero con todos sus escritores y la
inyección posterior de fallo de lectura/503. Es necesario diagnosticar la señal,
el resultado del future y las esperas antes de certificar el cierre.

Pool: aprobaron comprobaciones de las tres conexiones después de éxito HTTP,
configuración ausente, integridad global inválida y rechazo de transacción exterior.
La prueba reutilizada del gestor confirmó además rollbackOnly, excepción deliberada
y error de integridad con SNAPSHOT, retornando READ_COMMITTED tanto en JDBC como
en sys.dm_exec_sessions. No se certifica todavía el fallo de lectura inducido en el
endpoint, porque el test falló antes de llegar a ese tramo.

No se encontró SQL 1205, HY008, TransactionTimedOutException ni avisos Hikari de
starvation/validación en el log final. Una captura de main mostró espera JDBC al
consultar sys.dm_exec_sessions durante verificarPoolEvaluacion; SQL Server ~76.94%
CPU y 1.052 GiB/3 GiB. Son observaciones, no una causa demostrada. El intento posterior
de consultar esperas SQL encontró el contenedor ya cerrado; no hay captura SQL válida.
Las observaciones históricas de contención/Hikari/timeouts permanecen abiertas.

Evidencias ignoradas: target/deudores-final.log (interrumpida),
deudores-definitivo.log, deudores-definitivo.xml y Surefire/Failsafe.
Archivos modificados desde WIP: DeudoresConsultaServiceImpl, DeudoresConsultaTest,
LionsunSystemV1ApplicationIT y este informe. Sin nuevos archivos productivos,
dependencias, migraciones ni cambios en pagos/correcciones/reversiones.
Se detiene la implementación conforme a la condición del responsable; sin commit/push.

## Revisión posterior de la señal — verificación dirigida aprobada

HEAD conservado: 9813de74215927e4f51ce39439b2f8a5d7225f8c, auditoria-lionsun.
Autorización limitada a diagnosticar la prueba, sin commit/push. En esta sesión se
modificaron únicamente LionsunSystemV1ApplicationIT y este informe; los otros cambios
pendientes se preservaron sin alterar la estrategia ni el código de producción.

Punto investigado: deudoresSnapshotHttpConcurrente. La señal leido.countDown ocurre
después de inv.proceed (consulta nativa ejecutada) y de verificar el nivel SQL real
con sys.dm_exec_sessions. Antes hay autenticación HTTP, controlador, autorización de
servicio, comienzo de SNAPSHOT y ejecución del agregado. Las evidencias originales
solo mostraban await(10) vencido: no registraban etapa ni respuesta del GET. Por ello
NO se puede demostrar en qué tramo se agotó ni atribuirlo a Hikari/memoria/SQL Server.

Cambios mínimos de prueba: marcador de etapas http-pendiente → consulta-iniciada →
consulta-ejecutada/verificando-aislamiento → aislamiento-verificado; si falta señal,
guardar iteración, etapa, HTTP terminado/pendiente y respuesta segura en target.
El fixture aislado comprueba la opción SNAPSHOT y la habilita únicamente en su base
efímera, usando la misma verificación de nombre/catálogo/contenedor ya autorizada.
No se cambia el límite de 10 segundos, ni el de liberación/escritores, ni assertions
financieras. No se eliminó la consulta de verificación ni se adelantó la señal.

Primero se ejecutó solo el método fallido con bootstrap indispensable y las tres
unitarias dirigidas: BUILD SUCCESS, 2 métodos IT aprobados, cero fallos/errores/omitidos.
Maven 2 min 04 s; clase IT 95.82 s. Bootstrap 3.458 s; prueba concurrente 24.032 s.
La señal llegó en las tres iteraciones; por construcción alcanzó consulta y nivel 5
antes del pago/corrección/reversión reales. Incluyó el tramo antes pendiente de
excepción de lectura inducida: GET 503, rollback, tres conexiones READ_COMMITTED
en JDBC y servidor, y siguiente consulta HTTP 200.

Después, conforme a la autorización, se ejecutó el conjunto dirigido: BUILD SUCCESS,
3 unitarias y 8 métodos IT aprobados, cero fallos/errores/omitidos. Maven 2 min 44 s;
clase IT 135.4 s. No contar las repeticiones de bootstrap/concurrente como casos nuevos.

| Método | Segundos |
|---|---:|
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | 3.735 |
| deudoresSnapshotObligatorio | 3.583 |
| deudoresContratoYCalculos | 31.673 |
| deudoresIntegridadFueraDePagina | 7.947 |
| deudoresConcurrenciaYAislamiento | 0.055 |
| deudoresEscritorAntesDeLectura | 6.271 |
| snapshotIntegridadYRestauracionTrasError | 4.483 |
| deudoresSnapshotHttpConcurrente | 19.204 |

Se confirmó contrato/seguridad, saldos y compensaciones sin duplicación, integridad
global fuera de página, error seguro sin SNAPSHOT, rechazo de transacción exterior,
lectura consistente contra pago/corrección/reversión y ausencia del ciclo específico
en escritor-primero. El pool volvió a READ_COMMITTED en las tres conexiones tras
éxito, rollback explícito, excepción, error de integridad y fallo de lectura inducido.
No se encontró SQL 1205, HY008, TransactionTimedOutException o avisos Hikari de
starvation/validación en el log del conjunto. Advertencias de prelogin/Mockito no
se atribuyen al timeout original. No se demuestra ausencia universal de deadlocks.

La causa original permanece incierta: estas aprobaciones no prueban una corrección
causal de una regresión funcional ni permiten cerrar las observaciones históricas.
Se conserva instrumentación para identificar la etapa si reaparece. No más cambios
de concurrencia ni aumentos de timeout. Dependencia operativa de habilitación SNAPSHOT
por entorno, costo de versionado/tempdb y falta de benchmark siguen documentados.

Evidencias ignoradas: target/deudores-senal-diagnostico.log,
deudores-senal-aislada.xml, deudores-cierre-verificacion.log y
deudores-cierre-verificacion.xml, Surefire/Failsafe. deudores-senal.txt solo se genera
si vence la señal; no se generó en estas ejecuciones. SQL Server efímero propio,
V1–V8 y JPA validate, un contenedor por vez; sin bases persistentes ni suite histórica.
Recursos cerrados, git diff --check correcto, cuatro archivos pendientes conservados,
sin commit/push ni staging. Se detiene para revisión.
