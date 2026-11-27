# GIT-03 — Consolidación Angular 04.3B

27/11/2026, feature/frontend-angular, base publicada 7b3a90936005069d0eaac0c2131cfbcb2b188959.

Se consolidan corrección básica, corrección monetaria y anulación de guías, con permisos, sesión, CSRF, idempotencia, recuperación explícita de respuestas inciertas y lectura posterior. Incluye los ensayos simulados, pruebas y procedimientos de B-1/B-2/B-3. Sin nuevas funcionalidades, cambios backend, migraciones, SQL, dependencias o rediseño.

## Evidencia y decisión del Product Owner

Confirmadas por el PO: corrección básica real, corrección monetaria sin pagos y anulación sin pagos. **Corrección monetaria con aplicaciones reales y anulación con aplicaciones reales permanecen pendientes.** El PO decidió realizarlas cuando exista la pantalla Angular de Cobranzas. Los procedimientos B-3 quedan como referencia futura, no como instrucciones ejecutadas ni aceptación financiera integrada.

También continúan pendientes Angular 05 — Cobranzas, conciliación B–F, causa raíz SQL 701/17803 y rediseño minimalista estilo Apple. Esta consolidación no inicia ninguno.

## Auditoría y commits

Rama/HEAD y remoto esperados comprobados. Inventario inicial: ocho archivos rastreados modificados y quince nuevos, todos del incremento. Fetch actualizado sin divergencias (0/0) desde la base. Main local/remoto permanece en d04c9f83c126cd019d19b4bb44abc8c51815aaf0.

Revisión de diff y fuentes nuevas; barrido de claves privadas, tokens GitHub, contraseñas literales y cabeceras con credenciales sin coincidencias. Tokens presentes en los ensayos están identificados como fixtures. No se incluyen credenciales, cookies reales, secretos DPAPI, datos privados o capturas de sesiones.

Se mantienen excluidos .local (incluido sqlserver.credential.xml y perfiles Chrome), target, logs, node_modules, dist y .angular. No se fuerza su incorporación ni se eliminan artefactos locales.

Se agrupan frontend y pruebas unitarias en un commit coherente; herramientas Chrome y documentación en otro. Los archivos compartidos no se fragmentan entre B-1 y B-2. La publicación será un push normal de feature/frontend-angular, sin merge/rebase/reset ni force push. Los hashes se informan en el cierre de la tarea para evitar autorreferencias en este documento.

## Verificación de esta consolidación

Build Angular y suite completa, ensayos Chrome de corrección básica, finanzas, detalle y registro, además de git diff --check. HTTP interceptado: sin escrituras comerciales contra backend/SQL. Las 15 unitarias Java dirigidas aprobadas en B-3 se conservan como evidencia anterior; no se presentan como una nueva ejecución Java en GIT-03.

Los resultados finales se detallan al cerrar la ejecución. Las validaciones automáticas no sustituyen las dos pruebas financieras reales aplazadas.

Resultados finales: build aprobado en 47.426 s (496.57 kB iniciales, sin advertencias); 399/399 pruebas Angular aprobadas, 12 suites, cero fallos/omisiones, Vitest 62.66 s más compilación 32.544 s. Cinco ensayos Chrome aprobados y terminados con código 0: finanzas, corrección básica, detalle, registro y gestión de Clientes. Todos usan HTTP simulado y cubren 1280/375/320 px. Diff --check aprobado; únicamente avisos de normalización LF/CRLF. Sin errores de verificación pendientes.
