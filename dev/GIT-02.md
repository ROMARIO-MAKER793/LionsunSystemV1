# GIT-02 — Consolidación de Clientes y Guías

Fecha: 26/11/2026. Rama `feature/frontend-angular`.

## Alcance verificado

- Angular 03.1–03.3: listado, filtros disponibles, paginación, ficha de cliente, creación, edición y estado.
- Angular 04.1–04.2: búsquedas por número y cliente, detalle de guía, aplicaciones y ajustes conforme a los contratos disponibles.
- Angular 04.3A: registro de nuevas guías con sesión, CSRF vigente por intento e idempotencia; recuperación explícita de un envío con resultado incierto.
- Pruebas unitarias, ensayos Chrome con respuestas simuladas, snippet de consultas GET y documentación de los incrementos.

No se cambian backend, SQL Server, Flyway, autenticación ni reglas financieras. No se repiten escrituras reales, cargas del generador o modificaciones de UX021-01. No se modifica la guía nueva de prueba.

## Auditoría y organización de commits

La auditoría inicial confirmó HEAD y `origin/feature/frontend-angular` en `d5a2c079e54d91cda96dc2f689cd7d68d37401e8`. `git fetch origin` terminó correctamente y la comparación dio 0 commits exclusivos locales y 0 remotos. El remoto esperado es `https://github.com/ROMARIO-MAKER793/LionsunSystemV1.git`.

Se revisaron los archivos modificados y los archivos nuevos, incluidos informes, scripts y pruebas. El barrido inicial de los 49 archivos pendientes no detectó patrones de secretos ni artefactos excluibles. Los tokens presentes en pruebas son fixtures identificados como tales; los ensayos Chrome interceptan todas las solicitudes API y no incorporan perfiles ni respuestas reales guardadas.

Los componentes de Clientes y Guías y sus pruebas comparten rutas, enlaces entre fichas, layout e interceptores CSRF. Para mantener cada commit coherente, el frontend completo se consolida junto con sus pruebas unitarias y configuración de ejecución. Un segundo commit agrupa las herramientas Chrome, el snippet de lectura y la documentación. No se crean revisiones intermedias con imports o rutas incompletos.

Se excluyen `.local/` —incluidos secretos DPAPI, perfiles temporales y el auditor auxiliar—, `frontend/node_modules/`, `frontend/dist/`, `frontend/.angular/`, cobertura, logs y configuraciones privadas. Estas rutas continúan ignoradas; no se fuerza su incorporación.

La publicación usa un push normal de la rama de trabajo. No se ejecutan merge, rebase, reset, force push ni creación de Pull Request. `main` conserva su referencia inicial `d04c9f83c126cd019d19b4bb44abc8c51815aaf0`.

## Evidencias manuales y alcance de su confirmación

El Product Owner comunicó en GIT-02:

- Escrituras administrativas de Clientes comprobadas contra el backend real.
- Búsquedas y detalle de guías comprobados; anteriormente identificó 970002, 970004 y 970005 como casos revisados.
- Registro real de una nueva guía con importe S/ 1.50 y saldo S/ 1.50.
- Lote UX021-01 preservado.

Estas confirmaciones se atribuyen al Product Owner. En esta consolidación no se repiten esas escrituras ni se afirma haber consultado automáticamente la base persistente. Los informes anteriores reflejan la evidencia disponible al cierre de cada incremento; este documento actualiza el estado general sin reescribir esos antecedentes.

## Verificación final de GIT-02

- `npm.cmd run build`: aprobado, sin errores TypeScript; 24.758 s, bundle inicial 468.64 kB.
- `npm.cmd test`: **260 pruebas aprobadas**, 10 suites, cero fallos y cero omitidas; Vitest 40.38 s y compilación de pruebas 24.570 s.
- Chrome `--gestion`: aprobado, 4.01 s; Clientes, ficha, alta, edición, estado, navegación y teclado con cuatro escrituras únicamente simuladas.
- Chrome `--detalle-guias`: aprobado, 7.52 s; búsquedas, ocho guías y detalles simulados, enlaces cruzados, cero escrituras.
- Chrome `--registro-guias`: aprobado, 3.21 s; respuesta perdida tras persistencia en memoria, consulta posterior y replay con la misma clave/cuerpo, sin segunda creación.
- Los tres ensayos Chrome cubren 1280, 375 y 320 px y no envían solicitudes al backend real.
- `node --check` de ambos scripts JavaScript: aprobado.
- `git diff --check`: aprobado; solo avisos de normalización LF/CRLF, sin errores de espacios.
- No se modifican archivos backend, migraciones o autenticación. No se ejecutan pruebas Java, al no existir cambios en esas capas.

## Pendientes expresos

- **Angular 04.3B no está implementado.** No se incorporan correcciones, anulaciones ni cambio de cliente.
- **La validación financiera integral B–F de Clientes continúa pendiente de confirmación explícita.** La revisión de guías representativas y las pruebas simuladas no acreditan por sí solas la conciliación completa de las cuatro pestañas de cada cliente.
- **SQL Server 701/17803:** la causa raíz definitiva sigue sin demostrarse. Esta consolidación no modifica memoria, CPU, afinidad o tiempos de espera.
- **Rediseño minimalista estilo Apple:** pendiente, sin cambios visuales generales en este trabajo.
- Se conservan las limitaciones de los contratos documentadas en 04.1/04.2: no hay listado general de guías ni consulta de aplicaciones/auditoría completa por guía. El intento idempotente de alta solo vive en memoria: consultar y reconciliar antes de forzar la salida ante un resultado incierto.

No se inicia ninguna funcionalidad posterior.
