# F1 — SQL Server aislado, esquema de usuarios y autenticación

Fecha: 2026-11-10. Alcance: exclusivamente F1. Sin commit ni push. F2 pendiente de autorización.

## Entorno y primera etapa

- Java/Javac: JBR 21.0.8; Maven Wrapper: Maven 3.9.15. Se configura JAVA_HOME solamente en el proceso de cada comando. No se modifican variables globales.
- Spring Boot 4.0.6, Hibernate 7.2.12.Final y JDBC SQL Server 13.2.1.jre11 permanecen gestionados por el proyecto.
- Testcontainers 2.0.5 y Flyway 11.14.1: versiones gestionadas por Spring Boot; sin versiones sobreescritas.
- Imagen oficial fija: `mcr.microsoft.com/mssql/server:2022-CU20-ubuntu-22.04`. Motor comprobado: **16.0.4205.1**. Licencia aceptada mediante `.acceptLicense()`, con autorización previa del usuario.
- Docker CLI/Engine 29.7.2, entorno Linux con 12 CPU y aproximadamente 3.66 GiB. Windows: aproximadamente 7.67 GiB totales; 0.94 GiB libres inicialmente y 0.65 GiB en una medición posterior.
- Cada contenedor SQL temporal tiene límite propio de 3 GiB y 2 CPU; `MSSQL_MEMORY_LIMIT_MB=2048`. No se cambiaron límites de Docker Desktop ni del host.
- Puerto aleatorio publicado exclusivamente en `127.0.0.1`, contraseña aleatoria en memoria, sin reutilización y sin volúmenes persistentes configurados.
- Primera etapa aprobada: SQL inició y aceptó JDBC. Una prueba de integración pasó, junto con las 14 unitarias originales. El contenedor se cerró al terminar.
- Medición inicial de cgroup: 655048704 bytes (aproximadamente 625 MiB). Durante la segunda etapa, `docker stats` mostró aproximadamente **980.5 MiB**, CPU 199.72% durante arranque y Ryuk aproximadamente 11.19 MiB. Son muestras puntuales, no un pico garantizado.
- La DMV `physical_memory_in_use_kb` devolvió 4194304 KiB, incompatible con el límite del contenedor; no se utiliza ese dato como consumo real. Se priorizan cgroup y Docker stats.
- Se observaron errores transitorios de prelogin durante inicialización; la prueba JDBC terminó correctamente. El margen de memoria del host es estrecho: no ejecutar varios SQL Server simultáneamente.

## Implementación

- Se reutilizan `Usuario`, `RolUsuario`, `UsuarioRepository`, `UsuarioMapper` y `UsuarioResponse`.
- `Usuario` dispone de identidad, nombre y username Unicode, hash, rol, activo, versión optimista y fechas técnicas UTC. No hereda de BaseEntity: se conserva intacta esa clase para las entidades financieras futuras. Se retira únicamente la colección inversa de ventas de Usuario para permitir validación independiente.
- Solo existen `VENDEDOR` y `ADMINISTRADOR` en el enum y en la restricción SQL.
- `IdentityConfiguration` registra exclusivamente Usuario como entidad administrada y UsuarioRepository como repositorio. El escaneo de componentes se limita a `com.lionsun.f1`.
- Controllers, servicios, repositorios y SecurityConfig antiguos permanecen en disco, pero no son beans activos. No se modificó su lógica financiera. El servicio anterior de usuarios permanece temporalmente inactivo para no exponer sus operaciones sin controles nuevos.
- `IdentityService` implementa el alcance activo de usuarios con transacciones y autorización de método; no expone cambios arbitrarios de rol. El username se normaliza a minúsculas y la base impone unicidad sin distinguir mayúsculas.
- BCrypt con coste 12. Contraseñas de al menos 12 caracteres y como máximo 72 bytes UTF-8; nunca aparecen en respuestas ni en el `toString` del request nuevo.
- Autenticación **HTTP Basic**, sin tokens JWT, sin sesión y sin formulario de login. Se debe usar TLS al desplegar fuera de loopback; el frontend aún no forma parte de esta fase.
- CSRF permanece activo, incluso con HTTP Basic. El cliente debe obtener token y cookie antes de POST.
- Solicitudes con campos JSON desconocidos se rechazan, incluido un intento de enviar un rol de administrador.
- Registro público inexistente; creación de vendedores exclusivamente por administrador. Los usuarios inactivos no pueden autenticarse.

### Endpoints activos

| Método | Ruta | Autorización |
|---|---|---|
| GET | `/api/auth/me` | Usuario autenticado y activo; identidad obtenida de Principal |
| GET | `/api/auth/csrf` | Usuario autenticado y activo; entrega token CSRF y cookie |
| GET | `/api/admin/usuarios` | ADMINISTRADOR |
| POST | `/api/admin/usuarios` | ADMINISTRADOR y token CSRF; crea únicamente VENDEDOR |

POST acepta `nombre`, `username` y `password`. No acepta rol ni usuario responsable. Todas las demás rutas se deniegan por defecto. Los controladores financieros no se registran.

### Migración

`src/main/resources/db/migration/V1__crear_usuario.sql` crea únicamente `dbo.usuario`, con PK identity, username único, restricciones de rol, versión no negativa y nombres válidos. Flyway crea además su tabla de historial.

Hibernate utiliza exclusivamente `validate`; SQL init está desactivado. Flyway clean está deshabilitado, baseline automático deshabilitado y validación de checksum activa. Flyway está apagado por defecto fuera de las pruebas: habilitarlo requiere configuración explícita del operador.

La configuración activa eliminó el destino y las credenciales literales anteriores. Requiere `LIONSUN_DB_URL`, `LIONSUN_DB_USERNAME`, `LIONSUN_DB_PASSWORD` y, para migrar un destino nuevo expresamente autorizado, `LIONSUN_FLYWAY_ENABLED=true`. No se ha creado ni configurado una base persistente para desarrollo. No reutilizar la anterior.

## Primer administrador: procedimiento local

No hay contraseña fija, seed, endpoint público de bootstrap ni credenciales versionadas.

1. En una ejecución futura autorizada, provisionar una base **nueva**, con credenciales externas y permisos de migración apropiados. Esta fase solo ejecuta migraciones dentro de Testcontainers.
2. En una terminal privada configurar las variables de destino nuevo y habilitar Flyway explícitamente. No escribir contraseñas literales en comandos o archivos versionados.
3. Obtener usuario/contraseña con `Get-Credential`; asignar temporalmente username y contraseña a `LIONSUN_ADMIN_USERNAME` y `LIONSUN_ADMIN_PASSWORD`; solicitar nombre con `Read-Host` para `LIONSUN_ADMIN_NAME`.
4. Establecer `LIONSUN_BOOTSTRAP_ADMIN=true` en el entorno del proceso y ejecutar el JAR con Java 21. `main` elige modo **sin servidor web** y cierra el contexto al terminar.
5. `FirstAdministrator.create` toma bloqueo `TABLOCKX, HOLDLOCK` dentro de una transacción. Rechaza el bootstrap si existe cualquier usuario; si está vacía, inserta un único ADMINISTRADOR con BCrypt. Un error no introduce contraseña en el mensaje.
6. Eliminar inmediatamente las variables de bootstrap y las credenciales temporales de la sesión. Iniciar después el backend en modo normal, sin la bandera. Proteger el acceso al entorno y al host; no habilitar Actuator/env ni depuración de secretos.

No existe todavía recuperación de administradores ni promoción de vendedores por API. No improvisar cambios SQL para ello: definir una operación administrada si se necesita después.

## Aislamiento verificable

- Surefire conserva la selección de unitarias puras y excluye el driver JDBC de su classpath de ejecución. Las 14 pruebas originales y su política de denegación permanecen intactas.
- Failsafe solo se configura mediante `-Pintegration`; las clases IT llevan tag `integration`.
- La integración crea su propio contenedor y una base `lionsun_f1_<aleatorio>` dentro de él. El JDBC inicial solo usa URL y contraseña obtenidas del contenedor vivo.
- `ContainerOnlyDriver` no permite destinos externos: resuelve únicamente una capacidad registrada por la prueba, verifica que su contenedor siga activo y delega al driver real de SQL Server. La capacidad se revoca al cerrar la prueba.
- El initializer de la prueba impone en la fuente de propiedades de mayor prioridad los destinos de Hikari y Flyway, el driver de barrera, validate y clean deshabilitado. No acepta URLs proporcionadas por el entorno del operador.
- Además registra el DataSource de pruebas programáticamente, con el driver de barrera y pool de tres conexiones. Así la configuración externa específica de Hikari o JNDI tampoco puede sustituir el destino. La prueba inspecciona el driver y URL del DataSource efectivo.
- Se prueba expresamente el rechazo de destinos no registrados antes de abrir conexión. No se consulta ni utiliza el destino anterior.
- No hay H2, creación automática por Hibernate, Flyway clean ni migración de esquema anterior.

## Comandos y evidencias

Cada invocación Maven usa Java 21 en su propio proceso y el perfil integration recibe DOCKER_HOST obtenido de `docker context inspect desktop-linux`.

```powershell
$env:JAVA_HOME = 'C:/Program Files/JetBrains/IntelliJ IDEA Community Edition 2024.3.7.1/jbr'
$env:PATH = "$env:JAVA_HOME/bin;$env:PATH"
.\mvnw.cmd -B -ntp test
$env:DOCKER_HOST = (docker context inspect desktop-linux --format '{{.Endpoints.docker.Host}}')
.\mvnw.cmd -B -ntp -Pintegration '-Dit.test=SqlServerContainerSmokeIT' verify
.\mvnw.cmd -B -ntp -Pintegration '-Dit.test=LionsunSystemV1ApplicationIT' verify
```

La ejecución conjunta autorizada es `./mvnw.cmd -B -ntp -Pintegration verify`; no se deben ejecutar contenedores SQL en paralelo en este equipo.

Tras la revisión de F1, el perfil fija `forkCount=1`, `reuseForks=true` y deshabilita explícitamente el paralelismo JUnit (métodos y clases en `same_thread`). Además, ambas clases de integración SQL llevan `@Isolated`, que impide su solapamiento dentro del motor JUnit aunque se habilitara paralelismo mediante otra configuración. Cada clase cierra su contenedor antes de terminar. La garantía se limita a una misma ejecución Maven de este proyecto: dos procesos Maven independientes no comparten esta exclusión. No se cambiaron límites de Docker ni se añadieron contenedores o memoria a la configuración.

Evidencias locales no versionadas: `target/f1-stage1-report.txt`, `target/f1-integration-build.log`, `target/failsafe-reports/`, `target/surefire-reports/` y, tras aprobar la integración, `target/f1-auth-report.txt`.

### Incidencias de construcción

- Maven Wrapper no pudo arrancar dentro del sandbox; se ejecutó con autorización fuera del sandbox. No fue un problema del proyecto ni de SQL Server.
- Primera compilación detectó que `EnableJpaRepositories` no dispone de `useDefaultFilters`; se corrigió usando exclusión explícita de los repositorios distintos de UsuarioRepository. La siguiente compilación y las 14 unitarias pasaron.
- Primera ejecución de integración F1: seis pruebas aprobadas y dos fallidas por códigos HTTP sustituidos durante el despacho interno de errores. La migración, Hibernate, autenticación, aislamiento y segundo arranque funcionaron. Se permite exclusivamente `DispatcherType.ERROR` para conservar el código original; esto no habilita acceso directo a `/error` ni a rutas antiguas.

### Cobertura de integración

| Prueba | Verificación real |
|---|---|
| `SqlServerContainerSmokeIT.officialDisposableSqlServerStartsAndAcceptsJdbc` | Imagen oficial, arranque, conexión JDBC, versión y muestra de memoria; sin Spring |
| `flywayMigratesEmptyDatabaseAndHibernateValidatesOnlyUsuario` | Base inicialmente vacía, V1 aplicada, historial válido y metamodelo exclusivo de Usuario |
| `bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt` | Primer administrador, rechazo de bootstrap repetido, hash BCrypt, fechas y versión |
| `correctIncorrectMissingAndInactiveAuthentication` | HTTP real: autenticación válida, inválida, ausente y usuario inactivo; respuesta sin hash |
| `administratorAllowedSellerDeniedAndCsrfRequired` | Permisos reales, CSRF obligatorio, alta de vendedor y duplicado rechazado |
| `arbitraryAdministratorRoleAndInvalidInputAreRejected` | Rechazo del campo rol y validaciones de entrada |
| `legacyFinancialEndpointsAndServicesAreAbsent` | Inspección de mappings/beans y denegación HTTP de rutas financieras antiguas |
| `driverRejectsAnyUnregisteredDestinationBeforeConnecting` | Destinos no autorizados rechazados antes de conexión y verificación del driver/destino efectivos |
| `secondBootPreservesUsersAndDoesNotRecreateTables` | Segundo contexto contra la misma base temporal: usuarios e IDs conservados, una sola V1 y login funcional |

Las 14 unitarias originales permanecen sin cambios: 11 de política de acceso y tres de precisión monetaria. La integración nueva no utiliza la política vacía de F0 para autorizar un servidor externo: incorpora la capacidad temporal y el driver de barrera exclusivos de Testcontainers.

## Resultado inicial de F1 y estado Git, antes de las correcciones

**Primera entrega de F1 verificada.** Compilación/empaquetado e integración de esa entrega: `BUILD SUCCESS`, 2026-11-10 16:16:07 America/Lima, duración 2 min 15 s. Los resultados actualizados de las correcciones figuran al final de este documento.

- Unitarias originales: **14/14 aprobadas**, cero fallos, errores u omisiones. No inician Spring ni cargan el driver JDBC.
- Arranque SQL/JDBC de primera etapa: **1/1 integración aprobada**.
- Integración de autenticación, Flyway, Hibernate, permisos, aislamiento y segundo arranque: **8/8 aprobadas** en la ejecución final con DataSource reforzado.
- En total: **23 pruebas distintas aprobadas** mediante las invocaciones explícitas documentadas; las nueve integraciones se ejecutaron en dos comandos selectivos, no como una única ejecución conjunta.
- Último reporte de barrera: 11 conexiones gestionadas por el driver autorizado, incluida la validación del destino efectivo. Solo se utilizaron contenedores creados por las pruebas.
- Verificación final `docker ps` y `docker stats`: **sin contenedores activos**, incluido SQL Server y Ryuk. Memoria libre de Windows al cierre: 923660 KiB, aproximadamente 0.88 GiB.
- Git: rama `auditoria-lionsun`, un commit por delante de origin por el F0 previamente autorizado (`9345104`); **ningún commit ni push de F1**. Índice vacío; `git diff --check` sin errores, con aviso de normalización LF/CRLF de Git.
- Alcance de F1: seis archivos existentes modificados y 12 archivos creados, enumerados debajo. Los dos archivos Java con modificaciones previas y los cuatro Markdown anteriores conservan sus hashes originales. Las pruebas unitarias y las barreras originales de F0 no se modificaron.
- No hay pruebas finales fallidas ni bloqueos críticos detectados. Persisten las limitaciones operativas indicadas al final. **No se inicia F2.**

### Archivos de F1

Modificados:

- `pom.xml`: starter Flyway, módulo SQL Server y módulo Testcontainers SQL Server; versiones heredadas.
- `src/main/java/com/lionsun/LionsunSystemV1Application.java`: escaneo limitado y ejecución de bootstrap sin servidor web.
- `src/main/java/com/lionsun/entity/Usuario.java`: mapeo independiente, fechas UTC y versión.
- `src/main/java/com/lionsun/enums/RolUsuario.java`: ADMINISTRADOR y VENDEDOR.
- `src/main/resources/application.properties`: configuración externa sin destino anterior, validate y Flyway protegido.
- `src/test/java/com/lionsun/integration/LionsunSystemV1ApplicationIT.java`: sustituye el contextLoads bloqueado de F0 por verificaciones reales dentro de un contenedor propio.

Creados:

- `src/main/java/com/lionsun/f1/IdentityConfiguration.java`
- `src/main/java/com/lionsun/f1/IdentitySecurity.java`
- `src/main/java/com/lionsun/f1/IdentityService.java`
- `src/main/java/com/lionsun/f1/IdentityController.java`
- `src/main/java/com/lionsun/f1/IdentityErrors.java`
- `src/main/java/com/lionsun/f1/FirstAdministrator.java`
- `src/main/java/com/lionsun/f1/BootstrapRunner.java`
- `src/main/resources/db/migration/V1__crear_usuario.sql`
- `src/test/java/com/lionsun/integration/SqlServerContainerSmokeIT.java`
- `src/test/java/com/lionsun/testsupport/IsolatedSqlServer.java`
- `src/test/java/com/lionsun/testsupport/ContainerOnlyDriver.java`
- `RESULTADO_F1_LIONSUN.md`

### Límites y trabajo pendiente

- El procedimiento CLI del primer administrador se documenta y su operación transaccional se prueba directamente; no se ejecuta contra ninguna base persistente. El aprovisionamiento de una base persistente nueva sigue pendiente.
- HTTP Basic es el mecanismo mínimo verificado de F1. Falta decidir la integración concreta del futuro frontend y configurar TLS en despliegue; no se implementó Angular ni autenticación JWT.
- No hay recuperación de contraseñas, gestión de sesiones, cambio de rol, recuperación del primer administrador ni endpoint de activación/desactivación en esta entrega. La autenticación sí respeta el estado activo existente en la base.
- No se han validado cargas sostenidas ni picos de memoria. Los resultados son de desarrollo con pocos usuarios en contenedores efímeros.
- Permanecen fuera de alcance clientes, guías, pagos, cobranzas, importación y todas sus tablas. El código anterior queda conservado e inactivo para su adaptación incremental.
- El cambio ADMIN → ADMINISTRADOR y el nuevo mapeo de Usuario corresponden exclusivamente al esquema nuevo: no son compatibles con apuntar al esquema anterior. No hacerlo.
- No se ejecutó ningún SQL contra la base anterior ni se modificaron límites de Docker, IntelliJ o variables globales durante esta fase.

Referencias oficiales de infraestructura: [módulo SQL Server de Testcontainers](https://java.testcontainers.org/modules/databases/mssqlserver/) y [requisitos de SQL Server Linux](https://learn.microsoft.com/en-us/sql/linux/install-upgrade/setup?view=sql-server-ver17). La compatibilidad efectiva se verifica además mediante compilación Java 21 y las pruebas reales indicadas.

Los cambios previos de VentaController.java y Pago.java y los cuatro documentos de requisitos/diseño/diagnóstico/plan se preservan; no se incluyen en staging ni se realizan commits.

## Correcciones autorizadas tras la revisión estática de F1

### Hallazgo histórico: INFORMATIVO

El propietario confirmó que los valores antiguos de `application.properties` eran exclusivamente ejemplos ficticios y nunca se utilizaron como credenciales reales. Por tanto, su presencia histórica se reclasifica como **informativa**, sujeta a no encontrar otros secretos reales. No se reescribe historial, no se eliminan commits y no se rotan valores ficticios. La configuración actual mediante variables de entorno se conserva.

La revisión estática acotada no identificó otros secretos reales; no constituye una certificación exhaustiva de todo el historial o archivos externos al repositorio.

### Bootstrap: una sola condición y rechazo de contexto web

- `BootstrapActivation` centraliza la decisión: únicamente `LIONSUN_BOOTSTRAP_ADMIN=true` en el **entorno del proceso** activa el modo. Las propiedades Spring, archivos y argumentos CLI con ese nombre no activan por sí solos el runner.
- Tanto `main` como la condición de registro de `BootstrapRunner` utilizan esa misma decisión. Se elimina la condición SpEL anterior basada en propiedades Spring.
- En modo bootstrap, `main` selecciona NONE y registra un initializer que rechaza cualquier contexto web antes del refresh, conexiones JDBC o inicio del servidor, incluyendo un intento externo de sobreescribir el tipo de aplicación.
- El runner vuelve a exigir un contexto no web antes de leer nombre, username o contraseña y antes de invocar al servicio. Esta segunda barrera también cubre arranques que no pasen por `main`.
- Se mantienen BCrypt, el bloqueo transaccional y el rechazo de tablas de usuarios no vacías. No se modifican endpoints ni funciones financieras.

### Archivos afectados exclusivamente por estas correcciones

- `pom.xml`: ejecución Failsafe y JUnit secuencial explícita.
- `src/main/java/com/lionsun/LionsunSystemV1Application.java`: condición compartida y validación previa al refresh.
- `src/main/java/com/lionsun/f1/BootstrapRunner.java`: condición compartida y barrera antes de acceder a secretos.
- Nuevo `src/main/java/com/lionsun/f1/BootstrapActivation.java`.
- Nuevo `src/test/java/com/lionsun/unit/BootstrapActivationTest.java`: cuatro pruebas puras de activación, condición compartida y rechazo web antes de acceder a secretos o crear administradores; sin iniciar contextos Spring, JDBC o Docker.
- Las dos clases IT SQL: aislamiento JUnit explícito mediante `@Isolated`.
- Este informe.

### Verificación de las correcciones

Comando conjunto: `./mvnw.cmd -B -ntp -Pintegration verify`, con Java 21 y DOCKER_HOST del contexto Linux únicamente en el proceso. Se establece el flag de bootstrap a false exclusivamente en ese proceso de pruebas. Log local: `target/f1-correcciones-build.log`.

**BUILD SUCCESS**, 2026-11-10 16:35:25 America/Lima; duración total **1 min 57 s**.

- **18 unitarias aprobadas**: las 14 originales permanecen intactas y pasan las cuatro nuevas pruebas de bootstrap. Ninguna de estas unitarias inicia contexto Spring, JDBC o Docker.
- **9 integraciones aprobadas conjuntamente**: ocho de `LionsunSystemV1ApplicationIT` y una de `SqlServerContainerSmokeIT`. Cero fallos, errores u omisiones.
- El log muestra que la clase de autenticación terminó sus ocho pruebas y cerró sus recursos antes de iniciar la clase smoke. Ambas se ejecutaron en el mismo proceso Failsafe, PID 25588, hilo `main`.
- Los mecanismos de exclusión son tanto de configuración (un fork y sin paralelismo JUnit) como de clase (`@Isolated`). La garantía no se extiende a dos comandos Maven independientes ejecutados simultáneamente.
- Verificación Docker al finalizar: sin contenedores activos. No se modificó Docker Desktop ni los límites existentes; no se realizó una medición de pico de memoria para esta corrección. Memoria libre final del host: 1325028 KiB, aproximadamente 1.26 GiB.
- Git: índice vacío, sin commit ni push; `git diff --check` sin errores. Los hashes de los cambios previos de VentaController.java, Pago.java y los documentos históricos protegidos siguen intactos.
- No hubo acceso a bases persistentes, cambios financieros ni inicio de F2.
