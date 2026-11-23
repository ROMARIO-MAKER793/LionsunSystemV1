# F6-D — Deudores y antigüedad

Base: auditoria-lionsun, 65d6b12a1271447aac66f885b302d15cfc97c7c0; árbol inicial limpio.
Fecha: 2026-11-23. Estado: IMPLEMENTADO Y VERIFICADO mediante pruebas dirigidas.
Revisión final aprobada; commit y push autorizados por el responsable.
El SHA y la coincidencia local/remoto se informan en la entrega de publicación.

## Contratos

GET /api/admin/reportes/deudores: clienteId opcional positivo, orden ANTIGUEDAD
(predeterminado) o DEUDA; page=0, size=20, size1..100, page>=0.
Solo clientes con deuda positiva, activos e inactivos. Filtro positivo inexistente:
200 vacío. Totales completos del conjunto filtrado, independientes de página.
ANTIGUEDAD: entrega pendiente más antigua ASC, deuda DESC, clienteId ASC.
DEUDA: deuda DESC, clienteId ASC.

GET /api/admin/reportes/deudores/{clienteId}/guias: page=0,size=20 (1..100).
Guías con saldo>0 por fechaEntrega ASC,id ASC. Cliente inexistente404; existente
sin deuda200 con resumen cero y guías vacías, conservando crédito si existe.
ID/página/tamaño/orden inválidos400. Página fuera de rango200 con totales completos.

ReporteDeudoresResponse: fechaConsulta, consultadoEn, zonaNegocio, filtros{clienteId},
orden, totales, clientes paginados. Totales: cantidadClientesDeudores,
deudaPendienteTotal, cantidadGuiasPendientes, creditoDisponibleClientesDeudores,
tramos. Crédito agregado solo de deudores incluidos: no es el crédito global F6-A.
ClienteDeudor: clienteId,nombre,activo,deudaPendienteTotal,cantidadGuiasPendientes,
creditoDisponible,fechaEntregaPendienteMasAntigua,diasAntiguedadMaxima,tramos,
ultimoPagoReal. Sin pendientes: fecha más antigua y días máximos null.
ReporteGuiasPendientesResponse: fechaConsulta,consultadoEn,zonaNegocio,
resumenCliente y guias paginadas. Guía: id,numeroGuia String,fechaEntrega,
cantidadDocenas,importeVigente,aplicadoNeto,saldoPendiente,diasAntiguedad,tramo.
Página explícita: contenido,page,size,totalElementos,totalPaginas,hasNext.
No entidades JPA, claves/recibos/hashes ni secretos en DTOs.

## Fórmulas y fechas

Saldo VIGENTE confirmado en SNAPSHOT; sin fechaCorte ni reconstrucción histórica.
Una sola lectura de Clock.instant por respuesta proporciona consultadoEn UTC y
fechaConsulta en America/Lima, incluso al cruzar medianoche.
Antigüedad=días calendario entre entrega ACTUAL y fechaConsulta. Corrección de
entrega modifica días/tramo. Corrección monetaria, pagos y C4 no reinician edad.
Entrega pendiente futura: integridad500, no se oculta ni se trunca a cero.

Obligación=INICIAL+CARGO-ABONO-ANULACION. Aplicado neto por aplicación=original-
SUM(compensaciones). Saldo=obligación-SUM(aplicados netos). Deuda=SUM(saldos).
Disponible pago vigente=monto-aplicado neto; pago revertido exige aplicado0 y
disponible0. Crédito=SUM(disponibles). No se resta crédito de deuda ni se aplica
automáticamente. C4 no genera nuevo ingreso. PEN/BigDecimal, escala2 sin redondeo.

Tramos exactos: DIAS_0_30 (0..30), DIAS_31_60 (31..60), DIAS_61_90 (61..90),
MAS_90 (>=91). Cada tramo: tramo,importePendiente,cantidadGuiasPendientes.
Se suman saldos pendientes, no importes originales. Servicio verifica cuatro
tramos completos/ordenados y conciliación de importes y cantidades en resumen
y clientes devueltos. Guías anuladas/saldadas no figuran como pendientes.

Último pago real: fecha máxima de Pago.fechaPago por cliente original de cobranza,
incluyendo originales hoy revertidos; cantidadPagosEnFecha y
cantidadRevertidosEnFecha agregadas en esa fecha. Sin pagos:null.
C4/compensaciones no participan. No se elige un importe arbitrario entre pagos
con igual fecha. Nombres actuales; no se altera último pago vigente de EstadoCuenta.

## SQL, integridad y seguridad

Módulo operaciones, controller -> Service -> ServiceImpl -> repository JDBC.
Un único bloque SQL para listado, totales y detalle F6-D; preagregaciones de F6-A
conservadas como base de lectura, sin invocar sus reportes ni modificar fuentes.
Ajustes por guía; compensaciones por aplicación; netos por guía/pago; obligaciones,
saldos; crédito por pago/cliente; última fecha/pagos en ella; tramos por cliente.
No hay joins multiplicativos de colecciones crudas, llamadas por cliente a C1/
EstadoCuenta ni carga de todos los clientes/guías en Java. Paginación en SQL.
Validación, totales, conteos y página comparten SNAPSHOT4096 readOnly local.
Se rechaza transacción exterior, sin fallback, locks explícitos, cambios globales,
Hikari/timeouts, dependencias o migraciones nuevas.

Integridad de todas las cuentas del filtro, antes de excluir no deudores y fuera
de página. Sin filtro: ámbito global. INICIAL único, tipos/montos/cliente coherentes;
compensaciones positivas/no excesivas; netos no negativos y no cruces vigentes;
obligaciones/saldos válidos; anuladas con cierre ANULAR_GUIA y obligación/aplicado0;
fuentes no sobreaplicadas y revertidas neutralizadas; crédito no negativo y
entrega pendiente no futura. Neto inválido entre clientes invalida la lectura
si cualquiera de los dos pertenece al ámbito. No copia el oráculo C5 a producción.

Solo ADMINISTRADOR en ambas rutas GET y servicio. Basic/usuarios activos, CSRF
de escrituras y denegación por defecto preservados. GET sin token CSRF.
401 autenticación ausente/inválida/inactiva; 403 vendedor; 500 integridad genérico;
503 indisponibilidad/SNAPSHOT ausente. Los endpoints previos de ambos roles intactos.
ALLOW_SNAPSHOT_ISOLATION sigue siendo requisito operativo por entorno aprobado.

## Verificación

ReporteDeudoresTest: 6 aprobadas, 0 fallos/errores/omitidas. Maven1min11s,
clase1.903s; BUILD SUCCESS. Evidencia target/f6d-unitarias.log y XML Surefire.
ReporteDeudoresIT: 6 aprobadas, 0 fallos/errores/omitidas; BUILD SUCCESS.
Maven7min21s; clase409.6s. Una ejecución por grupo, sin reintentos.
Evidencias target/f6d-integracion.log y XML Failsafe de ReporteDeudoresIT.
Pool/contexto cerrados y contenedor efímero detenido por el fixture.
Comando unitario: mvnw.cmd -o -B -ntp test -Dtest=ReporteDeudoresTest.
Comando integrado: mvnw.cmd -o -B -ntp -Pintegration test-compile
failsafe:integration-test failsafe:verify -Dit.test=ReporteDeudoresIT.
Sin repetir unitarias durante integración ni ejecutar suites históricas.
Java21 explícito, Maven Wrapper offline. Un SQL Server efímero con V1–V10/JPA
validate y ContainerOnlyDriver, sin conexiones persistentes.
Fixtures SQL dirigidos de lectura, no repetición de suites C1–C5: siete límites,
pago parcial/completo, corrección monetaria/entrega, anulación, reversión, crédito
separado, C4, último pago revertido/misma fecha, inactivo, filtros/páginas/órdenes,
roles HTTP/servicio, integridad fuera de página/no deudores, SNAPSHOT con commit
intermedio y GET sin escrituras. Constantes independientes más contraste con
deudores/estado-cuenta/C1/F6-A en poblaciones apropiadas.

Valores conciliados: deuda225.07, 3 clientes deudores, 9 guías pendientes.
Crédito de deudores25.00 frente a crédito global F6-A145.00: la diferencia incluye
los clientes sin deuda con crédito20.00 y100.00. Cliente parcial: obligación105.00,
aplicado neto50.00 (40.00 inicial y10.00 C4), deuda55.00 y crédito20.00.
Cliente de límites: deuda70.07 repartida20.02/20.02/20.02/10.01, 7 guías;
edad máxima91. Cliente con reversión: deuda100.00, crédito5.00; última fecha
2026-11-22 con dos pagos originales y uno revertido. El detalle excluye guías
anuladas y totalmente pagadas; conserva el crédito de esos clientes.
Comparación exacta de filas antes/después de GET y de instantánea frente a
commit intermedio aprobadas; aislamiento restaurado a READ_COMMITTED.

Incidencias: avisos prelogin durante arranque y Mockito de agente dinámico.
Arranque Spring225.478s; aviso Hikari "Thread starvation or clock leap detected"
con delta2m57s. No se demuestra su causa ni se atribuye a memoria/CPU/SQL.
Las pruebas terminaron aprobadas sin cambios de parámetros ni diagnósticos extra.

## Archivos, límites y riesgos

Nuevos: ReporteDeudoresController, ReporteDeudoresResponse,
ReporteGuiasPendientesResponse, ReporteDeudoresService/Impl,
ReporteDeudoresRepository, ReporteDeudoresTest, ReporteDeudoresIT y este informe.
Modificados: LionsunSystemV1Application (imports explícitos), ConfiguracionSeguridad
(dos GET administrativos). Sin traslados ni eliminaciones.
F6-A/B/C, C1–C5, modelos, dependencias y V1–V10 intactos.
git diff --check aprobado. Sin verificaciones esenciales pendientes.
Revisión final de los once archivos y evidencias conservadas sin bloqueantes;
no se repitieron Maven ni Docker. Publicación limitada a estos archivos, sin
secretos, target, logs, XML ni diagnósticos temporales. Contratos anteriores intactos.

Cada solicitud tiene su propia instantánea: páginas distintas pueden desplazarse
por cambios confirmados entre solicitudes. ConsultadoEn no permite reabrir un
snapshot. El trabajo SQL puede crecer con movimientos aunque la página sea pequeña;
no se midió rendimiento ni se optimizaron índices sin evidencia.
Persisten JDBC/HY008 histórico sin causa completa demostrada, latencias,
arranque lento observado, aviso Hikari de starvation/salto de reloj sin causa
demostrada, benchmark pendiente y concurrencia no exhaustiva. Sin SLA ni garantía de ausencia
universal de deadlocks. No se implementa Angular, F6-E, intereses o scoring.
