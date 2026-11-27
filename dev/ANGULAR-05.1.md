# Angular 05.1 — Consulta de cobranzas por cliente

Actualización GIT-04: el Product Owner confirmó la consulta real de los cinco pagos UX021-01, sin duplicar ingresos por aplicaciones o créditos. Las menciones posteriores a validación pendiente describen el estado al implementar; quedan sustituidas por esta confirmación. Véase GIT-04.md.

27/11/2026. Rama feature/frontend-angular, base 14b6e7f8141c553ef7f47e517f2d16330cf2ed33, árbol inicial limpio. Sin commit/push, cambios backend, autenticación, SQL o Flyway. Solo consultas; no se registra, aplica, modifica ni revierte dinero.

## Contratos reales

Se inspeccionaron CobranzaController, CobranzaConsultaServiceImpl, CobranzaRepository, DTOs de página/cobranza/pago/aplicación/crédito, MetodoPago, configuración de permisos y ReporteCobranzasController.

| GET | Alcance |
|---|---|
| `/api/clientes?nombre=texto&page=n&size=20` | Selección de cliente por nombre parcial; lista simple, sin total/hasNext. Servicio existente ClientesService |
| `/api/clientes/{id}/cobranzas?page=n&size=20` | PaginaCobranzasResponse: content, page, size, hasNext. Un pago original por cobranza en la implementación vigente |

Ambos permiten ADMINISTRADOR, VENDEDOR y LECTOR. Inactivos conservan consulta. Orden de cobranzas por registro técnico descendente e ID descendente, sin reordenamiento local. Backend admite size 1–100; la pantalla fija 20.

También existe GET `/api/cobranzas/{id}`, no utilizado porque la página por cliente ya incluye los datos necesarios. No existe GET comercial global `/api/cobranzas`. Reporte `/api/admin/reportes/cobranzas` y sus agrupaciones son contratos administrativos distintos, para ADMINISTRADOR/LECTOR; requieren desde/hasta y admiten sus filtros propios. No se usan para el listado por cliente ni se solicitan con VENDEDOR.

PagoConsultaResponse proporciona pagoId, codigoPago, monto original, metodoPago, fechaPago, aplicaciones, estado VIGENTE/REVERTIDO y reversión opcional. Métodos reales: EFECTIVO, YAPE, PLIN, TRANSFERENCIA_BCP. Aplicaciones incluyen numeroGuia/guiaId, importeAplicado, importeNeto, fechaAplicacion y compensaciones. La referencia bancaria externa no está en este DTO: no se inventa un campo de búsqueda o presentación para ella.

## Pantalla y consultas

Se activa Cobranzas para los tres roles, en sidebar y menú móvil, ruta protegida `/app/cobranzas`. Carga del componente al navegar, conservando el presupuesto inicial. Diseño corporativo actual, sin rediseño general ni botones de escritura.

- Buscar nombre y seleccionar cliente. No se consulta ninguna cobranza antes de elegir; tampoco se recorren todos los clientes. La búsqueda requiere texto y pagina manualmente las coincidencias; sin nombre no se enumera un directorio completo.
- Una página de cobranzas usa un solo GET, sin GET por pago, aplicación o guía. Los enlaces de guía usan los IDs y números devueltos, conservando ceros.
- Cada tarjeta es un pago original: fecha efectiva, monto PEN, método, estado, responsable y registro en Lima. Una reversión se explica sin borrar el ingreso histórico ni presentarlo como dinero vigente.
- Las aplicaciones se despliegan dentro del pago, con original/neto y compensaciones informados. No generan tarjetas de ingreso adicionales. No se calcula crédito, neto, saldo o total de página.
- Actualizar fuerza el GET de la página seleccionada, sin duplicarlo si ya está en curso. Selección idéntica repetida no duplica una lectura correcta/en curso; reintentar permite renovar errores. El nombre del encabezado procede de la selección de cliente.
- Limpiar, salir y logout cancelan peticiones y eliminan datos. Cambiar de cliente cancela la página anterior y reinicia paginación. Se cancela también una búsqueda de clientes sustituida.
- Carga, vacío, error, reintento y páginas explícitos. Los cuerpos de error no se reproducen. El interceptor existente limpia/redirige ante 401; 403 se muestra como falta de permiso.
- No se añaden almacenamiento persistente ni caché global de resultados. Al salir y volver se selecciona nuevamente el cliente. Fechas de pago se muestran como LocalDate, sin desplazamiento de día por UTC; registros técnicos se presentan en UTC−05:00.

El backend sigue siendo la autoridad de permisos y consistencia. El frontend valida la página, pertenencia del cliente y campos principales antes de mostrarla. Las lecturas monetarias conservan el modelo numérico de los servicios existentes: importes extremos fuera de precisión de Number siguen siendo una limitación, sin introducir cálculos financieros para compensarla.

## Archivos

Nuevos: `frontend/src/app/cobranzas/cobranzas.ts`, `.html`, `.css`, `.spec.ts` y este informe.

Modificados: `app.routes.ts`, `layout/layout.ts`, `layout/layout.html`, `inicio/inicio.spec.ts` (expectativa de navegación autorizada) y `dev/clientes-chrome.tests.mjs` (modo `--cobranzas`). Sin traslados/eliminaciones. ClientesService y los contratos de backend/autenticación no se modifican.

## Verificación

Build y suite Angular completa. Chrome `--cobranzas` reutiliza la infraestructura y fixtures existentes, interceptando toda API. Comprueba B=80, C=150, D=100+200 y E=170, una página por cliente, sin N+1, crédito no contado como ingreso, limpieza, teclado/menú móvil y anchos 1280/375/320. No consulta SQL ni acredita esos datos persistentes.

Se ejecutan además regresiones Chrome de Clientes/gestión, detalle de Guías y operaciones financieras, siempre con HTTP simulado. Pruebas unitarias nuevas: navegación de los tres roles, evento DOM de búsqueda, métodos/fechas, pagos y aplicaciones separados, caso E con aplicación 120, reversión, paginación, deduplicación, selección rápida, errores 401/403/404/500/red, logout y contrato de otro cliente rechazado.

Incidencias: la primera suite mostró la expectativa antigua de Cobranzas deshabilitado para vendedor; se reemplaza por cero botones pendientes y enlace activo, conservando las comprobaciones de ausencia de reportes. Hubo además timeout aislado en Login HTTP 0; se repite por separado sin aumentar timeouts ni cambiar esa prueba. No se atribuye una causa raíz no medida.

Resultado final del 27/11/2026:

- `npm.cmd run build`: aprobado, compilación 44,036 s; paquete inicial 496,80 kB y componente Cobranzas diferido 12,47 kB.
- `npm.cmd test`: 420/420 pruebas aprobadas en 13 archivos, incluidas 21 de Cobranzas. Compilación de pruebas 35,447 s y ejecución 70,66 s. La repetición completa aprobó también Login, sin modificar sus límites ni aserciones.
- `node dev/clientes-chrome.tests.mjs --cobranzas`: OK, cinco pagos simulados y anchos 1280/375/320.
- Regresiones Chrome `--gestion`, `--detalle-guias` y `--finanzas-guias`: OK, con HTTP simulado.
- `node --check dev/clientes-chrome.tests.mjs` y `git diff --check`: aprobados. Git advierte únicamente de su conversión habitual LF/CRLF.
- No se ejecutan pruebas Java ni integraciones SQL en este incremento de frontend. La comprobación autenticada del lote persistente queda pendiente del PO; no hubo escrituras comerciales.

## Validación real UX021-01 en Chrome — solo GET

1. Con los servicios existentes disponibles, abrir localhost:4200 e iniciar sesión. Cobranzas → buscar UX021-01. No volver a ejecutar el generador ni crear pagos.
2. Seleccionar cada cliente real identificado por su nombre; no asumir IDs. Contrastar Network: GET clientes y después GET cobranzas de ese cliente; sin POST/PUT/PATCH/DELETE comerciales ni reportes administrativos.

| Cliente | Pagos originales esperados | Comprobación |
|---|---|---|
| B | 80, EFECTIVO | Una tarjeta, aplicación original 80 |
| C | 150, YAPE | Una tarjeta, sin convertir su saldo de guía en estado de pago |
| D | 100 EFECTIVO y 200 YAPE | Dos tarjetas independientes, no una tarjeta por aplicación |
| E | 170 TRANSFERENCIA_BCP | Una tarjeta; aplicación original 120. Crédito 50 no es otro ingreso |

Los cinco pagos suman 700 según el lote documentado. La pantalla no calcula un total global recorriendo clientes ni suma páginas. Los pagos tienen la fecha efectiva del plan de carga (25/11/2026 según documentación), no necesariamente la fecha actual. Verificar la respuesta real y reportar diferencias, sin modificar datos para igualar fixtures. El crédito de E se puede contrastar por la ficha existente del cliente, fuera de esta pantalla.

3. Probar Actualizar, Limpiar, páginas disponibles y los enlaces a guías. A 375/320 px revisar tarjetas, menú, Tab y Escape. Probar cada rol; vendedor nunca debe pedir `/api/admin/reportes/`.
4. Reversiones se muestran únicamente si la API las devuelve. No generar una reversión real para esta revisión. Logout debe eliminar resultados y selección.

No se dispuso de una sesión autenticada reutilizable del PO para consultar el lote persistente desde herramientas. Por tanto, los importes reales anteriores quedan pendientes de su confirmación; los ensayos simulados no se presentan como nueva validación SQL.

## Para Angular 05.2

Requiere autorización de alcance y revisión previa del contrato POST cobranzas: selección de cliente/guía, método, fecha, monto exacto, distribución GUIA/FIFO/MANUAL, recibos, sesión/CSRF, idempotencia, excedentes y recuperación. No asumir que un pago incluye automáticamente créditos previos. Acordar el formulario y sus escenarios antes de implementar. Las pruebas reales de corrección/anulación con aplicaciones aplazadas por el PO podrán prepararse cuando exista esa pantalla. Reversiones y aplicación expresa de crédito requieren sus propios alcances; no se implementan en 05.1.

Continúan pendientes conciliación B–F, SQL 701 y rediseño visual posterior. No se inicia 05.2 ni se crean commits o push.
