# Traslado temporal y validación de jar-local en Windows con 16 GB

7 de diciembre de 2026. Base: `0f6295019d749080703980cad11154d3d1a2396e`. Rama temporal: `wip/jar-local-16gb-20261207`. El hash del commit de trabajo y del bundle se entregan en el recibo externo al commit, para evitar una referencia a sí mismo.

## Estado que se conserva

Se trasladan los once cambios pendientes de `jar-local` sin reconstruirlos ni modificarlos, más este documento. El commit es un punto de trabajo **pendiente de validación**, no una versión aprobada para datos reales. No hay push.

Revisión: el perfil Maven es optativo y separa su directorio de construcción; no añade dependencias ni cambia migraciones. El controlador y el matcher públicos permiten solo lecturas del shell/assets; no sustituyen las reglas de las API. La exclusión de revalidación de sesión afecta a esas lecturas públicas. Esos ajustes Java también actúan en desarrollo, aunque no se seleccione el perfil Maven: verificar ese alcance al aceptar el cambio. No se añaden cambios de seguridad o de reglas financieras durante este traslado.

Evidencia anterior: 28 comprobaciones ligeras del lanzador aprobadas el 5/12. El 7/12 se detuvo la validación con 423 MiB disponibles, sin Java/Maven. No existen resultados del JAR integrado real, de sus pruebas Java nuevas ni de su navegación autenticada. Los resultados anteriores a este código no cierran esas brechas. Consultar [JAR-LOCAL-01](JAR-LOCAL-01.md) y [reanudación anterior](REANUDACION-20261203.md).

## Qué trasladar y cómo recuperarlo

La entrega contiene un bundle Git **incremental**, una copia de esta guía y un recibo con base, rama, commit, inventario y SHA-256. El bundle incluye solo los objetos nuevos del commit respecto de `0f62950`; necesita un repositorio que ya contenga esa base. No permite clonar por sí solo un repositorio vacío. No se empaqueta el historial completo de la laptop ni sus archivos ignorados. [Funcionamiento de bundles y prerrequisitos](https://git-scm.com/docs/git-bundle).

No copiar el workspace, `.git` completo, `.local`, `.idea`, `.env`, archivos DPAPI, perfiles/cookies Chrome, logs privados, `target`, `dist`, `node_modules`, cachés de usuario, backups, MDF/LDF, volúmenes Docker ni bases. Los scripts y fixtures versionados contienen únicamente ejemplos/datos ficticios; no contienen credenciales operativas. Transferir los archivos de entrega por un medio privado. El hash permite comprobar integridad; compararlo con el comunicado por el responsable, no solo con otro archivo recibido por el mismo medio.

En una carpeta nueva y propia del destino, sin sobrescribir proyectos del amigo, clonar desde la URL habitual del repositorio **sin tokens en la URL**, usando acceso de lectura propio. No usar `--depth 1`:

```powershell
git clone --single-branch --branch feature/frontend-angular 'URL_DEL_REPOSITORIO_SIN_TOKEN' LionsunSystemV1-validacion
if ($LASTEXITCODE -ne 0) { throw 'Clone fallido' }
Set-Location -LiteralPath LionsunSystemV1-validacion
git cat-file -e '0f6295019d749080703980cad11154d3d1a2396e^{commit}'
if ($LASTEXITCODE -ne 0) { throw 'Falta la base del bundle; detener y obtenerla del repositorio original' }
$bundle = 'D:\TrasladoLionsun\jar-local-16gb.bundle'
Get-FileHash -LiteralPath $bundle -Algorithm SHA256
# Comparar el hash con el recibo antes de continuar.
git bundle verify $bundle
if ($LASTEXITCODE -ne 0) { throw 'Bundle no verificable en este repositorio' }
git fetch $bundle 'refs/heads/wip/jar-local-16gb-20261207:refs/heads/wip/jar-local-16gb-20261207'
if ($LASTEXITCODE -ne 0) { throw 'Importacion fallida' }
git switch wip/jar-local-16gb-20261207
if ($LASTEXITCODE -ne 0) { throw 'No se pudo seleccionar la rama temporal' }
git rev-parse HEAD
git rev-parse HEAD^
git status --short
```

Comparar HEAD con el recibo y su padre con `0f62950`; exigir árbol limpio. El clon puede tener un `origin/feature/frontend-angular` más reciente: no fusionarlo ni rebasar el checkpoint como parte de este ensayo. No aplicar además los once archivos o un parche anterior. No usar `git push`. Si no hay acceso al repositorio original, hace falta obtener de manera autorizada la base; no convertir automáticamente el bundle en una copia de todo el historial.

## Herramientas y versiones

| Componente | Requisito del checkpoint |
| --- | --- |
| Windows | Equipo x64/amd64 de 16 GB, versión compatible con Docker Desktop y virtualización disponible. No usar Windows ARM para este ensayo SQL |
| PowerShell y Git | Windows PowerShell 5.1 y Git for Windows; no se necesita IDE |
| Java | JDK **21** completo, seleccionado explícitamente; registrar vendor y patch. Para ejecutar el JAR basta Java 21, pero para compilar se requiere JDK |
| Maven | Wrapper del repositorio: Maven **3.9.15**, Wrapper **3.3.4**. No instalar Maven global ni modificar el Wrapper |
| Node | **24.x** o **22.x desde 22.12.0**, según `engines`; se recomienda mantener una de esas líneas sin cambiar el lock |
| Angular | Lock: core **21.2.26**, CLI/build **21.2.31**; usar CLI local. No instalar Angular global |
| Frontend adicional | TypeScript **5.9.3**, Vitest **4.0.18**, resueltos por `npm ci` |
| Backend | Spring Boot **4.0.6** del POM. Testcontainers **2.0.5** y Flyway **11.14.1** según resolución histórica gestionada; confirmar el árbol resuelto y no fijar versiones alternativas |
| Docker | Docker Desktop con motor de contenedores **Linux** local. Referencia histórica Engine **29.7.2**, no requisito de actualización/downgrade. Registrar Desktop/Engine/API y validar compatibilidad con smoke |
| SQL de integración | Imagen fija `mcr.microsoft.com/mssql/server:2022-CU20-ubuntu-22.04`, SQL Server 2022. No sustituir por `latest` |
| Chrome | El caso existente de `AutenticacionApiIT` requiere `C:/Program Files/Google/Chrome/Application/chrome.exe` y `node.exe` en PATH; si falta Chrome se omite, lo que no acredita la navegación |

Este documento no ejecuta instalaciones ni modifica la laptop del amigo. El propietario debe consentir el uso del equipo y cualquier instalación, reinicio, cambio de WSL/Docker o aprovisionamiento. Si las herramientas existentes no satisfacen los requisitos, detener esa etapa y usar un entorno propio o una VM aprobada. No cambiar servicios ni cerrar programas ajenos.

Para Docker en Windows, seguir los requisitos actuales de [Docker Desktop](https://docs.docker.com/desktop/setup/install/windows-install/) y su [backend WSL 2](https://docs.docker.com/desktop/features/wsl/). Usar Docker Desktop desde Windows; no instalar otro daemon dentro de una distribución WSL. Testcontainers necesita un runtime compatible; no habilitar Docker API TCP sin TLS ni desactivar Ryuk para sortear problemas. [Testcontainers: runtime soportado](https://java.testcontainers.org/supported_docker_environment/).

## Preparación de herramientas y cachés: solo en el destino autorizado

Abrir una consola nueva sin JDBC/bootstrap heredados ni overrides Spring/JVM/Maven/Node. Examinar nombres, nunca valores:

```powershell
Get-ChildItem Env: | Where-Object Name -Match '^(LIONSUN_DB_|LIONSUN_BOOTSTRAP_|SPRING_|JAVA_TOOL_OPTIONS$|JDK_JAVA_OPTIONS$|_JAVA_OPTIONS$|JAVA_OPTS$|NODE_OPTIONS$|MAVEN_ARGS$|MAVEN_OPTS$|DOCKER_HOST$|TESTCONTAINERS_)' | Select-Object Name
$jdk = 'C:\Java\jdk-21'
$env:JAVA_HOME = $jdk
& "$jdk/bin/java.exe" --version
& "$jdk/bin/javac.exe" --version
node.exe --version
npm.cmd --version
wsl.exe --version
docker version
docker context inspect --format '{{.Endpoints.docker.Host}}'
docker info --format 'OS={{.OSType}} ARCH={{.Architecture}} RAM={{.MemTotal}} CPU={{.NCPU}}'
docker ps -a
```

Sustituir `$jdk` por el JDK real. Exigir Java/Javac 21 y daemon local Linux amd64; si el contexto apunta a otro equipo, detener sin cambiarlo automáticamente. No imprimir credenciales ni copiar `settings.xml`, `.npmrc` o `.testcontainers.properties` privados del origen. Usar cuentas propias y no guardar tokens en el equipo prestado.

Tener 16 GB instalados no garantiza margen. Antes de cada preparación/build exigir al menos **1536 MiB físicos disponibles**. Para cada integración y preproducción, exigir al menos **3 GiB físicos libres**, **6 GiB efectivos del motor Docker**, cero Maven, cero JAR del proyecto y ningún contenedor activo. No debe haber otro motor SQL de uso ajeno activo; no detenerlo: posponer o usar un entorno separado. Los contenedores de este proyecto conservan sus límites de **3 GiB, 2 CPU y SQL interno 2048 MiB**, sin reutilización y con puerto aleatorio en loopback.

Solo en el destino, con red y recursos admitidos, preparar dependencias una vez, por separado:

```powershell
# Comprobar memoria y ausencia de otras cargas antes de cada comando.
Push-Location frontend
try {
    npm.cmd ci
    if ($LASTEXITCODE -ne 0) { throw 'Preparacion npm fallida' }
} finally { Pop-Location }
& ./mvnw.cmd -B -ntp -Pintegration -DskipTests -DskipITs verify
if ($LASTEXITCODE -ne 0) { throw 'Preparacion Maven fallida' }
docker pull mcr.microsoft.com/mssql/server:2022-CU20-ubuntu-22.04
if ($LASTEXITCODE -ne 0) { throw 'No se preparo la imagen aprobada' }
```

El Wrapper puede descargar su distribución; la invocación con ambos flags compila y resuelve plugins, **no ejecuta pruebas**. El JAR de esa preparación no contiene necesariamente Angular: no utilizarlo como artefacto integrado. Maven offline de los lanzadores necesita esta caché. Las imágenes auxiliares de la versión real de Testcontainers pueden descargarse durante el primer smoke; no fijar un Ryuk arbitrario ni desactivar su limpieza. No ejecutar estas preparaciones en la laptop de 8 GB como parte de este traslado.

## Primero: cerrar jar-local

Reutilizar [JAR-LOCAL-01](JAR-LOCAL-01.md), con Docker/SQL detenidos cuando no sean necesarios y sin IDE. En el destino:

```powershell
& ./dev/jar-local.tests.ps1
& ./dev/jar-local.ps1 -Accion probar-java -JavaHome $jdk
# Revisar los XML de esa invocación y cualquier omisión antes de seguir.
& ./dev/jar-local.ps1 -Accion compilar -JavaHome $jdk
# Usar la ruta exacta devuelta por compilar, no seleccionar el JAR más reciente de otra carpeta.
$jar = 'C:\ruta\del\intento\LionsunSystemV1-0.0.1-SNAPSHOT.jar'
& ./dev/jar-local.ps1 -Accion inspeccionar -Jar $jar
```

Conservar los directorios únicos creados por los lanzadores, SHA-256 del JAR, HEAD, comandos y resultados. No ejecutar `probar-java` y build al mismo tiempo. Las guardas originales no se rebajan. Los ZIP sintéticos del lanzador no cuentan como JAR real.

**El arranque necesita un destino distinto del SQL efímero aleatorio de Testcontainers:** el lanzador actual admite exactamente `LionsunSystemV1_Pruebas` en `127.0.0.1:14333`, con esquema ya preparado, cuenta restringida y datos ficticios. No transportar ninguna base para satisfacerlo ni apuntar a una base del amigo. Si ese destino aislado no existe, dejar el arranque/HTTP pendientes y solicitar su aprovisionamiento separado; no instalar Express, abrir puertos, habilitar Flyway ni modificar el lanzador para improvisar un destino. Las integraciones siguientes sí pueden ejecutarse sin Express, pero no sustituyen la validación del JAR.

Cuando exista ese entorno de pruebas aprobado, seguir el bloque de variables/credencial interactiva de JAR-LOCAL-01, con secretos nuevos del destino y sin escribirlos en comandos. Ejecutar el arranque existente, Flyway desactivado, Java en primer plano y HTTP en loopback. En otra consola:

```powershell
& ./dev/jar-local.ps1 -Accion probar-http -Jar $jar
```

Completar Chrome real: login, restauración de sesión al recargar `/app/clientes` y una ficha ficticia, una pantalla diferida de reportes, logout, retorno al login y permisos de los roles de prueba. Verificar `/ui/` y MIME de assets, 404 de archivo ausente y JSON de API. No registrar pagos ni modificar datos empresariales para probar el despliegue. Parar el JAR con Ctrl+C y comprobar que 8484 queda libre; eliminar las variables privadas de esa consola o cerrarla antes de las integraciones. No alterar servicios del amigo para liberar puertos.

## Después: integración normal por grupos, sin suites especiales

Antes de cada invocación, comprobar en consola limpia:

```powershell
$ErrorActionPreference = 'Stop'
$memoria = Get-CimInstance Win32_OperatingSystem
if ($memoria.FreePhysicalMemory -lt 3*1024*1024) { throw 'Menos de 3 GiB libres: no iniciar Maven' }
$ramDocker = & docker info --format '{{.MemTotal}}'
if ($LASTEXITCODE -ne 0 -or [long]$ramDocker -lt 6GB) { throw 'Docker sin 6 GiB efectivos' }
$activos = @(& docker ps --format '{{.ID}}')
if ($LASTEXITCODE -ne 0 -or $activos.Count) { throw 'Docker no disponible o hay contenedores activos: no iniciar SQL adicional' }
Get-Process java -ErrorAction SilentlyContinue | Select-Object Id,ProcessName
Get-Service -ErrorAction SilentlyContinue | Where-Object { $_.Name -match '^MSSQL(SERVER|\$)' -and $_.Status -eq 'Running' } | Select-Object Name,Status
```

Los dos últimos comandos requieren revisión: no proceder si son Maven/JAR del proyecto o hay otro SQL activo. Revisar también la ausencia de configuración externa indicada antes. No se añade `-Dlionsun.preprod.aislado=true` a los grupos normales.

| Orden | Selección exacta `-Dit.test` | Qué comprobar antes de avanzar |
| --- | --- | --- |
| 1 | `SqlServerContainerSmokeIT` | Docker/JDBC e imagen aprobada; sin Spring ni migraciones en ese smoke |
| 2 | `AutenticacionApiIT,RolLectorIT` | Sesión, CSRF, roles, navegación Chrome y ausencia de omisiones no resueltas |
| 3 | `ReporteVentasIT,ReporteDeudoresIT,ReporteCobranzasIT,MovimientosGuiasClienteIT,ResumenAdministrativoFinancieroIT` | Consultas, CSV, aislamiento y no escritura según los tests existentes |
| 4 | `LionsunSystemV1ApplicationIT` | Clase financiera completa, fixtures y orden preservados; no partir por métodos arbitrarios |

Hay nueve clases normales en esta selección. `BodySecretIT` y `PreproduccionCarteraIT` quedan fuera. `ResumenAdministrativoDiagnosticoIT` es diagnóstico optativo, no parte de estos grupos: no activar su propiedad ni contar su omisión como fallo de este plan.

**Prerrequisito de Chrome del grupo 2:** `AutenticacionApiIT` busca `frontend/dist/frontend/browser/index.html`, mientras el JAR compila Angular en su carpeta única. Preparar también el build normal una vez; no copiar el índice `/ui/` del JAR como sustituto:

```powershell
Push-Location frontend
try {
    npm.cmd run build
    if ($LASTEXITCODE -ne 0) { throw 'Build requerido por Chrome fallido' }
} finally { Pop-Location }
```

Con las guardas revisadas, elegir **un solo grupo** y ejecutar el siguiente bloque. Repetirlo solo para pasar al grupo siguiente tras revisar el anterior; no pegar una secuencia que ignore los fallos:

```powershell
$clases = 'SqlServerContainerSmokeIT'
$inicio = [DateTime]::UtcNow
& ./mvnw.cmd -o -B -ntp -Pintegration "-Dit.test=$clases" test-compile failsafe:integration-test failsafe:verify
$codigo = $LASTEXITCODE
$evidencia = Join-Path $PWD ('target/evidencias-16gb/' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $evidencia | Out-Null
git rev-parse HEAD | Set-Content -LiteralPath (Join-Path $evidencia 'source-head.txt')
$clases | Set-Content -LiteralPath (Join-Path $evidencia 'seleccion.txt')
foreach ($clase in $clases.Split(',')) {
    $ruta = Join-Path $PWD "target/failsafe-reports/TEST-com.lionsun.integration.$clase.xml"
    if (!(Test-Path -LiteralPath $ruta) -or (Get-Item -LiteralPath $ruta).LastWriteTimeUtc -lt $inicio) {
        throw "Falta XML nuevo de $clase; conservar consola y no aprobar la etapa"
    }
    Copy-Item -LiteralPath $ruta -Destination $evidencia
    [xml]$xml = Get-Content -Raw -LiteralPath $ruta
    $xml.testsuite | Select-Object name,tests,failures,errors,skipped,time
}
if ($codigo -ne 0) { throw "Grupo fallido con exit ${codigo}: no reintentar ni avanzar sin diagnostico" }
```

Revisar manualmente también que cada XML tenga tests positivos, cero failures/errors y que los skips estén explicados. Si falló Maven, conservar la salida privada y los XML disponibles antes de cualquier diagnóstico; nunca presentar solo los XML de las clases que sí terminaron como un grupo aprobado. Un resumen Failsafe antiguo no acredita esta invocación. Si hay una modificación durante las correcciones, registrar el diff y el nuevo identificador de fuentes antes de repetir la selección afectada.

Después de cada grupo, revisar `docker ps`, ausencia de Maven y memoria. Testcontainers debe cerrar su SQL propio. Si hay restos, identificar sus IDs/etiquetas y diagnosticar; no usar `docker prune`, borrar volúmenes ni detener contenedores ajenos. Una invocación Maven a la vez; el POM ya establece fork único y JUnit sin paralelismo. No cambiar su configuración.

## Suites especiales: solo en entorno realmente independiente

`BodySecretIT` y `PreproduccionCarteraIT` usan `ServidorPreproduccion`: requieren la propiedad de aislamiento y un SQL propio. La laptop prestada no se considera aislada solo por tener 16 GB ni por pasar un switch. Exigir un equipo/VM Windows de pruebas independiente, sin bases, contenedores, credenciales o volúmenes operativos, sin motor SQL persistente activo ni otras suites. Si no se cumple, ambas suites quedan pendientes; no sortear las guardas.

Reutilizar exactamente el lanzador existente y [PREPROD-02A](PREPROD-02A.md). No añadir variables JVM/JDBC que el lanzador rechaza. En ese destino, tras comprobar las condiciones, ejecutar una etapa por vez:

```powershell
& ./dev/preprod-02a.ps1 -JavaHome $jdk -ServidorAislado -Etapa smoke
# Revisar resultado, XML nuevos, memoria y cierre del SQL antes de ejecutar nuevas.
& ./dev/preprod-02a.ps1 -JavaHome $jdk -ServidorAislado -Etapa nuevas
```

La etapa `nuevas` selecciona únicamente las dos suites especiales, de forma secuencial. Conservar copia de sus XML nuevos y la revisión exacta, revisando ambos resultados. No ejecutar `-Etapa completa` por rutina: mezcla todas las selecciones y no es requisito automático de este traslado. Una futura regresión conjunta conserva su propio estado pendiente y no se acredita sumando ejecuciones dirigidas.

## Supervisión, criterios de aceptación y regreso

Durante builds/integraciones, observar desde otra consola (sin lanzar otra suite):

```powershell
Get-CimInstance Win32_OperatingSystem | Select-Object @{Name='LibreMiB';Expression={[math]::Floor($_.FreePhysicalMemory/1024)}}
Get-CimInstance Win32_PerfFormattedData_PerfOS_Memory | Select-Object PercentCommittedBytesInUse,PagesInputPersec
docker stats --no-stream
```

Antes de cada integración deben seguir disponibles 3 GiB en el host y los 6 GiB efectivos en Docker. Durante la ejecución detener ordenadamente el Maven/JAR propio ante presión, paginación sostenida, margen menor de 1536 MiB sostenido, OOM, errores SQL 701/17803 o degradación marcada. No esperar un OOM para parar, no rebajar las guardas, no ampliar timeouts ni reiniciar SQL para fabricar un resultado favorable. Un warning Hikari aislado no demuestra la causa. Las guardas de admisión no son vigilancia continua: el lanzador `jar-local` supervisa builds, pero el JAR en primer plano y el lanzador de preproducción requieren observación.

| Cierre | Criterio verificable |
| --- | --- |
| Traslado íntegro | Bundle verificado, HEAD y padre correctos, árbol limpio e inventario de doce archivos del commit; once cambios preservados más esta guía |
| Java/UI sin SQL | Pruebas dirigidas del checkpoint ejecutadas, XML nuevos aprobados, sin atribuirles evidencia anterior |
| JAR integrado | Build real aprobado, inspección y SHA-256, shell/assets reales, F5 y chunks en Chrome, sesión/CSRF/roles conservados, conexión acreditada solo a la base aislada de pruebas |
| Integración normal | Nueve clases identificadas, resultados nuevos completos por grupo, ningún fallo/error ni omisión pendiente; un solo SQL y sin bases persistentes |
| Suites especiales | Ambas ejecutadas mediante el procedimiento aislado; si falta entorno o ejecución, declarar pendiente expresamente |
| Límites | Sin datos reales, cambios financieros/migraciones, exposición de red ni push. La validación técnica no es aceptación comercial ni certificación productiva |

No aprobar el cambio completo si faltan arranque/HTTP reales, tests esenciales o existen fallos sin explicar. Si solo se pudo compilar, informar «compilado, ejecución pendiente». Mantener separados el resultado de jar-local y la aceptación financiera/comercial del MVP.

Para regresar: conservar commit/diff de cualquier corrección autorizada, inventario, versiones, comandos, XML y hashes de artefactos. Revisar los logs antes de trasladarlos: pueden contener cookies o secretos efímeros; no copiarlos indiscriminadamente ni publicarlos. No trasladar perfiles de navegador, `.env`, configuración de cuentas, bases ni volúmenes. Devolver cambios mediante otro bundle incremental privado o el mecanismo Git que el responsable autorice; no hacer push por iniciativa propia. La limpieza o desinstalación en el equipo prestado corresponde al propietario; no ejecutar borrados masivos, prune ni cambios globales.
