# GIT-10 — Publicación de BODY-V1-03

30/11/2026. Rama `feature/frontend-angular`, base publicada `97f091d49f14c08247c680365f82c083802fc853`. Consolidación autorizada de permisos de lectura, sin nuevas funcionalidades.

## Alcance y revisión

Inventario inicial: nueve archivos modificados y BODY-V1-03.md nuevo, todos del incremento. Se añade este informe. Revisados todos los diffs y el informe: exclusivamente acceso ADMINISTRADOR/LECTOR al GET Body Secret en HTTP, Service y Angular, mensaje de permisos, pruebas, simulación y documentación.

VENDEDOR/anónimo siguen denegados. LECTOR continúa sin escrituras ni exportación de cobranzas. No hay cambios en cálculos, saldos, crédito, contrato, configuración externa, entidades, migraciones o Docker. Sin identidades reales configuradas, acceso SQL o nuevas dependencias.

Revisión de contenido y barrido de indicadores de secretos sin hallazgos de credenciales, tokens reales, claves privadas o datos comerciales. Los importes/identificadores añadidos son fixtures en memoria; no se introduce ningún RUC real. No se incluyen archivos privados, .env, .local, logs, perfiles, target, dist, node_modules o .angular.

## Verificación

Resultados de repetición:

- Java 21.0.8 explícito y Maven Wrapper offline: 48/48 aprobadas, cero fallos/errores/omisiones, 1 min 55 s. Compilación de producción y pruebas; BodySecretTest, BodySecretSeguridadTest, ReporteDeudoresTest, ConfiguracionTecnicaTest y SesionSeguraTest. Las fuentes IT solo se compilaron.
- Suite Angular completa: 742/742 aprobadas, 20 archivos, cero fallos/omisiones, Vitest 85,86 s más compilación 45,158 s.
- Build producción: aprobado en 28,192 s, inicial 499,85 kB y Body Secret diferido 6,40 kB.
- Sintaxis Node de ambos scripts Chrome y git diff --check: aprobados, solo avisos habituales LF/CRLF.
- Sin nuevas regresiones detectadas en las verificaciones ejecutadas. Advertencias existentes de deprecación Java, operaciones unchecked y auto-adjunción de Mockito, sin errores de compilación o pruebas.

Chrome 1280/375/320 conserva la evidencia aprobada de BODY-V1-03 con API totalmente simulada y cero escrituras. GIT-10 verifica sintaxis; no repite Chrome ni inicia servicios. La integración SQL y la validación comercial real permanecen pendientes, no se declaran ejecutadas.

## Publicación

Fetch inicial confirmó origin en la base prevista y divergencia 0/0. `main` local permanece en `d04c9f83c126cd019d19b4bb44abc8c51815aaf0`.

Dos commits: permisos con pruebas Java/Angular; ensayo y documentación en otro commit. Staging con rutas explícitas y revisión del índice antes de cada commit. Fetch y comprobación de divergencia antes del push normal exclusivamente a `feature/frontend-angular`, sin force, merge, rebase o cambios a main. Hashes y HEAD remoto se reportan en el cierre para evitar autorreferencias.

## Pendientes

Integración SQL/SNAPSHOT y concurrencia, activación controlada y comparación con las cuatro cuentas reales. Body Secret continúa deshabilitado por defecto y **no está validado con las cuentas reales de Lionsun**. Publicar permisos no acredita preparación general para producción.
