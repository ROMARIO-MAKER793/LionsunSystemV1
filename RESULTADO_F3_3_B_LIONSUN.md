# F3.3-B — Corrección monetaria de guías sin pagos

Rama auditoria-lionsun; base 37f5a101a0f0415919a34beb36b7d9bfd1eb2b96.
Inicio con árbol limpio. Sin commit/push ni activación de F4.

## Comportamiento

PATCH /api/guias/{id}/importe recibe version, motivo y nuevoImporte, con
Idempotency-Key, HTTP Basic y CSRF. VENDEDOR solo corrige sus guías;
ADMINISTRADOR cualquiera. Se reutiliza BarreraFaseSinPagos sin modificaciones.
Nuevo importe estrictamente positivo, decimal(19,2), centavos exactos sin
redondeo. Sin cambio efectivo: 400. No se modifica cantidadDocenas.

Importe vigente = INICIAL + CORRECCION_CARGO - CORRECCION_ABONO.
Se exige exactamente un INICIAL, tipos conocidos, montos positivos dentro de
rango y centavos exactos; el resultado debe ser positivo y estar dentro de rango.
Una inconsistencia devuelve 500 sin detalles internos; no se completa con cero.
Cada corrección inserta un movimiento por la diferencia absoluta; su tipo
determina el signo. INICIAL no se sobrescribe. Fecha efectiva: fecha del Clock
del servidor en America/Lima. El ajuste referencia cliente, guía y operación;
la operación conserva actor, motivo e instante técnico.

Ejemplo: INICIAL 100.00; nuevoImporte 130.00 inserta cargo 30.00;
nuevoImporte posterior 90.00 inserta abono 40.00. Original 100.00,
vigente/pendiente 90.00, sin modificar docenas ni crear crédito monetario.

## Transacción, versión y lecturas

EjecutorOperacion conserva su frontera transaccional: reserva, barrera,
lockById, permiso, comparación de versión, incremento de versión, ajuste,
historial y recibo.
No hay transacción exterior, REQUIRES_NEW ni cambios de algoritmo canónico.
El importe normalizado a dos decimales participa en la huella junto con ID,
versión y motivo normalizado. Replay devuelve el recibo original, sin recalcular.

EntityManager.lock usa PESSIMISTIC_FORCE_INCREMENT sobre la
Venta ya bloqueada, porque insertar Ajuste no ensucia por sí mismo Venta.
El incremento se hace antes de insertar Ajuste y antes del snapshot posterior;
se revierte con todos los efectos si falla auditoría o recibo. Este orden obtiene
el lock exclusivo de Venta antes de insertar hijos: un lector que retiene lock
compartido puede terminar de leer movimientos sin esperar un hijo sin confirmar
cuyo escritor espera a su vez esa Venta. No se cambian los timeouts.

Las consultas por ID, número y página usan PESSIMISTIC_READ dentro de sus
transacciones readOnly existentes. Los locks se mantienen hasta su finalización;
los escritores de F3 bloquean la misma Venta antes de cambiar campos o deuda.
Así se evita mezclar la versión leída con movimientos de otra corrección.
No se modifica el aislamiento global ni se requiere activar snapshot isolation.
El listado consulta todos los movimientos de los IDs de la página en un lote,
sin paginar colecciones ni hacer una consulta de movimientos por guía.
No se promete una instantánea entre peticiones de páginas distintas.

GuiaResponse conserva importeInicial y saldoInicial como datos originales y
añade importeVigente y saldoPendiente. Sin pagos, saldoPendiente=importeVigente.
Se actualizan ambos GET individuales, listado y respuesta/auditoría del PATCH
básico. Los recibos nuevos incluyen estos campos; los históricos se reproducen
sin reescritura, por lo que pueden no contenerlos.

## Migración y archivos

Única migración nueva: V5__habilitar_correccion_importe_guia.sql.
Amplía ck_ajuste_tipo con CORRECCION_CARGO/CORRECCION_ABONO y
ck_operacion_tipo con CORREGIR_IMPORTE_GUIA. Conserva todos los tipos anteriores,
CHECK de motivo, monto positivo, FK, índices y unicidades. V1–V4 intactas.
No se crean tablas, columnas, índices ni entidades.

Creados: CorregirImporteGuiaRequest, V5, CorreccionImporteGuiaTest y este informe.
Modificados: ConfiguracionSeguridad (solo la nueva ruta), GuiaController,
GuiaService, GuiaServiceImpl, TipoAjuste, AjusteRepository, VentaRepository,
GuiaMapper, GuiaResponse, GuiaConsultaTest, GuiaListadoTest y
LionsunSystemV1ApplicationIT. Sin traslados ni eliminaciones.

## Verificación

Java 21 explícito (jdk-21.0.12), Maven Wrapper, ejecuciones secuenciales.

Unitarias finales: 18 aprobadas, 0 fallos, 0 errores y 0 omitidas;
BUILD SUCCESS, Maven 40.424 s. Distribución: CorreccionImporteGuiaTest 3,
GuiaConsultaTest 4, GuiaListadoTest 4, CorreccionGuiaContratoTest 2,
BarreraFaseSinPagosTest 3 y ManejadorErroresGuiaTest 2.
Comprueban fórmula, rechazo de movimientos corruptos, entradas monetarias
inválidas, cardinalidad del inicial, consulta por lote y contratos previos.

Integración final: 4 métodos aprobados, 0 fallos/errores/omisiones,
BUILD SUCCESS, Maven 3 min 36 s; JUnit de clase 176.8 s:

| Método | Segundos |
|---|---:|
| flywayMigratesV1AndV2AndHibernateValidatesOnlyActiveSlice | 1.222 |
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | 4.166 |
| correccionMonetariaGuias | 74.954 |
| lecturasGuiasRetienenBloqueoHastaLeerMovimientos | 8.819 |

SQL Server 2022 CU20 en Testcontainers, base nueva aleatoria y guard
ContainerOnlyDriver. Flyway aplica V1–V5 y Hibernate valida exactamente los seis
tipos y repositories actuales. No se accede a bases persistentes.
La compilación completa de producción y pruebas usa release 21.

El caso monetario comprueba aumento 100→130, reducción 130→90, original/docenas,
fecha Lima, actor/motivo/snapshots, permisos, CSRF, entradas inválidas, 404,
replay normalizado y posterior a otros cambios, conflicto de clave y versión,
GET por ID/número/listado, respuesta del PATCH básico, rollback de auditoría y
recibo (incluye versión, ajuste y reserva), reutilización de clave fallida y
barrera incompatible para ambos roles. La carrera monetaria contra PATCH básico
observa twoDistinctSessionsBlocked=true y respuestas [200,409].

Se comprueba que los tres GET esperan ante una escritura sin confirmar y, tras
rollback, devuelven el estado confirmado de la guía solicitada. Otro caso abre
una transacción readOnly, lee por cada uno de los tres métodos del repository,
inicia un PATCH monetario independiente y verifica mediante DMV que este espera
al SPID lector. Lee los movimientos mientras el escritor espera; solo al terminar
la lectura confirma el escritor con nueva versión. Esto verifica la retención del
lock entre consultas bajo READ_COMMITTED, no solo el bloqueo durante un SELECT.
Las alteraciones SQL de escenarios negativos solo afectan la base efímera:
CHECK y tabla sintética se retiran en finally; escrituras de corrupción se revierten.

### Intentos anteriores conservados

- El primer arranque del wrapper en sandbox falló antes de ejecutar Maven.
- Primera ejecución unitaria: 15 casos, 0 fallos y 2 errores por stubbing anidado
  de Mockito en GuiaConsultaTest, Maven 1 min. Se corrigió la preparación de
  mocks; no se debilitaron assertions. Después aprobaron las 18 unitarias finales.
- Integración 1: 3 casos, 2 aprobados y 1 error del helper CSRF al autenticar un
  usuario inactivo, Maven 3 min 29 s. Corregido preparando el token con usuario
  activo y enviando después autenticación inactiva.
- Integración 2: 3 casos, 2 aprobados y 1 fallo real: el recibo devolvía versión 0
  tras intentar forzarla mediante una consulta del repository. Maven 2 min 44 s.
  Se sustituyó esa consulta por EntityManager.lock explícito.
- Integración 3: 4 casos, 2 aprobados, 1 fallo de selección de la guía en el
  listado y 1 error SQL 1205 en la prueba de retención de locks; Maven 3 min 44 s.
  Se corrigió la prueba para localizar el ID solicitado dentro del listado.
  El deadlock motivó adelantar el incremento forzado a la inserción del ajuste,
  eliminando la espera circular lector de movimientos/escritor de Venta.
- Integración 4: los cuatro casos aprobados descritos arriba, incluyendo ambos
  sentidos de la concurrencia lectura/escritura. No se aumentaron timeouts ni
  cambiaron assertions para ocultar los fallos.

Estos intentos no se suman como casos nuevos al balance final. No se ejecutaron
la suite completa C8, smoke ni suites completas anteriores de F3.

Evidencia ignorada en target: f33b-unit.log, f33b-unit-final.log y
f33b-unit-final-reports; f33b-integration.log (intento 1),
f33b-integration-final.log (intento 2), f33b-integration-third.log (intento 3),
f33b-integration-fourth.log (ejecución aprobada), copias first/second/third/final
de reportes de integración con prefijo f33b-integration y f2-concurrency-report.txt.
Solo se contabilizan los conjuntos/clases seleccionados; otros XML anteriores
que puedan permanecer en target no son evidencia de esta ejecución.

Hubo avisos prelogin durante preparación de contenedores; el arranque terminó.
En la integración final no se encontraron HY008, QueryTimeoutException,
Thread starvation, Failed to validate connection ni SQL 1205. Esto no determina
la causa de avisos históricos de Hikari/JDBC. Se conservan las incidencias previas.
Un solo SQL Server a la vez; al cierre docker ps no muestra contenedores y no
quedan procesos Maven/Failsafe. Cierre normal de Testcontainers, sin tocar recursos
ajenos. No se realizaron benchmarks de rendimiento.

## Git y revisión final

Rama auditoria-lionsun; HEAD base conservado. Doce archivos modificados y cuatro
nuevos, sin staging, commit ni push. git diff --check correcto.
Sin cambios en AGENTS.md, arquitectura, POM, application.properties, V1–V4,
EjecutorOperacion/ComandoCanonico, BarreraFaseSinPagos o cobranzas.
Sin traslados ni eliminaciones. Incremento preparado para revisión del responsable;
no se comienza F4.

## Límites para F4

La barrera verifica composición y metadatos de esta fase; no consulta antecedentes
financieros externos ni certifica una historia eliminada de otra base.
F4 deberá sustituirla por consultas reales de antecedentes y protocolo concurrente,
incluyendo pagos/aplicaciones revertidos o compensados. No se debe debilitar
la barrera ampliando listas o añadiendo un flag para evitarla.
No se activan Pago/AplicacionPago ni se implementan compensaciones, anulaciones,
reversiones, precios promedio o saldos persistidos duplicados.
Al habilitar pagos, saldoPendiente deberá descontar aplicaciones netas y dejará
de ser simplemente importeVigente. Esa evolución no se anticipa en F3.3-B.
