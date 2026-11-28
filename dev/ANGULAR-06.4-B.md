# Angular 06.4-B — CSV de cobranzas

Base 28c730d8fe182cfab705349ed07992f330127d9e, feature/frontend-angular. Modificaciones Java y Angular autorizadas exclusivamente para exportación. Sin commits/push, migraciones, tablas, configuración SQL/Docker ni escrituras o exportaciones persistentes durante las pruebas.

## Contrato

GET `/api/admin/reportes/cobranzas/exportacion`

- ADMINISTRADOR únicamente: regla GET exacta en ConfiguracionSeguridad y @PreAuthorize específico del servicio. Permisos de los reportes existentes intactos.
- `desde`, `hasta` ISO obligatorios, inclusivos, máximo 31 días. Filtros opcionales AND: `clienteId`, `metodoPago`, `cobradorId`, conforme al reporte existente. Sin page, size ni agrupación como parámetros de exportación.
- 200 `text/csv;charset=UTF-8`, BOM EF BB BF; Content-Disposition attachment con nombre por período, Content-Length, Cache-Control no-store y X-Export-Rows.
- 400: fechas/IDs/método inválidos o intervalo mayor de 31 días. 401/403 sesión/permisos; 422 si supera 1.000 eventos, sin archivo parcial; 500 integridad; 503 indisponibilidad/SNAPSHOT conforme al servicio existente. Un conjunto vacío genera cabecera y cero filas.

## Lectura y consistencia

Reutiliza el repository, filtros, validaciones, mapeo de eventos y ejecutor SNAPSHOT del reporte. En una única transacción readOnly SNAPSHOT: totales completos/integridad; rechazo si cantidadIngresos+cantidadReversiones supera 1.000; una sola consulta de eventos con OFFSET 0 y FETCH 1001; verifica que la cantidad recibida coincida con el conteo del mismo snapshot. Sin bucle de páginas ni nueva consulta financiera más pesada. Se conservan ingresos originales positivos incluso hoy revertidos y reversiones negativas por su propia fecha efectiva. Sin aplicaciones ni compensaciones como ingresos.

Finaliza la transacción antes de serializar bytes y responder HTTP. Sin streaming bajo transacción, archivos temporales, dependencias nuevas ni almacenamiento permanente en servidor. Se mantiene el requisito SNAPSHOT ya existente; no se cambia su configuración ni se aplica fallback.

## CSV

Separador `;`, saltos CRLF, UTF-8 con BOM, punto decimal, dos decimales sin miles ni notación científica, fechas ISO y registro UTC con Z. Columnas:

Fecha efectiva; tipo; cliente ID/nombre; método; cobrador ID/nombre; pago ID/código; cobranza ID; importe original PEN; efecto PEN; estado actual; fecha del pago original; operación ID; actor ID/nombre; registro UTC; referencia externa.

Texto no confiable siempre entre comillas, comillas internas duplicadas y prefijo apóstrofo para forzarlo como literal, incluidos posibles espacios/controles antes de fórmulas. Se preservan separadores y saltos dentro de campos entrecomillados. El prefijo es parte de la representación exportada y puede verse según el importador; no modifica los datos persistidos. Nunca se construyen fórmulas `="..."`. Los negativos financieros se escriben como números decimales confiables, sin apóstrofo. No hay números de guía en este contrato; códigos de pago se tratan como texto.

## Angular

Botón Exportar CSV visible solo para ADMINISTRADOR, con límites antes de descargar. Usa filtros **aplicados** del reporte completo, incluso desde una vista agrupada; no exporta grupos ni la página visible. Los cambios pendientes requieren Consultar primero. Bloquea doble envío; cancela por cambio de filtros/consulta o logout; sin reintentos automáticos.

Recibe ArrayBuffer y comprueba status, Content-Type, attachment, BOM, UTF-8 válido, cabecera, 19 columnas, cierre de campos entrecomillados, final CRLF y número de registros conforme a X-Export-Rows (hasta 1000). Límite defensivo de respuesta en cliente 8 MB. No convierte importes a Number ni recalcula totales; los únicos números son conteos y fechas. Solo entonces crea Blob y URL temporal; la revoca después de iniciar descarga. Errores HTTP, contenido incompleto y bloqueo del navegador no anuncian éxito. No se puede confirmar desde JavaScript que el usuario guardó el archivo en disco.

## Archivos

- Backend modificados: ReporteCobranzasService, ServiceImpl, Controller, ConfiguracionSeguridad; nuevo CsvCobranzas como utilidad de formato.
- Angular: nuevos exportar-cobranzas.ts; modificados ingresos.ts/html/spec.ts.
- Pruebas: nuevo ExportacionCobranzasTest; ampliado ReporteCobranzasIT; dev/ingresos-chrome.mjs y clientes-chrome.tests.mjs permiten respuesta CSV y captura en memoria (`--ingresos --csv`). Este informe.

## Pruebas y límites de verificación

- Java 21 explícito, Maven Wrapper offline: ExportacionCobranzasTest y ReporteCobranzasTest, **14/14 aprobadas**, 1 min 14 s. Incluye proxy Spring que deniega LECTOR/VENDEDOR, límites de 31/32 días y 1000/1001 eventos, filtros, SNAPSHOT, rechazo de conjunto incompleto, UTF-8, tildes, comillas, separadores, controles/formulas y negativos exactos. Todas las fuentes Java, incluida la integración preparada, compilaron.
- Integración SQL **no ejecutada**: existe SQL persistente activo; AGENTS exige un solo contenedor SQL y hay incidente de memoria abierto. No se detuvo ni modificó. El nuevo caso de ReporteCobranzasIT queda preparado para un entorno autorizado sin el contenedor persistente activo: CSV HTTP, cabeceras, número de filas y límite de período. La integración y la consistencia real ante concurrencia SQL siguen pendientes de ejecución aislada.
- Producción final aprobada: 28,795 s, 499,31 kB iniciales. Presupuestos intactos.
- Primera suite Angular: 717 aprobadas, 1 fallida por ArrayBuffer del fixture perteneciente al codificador Node y no al realm de navegador que exige HttpTestingController. Se corrigió copiando los bytes a ArrayBuffer del entorno; sin relajar assertions. Se añadieron pruebas de respuesta incompleta y descarga bloqueada. Repetición completa final: **720/720**, 19 archivos, 59,30 s y compilación 28,223 s; sin fallos pendientes.
- Chrome `--ingresos --csv` aprobado: captura Blob en memoria, BOM, 1280/375/320 y regresión de Ingresos; no descarga datos reales. También aprobaron --movimientos, --deudas, --cobranzas, --registro-cobranzas, --credito-existente, --reversion-pagos, --gestion, --detalle-guias y --finanzas-guias. Diez ejecuciones Chrome en total. Sintaxis Node y git diff --check aprobados.

## Validación manual segura posterior

1. Con backend actualizado, entorno saludable y sesión ADMINISTRADOR, Reportes → Ingresos. Seleccionar PRUEBA UX054-REV y 28/11/2026, pulsar Consultar, luego Exportar CSV. Es una lectura; no registrar ni revertir operaciones.
2. Conservar el archivo local de prueba de manera privada. Revisar dos eventos conocidos: ingreso original +60.00 y reversión -60.00, mismo pago histórico REVERTIDO. No suponer que un filtro global contiene solo estos datos. Comparar cantidad con X-Export-Rows y filtros aplicados.
3. Excel: Datos → Desde texto/CSV, UTF-8 y delimitador punto y coma. Para preservar exactamente códigos y **todos** los dígitos monetarios, importar dichas columnas como texto; Excel puede redondear números mayores de 15 dígitos. Para cálculos con cifras pequeñas, configurar explícitamente interpretación del punto decimal; no confiar en el doble clic ni en la configuración regional. Comprobar tildes, ñ, comillas, campos multilínea y prefijos protectores. El PO confirmó posteriormente en GIT-08 la apertura real y separación correcta de columnas; los casos extremos de precisión y fórmulas siguen siendo verificaciones automatizadas, no una validación exhaustiva en Excel.
4. Probar intervalo de 32 días: error sin archivo. LECTOR debe mantener consultas pero sin botón ni acceso a exportación. El exceso de 1000 filas está simulado en pruebas: no crear una carga financiera para probarlo manualmente.
5. Cancelar la descarga en navegador no modifica operaciones. Ante lentitud SQL, detener la prueba, sin repetir masivamente ni reiniciar servicios.

Validación real confirmada por el PO en GIT-08: archivo cobranzas-2026-11-28-2026-11-28.csv de PRUEBA UX054-REV, importado en Excel mediante Datos → Desde texto/CSV; UTF-8 y punto y coma reconocidos, dos movimientos, ingreso +60.00 y reversión −60.00, neto 0.00, cobranza 1006, operaciones 2022/2023, historial conservado y columnas correctas. Excel mostró apóstrofos iniciales en ciertos textos: es una observación UX documentada; no se eliminó ni debilitó la protección.

Pendientes: integración SQL aislada, mejoras de presentación segura, casos límite financieros y de Excel, auditoría integral; estabilidad y causa raíz 701/17803; conciliación B–F; rediseño UX completo. No XLSX/PDF, exportación de deudores ni rediseño en este incremento. Lectura completa no equivale a corte histórico: estado y nombres son los actuales del snapshot de generación. Permisos de exportación masiva limitados a ADMINISTRADOR según autorización del incremento.
