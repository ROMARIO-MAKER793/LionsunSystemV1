# JAR local de Angular + Spring Boot (solo pruebas)

Incremento sobre `0f62950`, rama `feature/frontend-angular`. No autoriza apertura con datos reales, cambios de firewall ni migraciones de la base operativa.

## Alcance e implementación

El perfil Maven `jar-local` reutiliza el empaquetado ejecutable de Spring Boot y el procesamiento de recursos ya disponibles. No añade plugins ni dependencias. `dev/jar-local.ps1 compilar` ejecuta secuencialmente el CLI Angular instalado (equivalente al `ng build` existente) y el Maven Wrapper. No inicia Docker, Angular Dev Server, Spring ni SQL durante la compilación.

Cada intento utiliza `target/jar-local/<fecha-id>/`: Angular produce `angular/browser`, Maven copia su contenido a `BOOT-INF/classes/static/ui/` y genera el JAR en esa misma carpeta del intento. No se copia nada a `src/main/resources`, no se modifica el `dist` frontend habitual y no se reutilizan clases/assets de intentos anteriores. El perfil Maven por sí solo **no compila Angular**: usar el lanzador y comprobar el artefacto. El comando `package` omite tests de forma explícita; no acredita pruebas aprobadas.

El build específico conserva `<base href="/">` y emplea `--deploy-url=/ui/`, incluidos los chunks cargados de forma diferida. El desarrollo por puerto 4200 y su proxy permanecen como estaban. La aplicación empaquetada utiliza un solo origen HTTP: las URL relativas `/api/...` ya existentes no requieren CORS ni proxy.

`ControladorFrontend` entrega directamente `index.html` en GET/HEAD a `/`, `/login`, `/app` y `/app/**`. No usa un fallback global ni un forward hacia `/api`. Los recursos reales se sirven mediante Spring Boot en `/ui/**`; un archivo inexistente conserva su error y `/app/no-existe.js` responde 404. Las rutas ajenas a estos espacios mantienen la denegación por defecto. No se autoriza POST a las rutas de UI.

El shell y los assets son públicos; no contienen datos de usuarios o financieros. Mantienen los filtros y cabeceras de Spring Security. Su carga no consulta SQL para revalidar una sesión anterior: esto permite mostrar el login aunque haya vencido una sesión o SQL no esté disponible. Las API protegidas siguen revalidando activo/rol, con los permisos existentes, sesión HttpOnly, BCrypt y CSRF. No se cambia HTTP Basic (sigue deshabilitado). El shell se entrega con `Cache-Control: no-store` para evitar fijar un índice de una versión anterior.

## Recursos y preparación

- Windows PowerShell 5.1; Java 21 indicado por ruta, preferiblemente instalado fuera de IntelliJ. El JAR solo necesita su runtime Java 21 para ejecutarse, no Maven ni Node.
- Para compilar: JDK 21 completo, Node admitido por `frontend/package.json`, `frontend/node_modules` preparado y caché Maven/Wrapper disponible. El lanzador no instala dependencias y usa Maven offline. Si falta una dependencia, detener y preparar la caché en una tarea separada; no cambiar versiones para resolverlo.
- Admisión conservadora: **1536 MiB físicos libres** antes de una compilación, tests Java o arranque. Durante build/tests se comprueba memoria cada dos segundos y se termina únicamente el árbol de procesos propio si baja de 512 MiB. Los límites no certifican capacidad ni rendimiento. No ejecutar cargas simultáneas.
- No cerrar automáticamente aplicaciones ajenas. Guardar trabajo y liberar memoria antes del ensayo. Si hay presión, no rebajar la guarda: continuar con sintaxis y preparación, dejando la validación real pendiente.
- SQL Server 2022 Express ya aprovisionado, base **exclusiva de pruebas** `LionsunSystemV1_Pruebas`, esquema vigente previamente preparado y cuenta SQL de pruebas con permisos adecuados. Este incremento no crea bases ni usuarios y no aplica migraciones. No reutilizar credenciales comerciales ni el lanzador `dev/local.ps1`, que corresponde a Docker Dev.

## Compilación y pruebas dirigidas

Desde la raíz, en una consola limpia; sustituir la ruta por un JDK 21 existente:

```powershell
$jdk = 'C:\Java\jdk-21'
& ./dev/jar-local.tests.ps1
& ./dev/jar-local.ps1 -Accion probar-java -JavaHome $jdk
# Revisar los XML de esa invocación antes de compilar.
& ./dev/jar-local.ps1 -Accion compilar -JavaHome $jdk
```

`probar-java` selecciona únicamente `FrontendEmpaquetadoTest` y la regresión existente `SesionSeguraTest`, con repositorio simulado y sin DataSource. No selecciona `*IT`, Testcontainers ni suites pesadas. Genera evidencia propia en `target/jar-local-tests/<id>/`.

`compilar` ejecuta el equivalente a estos comandos, con directorio nuevo y logs privados por etapa:

```text
node --max-old-space-size=768 frontend/node_modules/@angular/cli/bin/ng.js build --configuration=production --output-path=<intento>/angular --deploy-url=/ui/
mvnw.cmd -o -B -ntp -Pjar-local -Djar.local.directory=target/jar-local/<id> -DskipTests -DskipITs package
```

El CLI Angular se ejecuta desde `frontend`, con la ruta absoluta a `ng.js`. Maven utiliza temporalmente `JAVA_HOME` y `MAVEN_OPTS=-Xms64m -Xmx384m`; los restaura al terminar. El fork de tests dirigidos tiene heap máximo de 384 MiB. No se modifican límites globales, pool JDBC, SQL, aislamiento ni timeouts. Los fallos se conservan; no hay reintentos automáticos.

Copiar la ruta exacta del artefacto que devuelve el comando, sin elegir un JAR anterior por su nombre:

```powershell
$jar = 'C:\ruta\LionsunSystemV1\target\jar-local\<fecha-id>\LionsunSystemV1-0.0.1-SNAPSHOT.jar'
& ./dev/jar-local.ps1 -Accion inspeccionar -Jar $jar
```

La inspección verifica manifest ejecutable, clase del controlador frontend, configuración, índice Angular, referencias de assets y ausencia de fixtures/sourcemaps; imprime SHA-256. No inicia Java y no sustituye un arranque real. Guardar también HEAD, diff y selección de pruebas: durante este incremento HEAD sigue siendo `0f62950` más cambios pendientes, no un commit nuevo.

## Arranque aislado mediante variables de entorno

No reutilizar una terminal con overrides `SPRING_*`, bootstrap o parámetros JVM/Maven. El lanzador los rechaza sin imprimir valores. No admite argumentos Spring arbitrarios.

```powershell
$env:JAVA_HOME = 'C:\Java\jdk-21'
$env:LIONSUN_DB_URL = 'jdbc:sqlserver://127.0.0.1:14333;databaseName=LionsunSystemV1_Pruebas;encrypt=true;trustServerCertificate=true'
$credencialPruebas = Get-Credential -Message 'Cuenta SQL restringida de la base aislada de pruebas'
$env:LIONSUN_DB_USERNAME = $credencialPruebas.UserName
$env:LIONSUN_DB_PASSWORD = $credencialPruebas.GetNetworkCredential().Password
try {
    & ./dev/jar-local.ps1 -Accion iniciar -Jar $jar
} finally {
    Remove-Item Env:LIONSUN_DB_PASSWORD -ErrorAction SilentlyContinue
    Remove-Item Env:LIONSUN_DB_USERNAME -ErrorAction SilentlyContinue
    $credencialPruebas = $null
}
```

Los valores privados solo viven en el proceso; no escribirlos en `.ps1`, Git, argumentos Java, historial de comandos o documentos. Proteger las consolas y logs locales. La ruta del JAR y el JDK se pasan explícitamente: IntelliJ puede estar cerrado.

El lanzador rechaza cualquier URL distinta de la anterior, incluidos `Operativa`, otro servidor, otro puerto o propiedades JDBC adicionales. Esa validación ocurre antes de lanzar Java. También rechaza credenciales vacías y un puerto HTTP ocupado, sin detener procesos ajenos.

Ejecuta directamente `java -Xms128m -Xmx384m -jar ...`, con configuración classpath, `server.address=127.0.0.1`, puerto HTTP 8484 y `spring.flyway.enabled=false` fijados en los argumentos. Hibernate conserva `ddl-auto=validate`. **No ejecutar con `LionsunSystemV1_Operativa` ni habilitar Flyway como solución a un error de esquema.** El usuario SQL debe tener acceso exclusivamente al destino de pruebas; el nombre de una base no demuestra por sí solo su aislamiento administrativo.

`cookie.secure=false` y `trustServerCertificate=true` se limitan a este ensayo HTTP/JDBC en loopback. El valor seguro predeterminado del proyecto permanece intacto. Este lanzador no prepara HTTPS, LAN, Internet ni producción; no reutilizarlo para exponer la aplicación fuera de la laptop.

## Verificar el JAR servido y la navegación

Tras observar el arranque satisfactorio, en otra consola:

```powershell
& ./dev/jar-local.ps1 -Accion probar-http -Jar $jar
```

Las comprobaciones HTTP usan solo `127.0.0.1:8484` y acceso anónimo: shell idéntico al índice del JAR en rutas profundas, assets referenciados en el HTML, errores de recursos, JSON/401 de API, obtención de CSRF y rechazo de login sin token. No registran entidades ni ejecutan operaciones financieras. Usar solo contra el proceso de pruebas iniciado arriba. No prueban por sí solas la ejecución de Angular ni una sesión autenticada.

En Chrome, con una cuenta ficticia ya existente de esa base, completar y registrar:

1. Abrir `http://127.0.0.1:8484/login`. Confirmar render de Angular y JS/CSS con MIME correcto; ninguna solicitud a 4200 ni a otro origen.
2. Iniciar sesión; verificar el ciclo CSRF, login 204, cookie HttpOnly y `/api/auth/me` correcto. No compartir HAR/cookies/credenciales.
3. Visitar `/app/clientes`, abrir una ficha de prueba y recargar F5; repetir en `/app/guias` y un reporte permitido. Confirmar shell 200, restauración de identidad y contenido correspondiente. Recorrer al menos una pantalla diferida para verificar chunks `/ui/`.
4. Cerrar sesión y recargar una ruta protegida: Angular debe volver al login; la API permanece en 401. Repetir con roles de prueba existentes para confirmar las restricciones vigentes, sin cambiar roles o crear usuarios.
5. Abrir `/ui/no-existe.js`: debe ser 404, sin `index.html`. `/api/no-existe` conserva el rechazo actual y no devuelve un shell 200.
6. No registrar pagos ni guías como parte de esta validación del despliegue. Si se necesita una prueba funcional SQL posterior, acordar su selección y base por separado.

## Parada y diagnóstico

El proceso Java corre en primer plano. Parada normal: **Ctrl+C** en su consola; esperar el cierre de Spring/Hikari. No detener Express ni procesos ajenos. Durante el ensayo observar memoria en una segunda consola:

```powershell
Get-CimInstance Win32_OperatingSystem | Select-Object @{Name='LibreMiB';Expression={[math]::Floor($_.FreePhysicalMemory/1024)}}
Get-NetTCPConnection -State Listen -LocalPort 8484 -ErrorAction SilentlyContinue
```

El arranque tiene guarda de admisión; durante la ejecución en primer plano la vigilancia es manual. Si disminuye el margen, hay paginación sostenida o degradación, detener Java con Ctrl+C y conservar diagnóstico; no seguir navegando ni aumentar heap/timeouts. No dar por estable el despliegue con una sola muestra de memoria.

Los builds/tests guardan `angular.stdout.log`, `angular.stderr.log`, `maven.stdout.log`, `maven.stderr.log` y XML según la etapa. El runtime deja salida en consola privada; no guardar secretos ni publicar logs completos. Si se necesita conservarla, usar una carpeta privada fuera de Git. `target` se ignora por Git: preservar evidencia antes de limpiarlo.

Si falla la caché Maven offline o el CLI no está instalado, detener. Si falla el esquema, revisar con el responsable la preparación de la base de pruebas; no habilitar migraciones en este lanzador. Ante 401/403, revisar sesión/CSRF/rol sin desactivar protecciones. Si falta Angular, la inspección rechaza el JAR; no copiar un índice antiguo para obtener un 200.

## Red SQL y límites de la entrega

La lectura del 5 de diciembre confirmó listeners de SQL en `0.0.0.0:14333` y `[::]:14333`. Es una escucha en todas las interfaces, no limitada a loopback. La URL JDBC en `127.0.0.1` limita este cliente, **no la escucha del servidor**. El lanzador HTTP sí fija loopback para la aplicación. Windows informó firewall habilitado en los tres perfiles; no se localizaron reglas de entrada habilitadas cuyo nombre contenga `SQL` o `14333`. La búsqueda por nombre no descarta reglas genéricas, por programa o rangos de puertos.

Revisar perfiles y reglas efectivas de Windows y, si procede, realizar un ensayo autorizado desde otro equipo para determinar accesibilidad LAN. El listener por sí solo no demuestra exposición a Internet; tampoco permite afirmar que SQL está protegido. No se cambiaron firewall, interfaces, puertos, servicios ni router.

## Verificación de este incremento

Resultados del 5 de diciembre de 2026, sin commit ni push:

| Comprobación | Resultado |
| --- | --- |
| `& ./dev/jar-local.tests.ps1` | 28 aprobadas; última ejecución 1,45 s. Memoria/destino SQL sintéticos, rechazo completo de Operativa antes de Java, estructura ZIP, `cmd.exe` mínimo, exit code y parada simulada por presión |
| Parser PowerShell de ambos scripts | Aprobado |
| POM XML y presencia única del perfil | Aprobado; sin plugins/dependencias nuevos |
| Schema del CLI Angular instalado | `deployUrl` y `outputPath` disponibles; no equivale a compilar |
| `git diff --check` | Aprobado; aviso habitual LF/CRLF del filtro existente |
| `& ./dev/jar-local.ps1 -Accion probar-java -JavaHome 'C:/Program Files/JetBrains/IntelliJ IDEA Community Edition 2024.3.7.1/jbr'` | Guarda rechazada con 867 MiB libres (requiere 1536); exit 1 antes de ejecutar Java/Maven, menos de 1 s. No son tests Java fallidos: no se iniciaron |
| Build Angular + Maven/JAR nuevo | No ejecutado por falta de margen de memoria |
| Arranque en Express, HTTP y navegador | No ejecutados; sin acceso a bases ni credenciales privadas |
| Integraciones pesadas | Omitidas expresamente; ninguna ejecución Docker/Testcontainers |

Las muestras de memoria incluyeron 433, 1071, 614 y 867 MiB libres; no acreditan un margen sostenido. La prueba del lanzador nativo detectó dos incidencias internas, corregidas y cubiertas: quoting específico de `cmd.exe` y recuperación de `ExitCode` mediante handle en Windows PowerShell 5.1. Los errores de las herramientas durante su preparación no se atribuyen al código financiero.

Los comandos de inspección de red fueron `Get-NetTCPConnection`, `Get-NetConnectionProfile`, `Get-NetFirewallProfile`, `Get-NetFirewallRule` y sus filtros de puerto/dirección/aplicación, todos de lectura. No se cambió configuración de red ni se ensayó acceso desde otro equipo.

**Estado: preparación implementada, validación ejecutable pendiente.** El JAR real, tests Java, HTTP y Chrome solo se consideran aprobados cuando exista evidencia nueva con recursos admitidos. No atribuir resultados de `0f62950` a este código nuevo ni confundir los ZIP sintéticos de las guardas con un JAR ejecutable. El siguiente paso es liberar memoria y ejecutar una vez las pruebas dirigidas; después, si pasan y se mantiene margen, compilar e inspeccionar el JAR. El arranque requiere además la cuenta restringida y confirmación de que la base de pruebas está preparada y aislada.

Fuentes de implementación: [recursos estáticos Spring Boot 4](https://docs.spring.io/spring-boot/4.0/reference/web/servlet.html) y [autorización de recursos mediante permitAll](https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html). Se conserva el procesamiento MVC/seguridad del proyecto, sin ampliar el escaneo de componentes.
