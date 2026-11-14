# F4.2-B — Distribución manual de pagos

Base: auditoria-lionsun, HEAD 16c91a4616a12c6aa4dc7d45a2b6660d9a425630.
Se confirmó árbol limpio antes de empezar. Sin commit/push ni otro incremento.
La instrucción de este incremento prevalece sobre las previsiones generales de
crédito/excedentes del plan: aquí se rechazan, no se implementan.

## Contrato HTTP

POST /api/cobranzas conserva Basic, CSRF, Idempotency-Key y HTTP 201.
Se agrega MANUAL al enum de modoDistribucion y aplicaciones al DTO existente:

```json
{
  "clienteId": 1,
  "monto": 800.00,
  "metodoPago": "TRANSFERENCIA_BCP",
  "fechaPago": "2026-11-14",
  "referencia": "Referencia bancaria opcional",
  "observaciones": "Aplicar a guías seleccionadas",
  "modoDistribucion": "MANUAL",
  "aplicaciones": [
    {"guiaId": 101, "monto": 300.00},
    {"guiaId": 103, "monto": 500.00}
  ]
}
```

MANUAL requiere guiaId de cabecera ausente/null y lista no vacía, sin entradas
nulas ni IDs duplicados. Cada entrada contiene ID positivo e importe positivo,
representable exactamente en centavos decimal(19,2). La suma debe coincidir con
monto; no se redondea ni se reasigna un importe inválido a otra guía.
aplicaciones es exclusivo de MANUAL: en directo/FIFO debe omitirse o ser null;
una lista proporcionada fuera de MANUAL se rechaza en vez de ignorar selecciones.
No se recibe actor ni responsable del pago desde el request. Cliente inactivo
puede pagar deuda; rol y usuario autenticado activo se validan como antes.
Métodos EFECTIVO/YAPE/PLIN/TRANSFERENCIA_BCP y reglas de fechas de F4.1 intactos:
fechaPago no futura en Lima, fechaAplicacion generada por Clock y timestamp UTC
mediante Operacion. No se cambia el movimiento INICIAL ni ningún Ajuste.

Respuesta MANUAL, ejemplo ilustrativo con saldos previos 500 y 700:

```json
{
  "versionContrato": 3,
  "operacionId": 25,
  "cobranzaId": 3,
  "pagoId": 3,
  "codigoPago": "PAGO-25-1",
  "monto": 800.00,
  "metodoPago": "TRANSFERENCIA_BCP",
  "fechaPago": "2026-11-14",
  "fechaAplicacion": "2026-11-14",
  "aplicaciones": [
    {"aplicacionId": 3, "guiaId": 101, "importeAplicado": 300.00, "saldoPendiente": 200.00},
    {"aplicacionId": 4, "guiaId": 103, "importeAplicado": 500.00, "saldoPendiente": 200.00}
  ]
}
```

400: lista/entrada/ID/monto/suma inválidos, duplicados, combinación ambigua de modo
y guiaId/lista o fecha futura. 401: autenticación inválida/inactiva. 403: CSRF o
rol no autorizado. 404: cliente/guía inexistente. 409: otra cuenta, saldo insuficiente,
conflicto idempotente o de concurrencia, siguiendo F4.1. 500: fallo interno sin SQL
en el cuerpo. No hay endpoint nuevo ni se exponen entidades JPA.

## Compatibilidad e idempotencia

Se conservan literalmente tipo de operación y campos/orden de las huellas
originales para directo y FIFO. Sin modo o GUIA: recibo versión 1 sin cambiar JSON.
FIFO: recibo versión 2 sin cambiar campos/orden. Para reutilizar el mismo DTO en
los dos modos distribuidos se renombra ReciboCobranzaFifoResponse a
ReciboCobranzaDistribuidaResponse; el nombre Java no se serializa en JSON.
Se conservan constructores Java de request de 7/8 argumentos; el canónico nuevo
incluye aplicaciones. No se reescriben recibos históricos almacenados.

La selección MANUAL se copia a un TreeMap por ID, se rechazan duplicados y se
normaliza cada importe a escala 2 sin redondeo. La huella incluye discriminador
MANUAL, cliente, monto total normalizado, método, fecha, textos normalizados y
lista ordenada de pares [guiaId,importeTexto]. Permutar el arreglo o cambiar la
escala decimal sin cambiar valor da la misma identidad. Cambiar una asignación
da otra huella aunque el total siga igual. No se incluye saldo/versión actuales
ni fecha de aplicación generada, para reproducir recibos después de otros pagos.
EjecutorOperacion no cambia: mismo actor/tipo/clave y huella reproduce el recibo
sin nuevas filas; distinta huella da 409. Una clave nueva representa otro cobro;
la referencia bancaria no deduplica operaciones. Código backend PAGO-<operacionId>-1.

## Bloqueos, cálculos y atomicidad

Se preserva la puerta X del cliente antes de retener locks de guía. La selección
normalizada se bloquea por ID ascendente y se revalida pertenencia; no se bloquea
ni se aplica dinero a otras guías en MANUAL. Se leen movimientos y aplicaciones
en lotes de hasta 500 IDs, sin sumas por cada guía ni joins multiplicativos.
Cada monto se compara contra saldo derivado dentro de la transacción después
de obtener todos los locks. Se rechaza la solicitud íntegra si una guía no alcanza.
El orden de locks no modifica el mapa de importes seleccionado ni impone FIFO.
Solo cambian las versiones de las guías que reciben aplicación.

FIFO conserva su selección por fechaEntrega/ID y directo conserva su guía única.
Lecturas/correcciones conservan S de cliente antes de guías y revalidación de
cliente tras descubrimiento escalar. Cualquier antecedente histórico de aplicación
sigue bloqueando correcciones de ambos roles. Aislamiento global y timeouts intactos.
Dos manuales, manual/FIFO y manual/directo se serializan en la misma puerta X.
Las correcciones que confirman primero son visibles al calcular deuda; si el
pago confirma primero, versión/antecedentes impiden la corrección incompatible.

FIFO y MANUAL reutilizan registrarDistribucion: obtiene todos los locks exclusivos
antes de insertar hijos; crea una cobranza, un pago y secuencias de aplicación 1..N,
audita el pago con snapshot del recibo y completa la operación. Todo confirma o
revierte junto, incluida versión y reserva idempotente. No hay transacción exterior
ni REQUIRES_NEW. Historial identifica pago y operación; actor/instante vienen de ésta.
Los GET por ID, número y página mantienen sus contratos, bloqueos y saldo derivado;
no se crean saldos mutables. Un recibo es evidencia del resultado original, no saldo actual.

## Modelo y archivos

Sin migraciones: V6/V7 ya permiten varias aplicaciones de un pago a distintas
guías. UQ(operacion_id,secuencia) soporta 1..N; no hay UQ pago/guía restrictiva.
V1–V7, entidades, repositories, seguridad, ejecutor y algoritmo canónico intactos.

Creados: AplicacionManualRequest, DistribucionManualTest y este informe.
Trasladado/renombrado: ReciboCobranzaFifoResponse → ReciboCobranzaDistribuidaResponse.
Modificados: ModoDistribucion, RegistrarCobranzaRequest, PagoServiceImpl,
GuiaService, GuiaServiceImpl y LionsunSystemV1ApplicationIT. Sin borrado de funcionalidad.
La extensión de GuiaService se limita a bloquear/consultar las guías seleccionadas;
comparte la implementación de consulta por lote con el caso FIFO existente.

## Verificación

Java 21.0.8 explícito (JBR), Maven Wrapper offline, ejecuciones secuenciales.
Unitarias: 14 aprobadas, cero fallos/errores/omisiones, Maven 51.009 s:
DistribucionManualTest 4, SaldoCobranzaTest 2, GuiaConsultaTest 4, GuiaListadoTest 4.
Cubren copia ordenada, equivalencia de escala/orden, duplicados, nulos, vacíos,
rango/centavos, suma y prohibición de lista manual en los otros modos, más saldos
y antecedentes. Esas mismas 14 se repitieron dentro de verify sin contarlas como nuevas.

Integración: BUILD SUCCESS, 6 métodos aprobados, cero fallos/errores/omisiones.
Maven 12 min 19 s; clase JUnit 687.9 s incluyendo arranque y cierre.

| Método | Segundos |
|---|---:|
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | 4.693 |
| cobranzaSimpleAtomica (compatibilidad directo) | 73.525 |
| fifoDistribuyeYRevierteAtomicamente (compatibilidad FIFO) | 146.610 |
| manualRespetaSeleccionEIdempotencia | 201.385 |
| manualRollbackCompleto | 80.112 |
| manualConcurrencia | 81.996 |

SQL Server 2022 CU20 en Testcontainers, base nueva aleatoria, ContainerOnlyDriver,
Flyway V1–V7 y Hibernate validate. No conexiones persistentes, un único SQL Server
por vez. No se necesitaron reintentos de suites por fallos de pruebas.

La selección manual aplica 30 a A y 50 a C, omite B con deuda y conserva su versión;
prueba que el backend no redistribuye como FIFO. Después aplica 10 a una sola guía,
reproduce el primer recibo con el arreglo invertido y escalas distintas, y verifica
que no aumentan operaciones, pagos o aplicaciones. Una asignación distinta con
el mismo total y clave da 409. Se verifica un solo pago por cobranza, suma exacta,
cliente inactivo, CSRF, GET por ID/número/listado, antecedentes y versiones.
Se rechazan suma distinta, duplicados, null, lista vacía/entrada nula, cero,
negativos, centavos/rango inválidos, guía inexistente, ajena o sin saldo suficiente.
Los comandos rechazados no dejan reservas de operación confirmadas.

Fallos inducidos exclusivamente en el contenedor: CHECK temporal que rechaza la
segunda aplicación, historial o actualización del recibo. Se comparan las cinco
tablas de efectos/operación y las vistas/versiones anteriores; todo queda igual.
Se comprueba respuesta 500 sin cuerpo SQL y reutilización posterior de la clave
fallida. Constraints temporales retiradas en finally.

Carreras con sesiones SQL independientes y bloqueo real observado mediante DMV:
manual/manual y manual/FIFO ante fondos conjuntos excesivos producen [201,409].
Manual contra reducción monetaria permite solo el pago o la corrección incompatibles,
con saldos finales no negativos. Los tres modos toman la misma puerta X del cliente;
la normalización de IDs mantiene el orden de adquisición independientemente del JSON.
No se repitió la prueba larga de intercalación de listados de F4.2-A: la puerta y
rutas de lectura/corrección no se modifican; este incremento reutiliza el protocolo.
No se debilitan assertions ni se aumentan timeouts.

### Observaciones

Hubo demoras, avisos prelogin, agente dinámico de Mockito y errores CHECK esperados
de pruebas negativas. A las 15:52:12 el log registró Hikari Failed to validate
connection (The connection is closed) y un aviso TDS de conexión cerrada al intentar
cancelar un comando. Las pruebas aun así terminaron aprobadas; esto no identifica
la causa ni autoriza ajustar maxLifetime/timeouts. No se modificaron esos valores.
El stack guardado muestra al hilo principal esperando HTTP al crear el cliente de
manualRollbackCompleto, no un bloqueo financiero demostrado.

El diagnóstico heredado y acumulado f41-sql-waits.txt contiene fallos HY008 del
monitor; no se contabilizan como fallos de assertions ni se atribuye todo el archivo
a este incremento. Una captura fechada 20:49:28 UTC de esta ejecución muestra
PAGEIOLATCH_SH, blocking_session_id=0, durante INSERT de historial de cliente.
Es solo un instante: no prueba la causa de toda la demora ni descarta otras esperas.
No hay HY008, TransactionTimedOutException o SQL 1205 en el log integrado de aplicación.
No se cierran las observaciones previas de timeouts, Hikari o contención.

Omitidas por alcance: suite completa C8, smoke, benchmarks y fases futuras.
Al cierre docker ps vacío y sin procesos Maven/Failsafe; cierre normal de recursos.
Evidencia ignorada en target: f42b-unit.log, f42b-integration.log,
f42b-integration-final.xml, f42b-concurrency-final.txt, f42b-threads.txt y
f42b-sql-waits.txt (copia del diagnóstico acumulado). XML antiguos no seleccionados
no cuentan como resultados de este incremento.

Git: auditoria-lionsun, HEAD base conservado, sin staging/commit/push.
git diff --check correcto. Las migraciones V1–V7 y los módulos de operaciones,
configuración y auditoría no tienen diferencias. Se solicita revisión, sin iniciar
otros incrementos.

## Límites y observaciones abiertas

Sin pagos mixtos, crédito, excedentes, reversiones, compensaciones ni reportes.
No se ejecutan fases siguientes. No se accede a bases persistentes.
Los timeouts intermitentes, aviso Hikari y contención por cliente documentados
en F4.1/F4.2-A siguen abiertos sin causa atribuida ni declaración de resolución.
La puerta X serializa cobros de una misma cuenta; solicitudes grandes retienen
más locks y memoria. No se certifica rendimiento con cuentas grandes ni ausencia
universal de deadlocks ante SQL externo que omita el protocolo.