# UX-VISUAL-01 — Primera iteración visual Angular

Fecha: 01/12/2026. Rama: `feature/frontend-angular`.

## Alcance

Primera aplicación de la dirección minimalista aprobada: azul noche institucional, superficies blancas, fondo gris claro, acentos azules, tipografía del sistema, tarjetas redondeadas y sombras suaves. Se trabajó sobre los lineamientos escritos; no se recibió una imagen de maqueta para realizar una comparación exacta.

- Layout: lateral con iconos y estado activo, cabecera clara, título visible también en móvil y menú nativo modal con cierre y recuperación del foco.
- Inicio: cuatro KPI existentes con SVG decorativos, filtros segmentados, antigüedad y movimientos en tarjetas. Las explicaciones de período, deuda actual y reversiones se conservan.
- Banner: composición SVG abstracta, sin nombre, cifras, enlaces ni botones. Está después de los indicadores para dar prioridad a la información. El contenedor `.banner-visual` de `frontend/src/app/inicio/inicio.html` permite sustituir el SVG por una fotografía de producto en otra iteración. Es decorativo y se excluye de lectores de pantalla.
- Inicio de VENDEDOR: accesos a las mismas rutas de Clientes, Guías y Cobranzas disponibles en la navegación; se retira el texto obsoleto de módulos pendientes. No se solicitan reportes administrativos.
- Clientes, guías, cobranzas y reportes: colores y radios compartidos, formularios, resúmenes y tablas; las tablas anchas conservan su región de desplazamiento con teclado.
- Acceso: presentación y formulario adaptados al tema. No se modifican sesión, contraseña, CSRF ni mensajes del servicio.

No se modificaron servicios de datos, rutas, guards, contratos HTTP, reglas de saldos, crédito, idempotencia, entidades, SQL, Flyway, configuración Docker ni permisos de Body Secret. No se añadieron dependencias, fuentes remotas ni librerías de iconos.

## Base reutilizable

`frontend/src/styles.css` define colores semánticos, espaciados, radios y sombra. Los estilos de las pantallas utilizan estas variables, conservando sus disposiciones y reglas responsive. `shared/icono.ts` contiene SVG pequeños que heredan el color; son decorativos y los botones/enlaces mantienen su texto accesible. La marca existente admite un color de detalle para conservar su contraste en el header móvil.

Foco visible, controles de al menos 44 px, inputs de al menos 48 px y respeto a `prefers-reduced-motion`. La revisión de contraste, zoom y lectores de pantalla en navegador sigue formando parte de la aceptación visual; estos estilos por sí solos no certifican accesibilidad completa.

## Archivos

Nuevo: `frontend/src/app/shared/icono.ts`.

Modificados:

- `frontend/src/styles.css`.
- `frontend/src/app/layout/layout.ts`, `layout.html`, `layout.css`, `layout.spec.ts`.
- `frontend/src/app/inicio/inicio.ts`, `inicio.html`, `inicio.css`.
- `frontend/src/app/login/login.css`.
- `frontend/src/app/shared/marca.ts`.
- `frontend/src/app/clientes/clientes.css`, `cliente-formulario.css`, `ficha-cliente.css`.
- `frontend/src/app/guias/guias.css`, `guia-registro.css`, `guia-detalle.css`, `guia-correccion.css`, `guia-operacion.css`.
- `frontend/src/app/cobranzas/cobranzas.css`, `registro-cobranza.css`, `aplicacion-credito.css`.
- `frontend/src/app/reportes/deudas.css`, `ingresos.css`, `body-secret.css`, `reportes-nav.ts`.

También se actualiza `frontend/README.md` para enlazar esta evidencia y distinguirla de los incrementos históricos. Esta documentación se incorpora en `dev/UX-VISUAL-01.md`. No se trasladaron ni eliminaron archivos.

## Arranque local

Se reutilizan los lanzadores existentes; no hay una configuración nueva para el rediseño.

Requisitos: Java 21, Maven Wrapper del repositorio, Node compatible (`^22.12.0` o `^24.0.0`), dependencias Angular ya instaladas y Docker Desktop con la base de desarrollo previamente preparada. Se detectaron Node `v22.23.2`, npm `10.9.8`, el Java configurado por `local.ps1` y la credencial local DPAPI existente. No se imprime ni copia esa credencial.

Primero comprobar recursos y estado. En la laptop se observaron aproximadamente 497–780 MiB de RAM libres y lentitud reportada por el usuario; la última muestra fue de 497 MiB. No iniciar compilación Angular, pruebas o Java con esa presión. Liberar memoria y ejecutar las comprobaciones secuencialmente. No se considera una cantidad fija de RAM una garantía de capacidad.

Terminal PowerShell en la raíz:

```powershell
Set-Location C:\Users\LIONSUN\Desktop\LionsunSystemV1
.\dev\local.ps1 estado
```

Con el SQL existente `lionsun-dev-sqlserver` saludable y recursos suficientes, iniciar el backend:

```powershell
.\dev\local.ps1 backend
```

El lanzador comprueba si ya existe una instancia del backend y evita duplicarla. En el arranque normal deshabilita migraciones y no repite bootstrap. Si falta SQL, la base o la credencial, resolver ese prerrequisito mediante el procedimiento existente de `dev/DEV-LOCAL-01.md`; no ejecutar inicialización, migración o bootstrap para revisar el diseño.

En otra terminal, una vez que Spring Boot esté listo:

```powershell
Set-Location C:\Users\LIONSUN\Desktop\LionsunSystemV1\frontend
npm.cmd start
```

- Frontend: <http://localhost:4200/login>.
- Backend: <http://localhost:8484> (su raíz no es una pantalla web).
- API a través del proxy Angular: `http://localhost:4200/api/...` → `http://localhost:8484/api/...`.
- SQL existente: `127.0.0.1:11433`, base `LionsunSystemV1_Dev`.

No aceptar otro puerto si 4200 está ocupado: comprobar y reutilizar la instancia correspondiente. Angular puede servir la pantalla de acceso sin backend; iniciar sesión y consultar información requieren backend y SQL disponibles. Usar la cuenta existente del usuario; no se crearon cuentas ni contraseñas nuevas.

Comprobaciones HTTP de lectura, sin introducir credenciales:

```powershell
Invoke-WebRequest http://localhost:4200/login -UseBasicParsing | Select-Object StatusCode
Invoke-WebRequest http://localhost:8484/api/auth/csrf -UseBasicParsing | Select-Object StatusCode
```

Cerrar Angular y backend con Ctrl+C en sus respectivas terminales cuando se termine de revisar. Este procedimiento no requiere detener SQL ni eliminar contenedores o volúmenes.

## Verificación

- Análisis de sintaxis mediante herramientas ya instaladas: TypeScript `createSourceFile`, Angular `parseTemplate` y PostCSS `parse`. Se analizaron 76 archivos TS, 20 plantillas y 18 CSS, sin errores de sintaxis. Esto no comprueba tipos, inyección Angular ni compilación de producción.
- `git diff --check`: correcto.
- Contraste calculado de los tokens principales: texto 14,26:1; texto secundario 5,58:1; acento azul 5,67:1; texto del botón primario 13,62:1; texto del menú 11,48:1; borde de input 3,13:1. No equivale a una auditoría de todos los estados renderizados.
- El test de layout que exigía ausencia de cabecera se actualizó para comprobar el título en la nueva cabecera; se conservan las aserciones de identidad, cierre de sesión y menú.
- No se ejecutaron pruebas SQL ni escrituras financieras.
- Build, suite Angular y navegador: pendientes por presión de memoria al preparar esta evidencia. No se presentan como aprobados.
- No se arrancó el backend ni Angular durante esta comprobación. SQL apareció activo y saludable en una inspección posterior; esta tarea no lo inició ni reinició.

Con recursos suficientes, ejecutar por separado desde `frontend`:

```powershell
npm.cmd run build
npm.cmd test
```

Luego iniciar Angular y realizar los ensayos disponibles, uno a uno desde la raíz. Sus respuestas API son ficticias e interceptadas; no validan integración SQL:

```powershell
node dev/clientes-chrome.tests.mjs
node dev/clientes-chrome.tests.mjs --deudas
node dev/clientes-chrome.tests.mjs --registro-cobranzas
node dev/clientes-chrome.tests.mjs --body-secret
```

Aceptación visual pendiente: escritorio 1280 px, tablet 768 px, móvil 375 y 320 px; revisión del dashboard, errores/vacíos/carga, menú con teclado/Escape y retorno de foco, zoom 200 %, tablas desplazables, formularios con error y permisos ADMINISTRADOR/LECTOR/VENDEDOR. Comprobar los mismos importes antes/después mediante las consultas habituales, sin registrar operaciones para revisar estilos.

## Pendientes y segunda iteración

Completar build, suite y revisión real en navegador antes de aceptar el rediseño. Ajustar densidad y legibilidad con los trabajadores de Lionsun. Sustituir el placeholder por branding aprobado si se desea; pulir pantallas secundarias después de esa revisión. No se implementan nuevas métricas, reportes o funciones de V2. Este incremento no modifica el estado de aceptación financiera ni los pendientes previos de preproducción.

Sin commit ni push.
