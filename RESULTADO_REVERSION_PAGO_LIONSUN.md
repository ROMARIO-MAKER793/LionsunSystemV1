# Reversión administrativa completa de pagos

Base: auditoria-lionsun, HEAD 55e43e43a28cc46dd8fcf09d3c7c84c11239de7f; árbol inicial limpio.
Sin commit ni push. No se inicia otra fase.

## Contrato HTTP

POST /api/admin/pagos/{pagoId}/reversion, Basic, CSRF e Idempotency-Key obligatorios.
ADMINISTRADOR en HTTP y servicio. JSON exclusivo: `{"motivo":"Error de registro"}`.
Se rechazan campos adicionales, tipos incorrectos, motivo vacío y motivo normalizado
de más de 1000 caracteres. Actor activo obtenido de autenticación. No se reciben
importe, aplicaciones o fecha. Fecha efectiva derivada del instante de operación
en America/Lima; instante técnico UTC. Sin retroactividad en este incremento.

201 en creación y replay. 400 entrada/clave inválida; 401 autenticación; 403 rol/CSRF;
404 pago inexistente; 409 otra reversión o contenido distinto para la misma clave;
500 inconsistencia/fallo interno sin SQL en respuesta.
Recibo versión 1: operacionId, reversionId, pagoId, montoRevertido, fechaEfectiva,
registradoEn y aplicaciones con aplicacionId, compensacionId, guiaId,
montoCompensado y saldoPendiente final de la guía.

## Modelo compensatorio y V8

ReversionPago y CompensacionAplicacion inmutables (@Immutable, updatable=false),
sin cascadas. V8 crea las dos tablas aprobadas, FK, UNIQUE de pago/operación de
reversión y de operación/aplicación, monto positivo e índice por aplicación.
Amplía exclusivamente ck_operacion_tipo con REVERTIR_PAGO. El CHECK existente
exige motivo para ese tipo. No cambia V1–V7 ni tablas financieras originales.

Conserva Cobranza/Pago/AplicacionPago. Cada original se compensa exactamente por
su monto; se valida suma de aplicaciones igual al pago y ausencia de compensaciones
previas para un pago aún vigente. No se soportan liberaciones previas de fases futuras.
Directo, FIFO y MANUAL usan sus destinos originales, sin redistribución.
Historial vinculado al pago guarda guías/saldos anteriores y recibo posterior;
operación aporta actor, motivo e instante. No hay crédito, devolución o nuevo ingreso.

## Consultas y compatibilidad

SUM de compensaciones agrupado primero por aplicación; luego resta al original y
agregación por guía. Detecta cualquier aplicación sobrecompensada, aunque otras
aplicaciones pudieran ocultarla en el total. Guías admiten aplicado neto cero y
rechazan negativos; estado de cuenta y validación de cobros reutilizan esos netos.
No se filtran simplemente pagos revertidos ni se multiplican originales por hijos.
Antecedentes conservan existsByVentaId sobre aplicaciones originales.

Historial conserva campos originales y añade pago.estado VIGENTE/REVERTIDO y
pago.reversion (id, operación, actor, nombre actual, motivo, fecha e instante).
Una consulta adicional por lote de pagos mantiene cantidad constante de consultas:
cinco para página no vacía y seis para detalle, excluyendo autenticación.

ultimoPago ahora significa último pago VIGENTE, orden fechaPago DESC, pagoId DESC;
null si ninguno permanece vigente. Pago registrado históricamente incluye también
los revertidos, que siguen visibles en historial con monto y aplicaciones originales.
Recibos almacenados, códigos originales y huellas de cobro no se reescriben.
Replay del cobro original conserva su resultado histórico aunque ya esté revertido.

## Transacción y concurrencia

EjecutorOperacion sin cambios: reserva, efectos, versiones, auditoría y recibo
atómicos. Sin transacción exterior ni REQUIRES_NEW. Huella de reversión con pagoId
y motivo normalizado; fechas/saldos generados quedan fuera. Error revierte la clave.

Descubrimiento escalar de cliente; puerta X de cliente; revalidación de pago;
guías por ID ascendente y validación de aplicaciones; incremento exclusivo de
versiones antes de insertar hijos; compensación completa y verificación de saldos
finales mediante el cálculo común antes del commit. UNIQUE(pago_id) protege contra
doble reversión adicionalmente al protocolo. Otra clave sobre pago revertido da 409.
Lecturas usan la puerta S existente; nuevos cobros la X, con orden cliente→guías.
Sin cambios de aislamiento, timeouts ni algoritmo de idempotencia.

## Verificación

Java 21.0.8 explícito (JBR) y Maven Wrapper offline. Unitarias dirigidas:
HistorialCobranzaTest (3), EstadoCuentaTest (3), GuiaConsultaTest (4),
GuiaListadoTest (4), SaldoCobranzaTest (2): 16 aprobadas, sin fallos/errores/omisiones,
39.178 s total. El primer intento dentro del sandbox no pudo iniciar el Wrapper;
se repitió con permisos de entorno, sin cambios de dependencias.

Primera integración: BUILD SUCCESS, las mismas 16 unitarias y 7 métodos IT,
0 fallos/errores/omisiones; Maven 8 min 24 s, clase IT 461.6 s.
SQL Server 2022 CU20 Testcontainers, base aleatoria protegida por ContainerOnlyDriver,
Flyway V1–V8 y JPA validate. Sin bases persistentes ni contenedores SQL simultáneos.

| Método | Segundos |
|---|---:|
| flywayMigratesV1AndV2AndHibernateValidatesOnlyActiveSlice | 1.045 |
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | 5.406 |
| historialCobranzasContratoYLotes | 27.843 |
| estadoCuentaTotalesYUltimoPago | 83.636 |
| reversionCompletaContratosYSaldos | 73.754 |
| reversionRollbackYRestricciones | 29.433 |
| reversionConcurrencia | 41.201 |

Verifica modos Directo/FIFO/MANUAL, compensaciones exactas, otros pagos originales
preservados, saldos reabiertos, nuevo cobro, antecedentes, motivo/campos extra,
rol/CSRF, replay normalizado, conflicto/doble reversión, historial y ultimoPago.
Fallos inducidos en segunda compensación, historial y recibo revierten efectos,
operación y versiones; clave reutilizable. UNIQUE de reversión y CHECK de monto
probados en SQL Server. Carreras con sesiones independientes y esperas SQL
observadas: dos reversiones y reversión contra nuevo cobro, resultados seriales válidos.

Segunda integración complementaria: BUILD SUCCESS, mismas 16 unitarias y dos
métodos IT aprobados sin fallos/errores/omisiones. Maven 3 min 19 s; clase IT
141.2 s. Bootstrap 7.002 s; reversionReplayConcurrenteYLectores 27.633 s.
Comprueba permiso administrativo también al invocar directamente el Service,
usuario HTTP inactivo, lectura de cuenta que retiene S y bloquea una reversión
HTTP real (espera observada en SQL), lectura repetida idéntica y saldo posterior.
Dos solicitudes con igual clave solapadas producen 201/201, mismo recibo y una
reversión; la colisión UNIQUE de operación es esperada y se resuelve por replay.
Comprueba FK y UNIQUE de compensaciones y sobrecompensación inducida: GET de guía
y estado de cuenta devuelven 500, sin truncar negativos. Datos inducidos limpiados
en finally dentro del contenedor de pruebas.
En total: 16 unitarias distintas y 8 métodos IT distintos (bootstrap se repite),
incluidos cuatro métodos nuevos de reversión. No sumar las repeticiones como casos nuevos.

Avisos prelogin antes de disponibilidad del contenedor y Mockito sobre agente dinámico.
Errores CHECK intencionales en rollback. Se observó lentitud: una captura mostró
main esperando respuesta JDBC, SQL Server ~106.73% CPU, ~1.15 GiB/3 GiB y host
~797352 KiB libres; estos datos no demuestran causalidad. Un segundo intento de
captura encontró el proceso ya terminado normalmente. No se modificaron timeouts.
No se encontraron Thread starvation, Failed to validate connection,
TransactionTimedOutException, HY008 ni SQL 1205 en los dos logs integrados de esta
entrega. No se declaran resueltas observaciones históricas.

Evidencias ignoradas en target: reversion-unit.log, reversion-integration.log,
reversion-integration-first.xml, reversion-readers.log, reversion-readers-final.xml
y Surefire/Failsafe. Comandos: Maven Wrapper con -o -B -ntp, selección -Dtest de
las cinco clases unitarias enumeradas; integración añade -Pintegration y
-Dit.test=LionsunSystemV1ApplicationIT# con los métodos de cada conjunto, objetivo
verify. Solo unitarias usa objetivo test.
Omitidas: suite histórica completa, smoke y benchmarks.
Al cierre docker ps vacío y sin procesos Maven/Failsafe. git diff --check correcto.

## Archivos y Git

Creados: V8, ReversionPago, CompensacionAplicacion y sus repositories,
RevertirPagoRequest, ReciboReversionPagoResponse, ReversionPagoService/Impl,
ReversionPagoController y este informe.
Modificados: composición de aplicación/persistencia, seguridad HTTP,
AplicacionPagoRepository, PagoRepository, GuiaServiceImpl, PagoConsultaResponse,
CobranzaConsultaServiceImpl, HistorialCobranzaTest y LionsunSystemV1ApplicationIT.
Sin traslados ni eliminaciones. EjecutorOperacion, ComandoCanonico, originales
financieros, V1–V7 y POM intactos. Cambios pendientes de revisión, sin staging,
commit ni push en auditoria-lionsun.

## Riesgos y límites

Contención por cliente, timeouts intermitentes y avisos Hikari siguen abiertos;
no se atribuye causa ni se modifican parámetros para ocultarlos. Las consultas
retienen locks y el trabajo crece con las aplicaciones. No certifica carga productiva.
La integridad de sumas entre filas depende del servicio/protocolo transaccional;
las restricciones SQL no sustituyen esas validaciones. Sin permisos DML de
despliegue preparados aquí, @Immutable no equivale a impedir SQL externo.
No incluye parcialidad, solicitudes, reversión de guías, crédito, devolución,
deudores, frontend ni reportes. Pruebas exclusivamente sobre SQL Server efímero.
