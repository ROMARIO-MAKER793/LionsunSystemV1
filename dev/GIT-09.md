# GIT-09 — Consolidación y publicación de BODY-V1-02

30/11/2026. Rama `feature/frontend-angular`, base `7a473223ea57c9f9146ecf53ee14b88fe57cb48e`. Publicación expresamente autorizada del resumen comercial Body Secret. Sin nuevas funcionalidades.

## Auditoría de alcance y seguridad

Inventario inicial: 17 archivos nuevos y 6 modificados, todos de BODY-V1-02. Se añade este informe. Revisión de composición explícita, endpoint y permisos HTTP/Service, configuración externa deshabilitada por defecto, consulta SNAPSHOT, reutilización de cálculos de deudores y Angular. No se modifican reglas financieras, clientes, guías, pagos, aplicaciones, migraciones o Docker.

La plantilla `dev/body-secret.env.example` contiene activación false, miembros vacíos y placeholders. Los IDs/documentos de pruebas son ficticios; no se configura pertenencia real. Revisión de contenidos y barrido de indicadores de secretos sin hallazgos de credenciales reales, tokens, claves privadas ni datos comerciales. El arnés Chrome conserva sus fixtures previos y añade el modo Body Secret con HTTP simulado.

Excluidos `.local`, `.env` privados, credenciales, perfiles Chrome, logs, target, node_modules, dist y .angular. No se ejecutan operaciones financieras ni se inicia SQL Server. No se instala ninguna dependencia.

## Publicación

Fetch inicial confirmó origin en la base indicada y divergencia 0/0. `main` permanece en `d04c9f83c126cd019d19b4bb44abc8c51815aaf0`.

Dos commits coherentes: funcionalidad backend/frontend con pruebas Java/Angular; ensayos Chrome, plantilla e informes en un segundo commit. Staging mediante rutas explícitas y revisión del índice antes de cada commit. Publicación mediante push normal exclusivamente a `feature/frontend-angular`, sin force, merge, rebase o cambios a main. Los hashes y el HEAD remoto comprobado se informan en el cierre para evitar autorreferencias.

## Verificación GIT-09

Resultados de la repetición:

- Java 21.0.8 explícito, Maven Wrapper offline, compilación y cinco clases dirigidas: 42/42 aprobadas, cero fallos/errores/omisiones; 1 min 45 s. BodySecretTest 20, BodySecretSeguridadTest 4, ReporteDeudoresTest 6, ConfiguracionTecnicaTest 2 y SesionSeguraTest 10.
- Suite Angular completa: 742/742 aprobadas, 20 archivos, sin fallos/omisiones; Vitest 81,96 s más compilación 46,708 s.
- Build de producción: aprobado en 25,838 s; inicial 499,85 kB y componente diferido Body Secret 6,38 kB.
- Sintaxis Node de `dev/body-secret-chrome.mjs` y `dev/clientes-chrome.tests.mjs`: aprobada.
- `git diff --check` e índice revisado: aprobados; solo avisos habituales LF/CRLF.
- Sin nuevas incidencias funcionales. Advertencias existentes de deprecación Java y auto-adjunción de Mockito, sin errores de compilación o pruebas. Integración SQL omitida expresamente; no se inició SQL ni se modificó Docker.

Chrome 1280/375/320 mantiene la evidencia previa de BODY-V1-02, con toda /api/ simulada y cero escrituras. No se repite Chrome ni se inicia un servidor frontend en GIT-09; se verifica sintaxis de sus dos scripts.

## Pendientes vigentes

- Integración SQL real de composición JDBC/SNAPSHOT y concurrencia, no ejecutada por restricción expresa.
- Activación controlada con las identidades verificadas del entorno correcto.
- Comparar deudas y créditos individuales y total con las cuatro cuentas reales de Lionsun. **Body Secret no está validado contra cuentas reales.**
- Permanecen separados los pendientes de preproducción: conciliación B–F, SQL 701/17803 sin causa raíz demostrada, recuperación/backups y despliegue productivo. Esta publicación no los resuelve ni autoriza operar con datos reales.
