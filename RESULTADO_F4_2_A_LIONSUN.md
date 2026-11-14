# F4.2-A — Distribución automática FIFO

Base: auditoria-lionsun, HEAD 7f679b3bb9e71de3aea739ff4a8cfc20f7991fd4.
Inicio con árbol limpio. Sin commit/push ni inicio de F4.2-B.

## Contrato compatible

POST /api/cobranzas conserva HTTP Basic, CSRF, Idempotency-Key y 201.
VENDEDOR/ADMINISTRADOR; actor y responsable autenticados. Cliente activo o inactivo.
modoDistribucion ausente/null o GUIA: requiere guiaId, conserva request válido,
recibo versionContrato=1 y bytes de huella canónica de F4.1. GUIA explícito es
un alias del comportamiento anterior. Los recibos anteriores no se reescriben.

FIFO explícito requiere omitir guiaId (o null); FIFO con guiaId devuelve 400.
No existe entrada de importes por guía ni se consume una distribución del cliente web.
El backend decide todos los destinos e importes.

```json
{
  "clienteId": 1,
  "monto": 250.00,
  "metodoPago": "EFECTIVO",
  "fechaPago": "2026-11-14",
  "modoDistribucion": "FIFO",
  "referencia": null,
  "observaciones": "Cobro distribuido"
}
```

Ejemplo ilustrativo: tres guías de 100, en orden FIFO 12,13,11:

```json
{
  "versionContrato": 2,
  "operacionId": 25,
  "cobranzaId": 3,
  "pagoId": 3,
  "codigoPago": "PAGO-25-1",
  "monto": 250.00,
  "metodoPago": "EFECTIVO",
  "fechaPago": "2026-11-14",
  "fechaAplicacion": "2026-11-14",
  "aplicaciones": [
    {"aplicacionId": 3, "guiaId": 12, "importeAplicado": 100.00, "saldoPendiente": 0.00},
    {"aplicacionId": 4, "guiaId": 13, "importeAplicado": 100.00, "saldoPendiente": 0.00},
    {"aplicacionId": 5, "guiaId": 11, "importeAplicado": 50.00, "saldoPendiente": 50.00}
  ]
}
```

Se conservan validaciones de monto positivo decimal(19,2), centavos exactos,
fechas no futuras Lima, métodos y textos de F4.1. Sin guía pendiente o deuda
insuficiente: 409 sin crear efectos ni reservar definitivamente la clave.
La última guía puede quedar parcialmente pendiente; sumatoria de aplicaciones=pago.
No se descartan excedentes: se rechaza la operación completa.

## Concurrencia, cálculos e idempotencia

EjecutorOperacion mantiene su frontera y algoritmo: reserva, efectos, historial
y recibo juntos; rollback de todos los efectos y de las versiones ante cualquier fallo.
No hay transacción exterior ni REQUIRES_NEW. Se usa REGISTRAR_COBRANZA existente.
La huella FIFO incluye discriminador FIFO y entradas normalizadas, no destinos,
versiones/saldos calculados ni fecha de aplicación generada. Replay devuelve el
recibo original sin redistribuir, aunque haya nuevas cobranzas o deuda diferente.
Misma clave/actor/tipo con otro contenido o modo da 409; no se deduplican claves
nuevas por referencia bancaria. Un único ingreso por solicitud, posición 1 y
código backend PAGO-<operacionId>-1; cada aplicación lleva secuencia FIFO estable.

Orden de locks: cliente, IDs de todas sus guías ascendente, lectura de saldos,
ordenación de distribución por fechaEntrega ascendente e ID ascendente, incremento
forzado de versiones de afectadas por ID ascendente, y solo después inserción de hijos.
No confiar en ORDER BY de un SELECT masivo para afirmar orden físico de locks:
se toman locks explícitos por ID. Se mantienen también guías liquidadas bloqueadas
hasta terminar, para estabilizar el conjunto y las fechas que F3 puede corregir.
Ambos modos de cobranza toman primero la puerta X de cliente descrita en la corrección puntual posterior. El alta de guía conserva su lock original de cliente.
Dos FIFO del mismo cliente se serializan y el segundo consulta saldos confirmados actualizados.
Las correcciones F3 bloquean su guía; FIFO termina de bloquear todo antes de sumar
u ordenar, por lo que una corrección previa de fecha sí cambia el orden observado.
Corrección posterior al pago queda bloqueada por antecedentes históricos reales,
conservando existsByVentaId para ambos roles y el control de versión.
No hay cambios de aislamiento global, timeouts, permisos o algoritmos del ejecutor.

GuiaService.bloquearParaCobro exige transacción existente (MANDATORY) y el llamador
mantiene el lock de cliente. Devuelve DTOs con importe original, vigente y saldo.
Consulta movimientos y aplicaciones en lotes de hasta 500 guías para no superar
el límite de parámetros SQL Server. Los locks individuales requieren una consulta
por guía; las sumas y el mapeo no ejecutan una consulta de movimientos/aplicaciones
por cada guía. No hay joins entre colecciones que multipliquen importes.
GET por ID, número y listado mantienen sus contratos, bloqueos de lectura y
cálculos existentes; las aplicaciones nuevas participan automáticamente en el saldo.
No se almacena un saldo paralelo. Solo cambian versiones de guías afectadas.

## Esquema y alcance

Sin migraciones: V7 no tiene UQ pago/venta, permite varias aplicaciones de un pago
y UQ(operacion_id,secuencia) admite secuencias 1..N. V6 mantiene una cobranza por
operación y un ítem de pago en este caso de uso. V1–V7 intactas.
Se reutilizan entidades y repositories de cobranzas y auditoría de F4.1.
No se modifica Ajuste ni se crea crédito, devolución, reversión o reporte.

## Verificación inicial previa a la corrección puntual

Java 21.0.8 explícito (JBR), Maven Wrapper offline, ejecuciones secuenciales.
Unitarias dirigidas: GuiaConsultaTest 4, GuiaListadoTest 4, SaldoCobranzaTest 2:
10 aprobadas, cero fallos/errores/omisiones. Primer Maven: 26.397 s; se repiten
en las ejecuciones de integración sin contarlas como casos nuevos.

Integración final: BUILD SUCCESS, 5 métodos aprobados, cero fallos/errores/omisiones.
Maven 3 min 28 s; clase JUnit 175.6 s, incluye arranque/cierre:

| Método | Segundos |
|---|---:|
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | 3.774 |
| cobranzaSimpleAtomica (compatibilidad F4.1) | 51.059 |
| fifoDistribuyeYRevierteAtomicamente | 46.320 |
| fifoConcurrencia | 24.390 |
| fifoContraCorreccionFecha | 8.765 |

SQL Server 2022 CU20 efímero, base nueva aleatoria autorizada por ContainerOnlyDriver;
Flyway V1–V7 y Hibernate validate. No bases persistentes ni SQL Server simultáneos.
La prueba crea guías con orden de ID distinto del orden de entrega, empata dos
fechas y comprueba distribución 100+100+50, versiones, suma exacta por pago,
GET por ID/número/listado y bloqueo posterior por antecedente. Liquida con otro
pago, omite guías liquidadas, reproduce el recibo anterior sin redistribuir y
rechaza cambio de huella, FIFO con guiaId, exceso, cliente vacío y sin deuda.
Cliente inactivo incluido. La regresión F4.1 mantiene validaciones, permisos,
CSRF, idempotencia y respuesta anterior.
Se inyectan fallos en la segunda aplicación, historial y actualización de recibo:
se verifican filas de todas las tablas, versiones y vistas sin cambios tras rollback;
la clave fallida puede reutilizarse. CHECK temporales siempre retirados en finally.

Carreras reales con dos sesiones observadas bloqueadas: FIFO 150 vs 150 con deuda
200 produce 201/409; FIFO 30 vs 20 sobre remanente 50 produce dos 201 aplicados
solo a la guía todavía pendiente. FIFO vs reducción monetaria admite únicamente
uno de los efectos incompatibles. FIFO vs cambio de fecha verifica que, si la
corrección confirma primero, el cobro selecciona la otra guía ahora más antigua;
si confirma primero el pago, la corrección se rechaza. No se debilitan assertions
para aceptar sobreaplicaciones ni se aumentan timeouts.

### Intento inicial y observaciones

Primera integración: 4 métodos, 3 aprobados y 1 error, sin fallos de assertions;
Maven 4 min 12 s. Error SQLTimeoutException al consultar DMV desde el diagnóstico
del helper customer (límite diagnóstico 3 s), mientras se creaba el último cliente
vacío en fifoDistribuyeYRevierteAtomicamente. Las comprobaciones anteriores de
distribución/rollback ya habían terminado, pero no se contabiliza el caso como
aprobado. No demuestra un fallo financiero ni determina la causa de la demora HTTP.
Las carreras monetarias y F4.1 aprobaron en ese intento.

Se repitió el conjunto por ese error, la reutilización común de crearPago y la
nueva cobertura de corrección de fecha; todo el código de producción final fue
el ejecutado en los cinco casos aprobados. No hubo cambios de timeouts/aislamiento.
El helper de diagnóstico se actualizó para registrar SQLException del monitor
sin sustituir el resultado HTTP ni sus assertions. Esta última actualización del
helper se compiló después de la integración (test-compile: BUILD SUCCESS, 17.037 s);
no se repitieron integraciones por ese cambio exclusivo de observación.

Avisos prelogin en arranque, Mockito/agente dinámico y CHECK rechazados de forma
intencional. En el log integrado final no aparecen HY008, TransactionTimedOutException,
SQL 1205 o Thread starvation. Esto no resuelve ni explica los timeouts previos de F4.1.
Sin benchmarks ni suite histórica completa C8/smoke: omitidas por alcance.
Al cierre docker ps vacío y sin procesos Maven/Failsafe.
Evidencia ignorada: target/f42a-unit.log, f42a-integration.log (primer intento),
f42a-integration-final.log, f42a-compile-final.log, XML first/final y copias de
concurrencia first/final con prefijo f42a. Diagnóstico heredado: f41-sql-waits.txt.
Los XML antiguos restantes de target no se contabilizan como esta ejecución.

Estado anterior a la corrección puntual: rama auditoria-lionsun y HEAD base conservados; seis archivos modificados y
tres nuevos, sin staging, commit ni push. git diff --check correcto.

## Archivos y límites

Creados: ModoDistribucion, ReciboCobranzaFifoResponse y este informe.
Modificados: RegistrarCobranzaRequest, PagoServiceImpl, VentaRepository,
GuiaService, GuiaServiceImpl, ClienteRepository, LionsunSystemV1ApplicationIT y las unitarias GuiaConsultaTest, GuiaListadoTest, SaldoCobranzaTest y CorreccionImporteGuiaTest.
Sin traslados ni eliminaciones; ClienteRepository solo incorpora la puerta de cuenta necesaria. Sin cambios en POM,
configuración de entorno, seguridad, entidades o migraciones.
PagoServiceImpl reutiliza crearPago para ambos modos, conservando una sola
creación mantenida de la cobranza y su pago.

El coste de bloquear todas las guías del cliente crece con su historial y puede
producir contención; no se certifica rendimiento con cuentas grandes. No se impone
un límite funcional arbitrario ni se cambia el aislamiento para ocultarlo.
Sin distribución manual, métodos mixtos, excedentes, crédito, FIFO de crédito,
reversiones, compensaciones ni reportes. F4.2-B requiere autorización separada.
Los timeouts intermitentes de F4.1 permanecen como observación abierta con causa
no confirmada; los resultados de este incremento no demuestran su resolución.
## Corrección puntual autorizada — puerta de cuenta antes de guías

Riesgo identificado por revisión estática: FIFO podía retener X(A) y esperar la liberación de S(B)
del listado, mientras este retenía S(B) y esperaba X(A). El orden de presentación
descendente no implica ni garantiza un orden físico compatible de locks SQL.
UPDLOCK sobre cliente tampoco excluye lectores S. No se reprodujo ese deadlock
original ni se lo identifica como causa de los timeouts anteriores.

Se introduce una puerta en la fila existente del cliente, sin tabla/entidad/servicio
nuevo. Los pagos directo y FIFO usan SELECT con XLOCK,HOLDLOCK,ROWLOCK antes de
bloquear guías. No se fuerza la versión del cliente ni se actualiza su estado.
Los tres GET y ambas correcciones adquieren PESSIMISTIC_READ (S retenido) del
cliente antes de adquirir locks de guía. Lectores concurrentes siguen siendo
compatibles entre sí. Un pago espera antes de retener guías si hay lectores o
correcciones; si el pago posee la puerta X, estos esperan antes de retener guías.
Así el listado no puede intercalarse con la conversión a X de varias guías FIFO.
Los GET mantienen PESSIMISTIC_READ en Venta hasta terminar movimientos/aplicaciones.
Las correcciones mantienen lock de Venta, versión, propiedad y existsByVentaId.
El alta de guía conserva su protocolo anterior: no opera varias guías existentes.

Para GET por ID/número y correcciones se descubre cliente mediante proyección
escalar sin @Lock ni materialización de Venta. Bajo READ_COMMITTED esa consulta
termina y libera sus S de lectura antes de solicitar la puerta. No entrega deuda
ni versión. Tras tomar la puerta se bloquea la guía y se revalida el cliente;
si no coincide se rechaza con 409, sin continuar con una cuenta equivocada.
El listado conoce cliente desde la ruta y toma S directamente. Se mantienen el
orden de presentación, paginación, DTO, huellas y reglas de negocio. No se cambia
el aislamiento global ni se debilitan lecturas; se amplía la retención de locks
sobre la fila cliente durante esas transacciones. FIFO conserva orden de locks
por ID y todas las conversiones exclusivas antes de insertar hijos.

Una llamada interna que acceda a repositories directamente debe respetar la
puerta si participa de este protocolo; no se garantiza seguridad para escritores
SQL externos o futuros casos de uso que omitan esa coordinación. Las futuras
reasignaciones de cliente deberán bloquear cuentas implicadas antes de las guías.
Se mantiene como coste la contención por cliente y el bloqueo de su historial
completo para FIFO. No se promete ausencia universal de deadlocks en SQL Server.

### Verificación de la corrección puntual

Java 21.0.8 explícito, Maven Wrapper offline, procesos secuenciales.
Unitarias: 13 aprobadas, cero fallos/errores/omisiones: CorreccionImporteGuiaTest 3,
GuiaConsultaTest 4, GuiaListadoTest 4 y SaldoCobranzaTest 2; Maven 36.678 s.
Las fixtures se adaptan al descubrimiento de cliente y a la puerta; se mantienen
assertions de saldo, versión, datos corruptos, inexistencia y antecedentes históricos.

Integración de la corrección: BUILD SUCCESS, 7 métodos aprobados, cero
fallos/errores/omisiones. Maven 12 min 32 s; clase JUnit 732.6 s. Las mismas 13
unitarias también aprobaron dentro de verify, sin contarlas como casos nuevos.

| Método | Segundos |
|---|---:|
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | 4.463 |
| cobranzaSimpleAtomica | 62.212 |
| fifoDistribuyeYRevierteAtomicamente | 50.597 |
| fifoConcurrencia | 28.041 |
| fifoContraCorreccionFecha | 11.222 |
| puertaCuentaEvitaCicloParcial | 492.342 |
| pagoDirectoYFifoCompartenPuerta | 21.818 |

SQL Server 2022 CU20, base nueva efímera, ContainerOnlyDriver, V1–V7 y validate;
ninguna conexión persistente. Un solo contenedor SQL Server a la vez.
La prueba determinista repite para ID, número y página:
1. Una transacción lectora toma S del cliente y retiene S sobre B antes de leer A.
2. Arranca un FIFO independiente y verifica en DMV que espera contra el SPID lector.
3. El lector completa A/listado con saldo 100 y versión 0, sin esperar al escritor.
4. Al terminar la transacción lectora confirma el pago; los GET muestran A=0/B=50.
5. En la intercalación inversa, una transacción SQL del contenedor mantiene X del
   cliente y solo A exclusivo, simulando la fase parcial del escritor antes de hijos.
   Se lanza cada GET; se observa bloqueo contra su SPID y se consigue X(B) desde
   el escritor sin espera circular. Tras rollback, cada GET devuelve versión y
   saldo confirmados, no la versión temporal escrita.
La fase inversa controla manualmente locks reales sobre las mismas filas; no se
presenta como un callback pausado dentro de PagoService. La fase lectora usa los
servicios reales, y el pago FIFO real atraviesa su transacción completa.
Las carreras entre pagos verifican FIFO/FIFO y directo/FIFO con solo un 201 ante
importe conjunto excesivo. Los escenarios monetarios/de fecha y rollback de la
segunda aplicación, historial y recibo conservan las assertions previas.
No se amplían timeouts, no se omiten assertions ni se cambia orden de presentación.

Observaciones: la primera solicitud de integración se interrumpió en la herramienta
sin log ni procesos/contenedores iniciados; se comprobó su ausencia antes de
reintentar. No se contabiliza como ejecución de pruebas ni fallo funcional.
Durante la ejecución aprobada hubo una demora larga; clock.sleep solicitó 20 s y
reportó 417.756 s, y Hikari registró Thread starvation or clock leap, delta 7m19s.
Se conservan ambos hechos sin atribuir una causa (memoria, suspensión, reloj o
bloqueo SQL). El stack capturado mostraba al test ya en la carrera directo/FIFO;
la consulta externa de DMV llegó después del cierre del contenedor y no obtuvo
una captura causal de esa demora. No aparecen HY008, TransactionTimedOutException
ni SQL 1205 en el log integrado; todos los casos finalizaron aprobados.
Este aviso no demuestra la causa de los timeouts previos ni los declara resueltos.
También se conservan avisos prelogin y CHECK negativos esperados.

Evidencia ignorada en target: f42a-lock-unit.log, f42a-lock-integration.log,
f42a-lock-integration-final.xml, f42a-lock-concurrency-final.txt y f42a-lock-threads.txt.
No se ejecutó C8 ni suites completas; solo los métodos enumerados y unitarias dirigidas.
Al cierre docker ps vacío y sin procesos Maven/Failsafe.
Estado final: auditoria-lionsun, HEAD 7f679b3bb9e71de3aea739ff4a8cfc20f7991fd4,
once archivos modificados y tres nuevos respecto de HEAD; sin staging/commit/push.
V1–V7, ejecutor, huella técnica, configuración global y entidades sin cambios.
No se descartó trabajo anterior. git diff --check correcto. Se solicita revisión
antes de autorizar commit; no se inicia F4.2-B.