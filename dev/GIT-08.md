# GIT-08 — Publicación de exportación CSV de cobranzas

Base `28c730d8fe182cfab705349ed07992f330127d9e`, rama feature/frontend-angular. Publicación autorizada de 06.4-B, backend/frontend, pruebas y documentación. Sin nuevas funcionalidades ni cambios financieros, Flyway, esquema, recursos SQL/Docker o dependencias.

## Contrato y seguridad

GET /api/admin/reportes/cobranzas/exportacion: ADMINISTRADOR únicamente; desde/hasta obligatorios, hasta 31 días inclusivos y 1.000 movimientos. Filtros clienteId/metodoPago/cobradorId. Exceso de filas 422 sin archivo parcial. Los reportes de lectura conservan sus roles.

Reutiliza totales y eventos en una unidad SNAPSHOT acotada; se cierra antes de generar y transmitir bytes. CSV UTF-8 con BOM, separador punto y coma, punto decimal exacto, originales positivos y reversiones negativas. Textos protegidos con apóstrofo, comillas escapadas y campos multilínea entrecomillados. Sin sumar aplicaciones o crédito como ingresos. Sin guardar archivos permanentemente en servidor.

## Evidencia real aportada por el PO

Archivo cobranzas-2026-11-28-2026-11-28.csv, cliente ficticio PRUEBA UX054-REV, importado en Microsoft Excel mediante Datos → Desde texto/CSV. UTF-8 y separador reconocidos, columnas correctas, dos movimientos: ingreso +S/ 60, reversión −S/ 60, neto S/ 0; cobranza 1006, operaciones 2022/2023, historial conservado.

Excel muestra apóstrofos iniciales en determinados textos. Se documenta como observación UX; la protección de fórmulas no se elimina ni debilita. Esta prueba no equivale a una verificación exhaustiva de todas las versiones de Excel ni de importes superiores a su precisión numérica.

## Auditoría

Archivos revisados y preparados con rutas explícitas, separando funcionalidad y pruebas Java/Angular de ensayos Chrome/documentación. Sin archivos ajenos ni eliminaciones. Sin secretos detectados en la revisión. Excluidos CSV comerciales, .local, DPAPI, credenciales, cookies/tokens reales, claves de idempotencia reales, perfiles Chrome, logs sensibles, node_modules, dist, target y .angular.

No se ejecutan exportaciones reales ni escrituras persistentes. Integración SQL aislada preparada y compilada, **no ejecutada**, conforme a la restricción expresa de GIT-08. Sin iniciar contenedores ni tocar el persistente.

## Pendientes

Verificación final GIT-08: Java 21/Maven Wrapper offline, compilación y 14/14 unitarias aprobadas en 59,979 s; producción Angular aprobada en 48,349 s, 499,31 kB iniciales; suite completa 720/720, 19 archivos, 136,65 s y compilación de pruebas 27,176 s. Diez ejecuciones Chrome aprobadas (CSV en memoria más regresiones) en 1280/375/320. Sintaxis Node y git diff --check aprobados. Fetch confirmó origin en la base esperada, sin divergencia. Integración SQL no ejecutada.

- Integración automatizada SQL aislada y consistencia ante concurrencia SQL.
- Conciliación financiera B–F y casos límite financieros.
- Causa raíz SQL 701/17803 y estabilidad posterior al reinicio; el reinicio no demuestra solución definitiva.
- Auditoría integral.
- Mejoras de presentación segura del CSV, preservando protección contra fórmulas y precisión.
- Rediseño UX completo, no iniciado.
