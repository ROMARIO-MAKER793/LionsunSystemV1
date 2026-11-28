# Angular 06.2 — Ingresos y cobranzas por período

Rama `feature/frontend-angular`; HEAD de referencia `54d1812f9191a78bd33a7d02dcd2b742e3fb53cf`. Se conservaron los cambios pendientes de 06.1. Implementación exclusivamente frontend, consultas GET y pruebas simuladas. Sin commits, push, SQL, Docker, cambios Java ni escrituras financieras.

## Contratos reales

`GET /api/admin/reportes/cobranzas`

- `desde`, `hasta`: LocalDate ISO obligatorias e inclusivas, desde ≤ hasta.
- Filtros opcionales combinados con AND: `clienteId`, `metodoPago`, `cobradorId`.
- `page` desde cero y `size` entre 1 y 100; la pantalla solicita 20.
- Respuesta: `periodo`, `filtros`, `totales`, `movimientos`, `consultadoEn` UTC y `zonaNegocio=America/Lima`.
- `totales`: `bruto`, `reversiones`, `neto`, `cantidadIngresos`, `cantidadReversiones`. Importes exactos, neto admite negativos.
- `movimientos`: `contenido,page,size,totalElementos,totalPaginas,hasNext`. La cantidad es de eventos; un pago y su reversión son dos eventos, no dos cobros nuevos.

`GET /api/admin/reportes/cobranzas/agrupaciones`

- Mismos parámetros más `agruparPor=METODO|COBRADOR`, obligatorio.
- Respuesta: mismos metadatos y totales completos, `agruparPor` y página `grupos`.
- Grupo: `metodoPago` o `cobrador{id,nombre}`, el otro null, y `totales` propios del grupo completo. No se completan ni suman grupos en Angular.

Evento: `tipo=INGRESO_PAGO|REVERSION_PAGO`, `referenciaId`, `pagoId`, `codigoPago`, `cobranzaId`, `fechaEfectiva`, `fechaPagoOriginal`, `metodoPago`, `cliente`, `cobrador`, `actor`, `operacionId`, `registradoEn`, `montoOriginal`, `importeNeto`, `estadoPagoActual=VIGENTE|REVERTIDO`, `referenciaExterna` opcional.

Permisos **ADMINISTRADOR y LECTOR**, tanto en ConfiguracionSeguridad como en ReporteCobranzasServiceImpl. El informe histórico F6-C menciona solo ADMINISTRADOR; prevalece el código vigente que ya admite LECTOR. VENDEDOR no ve navegación de Reportes ni solicita estos endpoints, incluso desde la URL directa o el servicio Angular.

## Reglas verificadas y presentación

- Bruto: pagos por `Pago.fechaPago`, incluyendo originales hoy revertidos.
- Reversiones: montos originales por `ReversionPago.fechaEfectiva`, independientemente del período del ingreso original.
- Neto: entregado por backend, no calculado en Angular. Puede ser negativo si el período incluye reversiones de pagos anteriores.
- `INGRESO_PAGO` mantiene efecto positivo aun si su pago figura actualmente REVERTIDO. `REVERSION_PAGO` tiene efecto negativo. Se conservan ambas filas e identidades tipo+referenciaId.
- Las consultas SQL inspeccionadas no unen aplicaciones ni compensaciones. Crédito, aplicaciones, compensaciones, anulaciones de guías y uso de crédito existente no generan eventos de ingreso adicionales.
- Cobrador proviene de la cobranza original (`Cobranza.vendedor` en persistencia). Actor de una reversión puede ser otro administrador. **No existe vendedor de la guía en este reporte**, ni agrupación por vendedor comercial; no se inventa ni se consulta una guía por cada evento.
- Enumeración verificada y reutilizada: `EFECTIVO`, `YAPE`, `PLIN`, `TRANSFERENCIA_BCP`. Etiquetas comprensibles conservando códigos.
- Fechas efectivas son LocalDate y se muestran sin convertirlas por el huso del navegador. `consultadoEn` se presenta en UTC−05:00. Los atajos Hoy/Ayer/Últimos 7 días/Este mes reutilizan la utilidad existente con America/Lima; solo preparan parámetros, no métricas.
- Backend admite períodos futuros y vacíos sin límite artificial de duración. No hay reconstrucción histórica de nombres o del estado del pago; se etiqueta **estado actual**. Una reversión administrativa no demuestra devolución bancaria o salida física de caja.
- Eventos conservan orden del servidor: fecha efectiva DESC, registro DESC, operación DESC, tipo ASC, referencia DESC. Grupos: método ASC o ID cobrador ASC.
- Una única petición por vista devuelve totales y página en su propia transacción SNAPSHOT. Cambiar de vista o página puede observar movimientos posteriores; no se combina el resumen de una respuesta con filas de otra.
- Importes JSON preservados mediante el analizador decimal exacto compartido y formateados como texto. No se convierten a Number, no se suman páginas ni se calculan ingresos desde aplicaciones.

## Interfaz y filtros

Ruta diferida `/app/reportes/ingresos`, navegación Deudas/Ingresos compartida con 06.1.

- Período con fechas Desde/Hasta y método opcional, Consultar, Actualizar y Limpiar filtros.
- Filtro por cliente mediante búsqueda paginada y selección de ID real, incluyendo inactivos. Solo GET de Clientes al buscar voluntariamente; no se recorre el directorio.
- Vistas Movimientos, Por método y Por cobrador. Se carga exclusivamente la vista elegida.
- Filtro por cobrador seleccionándolo de un grupo confirmado por API; no se ofrece texto libre, IDs arbitrarios ni un directorio de usuarios supuesto. Se puede quitar el filtro.
- Resumen con las cinco métricas reales. Tabla de eventos con fecha efectiva, tipo, pago, cliente, método, cobrador, efecto y estado actual. Detalle expandible: importe y fecha originales, cobranza, actor y referencia cuando existe.
- Grupos con bruto, reversiones, neto y cantidades, incluida actividad con neto cero.
- Paginación con metadatos propios del backend; vacío por ausencia de filas, nunca deducido de neto cero.
- Editar filtros cancela la petición anterior y retira sus cifras; requiere consulta explícita. Cambiar vista, cliente o cobrador inicia nueva consulta y vuelve a página cero. Actualizar conserva la página aplicada.
- 400, 401, 403, red, 5xx y contratos incompatibles con mensajes en español. Sin reintentos automáticos. El interceptor existente limpia y redirige al login ante 401.
- Logout y salida de ruta cancelan peticiones y descartan resultados, filtros y búsquedas en memoria. Sin localStorage/sessionStorage ni CSRF/idempotencia propios porque no hay escrituras.

## Archivos

Creados en `frontend/src/app/reportes/`: `ingresos.model.ts`, `ingresos.service.ts`, `ingresos.ts`, `ingresos.html`, `ingresos.css`, `ingresos.spec.ts` y `reportes-nav.ts`.

Creados: `dev/ingresos-chrome.mjs` y este documento.

Modificados: `app.routes.ts` para la ruta diferida; `deudas.ts` y `deudas.html` únicamente para incorporar la navegación compartida; `dev/clientes-chrome.tests.mjs` para modo exclusivo `--ingresos`; informe `ANGULAR-06.1.md` para registrar la validación manual confirmada por el PO. Sin eliminaciones. Resto de cambios pendientes de 06.1 conservados.

## Verificación

- `npm.cmd run build`: aprobado, 30,341 s; carga inicial 499,14 kB y reporte diferido 24,50 kB. Presupuestos existentes conservados.
- Suite dirigida: **60/60**, 38,72 s de ejecución y 54,639 s de compilación.
- `npm.cmd test`: **677/677**, 18 archivos, 0 fallos; ejecución 114,84 s y compilación 52,828 s. Incluye las 48 pruebas de Deudas y las regresiones de Inicio, Clientes, Guías, Cobranzas, autenticación y layout. Base 617 más 60 nuevas.
- Chrome: **9 ensayos aprobados**, `--ingresos`, `--deudas`, `--cobranzas`, `--registro-cobranzas`, `--credito-existente`, `--reversion-pagos`, `--gestion`, `--detalle-guias`, `--finanzas-guias`. Responsive 1280/375/320, teclado, roles, reversiones en fecha distinta, filtros, páginas, errores, vacío y logout. API totalmente interceptada; sin backend ni SQL persistente.
- `git diff --check` y sintaxis Node aprobados; avisos LF/CRLF según configuración existente, sin errores de whitespace.
- Primera compilación dirigida falló por el tipo demasiado restrictivo del helper de respuestas: rechazaba un objeto con `movimientos`. Se corrigió únicamente su tipo genérico; la repetición dirigida y la suite completa aprobaron sin relajar assertions.
- Tras la suite completa se fijó únicamente el reloj Date de las pruebas nuevas en noviembre de 2026, manteniendo temporizadores reales para Angular/Router. Esto evita que los fixtures históricos dependan del mes en que se ejecuten. Repetición final dirigida: **60/60 aprobadas**, 25,04 s y compilación 46,704 s. No se cambió código productivo después de la compilación y suite completas. Sin fallos pendientes.
- Pruebas Java/SQL e integraciones persistentes omitidas deliberadamente. Contratos y reglas corroborados contra código y pruebas Java existentes, sin ejecutarlas. Validación real 06.2 confirmada posteriormente por el PO en GIT-06.

## Validación real posterior, solo lectura

1. Con el entorno saludable, entrar como ADMINISTRADOR o LECTOR. Reportes → Ingresos y cobranzas. No usar botones operativos de registro, crédito o reversión.
2. Consultar fechas que incluyan los pagos de UX021-01 y PRUEBA UX052-A/B/C; confirmar las fechas en Cobranzas, no inferirlas de la fecha de registro. Seleccionar cada cliente mediante búsqueda por nombre. Los cinco pagos históricos del lote UX021-01 fueron S/ 80, 150, 100, 200 y 170, total del lote S/ 700; ese lote **no representa todos los ingresos de la base** y hay que considerar reversiones posteriores si existen.
3. Consultar PRUEBA UX054-REV y localizar el pago original de S/ 60, `PAGO-2022-1`, cobranza 1006, y la reversión confirmada de operación 2023. Utilizar las fechas efectivas entregadas por el historial. El original permanece con efecto +S/ 60 y estado actual Revertido; el evento de reversión tiene efecto −S/ 60 en su propia fecha.
4. Si ambos pertenecen al mismo período y no existen más pagos del cliente en ese filtro, esperar bruto S/ 60, reversiones S/ 60, neto S/ 0, un ingreso y una reversión. Si fechas diferentes permiten separarlos: período del original +S/ 60 sin descontar la reversión posterior; período que incluye solo la reversión, bruto S/ 0/reversiones S/ 60/neto −S/ 60. **No modificar fechas ni registrar otro pago para fabricar ese caso.** Si están en el mismo día, esa separación solo se ha probado con HTTP simulado.
5. Cambiar a Por método y Por cobrador: comparar sus totales con los recibidos para el mismo filtro. Cobrador original y actor de reversión pueden diferir. No atribuir el cobro al vendedor de la guía. Filtrar voluntariamente por cobrador con el botón del grupo y luego quitarlo.
6. Comprobar que la aplicación de S/ 10 a 980013 no genera un ingreso nuevo y que las compensaciones de 980010/980011/980014 no aparecen como pagos adicionales. El pago FIFO de S/ 130 de UX052-C es un solo ingreso original, no S/ 130 más el crédito excedente. Contrastar mediante lectura del historial existente; no asumir que un total global pertenece exclusivamente a estos ensayos.
7. Revisar paginación disponible, fechas de inicio/fin inclusivas, vacío válido, Actualizar, Limpiar y navegación de vuelta a Deudas. Probar teclado y 1280/375/320 px con desplazamiento dentro de las tablas. VENDEDOR no debe consultar reportes administrativos.
8. En Network, comprobar solo GET a los contratos de reporte y búsqueda. Ante lentitud o indisponibilidad SQL, detener la validación y comunicar el incidente; no insistir con consultas repetidas ni reiniciar servicios.

## Límites y pendientes

- Sin agrupación por vendedor de guía, exportaciones, gráficos, datos bancarios, pruebas de devolución física ni operaciones de escritura. No se reconstruyen esas capacidades mediante consultas parciales.
- Los totales pertenecen al filtro completo, no a la página. No se suman páginas o agrupaciones en Angular para conciliar globalmente.
- Validaciones reales de 06.1 y 06.2 confirmadas por el PO. UX054-REV: ingreso original S/ 60 y reversión S/ 60, ambos con fecha efectiva 28/11/2026; neto S/ 0, un ingreso y una reversión, pago histórico REVERTIDO conservado. El caso de fechas distintas continúa cubierto con HTTP simulado, sin atribuirle validación real.
- SQL 701/17803, causa raíz y estabilidad tras el reinicio previo siguen abiertos. El reinicio recuperó disponibilidad; no demostró solución definitiva. Sin cambios ni diagnósticos SQL adicionales en este incremento.
- Conciliación B–F, casos límite financieros manuales y rediseño integral UX continúan pendientes.
- Angular 06.3 no iniciado: requiere alcance y autorización separados, inspección de sus contratos y validación correspondiente.

Fuentes inspeccionadas: ReporteCobranzasController, DTOs de reporte/agrupaciones, ServiceImpl y Repository; MetodoPago; ConfiguracionSeguridad; ReporteCobranzasTest e IT; RESULTADO_F6_C_REPORTE_COBRANZAS.md; Inicio/periodo, utilidades decimales, Clientes y Reportes 06.1 existentes. No se ejecutaron integraciones Java ni consultas SQL.
