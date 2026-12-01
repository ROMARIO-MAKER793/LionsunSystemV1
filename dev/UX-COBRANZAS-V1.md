# Rediseño visual de Cobranzas V1

Fecha: 01/12/2026. Rama `feature/frontend-angular`. Sin commit ni push.

## Pantallas y presentación

- **Cobranzas**: encabezado propio, subtítulo y contexto monetario. Nueva cobranza es una acción azul noche con SVG y «Registrar dinero recibido»; Aplicar crédito existente utiliza acento verde y «Usar dinero recibido anteriormente». Conservan rutas y condiciones de permiso originales.
- Búsqueda compacta en tarjeta, resultados con SVG, nombre, documento disponible, estado y selección explícita. Se conservan búsqueda por nombre y paginación reales. Antes del historial se identifica el cliente seleccionado y se mantiene Actualizar.
- **Historial**: cada tarjeta conserva el pago original y destaca su importe, método, fecha efectiva, estado y registro técnico. Vigente/revertido tienen texto y SVG diferentes. Las aplicaciones permanecen en un desplegable secundario, con importes original/neto y compensaciones. Se conserva la advertencia de reversión y el acceso administrativo autorizado. No se agregan totales ni otro ingreso por crédito sobrante.
- **Nueva cobranza**: formulario centrado a un máximo de 64 rem, secciones de cliente, datos del pago y referencia/observaciones. Campos en dos columnas donde hay ancho y una en móvil. Confirmación explícita resaltada, acciones alineadas y aviso azul que identifica el registro de dinero nuevo.
- **Aplicar crédito existente**: título específico, subtítulo solicitado y aviso verde que aclara que utiliza dinero anterior y no registra ingresos. Secciones de cliente, guía de destino e importe/motivo; el crédito consultado se reubica arriba conservando su valor y significado. Confirmación resaltada con cliente, importe y guía. No se duplica el crédito mostrado.
- Se retiró la barra redundante solo de esas tres rutas; la marca y el menú móvil permanecen. El sidebar conserva su implementación.

El contrato actual ofrece **FIFO y prioridad GUIA** al registrar un pago. No existe una modalidad manual adicional en este formulario; no se inventó ni añadió. Las advertencias de prioridad, excedentes y crédito anterior se mantienen.

## Archivos de este incremento

Modificados:

- `frontend/src/app/cobranzas/cobranzas.html`
- `frontend/src/app/cobranzas/cobranzas.css`
- `frontend/src/app/cobranzas/cobranzas.ts`
- `frontend/src/app/cobranzas/registro-cobranza.html`
- `frontend/src/app/cobranzas/registro-cobranza.ts`
- `frontend/src/app/cobranzas/aplicacion-credito.html`
- `frontend/src/app/cobranzas/aplicacion-credito.css`
- `frontend/src/app/cobranzas/aplicacion-credito.ts`
- `frontend/src/app/layout/layout.html`
- `frontend/src/app/layout/layout.ts`
- `dev/clientes-chrome.tests.mjs`
- `dev/cobranzas-registro-chrome.mjs`
- `dev/credito-chrome.mjs`

Nuevos:

- `frontend/src/app/cobranzas/operacion-cobranza.css`: presentación compartida únicamente por registro y crédito.
- `dev/cobranzas-visual-chrome.mjs`: datos ficticios y captura/comprobación de las vistas.
- `dev/UX-COBRANZAS-V1.md`: este informe.

El CSS base `registro-cobranza.css`, que también utiliza Reversión, **no se modificó en este incremento**. Se añadió una hoja separada para evitar extender el rediseño a esa operación. No se eliminaron ni trasladaron archivos. El árbol ya tenía cambios de incrementos anteriores, que se conservaron.

## Comportamiento preservado

Los tres TypeScript financieros solo agregan el componente Icono y, en registro/crédito, la referencia a la nueva hoja de estilos. Normalizando esos metadatos y finales de línea, su contenido coincide con la copia previa. Se compararon también los eventos de clic/cambio/envío, controles de formulario, atributos disabled y bindings financieros de las plantillas: permanecen iguales.

El método añadido al layout identifica exclusivamente las tres rutas de presentación. No autoriza operaciones ni cambia rutas. La vista de reversión mantiene su layout anterior.

No se modificaron servicios, endpoints, DTO, reglas de distribución, importes, crédito disponible, permisos, auditoría, reversiones, validaciones, bloqueo de intentos ni idempotencia. No se modificaron backend, SQL, migraciones o Docker. Los archivos de Inicio, Clientes, Ficha y Guías conservaron sus hashes respecto al comienzo del trabajo.

## Verificaciones completadas

Se reutilizó Angular en `http://localhost:4200` sin reiniciar servicios. Toda API de los ensayos Chrome se intercepta con datos ficticios; ninguna escritura llega al backend o a SQL.

```powershell
node dev/clientes-chrome.tests.mjs --visual-cobranzas
node dev/clientes-chrome.tests.mjs --cobranzas
node dev/clientes-chrome.tests.mjs --registro-cobranzas --capturar-cobranzas
node dev/clientes-chrome.tests.mjs --credito-existente --capturar-cobranzas
node dev/clientes-chrome.tests.mjs --reversion-pagos
node --check dev/clientes-chrome.tests.mjs
node --check dev/cobranzas-visual-chrome.mjs
node --check dev/cobranzas-registro-chrome.mjs
node --check dev/credito-chrome.mjs
git -c core.safecrlf=false diff --check
```

- **Compilación de desarrollo aprobada.** Durante las ediciones se registró NG2008 mientras aún no existía la nueva hoja referenciada. Tras crearla y notificar nuevamente el cambio de sus componentes, Angular completó la compilación. Los ensayos visuales verificaron las cabeceras nuevas para evitar dar por aprobada una compilación anterior.
- **Visual de Cobranzas: OK, salida 0.** Sin cliente, búsqueda, selección, documentos, pagos vigentes y revertidos, aplicaciones desplegadas, cliente sin pagos, error/reintento y accesos de ADMINISTRADOR/VENDEDOR/LECTOR. Sin escrituras.
- **Lectura de cobranzas: OK, salida 0, 4,04 s.** Importes originales 80, 150, 100/200 y 170 en fixtures, sin convertir el crédito en un segundo ingreso, sin consultas por fila ni almacenamiento financiero del navegador.
- **Nueva cobranza: OK, salida 0.** FIFO, prioridad GUIA, recibos v1/v2/v4, aplicaciones parciales, crédito nuevo separado, respuesta perdida, GET sin adoptar éxito, mismo cuerpo/clave con CSRF renovado, doble envío, acceso de consulta LECTOR sin formulario de escritura, teclado y cierre de sesión. Tres registros ficticios en memoria y cuatro intentos POST simulados; cero registros reales.
- **Crédito existente: OK, salida 0, 5,61 s en la ejecución final.** Selección explícita de guía, foco/teclado, motivo/confirmación, bloqueo del envío incierto, consulta sin adoptar resultado y replay del mismo intento. Una aplicación ficticia en dos intentos; ninguna cobranza nueva.
- **Reversión: OK, salida 0.** Regresión existente con doble envío, resultado incierto, consulta, replay, compensaciones y denegación de formulario a VENDEDOR/LECTOR. No se cambió su lógica ni presentación propia.
- **Responsive**: etapas de captura a 1440, 1280, 1024, 768, 375 y 320 px. Una etiqueta monetaria visible, un título, ausencia de barra redundante en escritorio, formularios centrados, controles de formulario con dimensiones visibles y sin desbordamiento de página. Se inspeccionaron las imágenes de escritorio, tablet y móvil de las tres pantallas y confirmaciones.
- Se corrigieron dos detalles detectados en capturas: salto innecesario del texto Buscar clientes y distribución de los paginadores móviles. Se repitieron después los escenarios afectados con capturas finales.
- Sintaxis de los cuatro scripts, comparación estática de comportamiento y `git diff --check`: aprobados.

Los ensayos visuales no certifican cuentas comerciales reales, seguridad del backend ni integración SQL. Los fixtures se mantienen exclusivamente en herramientas de prueba; no se añadieron datos ficticios a los componentes productivos.

## Evidencias finales

- `.local/cobranzas-visual-1796158353507/`: pantalla principal, resultados, historial, pago revertido, aplicaciones y cliente sin pagos.
- `.local/cobranzas-visual-1796158403332/`: nueva cobranza, cliente, confirmación, prioridad GUIA, resultado incierto y recibo.
- `.local/cobranzas-visual-1796158428148/`: aplicación de crédito, guías y confirmación.

Cada carpeta incluye PNG y `resultado.json` de las etapas de layout. La salida 0 y el resultado final del lanzador verifican además el flujo completo. Las evidencias están ignoradas por Git y contienen datos ficticios.

## Recursos y verificaciones pendientes

El control previo del runner unitario midió **357 MiB de RAM libres**, por debajo del umbral operativo de 1000 MiB de la protección local. No inició las pruebas unitarias de Cobranzas y Layout. Con esa presión de memoria tampoco se lanzó el build de producción. No se presentan como aprobados ni fallidos por código. La compilación de desarrollo y los ensayos de navegador sí se completaron.

No se detuvieron ni reiniciaron servicios para liberar memoria. No se instalaron dependencias ni se borraron archivos. No se ejecutaron integraciones SQL.

Cuando exista margen de RAM suficiente, desde `frontend`, ejecutar secuencialmente:

```powershell
npm.cmd run build
npm.cmd test -- --include src/app/cobranzas/cobranzas.spec.ts --include src/app/cobranzas/registro-cobranza.spec.ts --include src/app/cobranzas/aplicacion-credito.spec.ts --include src/app/cobranzas/reversion-pago.spec.ts --include src/app/layout/layout.spec.ts
```

Pendientes: ese build, runner unitario y aprobación visual del PO. Revisar en localhost `/app/cobranzas`, `/app/cobranzas/nueva` y `/app/cobranzas/aplicar-credito` con un usuario ya autorizado. No se configuraron identidades ni datos operativos nuevos.

## Estado Git

Rama `feature/frontend-angular`, cambios pendientes sin staging. No hubo commit ni push ni cambios en main. No se inició otro incremento.
