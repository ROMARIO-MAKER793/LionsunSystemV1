# F6-C — Reporte administrativo de cobranzas

Base: auditoria-lionsun, ee64f740f5ce8cadb3f4560d9d571b163cb40999; árbol inicial limpio.
Estado: IMPLEMENTADO Y VERIFICADO mediante las pruebas dirigidas registradas.
Revisión final aprobada; commit y push autorizados por el responsable.
El SHA y la coincidencia local/remoto se informan en la entrega de publicación.

## Contratos

GET /api/admin/reportes/cobranzas y GET /api/admin/reportes/cobranzas/agrupaciones.
Comunes: desde/hasta LocalDate ISO obligatorias e inclusivas, desde<=hasta;
clienteId, metodoPago, cobradorId opcionales con AND; page=0, size=20 (1..100).
IDs positivos; inexistentes 200 vacío; inválidos 400. Se admiten períodos futuros
y vacíos, sin límite artificial de antigüedad. Métodos exactos EFECTIVO, YAPE,
PLIN, TRANSFERENCIA_BCP. Clientes/cobradores inactivos incluidos.
Agrupaciones exige agruparPor=METODO o COBRADOR.

ReporteCobranzasResponse: periodo, filtros, totales, movimientos, consultadoEnUTC,
zonaNegocio=America/Lima. Totales: bruto, reversiones, neto, cantidadIngresos,
cantidadReversiones. Página: contenido, page, size, totalElementos, totalPaginas,
hasNext. totalElementos cuenta eventos, no cobranzas/pagos distintos.
ReporteCobranzasAgrupacionesResponse sustituye movimientos por grupos y añade
agruparPor. Grupo: metodoPago o cobrador{id,nombre} (el otro null), totales.
Sin entidades JPA, claves de idempotencia, huellas, hashes o recibos en la respuesta.

## Fórmulas y eventos

Bruto=SUM(Pago.monto por fechaPago del período), incluso originales revertidos.
Reversiones=SUM(Pago.monto original por ReversionPago.fechaEfectiva del período).
Neto=bruto-reversiones, admite negativos. PEN, BigDecimal escala2 exacta.
Crédito, aplicaciones, C4, compensaciones y anulaciones no crean ingresos.
Reversión registrada no prueba devolución de banco ni salida de caja física.

INGRESO_PAGO: identidad tipo+Pago.id, fechaPago, importeNeto positivo y operación
creadora. REVERSION_PAGO: tipo+ReversionPago.id, fechaEfectiva, importeNeto negativo
y operación que revierte. Ambos conservan pagoId, codigoPago, cobranzaId,
fechaPagoOriginal, método/cliente/cobrador originales, referenciaExterna opcional,
montoOriginal positivo, estadoPagoActual VIGENTE/REVERTIDO, actor{id,nombre},
operacionId y registradoEn UTC propios. Nombres actuales, sin reconstrucción histórica.
El estado actual nunca elimina ni cambia el signo del ingreso original.
El cobrador procede de Cobranza.vendedor, no del administrador que revierte.

Eventos ordenados por fechaEfectiva DESC, registradoEn DESC, operacionId DESC,
tipo ASC, referenciaId DESC. Agrupaciones por código de método ASC o cobrador ID
ASC. Grupos con actividad aunque neto cero; no grupos vacíos. Totales/conteos
independientes de página; fuera de rango devuelve página vacía con totales completos.

## SQL, integridad y consistencia

Módulo operaciones: controller, interfaz Service, ServiceImpl, repository JDBC
de proyecciones con el DataSource transaccional existente. UNION ALL de ingresos
y reversiones; joins solo hacia relaciones únicas. Sin aplicaciones/compensaciones
en consultas monetarias, sin N+1, sin cargar todos los eventos para paginar.
No se impone cardinalidad un pago por cobranza: se respeta V6 y sus posiciones.
Unicidad de reversión por pago garantizada por V8. No cambios SQL/migraciones.

Valida participantes incluso fuera de página: monto positivo, método válido,
relaciones obligatorias, operación REGISTRAR_COBRANZA/REVERTIR_PAGO y actores
existentes. Precisión exacta persistida en decimal(19,2), agregados BigDecimal sin
redondeo. No comprueba el rol ACTUAL del actor histórico. C2 ya rechaza fechaPago
posterior a fecha efectiva de reversión: se conserva esa relación, sin límites
nuevos de antigüedad ni comparación con instante técnico del ingreso.
La validación de un ingreso incluye su reversión existente, aunque posterior.
Error participante invalida respuesta; no se oculta con max(0). Sin recalcular
deuda, aplicaciones netas o crédito como requisito de este reporte.

Cada respuesta usa una transacción readOnly SNAPSHOT4096, patrón local F6-B.
Rechaza transacción exterior; sin fallback, NOLOCK, puertas financieras ni cambios
de aislamiento global/Hikari/timeouts. Totales incluyen validación y conteos de
eventos; detalle requiere dos sentencias. Agrupaciones: totales, conteo y página.
Requiere ALLOW_SNAPSHOT_ISOLATION en entorno aprobado. Distintas solicitudes/páginas
pueden observar cambios; consultadoEn informativo, no snapshot reutilizable.

## Seguridad y errores

ADMINISTRADOR en GET exactos y @PreAuthorize del servicio. Basic/usuarios activos,
CSRF de escrituras y denyAll conservados. GET sin CSRF ni Idempotency-Key.
200 vacío; 400 parámetros; 401 anónimo/inactivo/credenciales; 403 vendedor;
500 integridad genérico; 503 indisponibilidad transitoria/SNAPSHOT no disponible.

## Verificación

ReporteCobranzasTest: 6 aprobadas, 0 fallos/errores/omitidas; Maven53.092s,
clase2.348s. Evidencia target/f6c-unitarias.log y XML Surefire.

ReporteCobranzasIT: primera ejecución, 6 métodos, 5 aprobados, 0 fallos de assertion,
1 error y 0 omitidos; Maven3min44s, clase172.2s. BUILD FAILURE.
Error exacto: EmptyResultDataAccessException: Incorrect result size: expected 1,
actual 0, helper filas(), línea153, llamado desde formulasCreditoC4ReversionYF6A.
Una tabla vacía no devolvió fila con FOR JSON PATH. El error ocurrió antes de
consultar el reporte en ese método: no demuestra regresión de las fórmulas.

Corregido únicamente el helper: captura JSON como expresión escalar con COALESCE
a '[]', para tablas vacías y resultados grandes. No se debilitaron assertions.
En esa entrega no se repitió automáticamente la ejecución fallida. La ejecución
individual posterior fue autorizada expresamente y aprobó, como se registra abajo.

Aprobaron: atribución/filtros/inactivos/grupos; paginación/desempates; seguridad
HTTP y servicio; integridad participante/temporalidad C2; SNAPSHOT frente a commit
intermedio y restauración de aislamiento.

Verificación pendiente cerrada: ReporteCobranzasIT#formulasCreditoC4ReversionYF6A
APROBÓ en ejecución individual autorizada: 1 prueba, 0 fallos/errores/omitidas,
BUILD SUCCESS. Método10.841s; clase118.6s con arranque/cierre; Maven2min29s.
Sin unitarias, otros métodos, suites históricas ni reintentos.
El helper corregido permite tablas vacías mediante expresión JSON escalar y
COALESCE; no captura errores SQL ni altera assertions. Orden por ID y comparación
exacta antes/después. Sin modificaciones de código en esta sesión.

Conciliación F6-A/F6-C y constantes independientes del fixture:

| Período | Bruto | Reversiones | Neto | Eventos |
|---|---:|---:|---:|---:|
| Octubre 2025 | 280.12 | 0.00 | 280.12 | 4 |
| Noviembre 2025 | 30.03 | 180.04 | -150.01 | 3 |

Fixtures contienen excedentes, aplicación C4 y dos pagos bajo una misma cobranza.
C4 no agrega ingresos; reversión posterior conserva bruto histórico. Las filas de
pago, cobranza, reversion_pago, aplicacion_pago, compensacion_aplicacion, venta,
ajuste, operacion e historial_cambio permanecieron iguales antes/después de los GET.

Resultado global: 6 unitarias y 6 integraciones distintas aprobadas en sus
ejecuciones dirigidas; no hubo ejecución conjunta posterior de los seis métodos.
No quedan pruebas esenciales de F6-C pendientes.
Evidencias: target/f6c-integracion.log y target/f6c-integracion-inicial.xml
(primer intento conservado); target/f6c-verificacion-pendiente.log y XML Failsafe
del método individual aprobado. La única modificación de esta sesión es este informe.
SQL Server/pool/contexto cerrados al terminar; V1–V10 migradas y JPA validate.

Java21 explícito y Maven Wrapper offline. SQL Server efímero del fixture protegido
por ContainerOnlyDriver/IsolatedSqlServer, base aleatoria, sin destinos persistentes.
Fixtures SQL dirigidos, sin ciclos históricos: varios pagos en una cobranza,
dinero disponible y C4, reversión posterior/neto negativo, atribución original,
inactivos, filtros, grupos neto cero, paginación, roles HTTP/servicio,
integridad temporal y fuera de página, GET sin escrituras y SNAPSHOT frente a
commit intermedio. Constantes independientes y contraste F6-A sin filtros.
No se certifican nuevamente los comandos C1–C5 mediante estos fixtures de lectura.

## Riesgos y Git

Persisten antecedentes JDBC/HY008 sin causa completa demostrada, latencias,
benchmark pendiente y concurrencia no exhaustiva. No se certifica SLA/carga real.
No se crean índices sin evidencia ni se modifican V1–V10, F6-A/F6-B o C1–C5.
Sin Angular, exportaciones, rankings, caja física, conciliación bancaria o utilidad.
Archivos nuevos: controller, dos DTOs, repository, Service/ServiceImpl, dos tests
y este informe. Modificados: arranque (@Import exactos) y seguridad (dos GET exactos).
Sin traslados/eliminaciones ni dependencias nuevas. Publicación autorizada solo
de estos once archivos; se excluyen target, logs, XML y scripts generados.
Revisión final sin bloqueantes: contratos, fórmulas, atribución, agrupaciones,
filtros, paginación, SNAPSHOT, seguridad y helper coherentes con el alcance.
Sin diagnósticos opt-in obligatorios; fixtures sin dependencia del orden de métodos.
No se repitieron Maven ni Docker durante la revisión final.
git diff --check aprobado. Avisos Mockito de agente dinámico y prelogin de arranque;
sin cambios de timeouts/pool ni atribuirles el error determinista del helper.
