# UX-CLIENTES-V1 — Rediseño del listado de Clientes

Fecha: 01/12/2026. Rama: `feature/frontend-angular`. Sin commit ni push. Se conserva el trabajo anterior del árbol.

## Interfaz

- Un único título **Clientes** y subtítulo **Consulta y administra tus clientes**. La cabecera genérica del layout se omite solo en este listado. El rótulo del lateral y las cabeceras de otras vistas permanecen.
- **Nuevo cliente** es un enlace de navegación con apariencia de botón primario azul e icono SVG de suma, alineado a la derecha en escritorio. Conserva `/app/clientes/nuevo` y `puedeCrear()`; ADMINISTRADOR y VENDEDOR lo ven, LECTOR no.
- Búsqueda por nombre parcial y documento exacto, Buscar primario y Limpiar secundario. Las acciones mantienen los métodos originales.
- **Actualizar** permanece visible en la cabecera del listado y llama al mismo `cargar(true)`. Durante carga sigue deshabilitado.
- Tabla con nombres completos enlazados a `/app/clientes/:id`, documento y estados Activo/Inactivo con indicador discreto y texto explícito. Se reutilizan tipografía, tokens, radios y SVG existentes.
- Paginación integrada en el pie del listado, disponible también en vacío/error/carga con las mismas restricciones de botones. Se conservan Anterior, Siguiente y 20/50/100; no se inventan totales.
- En móvil, las mismas filas se presentan como tarjetas compactas. No se duplica la tabla ni se ocultan documentos, enlaces o estados. Los encabezados permanecen accesibles aunque se oculten visualmente.

No se añaden saldos, columnas financieras ni datos ficticios a la aplicación. Los datos siguen viniendo exclusivamente del servicio existente. Los ejemplos del ensayo están en `dev/` y no forman parte del frontend desplegable.

## Contratos y comportamiento conservados

`ClientesService`, DTOs, endpoints, rutas, guards y métodos de negocio de `Clientes` no se modifican. Nombre y documento siguen combinándose; el documento continúa enviándose con el parámetro API existente `dni`. No se agrega un filtro de activos: se incluyen activos e inactivos.

Se mantienen consulta inicial, cancelación, deduplicación, estado de sesión, paginación real, tamaño seleccionado y reinicio a página cero al buscar/cambiar tamaño/limpiar. Siguiente conserva la regla existente basada en la cantidad recibida; no se introduce un contrato `hasNext` distinto. No hay consultas nuevas por fila.

No se modificaron backend, reglas financieras, permisos, migraciones, Docker ni configuración de producción. Tampoco se detuvieron o reiniciaron servicios en este incremento.

## Archivos

Modificados:

1. `frontend/src/app/clientes/clientes.html`: cabecera, búsqueda, estados, tabla y pie.
2. `frontend/src/app/clientes/clientes.css`: estilos propios del listado y adaptación móvil.
3. `frontend/src/app/clientes/clientes.ts`: únicamente importación del componente SVG.
4. `frontend/src/app/clientes/clientes.spec.ts`: se añaden a los casos de roles existentes las comprobaciones del enlace de alta.
5. `frontend/src/app/layout/layout.ts`: señal de presentación para reconocer el listado de Clientes.
6. `frontend/src/app/layout/layout.html`: delegación de la cabecera de este listado a su componente.
7. `frontend/src/app/shared/icono.ts`: iconos de suma y búsqueda; se conservan los iconos anteriores.
8. `dev/clientes-chrome.tests.mjs`: modo `--visual-clientes` y actualización de dos selectores de Limpiar del listado; los demás escenarios conservan su comportamiento.

Nuevos:

9. `dev/clientes-visual-chrome.mjs`: simulación y ensayo del listado, reutilizando el controlador Chrome existente.
10. `dev/UX-CLIENTES-V1.md`: este informe.

No se trasladaron ni eliminaron archivos. Las herramientas y resultados temporales de `.local/` están excluidos de Git.

## Verificación ejecutada

**Desarrollo Angular y Chrome: correctos.** El servidor existente compiló y sirvió las plantillas, estilos e iconos actualizados; el navegador los renderizó en 1280, 1024, 768, 375 y 320 px. Sin desbordamiento horizontal de página ni tabla. Se revisaron visualmente las capturas de escritorio, móvil y pie móvil.

El ensayo final usa exclusivamente HTTP simulado, con todas las peticiones `/api/` interceptadas. No accede a backend/SQL, no inicia sesión con credenciales reales y rechaza escrituras. Escenarios:

- Nombre parcial, documento exacto con ceros iniciales y filtros combinados AND, incluido desacuerdo entre filtros que devuelve vacío.
- Limpiar y Actualizar; se conservan los parámetros API.
- Página siguiente, regreso y tamaños 20/50/100, con reinicio a página cero.
- Carga con Actualizar/paginación deshabilitados; vacío; error 503 sin revelar el cuerpo privado simulado; reintento.
- Apertura de ficha y formulario de nuevo cliente, cancelando sin guardar.
- ADMINISTRADOR, LECTOR y VENDEDOR, con visibilidad de alta según permisos existentes.
- Foco visible por teclado y árbol de accesibilidad de Chrome: la tabla móvil conserva su rol y tres encabezados de columna.
- Nombres largos, estados activo/inactivo y ausencia de importes en el listado.

Resultado: `OK`, salida 0. Los escenarios del ensayo final tardaron 8,56 s entre la creación de su carpeta de resultados y la escritura del resultado. Capturas y JSON: `.local/clientes-visual-1796147083932/`. Contienen exclusivamente información ficticia y no validan datos comerciales reales.

Sintaxis de siete fuentes Angular: correcta mediante TypeScript, `parseTemplate` y PostCSS. `node --check` de ambos scripts Chrome y `git diff --check`: correctos. No se instalaron dependencias.

## Verificaciones pendientes por recursos

El intento protegido de **build de producción no llegó a iniciarse**: se detectaron 469 MiB libres, por debajo del umbral de arranque de 1.000 MiB. No es un fallo de compilación ni un build aprobado. No se pausaron los servicios; en el incremento anterior esa pausa tampoco había liberado memoria suficiente.

La suite unitaria Angular no se ejecutó en este incremento por el mismo margen insuficiente. Las nuevas aserciones de `clientes.spec.ts` están preparadas y revisadas sintácticamente; no se presentan como aprobadas por el runner. Las pruebas de navegador sí se ejecutaron, pero no sustituyen toda la suite ni una integración SQL.

Con recursos suficientes, ejecutar por separado desde `frontend`:

```powershell
npm.cmd run build
npm.cmd test -- --include src/app/clientes/clientes.spec.ts --include src/app/layout/layout.spec.ts
```

Para repetir el ensayo visual, desde la raíz en Windows con Chrome instalado y Angular disponible:

```powershell
node dev/clientes-chrome.tests.mjs --visual-clientes
```

## Revisión local

Abrir <http://localhost:4200/app/clientes> con la cuenta habitual y recargar para ver la versión actual. Se reutilizan Angular en 4200, backend en 8484 y el proxy existente. No se crearon usuarios ni configuraron identidades reales.

Pendiente: completar build de producción y runner unitario cuando se recupere margen de memoria, y aceptación visual del PO con sus registros reales. No se inicia otra fase ni se añaden funciones al listado.
