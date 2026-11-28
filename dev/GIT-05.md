# GIT-05 — Consolidación de Angular 05.3 y 05.4

28/11/2026. Rama feature/frontend-angular, base publicada 57cc8ef8a5482ff770192d4d52e46eedc32534e6. Alcance: auditoría, verificaciones simuladas, commits coherentes y push normal; sin iniciar Reportes/Angular 06. No cambios Java, SQL/Flyway, autenticación o dependencias. No consultas SQL, operaciones financieras persistentes ni reinicios en esta tarea.

## Aceptación real declarada por el Product Owner

| Incremento | Escenario | Confirmación del PO |
|---|---|---|
| 05.3 | PRUEBA UX052-A, guía 980013 | Crédito inicial 30, aplicado 10, crédito final 20, deuda final 10; sin nueva cobranza |
| 05.4 | PRUEBA UX054-REV, guía 980014, cobranza 1006, pago PAGO-2022-1 | Importe original 60, reversión confirmada, operación 2023, compensación 60, saldo guía 100, pago REVERTIDO e historial conservado |

Importes en PEN. Son validaciones comunicadas por el PO; Codex no repite las escrituras para publicar. Las observaciones de ausencia de pago en REC-SQL-01 corresponden a la captura anterior de recuperación, no contradicen esta validación posterior. No se infiere que el pago actual sea idéntico al intento que tuvo resultado incierto; no se recibió evidencia de su clave original.

## Auditoría y organización

Los archivos pendientes pertenecen a crédito/reversión, pruebas, informes de implementación y diagnósticos/recuperación del incidente SQL durante sus ensayos. Se mantienen funcionalidades y pruebas unitarias juntas; ensayos Chrome e informes funcionales en otro commit, y antecedentes SQL en un commit documental separado. Se usan rutas explícitas y se revisa el índice antes de cada commit. Main se conserva en d04c9f83c126cd019d19b4bb44abc8c51815aaf0.

Barrido de secretos y revisión de contenido: sin credenciales reales, cookies, claves idempotentes, tokens reales o claves privadas detectados. Los tokens de los tests son fixtures. Los datos de aceptación son casos ficticios expresamente proporcionados por el PO; no se incluyen exportaciones comerciales ni recibos privados completos. .local/DPAPI, logs originales/capturas, perfiles Chrome, node_modules, dist, target y .angular permanecen excluidos. Los informes SQL contienen evidencia seleccionada y sus limitaciones, no archivos de log exportados.

## Verificación

Build Angular aprobado en 19,556 s, inicial 498,56 kB. Suite completa: **569/569**, 16 archivos, ejecución 45,79 s. Siete ensayos Chrome aprobados: --credito-existente, --reversion-pagos, --registro-cobranzas, --cobranzas, --gestion, --detalle-guias y --finanzas-guias, todos con API totalmente simulada y anchos 1280/375/320. Sintaxis de scripts y git diff --check aprobados. Sin pruebas Java/SQL ni escrituras comerciales. No se relajan aserciones ni se incrementan timeouts.

## Pendientes que permanecen abiertos

- Causa raíz de SQL Server 701/17803 desconocida. El fallo de asignación de memoria se documentó, pero no su origen definitivo.
- Estabilidad del motor tras REC-SQL-01 pendiente de observación prolongada. El reinicio recuperó disponibilidad; **no es una solución definitiva demostrada**.
- Conciliación financiera integral B–F.
- Rediseño integral UX; no se inicia. Persisten jerarquía visual, visibilidad de acciones y mensajes por mejorar.
- Angular 06 — Reportes, pendiente de autorización e inspección propias.
- Casos límite financieros no probados manualmente: concurrencia/replay real, consumo de muchas fuentes, reversión con crédito reutilizado y compensaciones previas, y demás variantes que cubren simulaciones o antecedentes Java. No se declaran aceptados por validar un caso principal.

Las simulaciones no sustituyen SQL real ni los casos principales aceptados prueban todos los límites. Ningún pendiente se implementa durante GIT-05.
