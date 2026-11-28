# GIT-06 — Consolidación de Reportes 06.1 y 06.2

Base `54d1812f9191a78bd33a7d02dcd2b742e3fb53cf`, rama `feature/frontend-angular`. Publicación normal autorizada por el Product Owner, sin cambios backend, autenticación, SQL, Flyway, Docker ni datos persistentes.

## Validación real confirmada por el Product Owner

- 06.1: reporte de deudores y antigüedad, fecha de entrega, permisos ADMINISTRADOR/LECTOR, crédito y deuda separados, clientes sin deuda excluidos del conjunto de deudores.
- Clientes ficticios UX052-A/B/C: comprobaciones funcionales de reportes confirmadas por el PO; aplicaciones y créditos no generan ingresos nuevos. No se afirma haber repetido esas lecturas durante GIT-06.
- 06.2: filtros, agrupaciones y demás comprobaciones funcionales confirmadas por el PO.
- PRUEBA UX054-REV: ingreso original S/ 60.00, reversión S/ 60.00, neto S/ 0.00; un evento original y una reversión, ambos con fecha efectiva 28/11/2026. Pago histórico conservado con estado REVERTIDO. Fechas distintas verificadas con simulación, no con este caso real.
- UX021-01 no representa el total global de la base. No se suman páginas ni se mezclan crédito, deuda e ingresos.

## Auditoría y publicación

Cambios revisados: componentes/modelos/servicios/estilos de Reportes, navegación y rutas, pruebas Angular, ensayos Chrome e informes. Sin cambios ajenos al incremento ni eliminaciones.

Se utilizarán rutas explícitas y revisión del índice antes de cada commit. Separación: funcionalidades junto con pruebas Angular coherentes; ensayos Chrome y documentación en un segundo commit. Fetch y comparación con origin antes del push normal; sin force, merge, rebase, reset ni cambios a main.

No se incluyen `.local`, DPAPI, logs, perfiles Chrome, node_modules, dist, target, .angular ni exportaciones. Los datos de fixtures y tokens de los ensayos son simulados; los casos documentados son ficticios confirmados por el PO. Revisión de secretos realizada sobre los archivos seleccionados, sin publicar valores sensibles.

## Limitaciones y pendientes

Verificación final GIT-06: producción aprobada en 42,238 s (499,14 kB iniciales); suite completa 677/677, 18 archivos, 0 fallos, 89,44 s y compilación de pruebas 42,681 s. Nueve ensayos Chrome simulados aprobados en 1280/375/320. Sintaxis Node y git diff --check aprobados. Sin lecturas o escrituras SQL ni pruebas financieras persistentes. Fetch confirmó origin en la base prevista, sin divergencia antes de los commits.

- Deudores: sin corte histórico, período ni filtro por tramo.
- Ingresos: sin agrupación por vendedor de guía; cobrador y actor de reversión pueden diferir.
- Angular 06.3 — Movimientos y auditoría: pendiente, no iniciado.
- Angular 06.4 — Exportaciones: evaluación pendiente.
- Conciliación financiera B–F y casos límite financieros no probados manualmente.
- Causa raíz SQL 701/17803 y estabilidad después del reinicio: abiertas. El reinicio recuperó disponibilidad, no demostró una solución definitiva.
- Rediseño integral UX minimalista estilo Apple: aplazado.
