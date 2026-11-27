# GIT-04 — Publicación de Angular 05.1 y 05.2

Rama feature/frontend-angular; base publicada 14b6e7f8141c553ef7f47e517f2d16330cf2ed33. Alcance: consolidar consulta y registro de cobranzas, pruebas y documentación; sin nuevas funcionalidades ni rediseño. Backend, autenticación, contratos Java, SQL/Flyway y datos existentes sin cambios.

## Validación real declarada por el Product Owner

El PO confirmó visualmente con Angular, backend y SQL Server reales los cinco pagos UX021-01 sin duplicación de ingresos y los casos siguientes. Codex documenta esa aceptación; no ejecuta ni repite escrituras reales durante GIT-04.

| Cliente ficticio | Guía | Operación validada | Resultado confirmado |
|---|---|---|---|
| PRUEBA UX052-A | 980010 | Pago 80 y corrección de importe 100 → 50 | Aplicado neto 50, crédito liberado 30, saldo 0 |
| PRUEBA UX052-B | 980011 | Pago 60 y anulación de guía de 100 | Crédito liberado 60, saldo 0, pago original conservado |
| PRUEBA UX052-C | 980012 | Pago FIFO 130 sobre guía de 100 | Aplicado 100, crédito nuevo 30, saldo 0, pago vigente |

Importes en PEN. Los dos escenarios financieros de Guías 04.3B con aplicaciones quedan validados por el PO. Los procedimientos previos se conservan como antecedentes; no constituyen una instrucción para repetir operaciones sobre esos registros.

## Auditoría y separación de commits

Todos los cambios rastreados y nuevos corresponden a 05.1/05.2. El primer commit mantiene funcionalidad y pruebas unitarias juntas, incluida la expectativa de navegación de Inicio. El segundo agrupa ensayos Chrome y documentación. Se usan rutas explícitas y revisión del índice antes de cada commit.

No se incorporan .local/DPAPI, cookies, claves idempotentes reales, credenciales, tokens reales, logs, perfiles Chrome ni exportaciones comerciales. Tokens de pruebas son fixtures identificados. node_modules, dist, target, .angular y .local permanecen ignorados. No se eliminan archivos del usuario. Main se conserva en d04c9f83c126cd019d19b4bb44abc8c51815aaf0.

## Verificación de publicación

Build de producción aprobado (31,539 s; inicial 497,56 kB). Suite completa: 483/483 en 14 archivos, 51,97 s de ejecución. Chrome --registro-cobranzas, --cobranzas, --gestion, --detalle-guias y --finanzas-guias: OK, con API íntegramente simulada y anchos 1280/375/320. Sin relajación de pruebas, sin pruebas Java/SQL ni escrituras comerciales nuevas. git diff --check aprobado; avisos habituales LF/CRLF sin errores. Fetch confirmó la base esperada y ausencia de divergencias antes de crear commits. La publicación usa push normal, sin merge, rebase, reset ni force.

## Trabajo pendiente

- Angular 05.3: aplicación explícita de crédito existente.
- Angular 05.4: reversión de pagos.
- Angular 06: reportes.
- Conciliación financiera B–F.
- Investigación del incidente SQL Server 701.
- Rediseño integral de interfaz y experiencia de usuario, sin iniciar en esta entrega.

Defectos UX observados por el PO: Nueva cobranza es difícil de encontrar; seleccionar una guía no parece interactivo; mensajes de validación demasiado genéricos; exceso de texto técnico en formularios y recibos; jerarquía visual y distribución de botones deficientes. Se documentan sin modificar pantallas ni contratos.
