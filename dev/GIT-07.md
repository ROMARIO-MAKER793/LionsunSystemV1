# GIT-07 — Consolidación de Angular 06.3

Base `be9b03666922f757334e6c23a60ff434dce06568`, rama `feature/frontend-angular`. Alcance: auditoría, verificación y publicación autorizadas. Sin nuevas funcionalidades ni cambios backend, autenticación, SQL, Flyway, Docker o datos persistentes.

## Validación real informada por el Product Owner

- 980010, PRUEBA UX052-A: creación S/ 80, aumento S/ 20, reducción S/ 50; importe vigente final S/ 50.
- 980011, PRUEBA UX052-B: creación S/ 100, anulación −S/ 100; obligación final S/ 0.
- 980014, PRUEBA UX054-REV: pago original S/ 60, reversión confirmada en ficha financiera, aplicado neto S/ 0, deuda de guía S/ 100. La reversión se consulta en Cobranzas/Ingresos, no como ajuste de guía.
- Selección de cliente, filtro por guía, paginación, motivos, responsables, fechas y enlaces validados por el PO. No se repitieron lecturas persistentes durante GIT-07.

Reportes 06.1–06.3 quedan funcionalmente validados por el PO dentro de sus contratos: deudas y antigüedad; ingresos/reversiones por período; ajustes de obligación por cliente/guía.

## Alcance y seguridad

Movimientos usa GET /api/admin/clientes/{clienteId}/movimientos-guias, solo ADMINISTRADOR/LECTOR; VENDEDOR sin acceso administrativo. No es auditoría universal: no incluye correcciones básicas, compensaciones, aplicaciones de crédito, reversiones de pagos ni valores anteriores/posteriores completos. Se conservan enlaces a las consultas específicas existentes.

Rutas explícitas y revisión del índice antes de los commits. Solo frontend, sus pruebas, ensayos e informes; sin eliminaciones. Excluidos .local, DPAPI, credenciales, cookies/tokens reales, claves idempotentes reales, logs sensibles, perfiles Chrome, node_modules, dist, target, .angular y exportaciones. Los fixtures de los ensayos son ficticios en memoria. Sin pruebas Java/SQL ni escrituras persistentes.

## Pendientes

Verificación final GIT-07: producción aprobada en 33,389 s, 499,31 kB iniciales; suite 709/709, 19 archivos, sin fallos, 97,31 s (compilación de pruebas 45,109 s). Diez ensayos Chrome con HTTP simulado aprobados en 1280/375/320. Sintaxis Node y git diff --check aprobados. Fetch confirmó origin en la base prevista, sin divergencia. Sin secretos detectados en los archivos revisados.

- Evaluación de 06.4 — Exportaciones, no iniciada.
- Conciliación financiera B–F y casos límite financieros pendientes.
- Causa raíz SQL 701/17803 y estabilidad posterior al reinicio: abiertas. Disponibilidad recuperada no demuestra solución definitiva.
- Auditoría integral de correcciones básicas: requiere contrato y autorización separados.
- Rediseño UX minimalista estilo Apple: aplazado, no iniciado.
