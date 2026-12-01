# UX-FICHA-CLIENTE-V1 — Ficha y estado de clientes

01/12/2026. Rama `feature/frontend-angular`. Sin commit ni push. Se conserva el trabajo anterior pendiente del árbol.

## Presentación

Se mantienen distribución, búsquedas, Nuevo cliente, tabla y paginación del listado aprobado. El estado se presenta mediante el componente compartido `EstadoCliente`: verificación y texto Activo en verde discreto; símbolo circular con signo menos y texto Inactivo en tono neutral. Ambos utilizan el booleano recibido del backend. Se ajustó únicamente el espacio de columnas del listado entre 601 y 900 px para acomodar el SVG sin desbordamiento.

Se retiran del layout los rótulos decorativos ESPACIO DE TRABAJO y Gestión de ventas y cobranzas. Se conservan navegación, marca, moneda y zona horaria, con su comportamiento responsive previo.

La ficha tiene tres bloques:

1. Volver a clientes y Actualizar ficha; nombre completo como título principal, documento, estado y enlaces autorizados a Editar datos y Desactivar/Reactivar. Durante carga o error de identidad se conserva un título de ficha de respaldo. No se crea un interruptor de estado ni se omiten las confirmaciones del formulario existente.
2. Los mismos cuatro indicadores: deuda actual, crédito disponible, guías pendientes y último pago vigente, con SVG, números destacados y colores suaves. No se calculan importes nuevos ni se compensa deuda con crédito.
3. Guías, Pagos, Crédito y Datos, con las mismas consultas, estados, tablas, navegación y paginación. Se mantienen las advertencias sobre ingresos originales, aplicaciones, compensaciones y crédito no aplicado automáticamente. Las tablas financieras anchas conservan su desplazamiento dentro de regiones accesibles, sin desbordar la página.

La lógica de `FichaCliente` y de `Clientes` no se modifica: solo se importan componentes de presentación. No se cambian servicios HTTP, contratos, rutas, seguridad, entidades, migraciones o cálculos. No se introducen datos ficticios en la aplicación.

## Auditoría estática de Activo/Inactivo

| Punto | Implementación verificada | Evidencia |
| --- | --- | --- |
| Almacenamiento | `dbo.cliente.activo`, bit NOT NULL; entidad `Cliente` con Boolean y `@Column(nullable=false)`. Altas con activo=true. Desactivar no borra cliente ni historial. | `V2__clientes_operaciones_historial.sql:7`, `clientes/entity/Cliente.java:39`, `ClienteServiceImpl.java:63` |
| Cambiar estado | Solo ADMINISTRADOR. Exige motivo, versión vigente, ejecución idempotente, bloqueo y auditoría de antes/después. | `clientes/service/impl/ClienteServiceImpl.java:91` y método `cambiarEstado` |
| Confirmación UI | Estado usa el formulario existente, permiso administrativo, motivo y casilla de confirmación requerida; no se preacepta. | `clientes/cliente-formulario.ts:49`, `:63`, `:112`; `ClientesService.puedeCambiarEstado()` |
| Edición de datos | ADMINISTRADOR y VENDEDOR, incluso para un cliente inactivo, según la implementación actual. LECTOR solo consulta. No se añadió una prohibición nueva por inactividad. | `ClienteServiceImpl` y `ClientesService.puedeEditar()` |
| Nuevas guías | Se rechazan para clientes inactivos, incluido ADMINISTRADOR. La comprobación backend ocurre dentro de la operación, después de bloquear al cliente. Angular también impide seleccionarlos para alta. | `guias/service/impl/GuiaServiceImpl.java:337`, `guia-registro.ts:88`, `guia-registro.html:19` |
| Pago de deuda existente | Un cliente inactivo sí puede pagar deuda. ADMINISTRADOR y VENDEDOR pueden registrar cobranzas, respetando distribución y saldos actuales. | `cobranzas/service/impl/PagoServiceImpl.java:23`, método `registrar` y rutas FIFO/GUIA/MANUAL |
| Pago que solo genera crédito | En reparto automático, para un cliente **inactivo** y distribución vacía se exige ADMINISTRADOR; VENDEDOR recibe 403. La condición no impone ese requisito general para clientes activos. | `PagoServiceImpl.java:107` |
| Pago mixto de un inactivo | Si parte cancela deuda y sobra crédito, la condición anterior no lo convierte en crédito puro: VENDEDOR puede hacerlo conforme a las reglas existentes. Manual exige suma exacta y no genera excedente. | `registrarAutomatico`, `normalizarManual`, `registrarManual` |
| Aplicación de crédito existente | ADMINISTRADOR y VENDEDOR pueden aplicarlo a deuda del mismo cliente, incluido inactivo, con los controles de guía/saldo/crédito existentes. LECTOR no escribe. | `cobranzas/service/impl/AplicacionCreditoServiceImpl.java`; integración existente `conciliacionC5Inactivo`, `LionsunSystemV1ApplicationIT.java:2363` |
| Operaciones históricas | La inactividad no constituye un bloqueo general de correcciones, anulaciones o reversiones. Siguen aplicándose sus permisos y restricciones propios; no se modifican aquí. | `GuiaServiceImpl`, `AnulacionGuiaServiceImpl`, `ReversionPagoServiceImpl` |
| Estado en listado y ficha | Listado incluye activos e inactivos. Ambos presentan el campo `activo` del DTO; no existe un estado visual alternativo ni un cambio optimista local. | `ClienteServiceImpl.listar/obtener`, `ClienteMapper`, plantillas de Clientes y Ficha |

No se encontró una discrepancia entre la advertencia de Angular para cobranzas de inactivos y el predicado backend: la restricción administrativa se refiere a **únicamente crédito**, no a cualquier excedente. Si el PO pretendiera otra regla, requeriría una aprobación separada; no se cambia automáticamente.

Esto verifica implementación por inspección, no demuestra ejecución SQL en este incremento. Existen pruebas de integración relacionadas en `LionsunSystemV1ApplicationIT` (incluidas conciliación de inactivos y carrera de cobros con 403 para crédito puro de inactivo); no se ejecutaron aquí.

## Significado de último pago

La ficha sigue usando `EstadoCuenta.ultimoPago`. `EstadoCuentaServiceImpl.java:70` llama a `PagoRepository.ultimoPorCliente`; su consulta (`PagoRepository.java:81`) excluye pagos con reversión y ordena por fecha de pago e ID descendentes. Se conserva monto, fecha efectiva y método. No se sustituye por fecha de aplicación ni por `ultimoPagoReal` del ranking de Inicio, que tiene otra semántica respecto a reversiones.

## Archivos de este incremento

Modificados:

- `frontend/src/app/clientes/clientes.ts`, `clientes.html`, `clientes.css`: reutilización del estado visual y ajuste de ancho en tablet.
- `frontend/src/app/clientes/ficha-cliente.ts`, `ficha-cliente.html`, `ficha-cliente.css`: presentación, cabecera propia, tarjetas e información detallada.
- `frontend/src/app/clientes/ficha-cliente.spec.ts`: expectativa del título actualizado al nombre recibido.
- `frontend/src/app/layout/layout.ts`, `layout.html`, `layout.css`: retirada de decoración y delegación de la cabecera de la ficha.
- `frontend/src/app/shared/icono.ts`: SVG ligeros de estado, edición, regreso y calendario.
- `dev/clientes-chrome.tests.mjs`, `dev/clientes-visual-chrome.mjs`: modo de ensayo de ficha y expectativas acordes al diseño.

Nuevos:

- `frontend/src/app/shared/estado-cliente.ts`: presentación compartida del estado.
- `dev/ficha-visual-chrome.mjs`: escenarios ficticios de ficha con toda API interceptada.
- `dev/UX-FICHA-CLIENTE-V1.md`: este informe.

No se eliminaron ni trasladaron archivos. No hay cambios productivos Java ni SQL.

## Verificación

- Angular en desarrollo compiló y sirvió los componentes actualizados en el servidor existente. Chrome real comprobó Ficha en 1280, 1024, 768, 375 y 320 px, sin desbordamiento de página. Se revisaron capturas de escritorio y móvil.
- Ensayo Ficha: cuatro KPI con deuda y crédito separados, último pago vigente distinto de uno revertido, pestañas/teclado, actualización de tres secciones iniciales y seis ya visitadas, paginación real de guías, href de guía por ID, pagos/aplicaciones/reversiones, fuentes e historial de crédito, datos, ausencia de último pago, vacío/error, cliente activo e inactivo, permisos ADMINISTRADOR/VENDEDOR/LECTOR, confirmación de estado sin marcar y regreso al listado. Resultado final OK, salida 0.
- Regresión del listado: búsquedas, filtros AND, paginación, 20/50/100, carga/vacío/error/reintento, navegación, roles y encabezados accesibles de tabla móvil. Resultado final OK, salida 0 en los mismos cinco tamaños.
- Todos los ensayos de navegador interceptan `/api/`, usan perfiles aislados y datos ficticios, y rechazan escrituras. No acceden a SQL ni validan saldos comerciales reales.
- Duración de escenarios finales, entre creación de carpeta y escritura de resultado: ficha 2,38 s; listado 9,42 s. Estas medidas excluyen apertura/cierre del proceso Chrome y no son tiempos de respuesta del backend real.
- `node --check` de los tres scripts y `git diff --check`: correctos.
- Las tablas financieras mantienen encabezados `scope=col`, foco visible, relación tab/panel y paginadores agrupados.

Se detectó y corrigió un desbordamiento del listado a 768 px causado por el nuevo ancho de las etiquetas SVG, sin relajar la aserción. En el ensayo de ficha se corrigieron dos problemas del propio ensayo: Cancelar estado debe volver a la ficha, conforme al formulario existente; y las comprobaciones tras recarga deben esperar las tres peticiones del documento nuevo para evitar observar el DOM anterior. No se cambiaron esos comportamientos de la aplicación ni se aumentaron timeouts.

Capturas y resultados ignorados por Git: `.local/ficha-visual-1796149293580/` y `.local/clientes-visual-1796149376613/`. Tras el ensayo de ficha solo se ajustó la altura mínima del rótulo KPI en móvil; no se repitieron cargas pesadas después de la caída de memoria. Las capturas son evidencia visual con datos ficticios.

## Límites, recursos y pendientes

Se midieron **309 MiB libres** con los servicios locales activos. No se lanzaron build de producción, runner unitario Angular, Maven ni integraciones SQL con ese margen. La expectativa modificada de `ficha-cliente.spec.ts` no se declara aprobada por el runner. Compilación de desarrollo y ensayos Chrome no sustituyen esas verificaciones.

No se pausaron ni reiniciaron servicios, ni se cambiaron límites o configuración Docker/WSL. Los recursos insuficientes y los incidentes SQL previos siguen fuera de este incremento visual.

Con recursos suficientes, desde `frontend`, ejecutar por separado:

```powershell
npm.cmd run build
npm.cmd test -- --include src/app/clientes/clientes.spec.ts --include src/app/clientes/ficha-cliente.spec.ts --include src/app/layout/layout.spec.ts
```

Desde la raíz, con Angular en 4200 y Chrome instalado en Windows:

```powershell
node dev/clientes-chrome.tests.mjs --visual-clientes
node dev/clientes-chrome.tests.mjs --visual-ficha
```

Revisión local: <http://localhost:4200/app/clientes>, abrir una ficha desde el listado. Backend y proxy existentes en 8484. Pendiente: ejecución de build/runner con RAM suficiente, validación visual del PO y pruebas SQL aisladas de las reglas auditadas antes de considerarlas verificadas en ejecución real.
