# Ajuste final de encabezados de Clientes y Ficha

Fecha: 01/12/2026. Rama `feature/frontend-angular`. Sin commit ni push.

## Cambio localizado

- El layout utiliza sus condiciones de vista existentes para ocultar la franja superior de escritorio solo en listado y ficha. Su etiqueta anterior no se renderiza en esas vistas; así no quedan duplicados ni un espacio reservado para la franja.
- Se mantiene la barra móvil de marca y menú para conservar la navegación.
- Clientes: título y subtítulo a la izquierda; `PEN · America/Lima` junto a Nuevo cliente a la derecha. La condición de permiso del enlace no cambió.
- Ficha: Volver a clientes a la izquierda; etiqueta y Actualizar ficha a la derecha. En móvil la agrupación admite salto de fila. A 320 px el botón pasa completo a otra fila para conservar su texto sin partirlo.
- La etiqueta comparte una clase CSS ligera entre ambas vistas, con los mismos valores de presentación de la etiqueta aprobada de Inicio. No se modificó ningún archivo de Inicio.
- El contenido bajo la cabecera conserva tarjetas, iconos, tablas, filtros, formularios, pestañas, acciones y cálculos. No hubo cambios de TypeScript productivo, servicios, backend, seguridad, DTO, rutas, SQL ni Docker.

## Archivos de este ajuste

Presentación:

- `frontend/src/app/layout/layout.html`
- `frontend/src/app/layout/layout.css`
- `frontend/src/app/clientes/clientes.html`
- `frontend/src/app/clientes/clientes.css`
- `frontend/src/app/clientes/ficha-cliente.html`
- `frontend/src/app/clientes/ficha-cliente.css`
- `frontend/src/styles.css`

Ensayos y documentación:

- `dev/clientes-visual-chrome.mjs`: etiqueta única y visible, alineación, ausencia de barra redundante y conservación del contexto original en el formulario de alta.
- `dev/ficha-visual-chrome.mjs`: comparación de diez propiedades CSS de la etiqueta contra Inicio, alineación junto a Actualizar ficha y ausencia de duplicaciones.
- `dev/UX-ENCABEZADOS-CLIENTES-FICHA.md`: este informe.

Se conservaron los cambios de iteraciones anteriores que ya estaban en el árbol de trabajo. No se eliminaron ni trasladaron archivos.

## Verificación real en navegador

Se utilizaron Angular en `http://localhost:4200` y Chrome real, secuencialmente, sin reiniciar servicios:

```powershell
node dev/clientes-chrome.tests.mjs --visual-ficha
node dev/clientes-chrome.tests.mjs --visual-clientes
node --check dev/ficha-visual-chrome.mjs
node --check dev/clientes-visual-chrome.mjs
git -c core.safecrlf=false diff --check
```

- Ficha, después del último ajuste del botón: OK, salida 0, 8,21 s. El ensayo abre Inicio, Clientes y Ficha; comprueba cinco tamaños (1280, 1024, 768, 375, 320 px), SVG y KPI, pestañas, actualización, navegación, permisos frontend y ausencia de desbordamientos. Las diez propiedades de la etiqueta coinciden con Inicio.
- Listado: OK, salida 0, 5,49 s. Cinco tamaños sin desbordamiento, alineación de etiqueta/botón en escritorio, filtros combinados, paginación, estados y navegación conservados. El formulario de alta ajeno al ajuste conserva el contexto del layout anterior.
- Se inspeccionaron las capturas de las tres pantallas en escritorio y móvil, incluido el resultado final a 320 px. La etiqueta permanece visible, única, y los controles accesibles.
- Los hashes SHA-256 de todos los archivos de Inicio antes y después son idénticos. También son idénticos los archivos PNG de Inicio a 1280 y 375 px frente a la evidencia anterior (`.local/ficha-visual-1796152722864/`), con el mismo conjunto de datos ficticios. Esto acredita que esa vista no cambió en los escenarios capturados.
- Sintaxis de los dos scripts y `git diff --check`: aprobados.

Estos ensayos interceptan toda API y usan datos ficticios en perfiles aislados. No escriben datos ni acceden a SQL; no validan cuentas comerciales ni permisos backend. No se ejecutaron build de producción ni runner unitario Angular en este ajuste pequeño de layout; continúan pendientes desde la iteración previa por el margen limitado de memoria de la laptop. La compilación del servidor de desarrollo y los ensayos de navegador sí se completaron.

## Evidencias

- Final de Inicio y Ficha: `.local/ficha-visual-1796155038158/`, `referencia-inicio-1280.png`, `referencia-inicio-375.png`, `ficha-1280.png`, `ficha-375.png`, `ficha-320.png` y `resultado.json`.
- Clientes: `.local/clientes-visual-1796154998187/`, `clientes-1280.png`, `clientes-375.png`, `clientes-320.png` y `resultado.json`.

Revisión del PO: entrar a `http://localhost:4200/app/clientes` y abrir una ficha desde el listado. Pendiente solamente la aprobación visual del PO para este ajuste; las comprobaciones técnicas generales no ejecutadas se distinguen arriba. No se inició otro incremento.
