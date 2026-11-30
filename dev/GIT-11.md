# GIT-11 — Publicación de PREPROD-02A

30/11/2026. Rama `feature/frontend-angular`, base publicada `9ee2d0261f2d9ebc7f8a1facd1e964b85ff573af`. Autorización: auditar y publicar únicamente pruebas, herramientas y documentación de PREPROD-02A.

## Alcance revisado

Inventario inicial: dos archivos modificados y cinco nuevos, todos dentro de src/test y dev. Se añade este informe. Revisados todos los diffs, fuentes nuevas y documentación: expectativas de composición vigentes, guías antiguas, lote A–F, replay del recibo descartado, Body Secret, CSV y lanzador por etapas.

Sin cambios en Java/Angular productivos, migraciones, pom.xml, Docker, reglas financieras o configuración de identidades reales. Los SQL de preparación/limpieza pertenecen exclusivamente a fixtures futuros sobre contenedores efímeros propios; no se ejecutaron.

Revisión manual y barrido de indicadores de secretos sin hallazgos de credenciales reales, tokens, claves privadas, RUC operativos o datos comerciales. Documentos y cantidades en tests son ficticios. No se incluyen .local, .env privados, logs, perfiles, target, dist o dependencias descargadas.

## Evidencia que se conserva

- Las pruebas nuevas están **preparadas, NO compiladas y NO ejecutadas**.
- No existe aprobación de integración SQL ni demostración de aceptación financiera A–F completa.
- GIT-11 no ejecutó Maven, Java, SQL, el lanzador ni contenedores.
- Se repitió el análisis sintáctico PowerShell mediante Parser.ParseFile, sin ejecutar el script: sin errores.
- git diff --check y revisión de rutas/índice: sin errores; avisos habituales LF/CRLF.
- Revisión estática de contratos y aislamiento no equivale a comprobar compilación o comportamiento SQL. Las evidencias previas de otras entregas no se atribuyen a estos tests nuevos.

## Git

Fetch inicial confirmó origin en la base indicada y divergencia 0/0. main local permanece en `d04c9f83c126cd019d19b4bb44abc8c51815aaf0`.

Dos commits: fuentes Java de pruebas y soporte; herramienta e informes. Staging explícito y revisión antes de cada commit. Nuevo fetch antes de push normal exclusivamente a feature/frontend-angular, sin force, merge, rebase o cambios a main. Hashes y HEAD remoto se informan al cerrar para evitar autorreferencias.

## Condiciones para PREPROD-02B

Servidor independiente de pruebas sin bases, credenciales ni volúmenes operativos; Java 21, distribución Wrapper/dependencias/imágenes aprobadas previamente disponibles, recursos acreditados y una sola ejecución Maven/SQL a la vez. El lanzador Windows exige confirmación ServidorAislado, 3 GiB físicos libres y, para integración, ningún contenedor activo y al menos 6 GiB de memoria total para Docker. Se recomiendan 16 GiB de RAM para planificar; no es una capacidad certificada.

Comenzar con `dev/preprod-02a.ps1 -JavaHome 'C:/Java/jdk-21' -ServidorAislado -Etapa compilar`, sustituyendo la ruta por el JDK del servidor. Solo tras revisar cada resultado avanzar separadamente por smoke, nuevas, reportes y aplicacion, según PREPROD-02A.md. Revisar fallos y omisiones; no reintentar para ocultar errores. La ejecución conjunta posterior corresponde a una autorización de PREPROD-02B, no a esta publicación.

Pendientes: primera compilación, ejecución SQL y concurrencia, análisis de resultados, aceptación financiera A–F y contraste Body Secret contra cuentas reales. También siguen abiertos estabilidad SQL 701/17803, backups/restauración y preparación operativa; publicar pruebas no acredita producción.
