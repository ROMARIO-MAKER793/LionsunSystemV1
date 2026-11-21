# F6-B — Reporte administrativo de ventas

Fecha: 2026-11-21. Base: auditoria-lionsun,
0c6703c34fcd150c18894876fcb9b225dfa5da71. Árbol inicial limpio.
Estado: IMPLEMENTADO Y VERIFICADO mediante las pruebas dirigidas registradas.
Revisión final aprobada; commit y push autorizados por el responsable.
El SHA y la coincidencia con el remoto se informan en la entrega de publicación.

## Contratos

- GET /api/admin/reportes/ventas: perspectiva ENTREGA (predeterminada) o MOVIMIENTOS.
- GET /api/admin/reportes/ventas/agrupaciones: agruparPor VENDEDOR o CLIENTE obligatorio.
- Comunes: desde/hasta ISO obligatorias, inclusivas, desde<=hasta; vendedorId y
  clienteId opcionales, combinados mediante AND. Fechas futuras admitidas al consultar.
- page=0, size=20 por defecto; page>=0, size 1..100. IDs deben ser positivos;
  IDs positivos inexistentes producen 200 vacío. No hay límite artificial de período.
- Ambos devuelven periodo, filtros, ventasPorEntrega, movimientosVentasPeriodo,
  consultadoEn (Instant UTC informativo), zonaNegocio=America/Lima y su página.
- HTTP: 200 incluido vacío/página fuera del conjunto; 400 parámetros inválidos;
  401 anónimo/credenciales inválidas/inactivo; 403 vendedor; 500 integridad genérico;
  503 indisponibilidad transitoria/SNAPSHOT no disponible, sin detalles SQL.

## Fórmulas y significado

Entrega selecciona Venta.fechaEntrega ACTUAL. Acumula todos los ajustes de esas
guías sin restringir sus fechas. Correcciones netas=cargos-abonos;
vigente=inicial+cargos-abonos-anulaciones. Cantidad incluye anuladas y saldadas.
Las anuladas conservan importe inicial e historia y tienen vigente cero.

Movimientos selecciona Ajuste.fechaEfectiva del período, independientemente de
la entrega actual. Neto=iniciales+cargos-abonos-anulaciones, admite negativos.
cantidadGuiasConMovimientos cuenta guías distintas, incluso con neto cero.
Cambiar entrega mueve su selección por entrega pero conserva INICIAL histórico.
No reconstruye lo conocido en una fecha pasada. No representa cobranza, deuda,
crédito ni utilidad. PEN, BigDecimal escala 2, sin redondeo ni punto flotante.

## Detalle y agrupaciones

ReporteVentasResponse contiene perspectiva y guias (contenido, page, size,
totalElementos, totalPaginas, hasNext). Cada guía expone id, numeroGuia como texto,
clienteId/clienteNombre, vendedorId/vendedorNombre, fechaEntrega, cantidadDocenas,
estado VIGENTE/ANULADA, fechaAnulacion nullable, importesAcumulados,
movimientosPeriodo y ultimaFechaMovimientoPeriodo nullable. MovimientosPeriodo
incluye los cuatro componentes, neto y cantidadGuiasConMovimientos (0 o 1 por fila).
Los importes acumulados se muestran también al consultar por movimientos.

ReporteVentasAgrupacionesResponse contiene agruparPor y grupos con la misma
envoltura paginada. Cada grupo contiene id, nombre y ambas perspectivas.
Incluye grupos con actividad por entrega O movimientos, incluso neto cero.
No añade maestros sin actividad. Nombres actuales; activos e inactivos incluidos.
El vendedor es el responsable de la guía, incluido administrador responsable;
no el actor de una corrección ni el responsable de cobranza.

Orden: entrega DESC,id DESC; movimientos última fecha efectiva del período DESC,
id DESC; grupos ID ASC, desconocido primero. Vendedor null se conserva con id null
y nombre "Sin vendedor asignado". El esquema vigente solo permite NUEVA y exige
su vendedor: esa rama defensiva no habilita importaciones ni debilita constraints.

Totales siempre completos para los filtros, independientes de página/perspectiva
de detalle. Cada perspectiva conserva su propia selección temporal. Los grupos
incluyen ceros para la perspectiva sin actividad.

## Implementación y garantías

Módulo operaciones: controller -> interfaz Service -> ServiceImpl -> repository
SQL de lectura escalar. DTOs explícitos sin entidades ni Page de Spring en JSON.
Repository JDBC usa el mismo DataSource de JPA y su conexión transaccional,
sin dependencias nuevas. Registro explícito por @Import, sin ampliar escaneos.

CTEs preagregan ajustes por guía; una fila por guía antes de agrupar/paginar.
No consulta GuiaService, no carga todo el conjunto en Java y no une pagos/aplicaciones.
Tres sentencias por respuesta: totales/validación, conteo, página. Operaciones con
decimales SQL conservan escala mediante conversiones previas a decimal(35,2).

Valida participantes de cualquiera de las perspectivas, incluso fuera de página:
INICIAL único, tipos conocidos, montos positivos, cliente coherente, obligación
positiva en vigentes; cero y cierre único/referencia ANULAR_GUIA en anuladas.
Errores invalidan toda la respuesta. Datos ajenos a ambos conjuntos/filtros no
bloquean el reporte. No repite conciliación global de pagos/crédito de F6-A.

Cada respuesta completa usa SNAPSHOT readOnly (aislamiento JDBC4096), patrón local
de F6-A con PlatformTransactionManager. Rechaza transacción exterior; sin fallback,
NOLOCK ni locks explícitos. Requiere ALLOW_SNAPSHOT_ISOLATION en el entorno aprobado.
Páginas/solicitudes distintas pueden observar cambios confirmados entre consultas;
consultadoEn no permite reabrir un snapshot histórico.

Solo ADMINISTRADOR en rutas GET exactas y @PreAuthorize en servicio. Basic, CSRF,
BCrypt y denegación por defecto preservados. GET sin token CSRF ni Idempotency-Key.
No cambia F6-A, C1–C5, entidades, V1–V10, timeouts ni Hikari de producción.

## Verificación

- Java 21 explícito (JBR), Maven Wrapper offline.
- Primer intento sandbox no inició el wrapper: "Cannot start maven from wrapper";
  no llegó a compilar ni ejecutar tests. Se solicitó ejecución fuera del sandbox.
- Unitarias dirigidas: ReporteVentasTest, 6 aprobadas, 0 fallos/errores/omitidas.
  Maven 51.386s; clase 1.659s. Log target/f6b-unitarias.log (ignorado).
- Integración: ReporteVentasIT, SQL Server 2022 efímero mediante IsolatedSqlServer
  y ContainerOnlyDriver, base aleatoria propia. 7 aprobadas, 0 fallos/errores/omitidas;
  clase 194.0s, Maven 4min10s, BUILD SUCCESS. V1–V10 aplicadas desde vacío y JPA validate.
  Contexto/pool cerrados y contenedor detenido por el cierre del fixture.
  Evidencia: target/f6b-integracion.log y target/failsafe-reports/TEST-com.lionsun.integration.ReporteVentasIT.xml.
- Comando de integración: mvnw.cmd -o -B -ntp -Pintegration
  -Dtest=ReporteVentasTest -Dit.test=ReporteVentasIT verify. El ciclo verify vuelve
  a incluir las seis unitarias F6-B; no selecciona pruebas históricas.
- Esa segunda ejecución unitaria también aprobó sus seis casos. Son 13 casos
  distintos verificados (6 unitarios y 7 integrados); no se suman repeticiones
  como cobertura adicional. No hubo reintentos de la integración.
- Casos: centavos, guía normal/pagada, corrección/anulación posteriores, cambio de
  entrega, filtros individuales/AND/vacíos/inactivos, grupos de neto cero,
  paginación/empates/totales, HTTP/servicio, integridad participante fuera de página,
  SNAPSHOT frente a commit de otra conexión y restauración de aislamiento.
- Fixtures SQL de lectura, sin ejecutar ciclos C1–C5. Comparación de filas financieras
  antes/después de los GET; corrupción deliberada limitada a base efímera y restaurada.
- git diff --check aprobado durante la revisión. Sin benchmark ni carga sostenida.
- Avisos de prelogin durante arranque; SQL Server terminó arrancando y las pruebas
  aprobaron. Avisos Mockito de agente dinámico; sin cambios de dependencias/JVM.
  Los 400 de parámetros se provocaron deliberadamente para verificar el contrato.

## Archivos y Git

Creados: ReporteVentasController; ReporteVentasResponse;
ReporteVentasAgrupacionesResponse; ReporteVentasRepository; ReporteVentasService;
ReporteVentasServiceImpl; ReporteVentasTest; ReporteVentasIT; este informe.
Modificados: LionsunSystemV1Application (tres imports explícitos) y
ConfiguracionSeguridad (solo dos rutas GET administrativas exactas).
Sin traslados ni eliminaciones. Rama auditoria-lionsun; base indicada al inicio.
Publicación autorizada exclusivamente de estos once archivos; sin logs, secretos
ni artefactos generados. Revisión final sin bloqueantes: fórmulas, filtros,
preagregación, paginación, autorización HTTP/servicio y SNAPSHOT consistentes.
Fixtures inicializados en BeforeAll; mutaciones temporales restauradas en finally,
sin dependencia del orden de los métodos. Sin diagnósticos nuevos ni casos omitidos.
Evidencias XML/logs conservadas suficientes: no se repitieron Maven ni Docker
durante la revisión final.

## Riesgos y límites

Persisten JDBC/HY008 histórico sin causa completamente demostrada, latencias,
benchmark pendiente, cobertura concurrente limitada y antecedentes de aislamiento
reorganizado sin ejecución conjunta posterior. F6-B no declara esos riesgos resueltos.
Los índices existentes pueden requerir evaluación futura con volumen real; no se
añadieron índices/migraciones sin evidencia. Cada consulta vuelve a preagregar el
conjunto filtrado: no se certifica SLA ni rendimiento con volúmenes productivos.

Sin Angular, F6-C/D/E, exportaciones, rankings, tablas de saldos ni migración V11.
Incremento cerrado técnicamente; publicación autorizada sin iniciar F6-C.
No quedan pruebas dirigidas esenciales pendientes. Las suites históricas y los
benchmarks no se ejecutaron, conforme al alcance autorizado.
