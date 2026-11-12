# C5 — Consolidación de identidad

Fecha: 12 de noviembre de 2026. Alcance autorizado: exclusivamente C5.

## Resumen y equivalencia funcional

Identidad queda en `com.lionsun.identidad`, con capas controller, dto, entity, repository, service/impl, mapper y bootstrap. La implementación vigente de F1 se conserva en `UsuarioServiceImpl` y `PrimerAdministradorServiceImpl`; los consumidores dependen de sus interfaces. No se recuperan las operaciones del servicio antiguo.

Se preservan GET `/api/auth/me`, GET `/api/auth/csrf`, GET/POST `/api/admin/usuarios`, campos JSON y códigos HTTP. Los nombres de métodos Java de negocio pasan a español. El alta sigue fijando VENDEDOR, normalizando username con Locale.ROOT y aplicando trim al nombre. `CrearVendedorRequest` conserva las restricciones y un toString completamente redactado.

Las anotaciones de autorización y transacción permanecen en las implementaciones. Bootstrap conserva activación exclusiva por entorno del proceso, barrera no web anterior a secretos/JDBC, transacción y `TABLOCKX, HOLDLOCK`, y rechaza una tabla de usuarios no vacía. Los callbacks, columnas y versionado de Usuario no cambian.

La composición pasa del escaneo de f1 al módulo identidad y mantiene imports explícitos para el resto. Persistencia selecciona los cuatro repositories y exactamente Usuario, Cliente, Operacion e HistorialCambio. HTTP Basic, BCrypt coste 12, CSRF, roles y denegación por defecto permanecen. Los cambios en clientes y fuentes financieras son exclusivamente imports necesarios por el traslado; no se activan finanzas ni se modifica su lógica.

## Archivos

Rutas de producción relativas a `src/main/java/com/lionsun/`.

Trasladados/adaptados (origen → destino):

- `f1/IdentityController.java` → `identidad/controller/UsuarioController.java`.
- `f1/IdentityErrors.java` → `identidad/controller/ManejadorErroresIdentidad.java`.
- `f1/IdentityService.java` → `identidad/service/impl/UsuarioServiceImpl.java`.
- `f1/FirstAdministrator.java` → `identidad/service/impl/PrimerAdministradorServiceImpl.java`.
- `f1/BootstrapActivation.java` → `identidad/bootstrap/BootstrapActivation.java`.
- `f1/BootstrapRunner.java` → `identidad/bootstrap/BootstrapRunner.java`.
- `entity/Usuario.java` → `identidad/entity/Usuario.java`.
- `enums/RolUsuario.java` → `identidad/entity/RolUsuario.java`.
- `repository/UsuarioRepository.java` → `identidad/repository/UsuarioRepository.java`.
- `mapper/UsuarioMapper.java` → `identidad/mapper/UsuarioMapper.java`; conserva solo toResponse.
- `dto/response/UsuarioResponse.java` → `identidad/dto/UsuarioResponse.java`.

Creados:

- `identidad/dto/CrearVendedorRequest.java`, extraído de IdentityService.CreateSeller.
- `identidad/service/UsuarioService.java`.
- `identidad/service/PrimerAdministradorService.java`.
- `src/test/java/com/lionsun/unit/IdentidadContratoTest.java`.
- Este informe `RESULTADO_C5_LIONSUN.md`.

Modificados:

- `LionsunSystemV1Application.java`.
- `configuracion/ConfiguracionPersistencia.java`.
- `configuracion/ConfiguracionSeguridad.java` (import).
- `clientes/service/impl/ClienteServiceImpl.java` (import).
- `entity/Pago.java`, `entity/Venta.java` (import de Usuario).
- `service/impl/VentaServiceImpl.java` (imports de Usuario y repository).
- `src/test/java/com/lionsun/unit/BootstrapActivationTest.java`.
- `src/test/java/com/lionsun/unit/ClienteBusquedaTest.java` (import).
- `src/test/java/com/lionsun/integration/LionsunSystemV1ApplicationIT.java`.

Eliminados sin sustitución funcional:

- `services/UsuarioService.java` y `service/impl/UsuarioServiceImpl.java` antiguos.
- `dto/request/UsuarioCreateRequest.java` y `dto/request/UsuarioUpdateRequest.java`.
- Métodos antiguos UsuarioMapper.toEntity/updateEntity, exclusivos de esos contratos.

Los once archivos trasladados dejan de existir en sus ubicaciones originales. Queda una implementación por servicio de identidad. UsuarioNotFoundException conserva un consumidor financiero inactivo y se mantiene para C6.

## Verificación

Java explícito: JetBrains Runtime OpenJDK 21.0.8, JAVA_HOME del proceso apuntando al JBR de IntelliJ. Maven Wrapper y dependencias existentes, sin cambios de POM.

| Ejecución secuencial | Aprobadas | Fallidas/errores/omitidas | Duración Maven |
|---|---:|---|---|
| `./mvnw.cmd -B -ntp test` tras el traslado | 30 unitarias existentes | 0 / 0 / 0 | 35.906 s |
| `./mvnw.cmd -B -ntp -Pintegration -Dtest=IdentidadContratoTest -Dit.test=LionsunSystemV1ApplicationIT verify` | 2 unitarias nuevas + 18 IT | 0 / 0 / 0 | 5 min 13 s |

Total: 32 unitarias distintas y 18 integraciones aprobadas. La clase IT tomó 276.27 s. Ambas ejecuciones compilaron main/tests con release 21 y terminaron con BUILD SUCCESS y código de salida 0. No hubo procesos Maven simultáneos.

Verificaciones: Basic válido/inválido/ausente/inactivo; CSRF y roles; rechazo de rol arbitrario y duplicado; JSON de respuesta con exactamente cinco campos de usuario; normalización; BCrypt coste 12; límite multibyte de 72 bytes aceptado y 74 rechazado con 400 genérico sin persistencia; DTO redactado y validaciones de caracteres. Las llamadas por UsuarioService rechazan al vendedor; ambas interfaces tienen una sola implementación registrada y proxies Spring. Bootstrap inicial y rechazo repetido ejecutados por PrimerAdministradorService, además de barreras no web cubiertas por unitarias. Callbacks de creación/actualización y versionado de Usuario comprobados.

La clase IT completa conserva regresión de clientes: búsquedas C4, permisos, auditoría, rollback, replay original, conflictos de contenido/versión y tres carreras SQL con sesiones distintas; segundo arranque con usuarios, clientes, operaciones, historial y migraciones conservados. No reapareció el timeout JDBC histórico de C2 en esta ejecución; su causa original sigue sin determinarse.

Persistencia: metamodelo exacto de cuatro entidades, cuatro repositories, cinco tablas incluyendo Flyway, migraciones V1/V2 desde vacío y Hibernate validate. Sin referencias Java residuales a los tipos antiguos trasladados. Comparación con HEAD confirma que Usuario, RolUsuario, UsuarioResponse, UsuarioRepository y BootstrapActivation conservan contenido salvo package/imports. V1/V2, POM y application.properties sin diff. `git diff --check` aprobó.

Solo un SQL Server efímero 2022 CU20, sin volúmenes/reutilización y con la barrera ContainerOnlyDriver. Se conservan 3 GiB/2 CPU y pool 3. La comprobación final de Docker no muestra contenedores activos. SqlServerContainerSmokeIT no se ejecutó: la clase IT seleccionada ya cubre migraciones, esquema y motor real dentro de este incremento; no hay pruebas omitidas dentro de las suites seleccionadas.

Incidencias observadas: avisos prelogin durante el arranque del contenedor, seguido de conexión y suite completas satisfactorias; un aviso Hikari de retraso de hilo (delta aproximado 51 s), sin fallo asociado demostrado. Medición puntual posterior: SQL Server 1.052 GiB/3 GiB y CPU 61.76%; Windows 655456 KiB libres sobre 8041336 KiB visibles. No es una medición de pico ni demuestra la causa del aviso. No se alteraron límites, timeouts, locks o assertions. Los errores SQL inducidos por las pruebas de rollback/colisión fueron esperados y sus assertions aprobaron.

Evidencia local: `target/c5-unit-build.log`, `target/c5-integration-build.log`, reportes Surefire/Failsafe y `target/f2-auth-report.txt`, `target/f2-concurrency-report.txt` (nombres históricos generados por la suite). Los logs conservan el hallazgo diagnosticado; no se copian valores sensibles al informe.

## Diagnóstico de seguridad — estado al cierre de C5

El hallazgo está confirmado en logs locales de pruebas: C3, C4 y esta ejecución C5 contienen cada uno un aviso de DefaultHandlerExceptionResolver con error del campo password y su valor rechazado. Solo se inspeccionaron datos de prueba; no hay evidencia de exposición de credenciales reales. Este informe omite los valores.

Ruta identificada en las fuentes Spring 7.0.7 disponibles localmente en la caché Maven (versión confirmada en el classpath del reporte de pruebas):

1. La validación de `@RequestBody @Valid` produce MethodArgumentNotValidException y BindingResult con FieldError; este conserva rejectedValue.
2. El advice de identidad solo trata DataIntegrityViolationException e IllegalArgumentException. La excepción de validación pasa al resolver MVC por defecto.
3. AbstractHandlerExceptionResolver registra mediante buildLogMessage la representación de la excepción; DefaultHandlerExceptionResolver habilita su categoría WARN.
4. MethodArgumentNotValidException.getMessage concatena los errores y FieldError.toString incluye rejectedValue. El toString redactado del DTO no interviene en ese recorrido.

Alcance: solicitudes que alcancen validación del alta de vendedor con password inválido por las restricciones del DTO. El endpoint requiere administrador y CSRF. Una contraseña válida no queda automáticamente expuesta por esta ruta porque no genera un FieldError de password. La comprobación adicional de bytes UTF-8 en el servicio lanza un error genérico, tratado por el advice existente. La revisión no certifica todos los niveles de logging ni todas las rutas futuras.

La respuesta HTTP actual no necesita contener el valor para que este aparezca en logs. `server.error.include-message=never` y `include-stacktrace=never` protegen el cuerpo HTTP, no el mensaje del resolver.

Propuesta para aprobación separada: personalizar de forma acotada el mensaje registrado por el resolver MVC que procesa esta validación, excluyendo valores rechazados y la representación completa de la excepción, y preservando su resolución HTTP existente. Revisar también los caminos DEBUG de los resolvers. Evitar silenciar indiscriminadamente todo el logging. Si se prefiere un handler específico, acordar antes el cuerpo/código/cabeceras resultantes y cubrir el posible logging DEBUG de ExceptionHandlerExceptionResolver; agregar solo un handler no prueba por sí mismo ausencia de filtraciones en todos los niveles.

Pruebas necesarias para esa corrección:

- Capturar eventos de logging y excepciones adjuntas con un marcador sintético no impreso, para password ausente/null/corto/largo y errores combinados; verificar ausencia del marcador en INFO/WARN/ERROR y DEBUG.
- Comparar cuerpo JSON, código 400 y cabeceras con el comportamiento previo; comprobar que no persiste usuario.
- Distinguir límites de caracteres y bytes UTF-8; probar casos válidos y rechazo del servicio.
- Conservar toString redactado y ausencia de contraseña/hash en me, listado, alta, errores, auditoría y recibos.
- Mantener Basic, permisos, CSRF y observabilidad útil sin valores de entrada sensibles.

Durante C5 no se modificó ningún handler, configuración de logging ni contrato HTTP para corregir este hallazgo. La petición exigía presentar primero el diagnóstico. La autorización posterior y sus resultados se documentan más abajo.

## Estado Git y límites

Inicio y cierre: rama `auditoria-lionsun`, HEAD `26cd6ec`. Árbol e índice inicialmente limpios; al cierre, índice vacío y cambios de C5 pendientes: diez archivos versionados modificados, quince rutas originales eliminadas y dieciséis archivos nuevos sin seguimiento. Once eliminaciones/nuevos corresponden a los traslados documentados. Sin commit ni push. V1/V2, POM y configuración runtime de propiedades quedan intactos. No se usan bases persistentes ni se inicia C6/F3.

Al cerrar C5, la corrección de la exposición en logs quedó pendiente de autorización. La observación histórica del timeout de C2 mantiene su seguimiento previsto para C8; no se cambian límites, locks, aislamiento ni assertions para ocultar fallos.

## Corrección de seguridad post-C5 — autorización posterior

Esta sección registra el trabajo autorizado después del diagnóstico anterior. No inicia C6 ni F3 y no modifica el resultado histórico de C5.

### Alternativas y decisión

A: un @ExceptionHandler de MethodArgumentNotValidException en identidad sería corto, pero ExceptionHandlerExceptionResolver seguiría recibiendo la excepción original y su clase base puede representarla en DEBUG. También exigiría reproducir el sendError actual para conservar el despacho de errores y su JSON. No basta con devolver un nuevo Map de error.

B, seleccionada: WebMvcConfigurer.extendHandlerExceptionResolvers antepone un resolver específico al DefaultHandlerExceptionResolver existente. El resolver específico solo acepta la validación del parámetro CrearVendedorRequest declarado en UsuarioController. Para errores ajenos retorna null, dejando la cadena original intacta. Se conservan los resolvers existentes y su orden relativo; no se construye un handler global.

La revisión local encontró otra ruta relevante: AbstractHandlerExceptionResolver utiliza DisconnectedClientHelper antes de construir el aviso habitual. Este helper puede interpretar frases contenidas en el mensaje de validación como desconexiones y registrar la excepción en DEBUG/TRACE. Por tanto, sobrescribir únicamente buildLogMessage no cubre todas las rutas.

La solución construye un MethodArgumentNotValidException diagnóstico con BindingResult nuevo, sin target, rejectedValue, argumentos, mensajes por defecto, source ni causa original. Solo admite campos nombre/username/password y códigos NotBlank/NotNull/Size/Pattern; los demás se sustituyen por etiquetas fijas campo/Validacion. Esta copia segura es la única entregada al tratamiento estándar de Spring, incluido el detector de desconexiones y el aviso de respuesta comprometida. No cambia el DTO, sus validaciones ni los servicios.

Se mantienen el constructor estándar de la excepción, su 400 y detalle genérico, cabeceras y sendError de Spring. La respuesta ya comprometida conserva estado, cabeceras y contenido. No se registra la excepción original ni se adjunta como causa de la copia.

### Archivos de esta corrección

Creados:

- `src/main/java/com/lionsun/configuracion/ConfiguracionErroresValidacion.java`.
- `src/main/java/com/lionsun/configuracion/ResolverValidacionVendedor.java`.
- `src/test/java/com/lionsun/unit/ResolverValidacionVendedorTest.java`.
- `src/test/java/com/lionsun/testsupport/CapturaLogs.java`.

Modificados sobre C5:

- `src/main/java/com/lionsun/LionsunSystemV1Application.java`: import explícito de configuración.
- `src/test/java/com/lionsun/unit/ConfiguracionTecnicaTest.java`: exclusión de la configuración en contexto no web y comparación contra la composición previa.
- `src/test/java/com/lionsun/integration/LionsunSystemV1ApplicationIT.java`: comparación HTTP y captura de eventos.
- `RESULTADO_C5_LIONSUN.md`: esta sección.

Sin traslados o eliminaciones adicionales. No se modifican entidades, repositories, servicios, migraciones, POM ni propiedades de logging/runtime.

### Evidencia y resultados

Corrección verificada en el alcance descrito: 14 unitarias distintas y seis integraciones aprobadas; sin fallos, errores u omisiones en las ejecuciones finales. Java 21.0.8 explícito y Maven Wrapper, una ejecución Maven y un SQL Server efímero a la vez. No se accedió a bases persistentes.

Primera ejecución unitaria: 13 pruebas, 12 aprobadas y una fallida; Maven 29.785 s. Falló exclusivamente una assertion nueva que suponía que un contexto no web no contiene ningún WebMvcConfigurer. La configuración nueva sí estaba excluida. La inspección de spring-security-config 7.0.5 identificó AuthorizationProxyWebConfiguration, importada por method security y presente previamente. Se corrigió la comprobación para comparar la composición MVC con/sin la configuración nueva, manteniendo la assertion de exclusión. No se modificó seguridad ni se eliminaron assertions existentes.

Segunda ejecución dirigida: 13/13 aprobadas, sin fallos/errores/omisiones, Maven 17.042 s. Compila main/tests con Java 21.0.8 explícito. Incluye las cinco pruebas del resolver, dos de contrato, dos técnicas y cuatro de bootstrap. Logs locales: `target/post-c5-security-unit.log` y `target/post-c5-security-unit-final.log`.

La comparación HTTP usa solicitudes secuenciales contra el mismo servidor/base efímera: primero la cadena original sin el resolver específico y después la cadena protegida. Solo durante la referencia de prueba se deshabilita temporalmente la categoría del resolver estándar, restaurándola en finally, para no reproducir el defecto conocido en archivos de log. No es configuración de producción ni un silenciamiento global. Se mantienen autenticación/CSRF en ambas fases.

Las comprobaciones comparan códigos, cabeceras salvo Date y JSON salvo el valor temporal timestamp; no eliminan campos contractuales adicionales. Comprueban ausencia de persistencia en rechazos. La captura inspecciona mensajes, mensajes formateados, argumentos, MDC, pares estructurados y causas/suppressed de throwables; los fallos usan mensajes genéricos sin imprimir los marcadores.

Integración dirigida: seis casos aprobados, cero fallos/errores/omisiones; Maven 3 min 31 s y clase IT 203.877 s. Se ejecutó `test-compile failsafe:integration-test failsafe:verify` con perfil integration y selección por métodos: metamodelo/migraciones, bootstrap, autenticación, permisos/CSRF/alta, contratos/UTF-8 y la nueva prueba de logging/comparación HTTP. No se repitió Surefire durante esa ejecución. Evidencia: `target/post-c5-security-integration.log` y reportes Failsafe.

La nueva prueba compara diez entradas: password ausente, null, corto, largo, validaciones combinadas, errores exclusivos de nombre o username con password válido, frases que activarían el detector de desconexiones y exceso de bytes UTF-8. Se comparan diez respuestas de referencia con veinte respuestas protegidas (diez en WARN y diez en DEBUG), siempre 400 y sin crear usuarios. Coinciden las cabeceras salvo Date y los cuerpos JSON salvo el valor timestamp. El rechazo adicional por bytes conserva el cuerpo genérico previo. Continúan visibles los campos password/nombre/username y los códigos Size/NotNull/NotBlank/Pattern. No se detectan marcadores en los eventos inspeccionados ni en las respuestas.

El alta con exactamente 72 bytes UTF-8 se prueba en DEBUG: 201, usuario VENDEDOR y autenticación posterior correcta, sin password/hash en la respuesta y sin marcadores en logging. La validación de 74 bytes devuelve 400. Los casos existentes seleccionados conservan BCrypt coste 12, autenticación ausente/inválida/inactiva, rechazo del vendedor y requerimiento de CSRF. Las unitarias verifican exclusión de la configuración nueva en no web, barreras del runner y conservación de encoder/reloj. La composición HTTP comprueba una configuración nueva, un resolver protector, inmediatamente anterior al resolver estándar que sigue disponible para los errores ajenos.

Comprobación final adicional: seis unitarias del resolver aprobadas, cero fallos/errores/omisiones; Maven 15.193 s. Se añadió un caso que activa expresamente el fallback DEBUG de AbstractHandlerExceptionResolver sin categoría WARN en esa instancia de prueba. Se conservan los casos de respuesta comprometida (estado 202, cabecera y cuerpo previos intactos), metadatos maliciosos/desconocidos, aislamiento de otras excepciones/controladores y orden de resolvers. Evidencia: `target/post-c5-security-debug-fallback.log`. Esta ejecución no repitió integración.

No se repitieron las unitarias ajenas ni la suite completa de clientes/concurrencia ni SqlServerContainerSmokeIT. Los seis métodos seleccionados de los diecinueve IT actuales aportan la cobertura pertinente; los trece restantes no fueron ejecutados en esta corrección. Se preservan las evidencias anteriores de C5 sin atribuirles una nueva ejecución.

Docker no mostró contenedores activos antes ni después. Se conservaron los límites de SQL Server y el pool existentes. No hubo fallos de integración ni timeout JDBC; el arranque de aplicación tomó 105.321 s y no se modificaron límites para reducirlo. Los avisos de conexión durante el arranque no impidieron la suite. No se afirma una causa de rendimiento ni se midió consumo máximo.

Estado Git final: rama auditoria-lionsun, HEAD 26cd6ec, índice vacío, sin commit/push. Incluyendo el trabajo previo de C5: once archivos versionados modificados, quince rutas eliminadas y veinte archivos nuevos sin seguimiento. La corrección agrega cuatro archivos y modifica los cuatro enumerados arriba, sin eliminaciones adicionales. V1/V2, POM y application.properties sin diff; `git diff --check` aprobó. C6/F3 no iniciadas.

### Riesgos y alcance

La protección cubre el recorrido actual de validación de CrearVendedorRequest. La lista permitida elimina los valores y mensajes de entrada, conservando campos, códigos y cantidad de errores; códigos futuros desconocidos tendrán etiqueta Validacion hasta una revisión autorizada. Se pierde deliberadamente el valor rechazado, no el aviso de validación.

Cambios futuros de Spring, validadores o handlers de identidad requieren mantener estas pruebas. Si desaparece el resolver estándar esperado, la configuración falla al arrancar en lugar de dejar silenciosamente la protección sin instalar. No se garantiza ausencia de secretos en instrumentación futura que registre cuerpos HTTP completos o eventos ajenos a esta ruta.

Los logs históricos de C3/C4/C5 no se reescriben ni eliminan; conservan evidencia sintética del diagnóstico anterior. No hay evidencia de credenciales reales expuestas.
