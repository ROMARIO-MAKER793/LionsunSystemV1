# F6-E — Historial monetario de guías por cliente

Base: auditoria-lionsun, 3650f7a5bebdb0cd75f8c7b2f552ede1bb3aca91; árbol inicial limpio.
Estado: IMPLEMENTADO Y VERIFICADO. Sin staging/commit/push.

## Contrato REST

Única ruta nueva: GET /api/admin/clientes/{clienteId}/movimientos-guias.
clienteId obligatorio positivo; guiaId opcional positivo, page=0,size=20,
page>=0,size1..100. Sin período obligatorio. Activos/inactivos y guías vigentes,
pagadas/anuladas incluidos. Cliente inexistente404; cliente sin movimientos200;
guiaId inexistente o ajeno200 vacío. IDs/página/tamaño inválidos400.
Página fuera del final200 vacía, conservando conteo completo.

MovimientosGuiasClienteResponse: clienteId, filtros{guiaId}, movimientos,
consultadoEn (Instant UTC informativo), zonaNegocio=America/Lima.
movimientos: contenido,page,size,totalElementos,totalPaginas,hasNext.
Cada fila: ajusteId,tipo,guiaId,numeroGuia,monto,variacionObligacion,fechaEfectiva,
operacionId,tipoOperacion,secuencia,actor{id,nombre},registradoEn,motivo.
numeroGuia se extrae como String, preservando ceros. Nombre actual del usuario;
no se promete snapshot histórico del nombre ni se usa el usuario de la consulta.
Tipos exactos de TipoAjuste: INICIAL,CORRECCION_CARGO,CORRECCION_ABONO,ANULACION.

## Signos y trazabilidad

Todos los montos originales positivos en PEN, BigDecimal escala2 sin redondeo.
INICIAL/CORRECCION_CARGO: variacionObligacion=+monto.
CORRECCION_ABONO/ANULACION: variacionObligacion=-monto.
Es variación de obligación, no ingreso/egreso de dinero ni delta de crédito.
No se recalculan deuda, crédito, aplicaciones o saldos históricos anteriores/posteriores.

Identidad=PK Ajuste.id; secuencia/tipo/fecha efectiva/monto de Ajuste.
Guía y número físico de Venta. Operacion referenciada por Ajuste.operacion_id
aporta tipo, actor_id, registrado_en UTC y motivo. Usuario aporta nombre actual.
Motivo puede ser null en INICIAL y se devuelve tal como está persistido.
Correcciones/anulación exigen motivo real no vacío conforme a invariantes vigentes.
No se usa HistorialCambio ni se interpretan recibos/JSON para inferir motivos.
No se exponen entidades JPA, claves de idempotencia, huellas, hashes o recibos.

## Consulta, filtros e integridad

SQL selecciona guías del cliente y filtro opcional de guía; cada Ajuste se une
solo con relaciones de clave única Venta/Operacion/Usuario. No hay N+1 ni joins
a colecciones de auditoría. Una fila por ajuste; no se carga el historial en Java.
Orden: registradoEn DESC,operacionId DESC,secuencia DESC,ajusteId DESC.
fechaEfectiva es informativa y no se modifica si cambia la entrega actual.
SQL pagina con OFFSET/FETCH y devuelve conteo independiente de página.

Existencia, validación/conteo y página en una transacción SNAPSHOT4096 readOnly,
patrón de reportes existentes. Rechaza transacción exterior, sin fallback ni
locks financieros. Spring restaura aislamiento al cerrar commit/rollback.
Requiere ALLOW_SNAPSHOT_ISOLATION habilitado en entorno aprobado. No modifica
configuración global, Hikari, timeouts ni transacciones de escrituras existentes.

Valida todas las guías/ajustes del filtro, incluso fuera de página: identidad,
monto positivo, cliente coincidente, secuencia/fecha presentes, tipo conocido,
operación/actor presentes. INICIAL exige REGISTRAR_GUIA y operación de alta de
la guía; cargo/abono CORREGIR_IMPORTE_GUIA; anulación ANULAR_GUIA.
INICIAL único por guía; cierre de anulación único y referencia consistente con
Venta.operacion_anulacion_id. Unicidad PK y (operacion_id,secuencia) según V3,
unicidad de cierre según V10. Precisión exacta de columna decimal(19,2) y servicio.
No se comprueba rol/activo ACTUAL del actor histórico ni se compara INICIAL con
fechaEntrega actual corregida. La validación del cierre aquí es identidad/referencia
del evento; no una repetición de C5 o conciliación de pagos de la guía.

Guía de otro cliente no participa ni revela datos. Sin guiaId, ámbito=guías del
cliente; con guiaId, solo esa guía si pertenece al cliente. Inconsistencia500
genérico; indisponibilidad transitoria/SNAPSHOT no disponible503 seguro.

## Seguridad e integración Angular

ADMINISTRADOR en ruta GET exacta y @PreAuthorize del servicio. Basic, usuarios
activos, CSRF de escrituras y denyAll conservados; GET no requiere token ni
Idempotency-Key. Vendedor403; anónimo/inactivo401 conforme seguridad vigente.
No se amplían permisos de rutas previas ni el escaneo general de componentes.

Angular puede sumar esta pestaña a los GET existentes de situación actual,
guías, dinero recibido, aplicaciones y crédito fuente; no hay endpoint gigante
ni nuevo estado de cuenta. Los movimientos C1 no son deltas sumables de crédito.
Este endpoint no incluye pagos, C4, compensaciones, reversiones ni cambios básicos
de fecha/docenas/observaciones. No crea un historial financiero global.

## Verificación

MovimientosGuiasClienteTest: 9 casos aprobados (incluidos los cuatro signos),
0 fallos, errores u omisiones. Maven: 1 min 05 s; clase: 2.547 s; BUILD SUCCESS.
Evidencia target/f6e-unitarias.log y XML Surefire.
MovimientosGuiasClienteIT: 5 métodos aprobados, 0 fallos, errores u omisiones;
0 reintentos. Maven: 2 min 55 s; clase: 139.2 s; BUILD SUCCESS.
Evidencia target/f6e-integracion.log, reporte TXT/XML de Failsafe y
target/failsafe-reports/failsafe-summary.xml (completed=5, errors=0,
failures=0, skipped=0, flakes=0, timeout=false).
Total: 14 casos aprobados el 23/11/2026, sin verificaciones dirigidas pendientes.
Comandos: mvnw.cmd -o -B -ntp test -Dtest=MovimientosGuiasClienteTest;
mvnw.cmd -o -B -ntp -Pintegration test-compile failsafe:integration-test
failsafe:verify -Dit.test=MovimientosGuiasClienteIT. La integración no repite unitarias.
Java21 explícito y Maven Wrapper offline; integración solo SQL Server efímero,
con ContainerOnlyDriver/IsolatedSqlServer, base aleatoria y migraciones V1–V10.
Fixtures SQL de lectura: cuatro tipos con signos, corrección y anulación sin pagos,
guía saldada, inactivo, actor distinto del solicitante, motivo/operación reales,
fechas efectivas antiguas frente a registro UTC, secuencias empatadas, filtros,
paginación, roles HTTP/servicio, integridad fuera de página y cierre, SNAPSHOT
frente a commit de otra conexión y comparación exacta de filas antes/después de GET.
Auditorías adicionales para la misma operación no multiplican ajustes.
Los cinco métodos ejecutados fueron:

- cuatroTiposTrazabilidadYGetSinEscrituras: cuatro signos, actor y motivo originales,
  guía saldada/anulada, cliente inactivo, fechas y comparación de todas las filas
  de las once tablas de negocio antes/después de los GET.
- filtrosPaginasYEmpates: guía ajena/inexistente, cliente vacío, secuencias,
  páginas sin duplicados y conteos completos incluso fuera del final.
- seguridadHttpServicioYParametros: administrador permitido, vendedor rechazado
  en HTTP y servicio, anónimo/inactivo, cliente inexistente y parámetros inválidos.
- integridadFueraDePaginaYCierre: operación incompatible, cliente incorrecto
  del ajuste y referencia de anulación inconsistente producen error seguro.
- snapshotMetadatosYRestauracion: cambio confirmado desde otra conexión entre
  conteo y página no altera la lectura iniciada; otra respuesta ve el cambio;
  se comprueba restauración de READ_COMMITTED en el pool.

Sin suites históricas C1–C5/F6-A–D, benchmarks o diagnósticos anticipados.
La integración observó un arranque de Spring de 75.367 s y un aviso de dialecto
Hibernate explícito; no se cambió configuración por esos mensajes. Esta ejecución
no demuestra que estén resueltos los incidentes históricos.

## Archivos, riesgos y límites

Nuevos: MovimientosGuiasClienteController, MovimientosGuiasClienteService/Impl,
MovimientosGuiasClienteRepository, MovimientosGuiasClienteResponse,
MovimientosGuiasClienteTest, MovimientosGuiasClienteIT y este informe.
Modificados: LionsunSystemV1Application (imports explícitos) y
ConfiguracionSeguridad (solo la ruta GET nueva). Sin eliminaciones/traslados,
dependencias ni migraciones nuevas. C1–C5 y F6-A/B/C/D permanecen intactos.
Revisión final: 8 archivos nuevos y 2 modificados; git diff --check correcto,
sin staging ni archivos generados incluidos. Rama y HEAD conservan la base.

Solicitudes/páginas separadas pueden observar nuevos registros o nombres actuales;
consultadoEn no reabre snapshots. No se certifican saldos históricos ni rendimiento.
Persisten JDBC/HY008 histórico, latencias ocasionales, arranque lento y aviso Hikari
de starvation/salto de reloj sin causa demostrada, benchmark pendiente y cobertura
concurrente no exhaustiva. No se declara ausencia universal de deadlocks.
