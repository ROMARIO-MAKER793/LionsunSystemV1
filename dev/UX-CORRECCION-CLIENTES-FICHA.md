# Corrección visual de Clientes y Ficha

Fecha: 01/12/2026. Incremento exclusivamente de presentación, sin commit ni push.

## Resultado y alcance

Se abrió Inicio en Chrome real desde localhost y se utilizó su implementación como referencia: cuatro tarjetas con iconos SVG de 46,39 px, acentos azul, verde, ámbar y morado, degradados suaves, radio de 20 px, sombras y cifras de peso 750.

La ficha utiliza esa misma presentación. El nombre recibido del cliente conserva el encabezado principal; en estados sin datos se sustituyó el título genérico por un encabezado accesible no visible. Se compactaron cabecera y acciones, se reforzó el selector de pestañas y se adaptaron las tarjetas a filas con icono lateral en celulares de hasta 430 px. Los valores, formatos monetarios, fechas y significado de los indicadores conservan sus bindings existentes. Los subtextos aclaran deuda, crédito sin aplicación automática y guías pendientes.

El listado aprobado no se volvió a rediseñar. Los textos «ESPACIO DE TRABAJO» y «Gestión de ventas y cobranzas» ya estaban retirados del layout existente: se verificó su ausencia renderizada sin añadir otra modificación al padre compartido. Se conserva el contexto monetario y horario, con su comportamiento responsive existente. Sidebar, rutas y acciones siguen disponibles según los permisos frontend existentes.

## Archivos de esta corrección

- `frontend/src/app/clientes/ficha-cliente.html`: presentación de cabecera, SVG y contexto de tarjetas.
- `frontend/src/app/clientes/ficha-cliente.css`: jerarquía compacta, tarjetas equivalentes a Inicio, pestañas y responsive.
- `frontend/src/app/shared/icono.ts`: icono SVG de monedas en el componente ligero existente.
- `dev/ficha-visual-chrome.mjs`: visita a Inicio, comparación de estilos computados, comprobación de cuatro SVG visibles, ausencia de textos, acciones y capturas de tarjetas completas.
- `dev/UX-CORRECCION-CLIENTES-FICHA.md`: este informe.

La rama ya contenía otros cambios visuales de incrementos anteriores; se conservaron. No se modificaron en este incremento el listado productivo, backend, endpoints, DTO, permisos, lógica financiera, migraciones ni Docker. No se eliminaron ni trasladaron archivos.

## Verificaciones ejecutadas

Con Angular ya servido en `http://localhost:4200` y Chrome instalado:

```powershell
node dev/clientes-chrome.tests.mjs --visual-ficha
node dev/clientes-chrome.tests.mjs --visual-clientes
node --check dev/ficha-visual-chrome.mjs
node --check dev/clientes-visual-chrome.mjs
node --check dev/clientes-chrome.tests.mjs
git -c core.safecrlf=false diff --check
```

- Ficha: OK, salida 0; duración del comando 9,76 s. Se visitaron Inicio, Clientes y Ficha. Comparación automática de ocho propiedades por tarjeta contra Inicio: color, fondo del icono, tamaño del contenedor, fondo, radio, sombra, tamaño y peso del valor. Cuatro SVG visibles confirmados. Se comprobaron pestañas, teclado, actualizar, paginación, enlaces, pagos/aplicaciones/reversiones presentados, crédito separado, datos, vacío/error, ausencia de último pago, activos/inactivos, confirmación sin aceptar y permisos frontend de ADMINISTRADOR/VENDEDOR/LECTOR.
- Listado: OK, salida 0; duración del comando 5,59 s. Búsquedas por nombre/documento/ambos mediante AND, limpiar, actualizar, anterior/siguiente, tamaños 20/50/100, carga/vacío/error/reintento, navegación a ficha/alta sin guardar, roles, foco y encabezados accesibles.
- Ambos ensayos comprobaron 1280, 1024, 768, 375 y 320 px sin desbordamiento de página. Se capturaron escritorio y móvil y se inspeccionaron imágenes de Inicio, listado y ficha, incluidas las cuatro tarjetas completas en móvil. Las acciones permanecen en el flujo de la página; no se escondieron en menús nuevos.
- Sintaxis de los tres scripts y `git diff --check`: correctos.

Los ensayos usan los componentes reales compilados por el servidor Angular existente y respuestas API ficticias interceptadas en perfiles Chrome aislados. Rechazan escrituras; no acceden a SQL ni demuestran exactitud de saldos comerciales o seguridad del backend. Los datos simulados solo están en las herramientas de prueba, no se añadieron al frontend productivo.

## Evidencias locales

Referencia y resultado final de ficha: `.local/ficha-visual-1796152722864/`.

- `referencia-inicio-1280.png`, `referencia-inicio-375.png`.
- `ficha-1280.png`, `ficha-375.png`, `ficha-320.png`.
- `tarjetas-ficha-1280.png`, `tarjetas-ficha-375.png`, `tarjetas-ficha-320.png`.
- `resultado.json`, con los estilos computados y comprobaciones.

Listado: `.local/clientes-visual-1796152740509/`, capturas de listado y pie a 1280/375/320 px y `resultado.json`.

La comparación inicial, antes del ajuste de tarjetas, quedó en `.local/ficha-visual-1796152508965/`. Las evidencias y perfiles locales están ignorados por Git.

## Recursos y pruebas pendientes

El build de producción no se inició: el control previo midió **498 MiB de RAM libres**, por debajo del mínimo operativo de 1000 MiB definido para este ensayo. El runner unitario Angular tampoco se inició con esa presión de memoria. No se declaran aprobados ni fallidos por código. No se pausaron ni reiniciaron servicios para este incremento.

La medición de disco mediante CIM con acceso al host mostró **206 794 989 568 bytes libres (192,59 GiB)** en C:. No existe un déficit de espacio demostrado para este intento; no se borraron archivos ni dependencias. Una consulta de disco sin acceso suficiente no se utilizó como evidencia de falta de espacio.

Con RAM suficiente y sin presión sobre SQL, ejecutar secuencialmente desde `frontend`:

```powershell
npm.cmd run build
npm.cmd test -- --include src/app/clientes/clientes.spec.ts --include src/app/clientes/ficha-cliente.spec.ts --include src/app/layout/layout.spec.ts
```

Pendientes: build de producción, runner unitario dirigido y aprobación visual del PO. La validación de cuentas comerciales e integraciones SQL corresponde a otro ensayo autorizado; no forma parte de esta corrección visual. No se afirma preparación integral para producción.

## Revisión local y Git

Entrar a `http://localhost:4200/app/clientes` y abrir una ficha desde el listado. Se reutilizaron los servicios locales existentes; no se cambiaron puertos ni proxy (backend local en 8484).

Rama de trabajo: `feature/frontend-angular`. Cambios pendientes sin staging, sin commit y sin push. No se modificó `main`.
