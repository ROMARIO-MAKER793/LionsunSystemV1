# Reanudación de LionsunSystemV1 en la laptop de 16 GB

3 de diciembre de 2026. Rama `feature/frontend-angular`; revisión de partida `962a3346d8684a9625fe71e602cfd9189cbc3f8a`.

Las correcciones dirigidas están preparadas para continuar las pruebas en otro equipo. **La regresión conjunta y la aceptación productiva siguen pendientes.** Los informes [MVP local Windows](MVP-LOCAL-WINDOWS-11.md) y [brechas de aceptación](MVP-LOCAL-BRECHAS-ACEPTACION.md) conservan sus evaluaciones del 1 y 2 de diciembre; este punto de reanudación incorpora los resultados posteriores.

## Cambios y resultados disponibles

Se modificaron exclusivamente tres archivos de pruebas: `dev/sesion-chrome.tests.mjs`, `LionsunSystemV1ApplicationIT.java` y `SesionesPrueba.java`. Se corrigieron pares cookie/CSRF, aislamiento y datos de escenarios, comprobaciones anteriores a C3/V10 y navegación LECTOR mediante enlaces. No se cambiaron reglas financieras, código productivo, seguridad, entidades, migraciones ni bases Express.

| Verificación del 3 de diciembre | Resultado |
| --- | --- |
| Seguridad y Chrome | 16 aprobadas; 5 min |
| Grupo financiero inicial | 13 aprobadas de 14; el conteo añadido en la carrera omitía un pago histórico |
| Reversión tras corregir ese conteo | 2 aprobadas; 1 min 56 s |
| Unitarias backend del intento `verify` | 192 casos: 191 aprobados y 1 diagnóstico omitido, sin fallos ni errores |
| Angular | 744 aprobadas en 20 archivos; runner 95,39 s |
| Build Angular | Aprobado en 46,25 s; aviso de bundle inicial 548,55 kB frente a 500 kB |
| Regresión conjunta | Interrumpida durante `AutenticacionApiIT`; sin resumen final Failsafe |

Estos resultados no certifican los 96 casos principales ejecutados juntos ni los cuatro casos funcionales de `BodySecretIT` y `PreproduccionCarteraIT`. No repetir las verificaciones anteriores por rutina: centrar la nueva ejecución en los pendientes y en la regresión conjunta del candidato actualizado.

## Memoria y condiciones para probar

La laptop original tiene 7,67 GiB de RAM utilizable. Sin Maven ni contenedores activos se midieron 526–790 MiB disponibles y, posteriormente, 939–948 MiB. Docker/WSL2 informa 3,66 GiB efectivos. El contenedor de integración conserva 3 GiB, 2 CPU y `MSSQL_MEMORY_LIMIT_MB=2048`; no se redujeron sus límites.

El intento conjunto utilizó heap Maven de 256 MiB y fork de 512 MiB. Windows registró presión y paginación; SQL efímero informó `process_physical_memory_low=1`. La captura JVM mostró espera JDBC durante metadatos de Flyway. Los reinicios Spring son explícitos en los escenarios de autenticación y los pools anteriores aparecen cerrados. No hay evidencia suficiente de fuga ni de una causa única de toda la lentitud.

Los dos controles de admisión posteriores rechazaron arrancar. No se ejecutó otra integración ni se modificaron Windows, Docker, WSL, servicios o SQL Express. El SQL Docker Dev quedó detenido, con su volumen conservado; los contenedores efímeros y procesos de integración terminaron.

Antes de cada etapa en el destino, comprobar al menos 3 GiB físicos disponibles, Docker con al menos 6 GiB efectivos, cachés e imagen aprobada preparadas y cero Maven/contenedores activos. Son guardas conservadoras del procedimiento de preproducción, no una garantía de capacidad por tener 16 GB instalados. Guardar y cerrar aplicaciones innecesarias antes del ensayo. No aumentar Docker a costa de dejar Windows sin memoria.

## Preparación en casa

1. Obtener esta rama actualizada de Git y abrir este documento. Los tres cambios publicados ya deben estar presentes; no aplicar además el parche local del diagnóstico.
2. Seleccionar Java 21 explícitamente y usar Maven Wrapper. Para Angular, preparar Node compatible con `frontend/package.json` y sus dependencias. Para el caso de navegador real se requieren Windows, Chrome y `node.exe` según la prueba existente.
3. Preparar Docker y la imagen `mcr.microsoft.com/mssql/server:2022-CU20-ubuntu-22.04`. Evitar compilaciones Angular e integraciones SQL simultáneas.
4. Verificar recursos y aislamiento. Ejecutar primero smoke y revisar resultados; después autenticación, la clase principal de 96 casos y los demás reportes. Una invocación Maven por clase permite liberar su JVM antes de la siguiente, sin modificar el POM ni trocear dependencias por métodos arbitrarios.
5. Ejecutar las dos suites especiales solamente en un equipo/VM realmente independiente mediante [preprod-02a.ps1](preprod-02a.ps1) y [PREPROD-02A](PREPROD-02A.md). Mantener sus guardas; `-ServidorAislado` no convierte por sí solo un equipo en aislado. En la laptop original no se activó la propiedad habilitante.
6. Solo después de etapas aprobadas y memoria estable, completar la selección conjunta. Conservar comandos, revisión, XML nuevos, omisiones y mediciones. Un `failsafe-summary.xml` de otra ejecución no acredita un intento interrumpido.

Ejemplo inicial, exclusivamente en Windows independiente con las condiciones del lanzador satisfechas:

```powershell
& ./dev/preprod-02a.ps1 -JavaHome 'RUTA_AL_JDK_21' -ServidorAislado -Etapa smoke
# Revisar salida y memoria antes de ejecutar por separado:
& ./dev/preprod-02a.ps1 -JavaHome 'RUTA_AL_JDK_21' -ServidorAislado -Etapa nuevas
```

El lanzador rechaza variables externas JDBC/bootstrap/JVM/Maven: no sortear esa protección para inyectar parámetros. Las etapas `reportes`, `aplicacion` y `completa` también existen; no ejecutar toda la secuencia sin revisar cada resultado. Detener ante señales de memoria baja, OOM, errores 701/17803 o degradación sostenida; conservar logs en lugar de elevar timeouts.

Para Linux, revisar [PREPROD-02B-01](PREPROD-02B-01.md): exige Linux amd64 independiente, rechaza WSL y no sustituye toda la validación Windows. El caso Chrome se omite en Linux y la prueba PowerShell utiliza `powershell.exe`; una omisión no se convierte en aprobación.

## SQL Express y configuración local

Según lo comunicado por el responsable: SQL Server 2022 Express, instancia `SQLEXPRESS`, puerto TCP `14333`; base `LionsunSystemV1_Operativa` creada sin migraciones y `LionsunSystemV1_Pruebas` con 11 migraciones, Hibernate validado y Spring arrancado. Los diagnósticos del agente no consultaron ni modificaron esas bases.

Se comprobó únicamente la configuración local de IntelliJ llamada `LionsunSystemV1 - Migraciones Pruebas`: apunta a la base de pruebas en `14333`, utiliza la cuenta migradora y tiene Flyway habilitado. Está en `.idea/workspace.xml`, ignorado por Git. Recrear la configuración y credenciales en la otra máquina; no publicarlas. Para uso normal preparar una configuración distinta con la cuenta de aplicación y el proceso de migración separado.

Para completar las integraciones no hace falta trasladar estas bases ni instalar Express: Testcontainers crea su propio SQL y bases efímeras. Si se desea ejecutar manualmente la aplicación con Express en casa, se necesita preparar esa instancia y sus identidades locales. Si hay datos que conservar, trasladarlos por backup/restauración autorizado y preparar también los logins; Git no transporta bases. Las credenciales DPAPI del equipo anterior tampoco se reutilizan simplemente copiándolas.

`dev/local.ps1` sigue correspondiendo al Docker Dev anterior, con `LionsunSystemV1_Dev` y puerto `11433`. No usarlo como si aprovisionara Express. No migrar la base operativa ni registrar datos reales como parte de la reanudación de pruebas.

## Evidencias locales y siguiente objetivo

Los logs, XML, mediciones y herramientas del diagnóstico permanecen en `target/diagnostico-integracion-20261203/` y `target/diagnostico-memoria-20261203/` de la laptop original. Git ignora `target/`; este resumen publica los resultados y los límites necesarios para retomar. Preservar esas carpetas antes de una limpieza local si se necesita la evidencia detallada.

El siguiente objetivo es completar la regresión en el equipo de 16 GB con margen medido. Después siguen la aceptación del destino Express, respaldo/restauración, preparación del despliegue y aceptación empresarial. El plazo deseado de esta semana no sustituye esas comprobaciones.
