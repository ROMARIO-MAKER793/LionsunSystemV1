# UX-VISUAL-02 — Jerarquía y distribución de Inicio

Fecha: 01/12/2026. Rama: `feature/frontend-angular`. Segunda iteración sobre los cambios visuales previos, que siguen pendientes de commit.

## Cambios

- Inicio financiero tiene un único `h1`: **Resumen comercial**, seguido de **Una mirada clara a tus ventas y cobranzas.**
- Se elimina de esta vista la cabecera duplicada «ESPACIO DE TRABAJO / Inicio» y el rótulo lateral. El enlace Inicio del menú se conserva para navegar.
- La barra contextual de escritorio se integra en la cabecera de Inicio mediante «Fechas de Lima · PEN». Se mantiene la barra de marca y menú en móvil. Las demás pantallas conservan su cabecera.
- Actualizar permanece en la cabecera, junto al contexto. Conserva exactamente su llamada a `cargar()`.
- Selector segmentado con botones blancos y borde, activo azul noche, hover azul suave y foco visible. Mantiene `aria-pressed`, acciones y rangos existentes.
- El período aplicado acompaña al selector. Los campos de fechas aparecen en una fila separada cuando se selecciona Fechas; las validaciones y el submit se conservan.
- Se reduce el espacio vertical antes de las métricas. En el ensayo final de 1280 px, los KPI empiezan aproximadamente a 185 px del borde superior de la ventana.
- Tarjetas con fondos de color muy suaves, degradados discretos, iconos mayores y sombras. Antigüedad y movimientos tienen acentos diferenciados.
- Banner sin texto ni acciones: de 150 a 64 px en escritorio y de 100 a 48 px en móvil. Permanece después de las métricas.
- VENDEDOR conserva la vista operativa y sus accesos existentes; su título pasa a ser `h1` al eliminar la cabecera del contenedor.

No se modificaron servicios HTTP, endpoints, guardas, roles, cálculos, filtros financieros, caché, idempotencia, backend, SQL ni Docker en esta iteración. No se añadieron dependencias ni funciones de V2.

## Archivos de esta iteración

Modificados, conservando los cambios anteriores:

1. `frontend/src/app/layout/layout.ts`: señal de presentación derivada del título para reconocer Inicio.
2. `frontend/src/app/layout/layout.html`: cabecera y barra contextual específicas por vista.
3. `frontend/src/app/layout/layout.css`: espacio del lateral y cabecera compacta de Inicio, manteniendo el menú móvil.
4. `frontend/src/app/layout/layout.spec.ts`: expectativa actualizada para que Inicio delegue el título al componente de contenido; conserva verificaciones de identidad, navegación y logout.
5. `frontend/src/app/inicio/inicio.html`: jerarquía, contexto, posición de Actualizar y agrupación de filtros.
6. `frontend/src/app/inicio/inicio.css`: disposición, selector, tarjetas y banner.

Nuevos:

7. `dev/inicio-visual-chrome.mjs`: ensayo visual con Chrome y API ficticia interceptada por CDP.
8. `dev/UX-VISUAL-02.md`: este informe.

No se eliminaron ni trasladaron archivos. El resto de cambios previos de UX-VISUAL-01 se conserva.

## Verificación realizada

- El Angular que ya estaba en 4200 sirve el nuevo código: `/login` y `/main.js` respondieron HTTP 200; el bundle contiene la nueva cabecera y la condición de Inicio.
- Chrome real, con perfil aislado y **todas las llamadas `/api/` interceptadas**, aprobado en 1280, 1024, 768, 375 y 320 px. No hay desbordamiento horizontal, cabecera duplicada ni texto en el banner. Hay un título principal y Actualizar permanece antes de los KPI.
- Se conservan los cuatro importes/cantidades ficticios de las respuestas. El cambio de período actualiza la selección y Actualizar solicita las tres consultas existentes. El error 503 no se transforma en indicadores con deuda cero.
- Se comprobó foco visible de teclado en el selector, controles de 44 px o más y cierre del menú móvil mediante Escape con recuperación del foco.
- ADMINISTRADOR y LECTOR muestran los KPI con respuestas simuladas; VENDEDOR conserva su vista operativa y no emite solicitudes de reportes. Esto comprueba el comportamiento de UI, no constituye una nueva prueba de autorización real del backend.
- Ejecución final del ensayo: aproximadamente 5,3 s, sin fallos. El Chrome creado por el ensayo se cerró al finalizar.
- Sintaxis del lanzador con `node --check` y `git diff --check`: correctos.

Capturas y resultado final de esta sesión, ignorados por Git: `.local/inicio-visual-1796141770352/`, archivos `inicio-1280.png`, `inicio-375.png`, `inicio-320.png` y `resultado.json`. Contienen exclusivamente datos ficticios. No se deben confundir con saldos ni aceptación financiera de Lionsun.

## Compilación y límites

Compilación y renderizado de **desarrollo** comprobados mediante el servidor Angular existente y Chrome. No se lanzó otro servidor.

Build de producción y suite unitaria Angular: **no ejecutados en esta iteración**. Se observaron 916 MiB libres antes del ensayo y 676 MiB en una muestra posterior. Con el incidente SQL reciente y servicios locales activos, se evitó añadir una compilación pesada. No se presentan la suite anterior ni el build anterior como evidencia de este incremento. La expectativa modificada de `layout.spec.ts` aún requiere ejecución por el runner de Angular.

No se ejecutaron integraciones SQL ni se registraron operaciones. Tampoco se modificó ni reinició ningún servicio en esta iteración.

## Revisión local

Frontend activo: <http://localhost:4200/app>. Backend existente: `http://localhost:8484`, a través del proxy Angular. Entrar con la cuenta habitual y recargar la página para ver la versión servida. Los comandos habituales y prerrequisitos siguen en `dev/UX-VISUAL-01.md` y `dev/DEV-LOCAL-01.md`.

Para repetir el ensayo, con Angular disponible y recursos suficientes, desde la raíz de Windows con Chrome instalado:

```powershell
node dev/inicio-visual-chrome.mjs
```

No requiere backend ni SQL; no introduce credenciales reales ni escribe operaciones. El perfil y las capturas se guardan bajo `.local/`.

Con memoria suficiente, desde `frontend`, ejecutar secuencialmente:

```powershell
npm.cmd run build
npm.cmd test
```

## Pendientes

Completar build de producción y suite Angular en condiciones de recursos adecuadas. Validación visual del PO con sus datos y trabajadores, sin registrar operaciones para probar estilos. Tercera iteración opcional: fotografía/branding del banner y ajustes finos de densidad y tamaño de texto tras esa revisión. No se proponen nuevas funciones financieras.

Sin commit ni push.
