# Rediseño visual de Guías V1

Fecha: 01/12/2026. Rama: `feature/frontend-angular`. Alcance: presentación de búsqueda, nueva guía, selección de cliente y detalle. Sin commit ni push.

## Cambios visuales

- Guías utiliza una cabecera propia con título, contexto `PEN · America/Lima` y Nueva guía con SVG de suma, conservando el permiso original del enlace. La franja superior de escritorio deja de aparecer en estas tres vistas; la marca y el menú móvil permanecen.
- La búsqueda se agrupa en una tarjeta con selector segmentado Por número/Por cliente, estado activo, hover y foco. La ayuda de seis dígitos está dentro del formulario. Actualizar y Limpiar búsqueda comparten una fila secundaria. No se introdujo una consulta inicial general de guías.
- Los clientes encontrados se presentan en filas con SVG, nombre, documento y estado seleccionado; los resultados, estados y paginación siguen usando las mismas respuestas. La tabla de guías tiene separadores suaves, iconos discretos y badges de estado con texto.
- Nueva guía está centrada, con ancho máximo de 64 rem y tarjetas alineadas. Los campos se distribuyen en dos columnas en escritorio/tablet y una en celular. La selección de cliente muestra una confirmación visual; Cambiar cliente sigue visible. Los inactivos conservan el bloqueo de selección.
- El detalle agrupa número, estado, entrega y cliente en una tarjeta. Las acciones autorizadas permanecen visibles en esa zona. El botón de refresco se denomina Actualizar guía. Los tres KPI usan SVG existentes y acentos azul, ámbar y verde, con importes destacados. Datos de registro, aplicaciones/cobranzas y ajustes mantienen sus operaciones y contenido con secciones mejor delimitadas.
- Las tablas financieras conservan desplazamiento horizontal dentro de una región con foco cuando su contenido excede el ancho del móvil; la página no desborda. No se ocultaron columnas financieras.

## Archivos intervenidos en este incremento

Presentación de Guías:

- `frontend/src/app/guias/guias.html`
- `frontend/src/app/guias/guias.css`
- `frontend/src/app/guias/guia-registro.html`
- `frontend/src/app/guias/guia-registro.css`
- `frontend/src/app/guias/guia-detalle.html`
- `frontend/src/app/guias/guia-detalle.css`

Imports de presentación y layout:

- `frontend/src/app/guias/guias.ts`
- `frontend/src/app/guias/guia-registro.ts`
- `frontend/src/app/guias/guia-detalle.ts`
- `frontend/src/app/layout/layout.ts`
- `frontend/src/app/layout/layout.html`
- `frontend/src/styles.css`

Ensayos/documentación:

- `dev/clientes-chrome.tests.mjs`: opción de capturas en los escenarios existentes de Guías.
- `dev/guias-visual-chrome.mjs`: nuevo capturador y comprobaciones de layout.
- `dev/UX-GUIAS-V1.md`: este informe.

No se eliminaron ni trasladaron archivos. Los cambios anteriores en otras pantallas permanecen en el árbol de trabajo; no forman parte de este incremento.

## Comportamiento preservado

Los tres TypeScript de Guías solo incorporan el import y registro del componente Icono existente. Su contenido restante coincide con la copia previa al trabajo, normalizando únicamente finales de línea. Se compararon además los eventos de formulario/clic, controles, atributos disabled y bindings monetarios de las tres plantillas antes y después: se conservan.

El nuevo computed del layout solo identifica las tres vistas para distribuir sus encabezados; no decide permisos. Las pantallas de corrección y anulación mantienen su encabezado original.

No cambiaron servicios, DTO, rutas, endpoints, validaciones, cálculo financiero, creación de intentos, idempotencia, manejo de respuestas inciertas ni seguridad. No hubo cambios backend, SQL, migraciones, Docker ni cuentas reales. Inicio, Clientes y Ficha conservaron los hashes de todos sus archivos respecto al comienzo del incremento. El sidebar no se modificó.

## Verificación ejecutada

Se reutilizaron Angular en `http://localhost:4200` y los servicios existentes, sin reinicios. Las pruebas de Chrome interceptan toda API con datos ficticios y no contactan con backend/SQL.

```powershell
node dev/clientes-chrome.tests.mjs --detalle-guias --visual-guias
node dev/clientes-chrome.tests.mjs --registro-guias --visual-guias
node dev/clientes-chrome.tests.mjs --visual-ficha
node --check dev/clientes-chrome.tests.mjs
node --check dev/guias-visual-chrome.mjs
git -c core.safecrlf=false diff --check
```

- Compilación Angular de desarrollo: aprobada, con bundle actual servido. Al implementar la condición visual se detectó TS2345 por un título potencialmente indefinido; se corrigió el fallback y se repitieron los ensayos contra la compilación nueva. Las primeras verificaciones que recibieron el bundle anterior no se consideran aprobación del diseño nuevo.
- Búsqueda/detalle: OK, salida 0. Número con ceros, ocho guías simuladas más el caso con ceros, importes/saldos, vacío 404, búsqueda por cliente, conservación de contexto, paginación, ausencia de consultas por fila, enlaces por ID, crédito separado de aplicaciones e ingresos y cero escrituras simuladas.
- Nueva guía, ejecución final: OK, salida 0, 6,10 s. Acceso desde Guías como VENDEDOR, búsqueda de cliente, inactivo no seleccionable, formulario sin número automático, consulta antes de guardar, envío incierto, consulta sin adoptar automáticamente, reintento con misma clave y cuerpo, un único registro simulado, recibo confirmado, detalle y recarga sin repetir POST. La escritura de ese ensayo existe únicamente en memoria del mock, nunca en SQL.
- Regresión Inicio/Clientes/Ficha: OK, salida 0. KPI, SVG, cabeceras, pestañas, actualización, navegación, estado, errores y permisos frontend existentes conservados.
- Capturas y verificaciones de los flujos de Guías a **1440, 1280, 1024, 768, 375 y 320 px**. Se comprobó centrado de Nueva guía con medición del centro del contenedor, dos/una columnas, una sola etiqueta visible, un solo título, tres SVG financieros en detalle y ausencia de franja redundante en escritorio. Sin desbordamientos de página. Se inspeccionaron imágenes de escritorio, tablet y móvil.
- Tras detectar en la captura que la confirmación de cliente estrechaba su nombre en móvil, se cambió esa fila a una cuadrícula y se repitió el ensayo completo de nueva guía. No se relajaron assertions de permisos ni importes.
- Sintaxis de los scripts y `git diff --check`: aprobados. Comprobación estática de lógica/bindings y hashes de vistas aprobadas: correcta.

## Evidencias locales

- Búsqueda por número, resultado, búsqueda de clientes, cliente elegido, detalle y aplicaciones: `.local/guias-visual-1796156635280/`.
- Guías con botón Nueva guía, formulario centrado, resultados de clientes y selección final: `.local/guias-visual-1796156768989/`.
- Regresión de Inicio/Clientes/Ficha: `.local/ficha-visual-1796156904721/`.

Cada carpeta incluye capturas y `resultado.json`. El JSON del capturador describe sus etapas de layout; el éxito del flujo completo corresponde también a la salida 0 y al resultado final del lanzador. Las evidencias contienen exclusivamente datos ficticios y están ignoradas por Git.

## Recursos y pendientes

El runner unitario dirigido a Guías y Layout no se inició: control previo **904 MiB libres**, por debajo del mínimo operativo de 1000 MiB usado por la protección local. El build de producción tampoco se inició: **489 MiB libres** en su comprobación previa. No se declaran aprobados ni fallidos por código; se evitó lanzar cargas adicionales con presión de RAM. No se detuvieron servicios ni se cambiaron límites de recursos.

Con RAM suficiente, ejecutar secuencialmente desde `frontend`:

```powershell
npm.cmd run build
npm.cmd test -- --include src/app/guias/guias.spec.ts --include src/app/guias/guia-registro.spec.ts --include src/app/guias/guia-detalle.spec.ts --include src/app/layout/layout.spec.ts
```

Pendiente la aprobación visual del PO y esas verificaciones de producción/unitarias. No se realizaron integraciones SQL ni se registraron operaciones reales; los ensayos visuales no certifican saldos comerciales ni seguridad backend.

Para revisar: abrir `http://localhost:4200/app/guias`, alternar los modos de búsqueda, abrir el detalle desde un resultado y entrar a `/app/guias/nueva` con un rol ya autorizado. Las rutas `/app/guias/:id` conservan el identificador real de cada respuesta; no usar los IDs ficticios del ensayo como datos operativos.
