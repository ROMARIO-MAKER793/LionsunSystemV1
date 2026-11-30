# BODY-V1-03 — Consulta de Body Secret para LECTOR

30/11/2026. Rama `feature/frontend-angular`, base `97f091d49f14c08247c680365f82c083802fc853`, inicialmente limpia. Alcance autorizado: ampliar exclusivamente la consulta Body Secret a LECTOR. Al cerrar la implementación, sin commit ni push; su publicación posterior autorizada se documenta en [GIT-10.md](GIT-10.md).

GET `/api/admin/reportes/body-secret`: ADMINISTRADOR y LECTOR permitidos, VENDEDOR 403 y anónimo 401. Cambio acotado tanto a la cadena HTTP como a `@PreAuthorize` del Service. No cambia contrato, cálculos, transacción SNAPSHOT, configuración externa ni manejo de identidades. Sin entidades, migraciones, Docker, SQL o datos reales modificados.

Angular reutiliza la pantalla y ruta: enlace en Reportes y permiso de servicio para ambos roles; VENDEDOR sin enlace ni solicitud. Mensaje de restricción actualizado. No se añade una pantalla o un flujo de escritura.

Pruebas nuevas: respuesta 200 para ambos roles por cadena HTTP y proxy Service reales con repositorios simulados; deuda y crédito sin compensación; configuración deshabilitada/inválida sin SQL ni total parcial; VENDEDOR/anónimo denegados. Regresión: LECTOR continúa sin permisos de alta/edición de clientes, pagos, usuarios, anulación/reversión y exportación CSV. Unitarias financieras existentes siguen verificando suma exacta, deuda cero e independencia de crédito.

Simulación Chrome ampliada para comprobar LECTOR autorizado con igual total y enlace, y VENDEDOR sin GET. Toda /api/ interceptada; no se usa backend ni SQL.

Resultados de verificación:

| Verificación | Resultado | Duración |
|---|---|---|
| Java 21.0.8 explícito/Maven Wrapper offline: BodySecretTest, BodySecretSeguridadTest, ReporteDeudoresTest, ConfiguracionTecnicaTest y SesionSeguraTest | 48/48; cero fallos/errores/omisiones | 2 min 15 s |
| Suite Angular completa, 20 archivos | 742/742; cero fallos/omisiones | Vitest 96,17 s + compilación 47,202 s |
| Build producción Angular | Aprobado; inicial 499,85 kB | 23,268 s |
| Chrome `--body-secret` | OK; 1280/375/320; ADMINISTRADOR/LECTOR y VENDEDOR, cero escrituras | 5,77 s |
| Sintaxis Node de ambos scripts y git diff --check | Aprobados | Avisos habituales LF/CRLF |

La ampliación tiene 10 casos de seguridad backend, incluyendo HTTP 200 y llamada directa al Service para ambos roles. La consulta conserva las deudas y créditos de fixtures en ambos permisos, en una transacción marcada readOnly/SNAPSHOT. No equivale a demostrar ausencia de modificaciones persistentes en SQL: no se ejecutó integración SQL ni se inició contenedor alguno. Las fuentes de integración solo se compilaron. No se encontraron regresiones en las verificaciones ejecutadas; permanecen advertencias existentes de deprecación y Mockito sin fallos. Angular se inició temporalmente para Chrome y se detuvo al terminar; API totalmente simulada.

Archivos modificados: ConfiguracionSeguridad.java, BodySecretServiceImpl.java, BodySecretSeguridadTest.java; Angular body-secret.service.ts, body-secret.html, body-secret.spec.ts y reportes-nav.ts; dev/body-secret-chrome.mjs y BODY-V1-02.md. Creado este informe. Sin traslados ni eliminaciones.

Pendientes: integración SQL y concurrencia real, activación controlada y comparación contra las cuatro cuentas reales de Lionsun. Esta entrega no demuestra esa validación ni habilita producción.
