# Angular 06.3 — Movimientos financieros y auditoría

Base `be9b03666922f757334e6c23a60ff434dce06568`, `feature/frontend-angular`, árbol inicialmente limpio. Solo frontend, sin commits/push ni cambios backend, autenticación, SQL, Flyway o Docker. Sin lecturas de datos persistentes, escrituras ni pruebas de carga.

## Contratos inspeccionados y alcance real

- `GET /api/admin/clientes/{clienteId}/movimientos-guias`: `guiaId` opcional positivo, `page=0`, `size=20` por defecto (1–100). IDs positivos y páginas no negativas. Cliente inexistente 404; cliente existente sin ajustes 200 vacío; guía inexistente o ajena al cliente como filtro devuelve vacío. Se comprueba previamente pertenencia de la guía en la interfaz para evitar confundir este vacío.
- DTO: `clienteId`, `filtros{guiaId}`, `movimientos{contenido,page,size,totalElementos,totalPaginas,hasNext}`, `consultadoEn` UTC, `zonaNegocio=America/Lima`.
- Cada ajuste: `ajusteId`, `tipo`, `guiaId`, `numeroGuia`, `monto`, `variacionObligacion`, `fechaEfectiva`, `operacionId`, `tipoOperacion`, `secuencia`, `actor{id,nombre}`, `registradoEn`, `motivo` (puede ser null en inicial).
- Solo ADMINISTRADOR y LECTOR en seguridad HTTP y servicio. VENDEDOR no ve navegación ni consulta el historial, aunque entre por URL o invoque el servicio Angular.
- Orden backend: registro DESC, operación DESC, secuencia DESC, ajuste ID DESC. No se reordena por fecha efectiva. Lectura SNAPSHOT por respuesta; páginas distintas pueden observar cambios posteriores.
- Tipos disponibles: `INICIAL`/`REGISTRAR_GUIA`, `CORRECCION_CARGO` o `CORRECCION_ABONO`/`CORREGIR_IMPORTE_GUIA`, `ANULACION`/`ANULAR_GUIA`. Los rótulos son creación, aumento, reducción y anulación. Monto positivo y variación firmada se presentan tal como los devuelve el servidor.
- Búsqueda de clientes: `GET /api/clientes?nombre=…&page=…&size=20`, reutilizando ClientesService. Activos e inactivos seleccionables por ID; sin recorrer directorio.
- Filtro de guía mediante `GET /api/guias?numero=…`: se conserva el número de seis dígitos y se comprueba `clienteId`; se envía su ID confirmado al historial. No se interpretan sus importes para completar ajustes ni calcular saldos.

### Otras consultas existentes, sin mezclarlas

- `GET /api/clientes/{id}/cobranzas` y `GET /api/cobranzas/{id}`: pago original, estado/reversión y aplicaciones con compensaciones. Ya disponibles en ficha de cliente/Cobranzas; se enlaza a la ficha, sin disparar solicitudes por cada ajuste.
- `GET /api/clientes/{id}/credito` y `/credito/movimientos`: crédito y eventos originales relacionados. El DTO de movimientos expone tipo, referencias de pago/cobranza/guía/aplicación, operación, actor ID, fechas e importe. El importe del evento **no es un delta de crédito que deba sumarse**. Ya consultables desde ficha del cliente.
- Las consultas de cobranza/crédito admiten ADMINISTRADOR, VENDEDOR y LECTOR según sus servicios actuales; esto no amplía el permiso del reporte administrativo.
- `GET /api/admin/reportes/cobranzas` y `/agrupaciones`: ingresos y reversiones por sus fechas efectivas, ya implementados en 06.2; enlace a esa sección.
- HistorialCambio tiene entidad y repository internos; no se encontró controlador que exponga snapshots de auditoría general. No se inventa una API universal ni se lee la tabla desde Angular.

## Límites explícitos

Esta sección muestra ajustes de obligación, **no un historial financiero completo**. No incluye corrección básica, aplicaciones, compensaciones, reversiones ni consumo de crédito como filas de ajustes. Se consultan en sus pantallas existentes cuando los DTO lo permiten. No se inventa un evento por un cambio de saldo.

No hay valores anterior/posterior, filtro por fecha ni tipo de operación en esta API. No se reconstruyen con sumas de páginas. No se puede exponer la auditoría de corrección básica con estos contratos. El creador de la guía no se usa como actor de operaciones posteriores: cada fila utiliza su actor real. Fecha efectiva se muestra como LocalDate; registro y consulta técnicos se convierten a Lima con UTC−05:00, conservando por separado ambos conceptos.

## Implementación

Ruta diferida `/app/reportes/movimientos`, navegación compartida con Deudas/Ingresos, búsqueda paginada de cliente, filtro por guía física validada, Actualizar, todas las guías, Limpiar, paginación y detalle expandible por teclado. Se muestran cliente y guía enlazados, motivo, operación y responsable. La interfaz explica los límites y diferencia variación de obligación de saldo e ingreso.

Importes leídos con JSON decimal exacto compartido y formateados como texto. No Number financiero, compensaciones, sumas de páginas ni almacenamiento persistente. Consultas canceladas al cambiar cliente, filtro, página, búsqueda, cerrar sesión o destruir ruta. 400/401/403/404, desconexión, 5xx y contrato incompatible con mensajes españoles; sin reintentos automáticos. El interceptor existente limpia y redirige al login ante 401.

Archivos creados:

- `frontend/src/app/reportes/movimientos.service.ts`: DTO, lectura exacta y GET autorizados.
- `frontend/src/app/reportes/movimientos.ts`, `.html`: pantalla y ciclo de vida; estilos funcionales existentes de Reportes reutilizados.
- `frontend/src/app/reportes/movimientos.spec.ts`: HTTP simulado.
- `dev/movimientos-chrome.mjs`: nuevo ensayo aislado.
- Este informe.

Modificados: `app.routes.ts`, `reportes-nav.ts`, `dev/clientes-chrome.tests.mjs`. Sin eliminaciones.

## Validación manual posterior, solo lectura

1. Con entorno disponible y saludable, ADMINISTRADOR o LECTOR: Reportes → Movimientos y auditoría. Buscar y seleccionar el cliente ficticio. No utilizar acciones de escritura de otras pantallas.
2. PRUEBA UX052-A, filtrar `980010`: revisar creación S/ 80, aumento S/ 20 y reducción de obligación, motivo, actor, operación y ambas fechas. Tras el aumento, la corrección fue de S/ 100 a S/ 50; el ajuste es S/ 50 y su variación −S/ 50. No se presentan anteriores/posteriores calculados. Abrir la ficha del cliente, pestaña Pagos, para contrastar la compensación de S/ 30 en las aplicaciones. Ese S/ 30 no es otro ajuste de obligación ni un nuevo pago.
3. PRUEBA UX052-B, filtrar `980011`: revisar creación y anulación. La liberación conocida de S/ 60 se consulta en aplicaciones/compensaciones y crédito de la ficha, no se infiere de la fila de anulación. La guía y su numeración siguen disponibles.
4. PRUEBA UX054-REV, filtrar `980014`: revisar los ajustes existentes. No esperar una fila de reversión de pago en este historial. En ficha/Cobranzas comprobar el original S/ 60 REVERTIDO, motivo, actor y compensación; en Ingresos consultar el período 28/11/2026 para ingreso original +S/ 60 y reversión −S/ 60, neto cero en el filtro confirmado por el PO. No duplicar esa reversión como ajuste o como devolución bancaria demostrada.
5. Probar filtro de guía de otro cliente (mensaje de pertenencia), número con ceros iniciales, Todas las guías, Actualizar, paginación disponible y Limpiar. Revisar tabla desplazable en 1280/375/320 y detalles mediante Tab/Enter.
6. VENDEDOR: sin acceso al reporte administrativo. Las consultas operativas conservan sus permisos propios. Ante lentitud SQL, detener la validación y comunicar el incidente; no repetir indiscriminadamente ni reiniciar servicios.

No modificar estos registros ni UX021-01. La validación real de 06.3 fue confirmada posteriormente por el PO en GIT-07: 980010 tuvo creación S/ 80, aumento S/ 20 y reducción S/ 50, con importe vigente S/ 50; 980011 tuvo creación S/ 100 y anulación −S/ 100, obligación final cero; 980014 conserva el pago S/ 60 y su reversión en la ficha financiera, aplicación neta cero y deuda de guía S/ 100. La reversión no constituye un ajuste de guía. Las simulaciones no sustituyen esta evidencia proporcionada por el PO.

## Verificación y pendientes

- Producción: aprobada en 41,976 s; carga inicial 499,31 kB y módulo diferido de Movimientos 16,30 kB. Presupuestos originales conservados. Un primer comando npm se invocó desde la raíz, donde no existe script build; se corrigió el directorio a frontend y la compilación real aprobó.
- Suite completa: **709/709**, 19 archivos, 0 fallos; 91,38 s y compilación de pruebas 40,504 s. Incluye **32 pruebas nuevas**, permisos, cuatro tipos, fechas, actor/motivo, precisión, filtro por pertenencia, cancelación, 401/403, vacío, red y logout. Tipos ajenos se rechazan como ajustes; no se simula corrección básica ni compensación como fila del historial.
- **Diez ensayos Chrome aprobados**: --movimientos, --deudas, --ingresos, --cobranzas, --registro-cobranzas, --credito-existente, --reversion-pagos, --gestion, --detalle-guias y --finanzas-guias. HTTP totalmente interceptado, 1280/375/320, teclado y regresiones. Sin backend ni SQL.
- Sintaxis Node y git diff --check aprobados; avisos de conversión LF/CRLF existentes sin errores de whitespace. Sin cambios de backend/autenticación ni pruebas Java/SQL. Validación real 06.3 confirmada por el PO en GIT-07.

Se inspeccionaron controller, DTO, service y repository de MovimientosGuiasCliente, configuración de seguridad, consultas de cobranza/crédito, GuiaResponse, HistorialCambio y pruebas Java existentes. No se ejecutaron integraciones SQL ni se alteraron reglas.

Para completar Reportes: validar este alcance con el PO y acordar si hace falta una futura API de auditoría de correcciones básicas/valores anteriores y posteriores, con permisos y contrato separados. No está implementada ni autorizada en este incremento. Exportaciones 06.4 no iniciadas. Conciliación B–F, casos límite financieros, causa raíz SQL 701/17803 y estabilidad tras reinicio siguen pendientes. El reinicio previo no demuestra una solución definitiva. Rediseño integral UX aplazado.
