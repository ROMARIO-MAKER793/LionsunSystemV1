# C8 — Auditoría final de consolidación C0–C7

Fecha: 12 de noviembre de 2026. Verificación sobre HEAD 3476565, rama auditoria-lionsun. Inicio con árbol e índice limpios. Sin autorización de commit/push ni inicio de F3.

## Dictamen

**Estado vigente tras la limpieza final del 13/11/2026:** el responsable aprobó la verificación funcional de las 58 pruebas y autorizó retirar el GlobalExceptionHandler inactivo. La clase se eliminó sin consumidores ni cambios funcionales; compilación completa y 13 pruebas dirigidas adicionales aprobadas. La última sección documenta esta actuación. Las advertencias Hikari/JDBC permanecen sin causa demostrada. Las anotaciones siguientes se conservan como historial.

**Actualización final del 13/11/2026:** tras autorización expresa de continuación sobre HEAD 643bfbc, aprobaron las 19 integraciones completas y el smoke (1), sin fallos, errores ni omisiones. Las 38 unitarias previamente aprobadas no se repitieron. Total verificado entre ambas etapas: 58 pruebas aprobadas. Se observó una advertencia Hikari de conexión cerrada y un aviso JDBC de socket cerrado, sin HY008 ni fallo de pruebas; su causa no está demostrada. C8 continúa pendiente de revisión y aprobación del responsable, con GlobalExceptionHandler antiguo pendiente de retirada estructural. La última sección contiene los resultados actuales; el dictamen siguiente corresponde exclusivamente a la ejecución histórica del 12/11.

**C8 no aprobada para cierre. Ejecución detenida con autorización posterior.** Las unitarias aprobaron, pero la integración conjunta presentó un criterio de concurrencia incumplido, varios timeouts JDBC y una espera sin límite en el caso de segundo arranque. No se generó un resultado final JUnit/Failsafe de C8. La interrupción cerró sus procesos y el contenedor efímero ya no existe. Además permanece un pendiente estructural inactivo. No se modifica código, configuración, requisitos, diseño futuro ni migraciones.

## Arquitectura e inventario

74 fuentes Java productivas. Monolito modular por negocio y capas; los servicios de negocio tienen interfaz e implementación única ServiceImpl. Los controllers activos consumen interfaces. EjecutorOperacion y ComandoCanonico son soporte técnico de operaciones y no requieren interfaces ficticias.

| Módulo | Fuentes | Responsabilidad y estado |
|---|---:|---|
| identidad | 14 | Usuarios, roles y bootstrap; activo con barrera no web para bootstrap |
| clientes | 13 | CRUD, estado y búsquedas aprobadas; activo; incluye excepción consumida por finanzas inactivas |
| guias | 14 | Venta/Ajuste y soporte antiguo; inactivo |
| cobranzas | 18 | Pago/AplicacionPago y soporte antiguo; inactivo |
| compartido | 2 | BaseEntity y ExcepcionNegocio para consumidores reales |
| operaciones | 4 | Comando canónico, frontera transaccional, idempotencia y persistencia de operaciones |
| auditoria | 2 | HistorialCambio y su repository |
| configuracion | 5 | Composición de persistencia, seguridad, reloj y logging seguro de validación |

Fuera de módulos: clase principal y GlobalExceptionHandler antiguo (dos fuentes). No existen declaraciones/imports de f1/f2 ni referencias productivas o de pruebas a Producto, PrecioCliente, DetalleVenta y su catálogo. Existen directorios antiguos vacíos en el workspace (incluidos f1/f2); no contienen Java ni son archivos versionados. No se borran durante esta auditoría.

Se mantienen seis pares Service/ServiceImpl: Usuario, PrimerAdministrador, Cliente, Ajuste, Pago y AplicacionPago; una implementación por interfaz. No existe servicio de Venta alternativo ni sustituto ficticio. Los únicos return null encontrados en fuentes son contratos legítimos: normalización de texto opcional y rechazo de aplicación del resolver específico; no implementaciones vacías para compilar.

### Pendiente estructural encontrado

`src/main/java/com/lionsun/exception/GlobalExceptionHandler.java` permanece como fuente obsoleta inactiva. La arquitectura prevé eliminarlo; C7 solo actualizó mecánicamente su dependencia a ExcepcionNegocio y documentó su permanencia. No está incluido en el scan de identidad ni en los imports explícitos. No representa una configuración activa alternativa, pero impide afirmar que se retiraron todas las fuentes obsoletas o que todo Java pertenece a los módulos definitivos.

Se informa y conserva: esta solicitud limita C8 a verificación y exige aprobación antes de corregir fuera de alcance. Su eliminación requiere decisión explícita; no es una regresión nueva ni se oculta con exclusiones del compilador.

### Retiradas comprobadas en el historial

- C1/C2: configuración insegura antigua y duplicación del soporte de operaciones/auditoría; composición explícita.
- C3/C4: una implementación de clientes y un repository con consultas compatibles con documentos duplicados; búsquedas según contrato aprobado.
- C5: servicio/contratos antiguos de usuario con rol/edición libres; extracción de los casos F1 a identidad. Corrección posterior de logging en el mismo commit c769b96.
- C6 (62dfc7e): 37 fuentes de catálogo y cadena de venta por productos retiradas, sin sustitutos.
- C7 (3476565): 35 traslados estructurales a módulos, sin activar finanzas ni modificar reglas.

## Seguridad y contratos

Inspección: una ConfiguracionSeguridad, un BCryptPasswordEncoder coste 12, HTTP Basic stateless, CSRF con CookieCsrfTokenRepository, roles VENDEDOR/ADMINISTRADOR y denyAll final. Actor derivado de autenticación; DTO de respuesta y mapper de usuario sin password/hash.

BootstrapActivation solo admite el entorno del proceso; main elige NONE y rechaza contexto web antes de refresh. BootstrapRunner vuelve a rechazar web antes de leer secretos. PrimerAdministradorServiceImpl conserva transacción, TABLOCKX/HOLDLOCK, tabla vacía y rechazo repetido. Las unitarias cubren las barreras no web sin JDBC.

Se conservan GET /api/auth/me, GET /api/auth/csrf, GET/POST /api/admin/usuarios y GET/POST /api/clientes, GET/PUT /api/clientes/{id}, PATCH /api/clientes/{id}/estado. Escrituras de clientes con Idempotency-Key y recibo contrato 1. No se uniforman errores ni se amplían capacidades de usuarios.

ResolverValidacionVendedor solo procesa la validación del DTO CrearVendedorRequest de UsuarioController. La copia diagnóstica no tiene target, valores rechazados, argumentos, mensajes de entrada ni causa original; solo campos y códigos permitidos. Cubre la detección interna de desconexión, logging WARN/DEBUG y respuesta ya comprometida. Se mantiene observabilidad útil. No se presenta esta protección como garantía sobre futuros loggers o capturas arbitrarias de cuerpos HTTP.

## Clientes, transacciones y consultas

ClienteRepository utiliza coincidencia parcial literal de nombre con LOCATE/LOWER, documento exacto y combinación AND; consultas paginadas con orden ID. La collation de SQL Server influye en sensibilidad; no se inventa una regla comercial adicional de acentos. Nombre/documento admiten duplicados y se incluyen clientes inactivos. Paginación page>=0, size 1–100 y normalización vigente.

Versionado y bloqueo pesimista en escrituras; creación/edición/estado se coordinan por EjecutorOperacion, sin transacción exterior del servicio. Operación, cambio, historial y recibo comparten transacción; reserva con flush. Unicidad por actor/tipo/clave y consulta limpia tras rollback; comparación de huella canónica y replay del recibo original. No se encontró REQUIRES_NEW ni implementación duplicada. Las consultas activas se validan con el contexto real; las financieras se inspeccionan como fuentes inactivas, sin certificar sus reglas futuras.

## Persistencia y aislamiento

ConfiguracionPersistencia enumera exactamente Usuario, Cliente, Operacion e HistorialCambio, y selecciona sus cuatro repositories. Guías/cobranzas no entran en el scan ni en imports de composición. Venta/Ajuste/Pago/AplicacionPago permanecen compilables pero no gestionados por JPA activo.

Migraciones idénticas al contenido de F2 (commit 0ab3141), comprobadas mediante identidad de blobs Git con el archivo actual:

- V1__crear_usuario.sql: 3d436e2fc11bd80f549251629cbf31416ab34dd6.
- V2__clientes_operaciones_historial.sql: 9515f89a7c64fa01d88a15d125063bb486542221.

Estos identificadores prueban igualdad de contenido; no son los valores numéricos de checksum de Flyway. Flyway conserva validate-on-migrate, clean-disabled y baseline deshabilitado; Hibernate ddl-auto=validate y SQL init deshabilitado. Sin nuevas migraciones ni modificación del esquema definido. El DDL de preparación y los CHECK temporales de pruebas pertenecen exclusivamente a la base efímera.

## Ejecuciones de C8

Java explícito OpenJDK JBR 21.0.8 mediante JAVA_HOME/PATH del proceso; Maven Wrapper. Primero `./mvnw.cmd -B -ntp test`: compilación main/tests (74/16 fuentes), 38 unitarias aprobadas, cero fallos/errores/omisiones, BUILD SUCCESS en 54.897 s. Evidencia: target/c8-unit-build.log y Surefire.

Después una única ejecución Maven con perfil integration y objetivos `test-compile failsafe:integration-test failsafe:verify`, sin selector de métodos/clases ni omisión de IT. No repite Surefire. Un fork reutilizado, JUnit sin paralelismo y ambas clases @Isolated. Los dos fixtures crean dos contenedores SQL sucesivos, uno a la vez; no se modifica infraestructura para compartirlos. Las solicitudes concurrentes de los casos de carrera son las necesarias para comprobar el protocolo y comparten el único SQL Server de su clase.

Integración interrumpida, sin resumen final ni XML nuevos. No se sustituyen por los reportes de C7. El diagnóstico y la detención autorizada se detallan al final.

Los XML Failsafe presentes antes de terminar esta ejecución pertenecen a C7 (seis métodos); no se reutilizan como evidencia de C8. No se declaran aprobados los casos de integración por el mero hecho de que se haya avanzado hasta ellos. El smoke test todavía no ha iniciado mientras está pendiente la clase de aplicación.

### Observación operativa durante C8

A las 12:09:20.903, antes de concluir el primer arranque, HikariPool-1 informó "Thread starvation or clock leap detected", delta 4 min 17.247 s. La aplicación terminó de arrancar a las 12:09:34.153, duración 353.346 s. No se deduce de ese aviso un agotamiento del pool, bloqueo SQL ni causa concreta de infraestructura.

Medición puntual posterior (12:09:36): SQL Server 1.045 GiB/3 GiB, CPU 83.01%; Windows 600664 KiB libres sobre 8041336 KiB visibles. No es una medición de pico ni corresponde necesariamente al intervalo que originó el aviso. No demuestra causalidad de memoria. Se conserva la ejecución original sin cambiar límites, timeouts, aislamiento, pool o assertions. La recurrencia del timeout C2 se evaluará separadamente con el resultado completo.

Posteriormente aparecieron avisos de socket cerrado y validación fallida de conexiones 91/92/90, y a las 12:19:14.811 otro retraso Hikari de 3 min 23.343 s. La inspección Docker de las 12:14:02 encontró el contenedor running, no pausado, OOMKilled=false, sin error de estado; SQL Server usaba 1.147 GiB y CPU 49.64%. Los logs del servidor no mostraron un reinicio en el tramo inspeccionado. Eso no prueba disponibilidad JDBC ni ausencia de otros problemas.

Se intentó una consulta diagnóstica de sesiones/transacciones/esperas mediante sqlcmd dentro del contenedor propio, con credencial solo en entorno, sin imprimirla. No llegó a ejecutar las consultas: expiró el login por demora de respuesta prelogin. Evidencia: target/c8-sql-diagnostic.log. No se obtuvieron esas DMV; no se aumenta su timeout ni se repite la suite para ocultar el incidente.

El reporte de carreras de esta ejecución registra: misma clave/contenido 201+201 y twoDistinctSessionsBlocked=true; diferente contenido 409+201 pero flag=false; edición 200+409 y flag=true. La segunda carrera incumple la assertion obligatoria de sincronización de la prueba, aunque sus códigos HTTP sean correctos. Su último snapshot de dm_exec_requests sí contiene dos sesiones suspendidas en LCK_M_IS (52 bloqueada por 69, 69 por 51); no sustituye al criterio de conteo sobre dm_os_waiting_tasks. El helper consulta primero el conteo, luego el snapshot, y utiliza una ventana de observación de 20 s. Las observaciones no son atómicas. No se demostró una duplicación de negocio ni se determinó por qué no se alcanzó el criterio dentro de esa ventana; atribuirlo a memoria, reloj o código sería una hipótesis.

Una inspección de pila con jcmd a las 12:29:18 muestra al hilo principal esperando HttpClient.send dentro del caso de paginación de búsquedas, posterior al caso histórico C2. Se confirma avance de la suite, sin reiniciarla ni alterar sus parámetros. No se interpreta una ejecución aún en curso como aprobada.

### Timeouts posteriores y límite del diagnóstico

El log registra QueryTimeoutException/SQLState HY008 a las 12:27:12 sobre INSERT de operacion, a las 12:30:12 sobre SELECT de operacion por actor/tipo/clave y a las 12:54:06 sobre INSERT de cliente. El segundo SQL coincide con la forma de la consulta del incidente C2, pero no se ha demostrado identidad del caso, clave o causa subyacente. Por tanto reaparece la categoría de timeout JDBC y también esa consulta; no se considera resuelta la observación C2. Los errores inducidos 547/2627 de rollback/colisión se distinguen de estos timeouts no esperados.

Hay otros avisos Hikari de retraso a las 12:26:41 (6 min 26.613 s), 12:29:25 (1 min 14.460 s) y 12:53:08 (22 min 42.507 s). No permiten distinguir por sí solos suspensión del host, salto de reloj, falta de CPU, memoria u otra causa. No se cambian límites para conseguir éxito.

La captura posterior al timeout por sqlcmd -Q devolvió un error de sintaxis cerca de SET: el transporte de comillas no conservó correctamente el comando. Ese intento no aporta DMV. Se corrigió únicamente la forma de enviar la consulta diagnóstica (stdin, sin alterar fuentes ni datos): volvió a expirar sin devolver filas. Evidencia: target/c8-sql-timeout-diagnostic.log y target/c8-sql-waits.log. Docker seguía running y OOMKilled=false a las 12:53:41, con SQL a 1.16 GiB/3 GiB y CPU 74.11%. Las capturas son posteriores, no contemporáneas a los primeros timeouts; no identifican un bloqueo causal.

A las 12:55:45, una segunda pila muestra al hilo principal leyendo un socket TDS en SQLServerStatement.executeQuery → scalar → secondBootPreservesUsersAndDoesNotRecreateTables, antes de cerrar/reabrir el contexto. La JVM llevaba 3159 s (unos 52 min 39 s). El helper scalar no configura query timeout y el socket tiene el comportamiento por defecto. Es una espera potencialmente indefinida; no se añade un límite ni se modifica la prueba sin aprobación. Se solicitó una decisión sobre detener la ejecución con su diagnóstico o continuar esperando. Hasta resolverlo no se fabrica un resultado de suite ni se inicia otra ejecución Maven.

Antes de cualquier nueva verificación: acordar el tratamiento de la ejecución bloqueada y conservar su evidencia; diagnosticar la disponibilidad SQL y la planificación temporal del entorno, obtener esperas/transacciones en el intervalo afectado si se reproduce, y evaluar la sincronización de la prueba de carreras. No se proponen aumentos de timeout ni se atribuye la causa a memoria por correlación. Una nueva ejecución o corrección requiere autorización y no convierte esta ejecución en aprobada.

## Riesgos y condiciones antes de F3

- Resolver expresamente la retirada del handler global antiguo; no ampliar escaneo a la raíz ni activar ese advice universal.
- Aprobar F3 con contratos de guías, estados, importes, deuda, permisos, concurrencia, idempotencia y auditoría; no reutilizar automáticamente las reglas antiguas inactivas.
- Diseñar nuevas migraciones autorizadas sin modificar V1/V2; el esquema vigente solo habilita identidad/clientes/operaciones/auditoría.
- Revisar AjusteMapper y venta opcional, sumas antiguas, edición de registros financieros y límites de aplicaciones en las fases correspondientes. No se corrigen en C8.
- Bootstrap sin recuperación y auditoría de altas de usuario limitada por V2 siguen siendo decisiones separadas. TLS, permisos SQL de despliegue, respaldo/recuperación y pruebas de carga requieren preparación propia.
- La observación C2 debe evaluarse con esta suite; ausencia de recurrencia no identifica ni descarta definitivamente su causa. Las advertencias Hikari se informan sin atribución automática a memoria.
- Los tests son evidencia de desarrollo, no certificación de ausencia de cualquier regresión o secreto en instrumentación futura.

## Archivos y Git

Solo se crea/actualiza RESULTADO_C8_LIONSUN.md. No se modifican fuentes, pruebas, POM, propiedades, requisitos o diseños. Logs/reportes y copias de diagnóstico permanecen ignorados en target. HEAD 3476565 conservado, sin commit/push; índice vacío. Git solo muestra este informe nuevo. Integración detenida; procesos propios y contenedor efímero ausentes en la comprobación final. La auditoría informa un resultado no aprobatorio; la consolidación no se declara cerrada.

## Resultados individuales — unitarias

| Clase | Método | Resultado | Tiempo s |
|---|---|---|---:|
| BootstrapActivationTest | webContextIsRejectedBeforeReadingSecretsOrCreatingAnAdministrator | APROBADA | 7.199 |
| BootstrapActivationTest | disabledUnlessProcessEnvironmentExplicitlyEnablesIt | APROBADA | 0.021 |
| BootstrapActivationTest | springConditionUsesTheSameProcessDecisionWithoutReadingSpringProperties | APROBADA | 0.084 |
| BootstrapActivationTest | nonWebRunnerPassesExternalCredentialsWithoutLoggingThem | APROBADA | 0.33 |
| CanonicalCommandTest | hashDistinguishesTypesNullsOrderAndTarget | APROBADA | 1.302 |
| CanonicalCommandTest | versionOneHashesRemainByteCompatibleAfterPackageMove | APROBADA | 0.007 |
| CanonicalCommandTest | normalizationPreservesAccentsAndOptionalNull | APROBADA | 0.011 |
| ClienteBusquedaTest | normalizaEspaciosSinPerderCerosYConservaPaginaYOrden | APROBADA | 0.143 |
| ClienteBusquedaTest | paginacionInvalidaConFiltrosConservaElError400SinConsultar | APROBADA | 0.075 |
| ClienteBusquedaTest | filtrosAusentesOVaciosUsanElListadoAnterior | APROBADA | 0.037 |
| ClienteBusquedaTest | documentoEsTextoSinLongitudObligatoriaNiConversionNumerica | APROBADA | 0.004 |
| ClienteContratoTest | requestsConservanLongitudesVersionMotivoYEstadoObligatorios | APROBADA | 1.86 |
| ClienteContratoTest | reciboConservaElJsonDeF2IncluyendoNulosYFechas | APROBADA | 0.156 |
| ClienteContratoTest | mapperConservaDatosVersionEInstantesSinModificarLaEntidad | APROBADA | 0.0 |
| ConfiguracionTecnicaTest | seguridadPorMetodosSigueAplicandoseEnUnContextoNoWeb | APROBADA | 3.137 |
| ConfiguracionTecnicaTest | contextoNoWebConservaEncoderBootstrapYRelojUtcSinInfraestructuraHttp | APROBADA | 2.116 |
| IdentidadContratoTest | conservaRestriccionesDelContratoDeEntrada | APROBADA | 0.069 |
| IdentidadContratoTest | requestRedactaTodosLosDatosEnToString | APROBADA | 0.0 |
| IntegrationDatabaseAccessPolicyTest | separateMigrationTargetCannotBypassTheGuardOrLeakItsUrl | APROBADA | 0.038 |
| IntegrationDatabaseAccessPolicyTest | noImplicitOrSelfDescribedTestTargetIsAuthorizedInF0(String)[1] | APROBADA | 0.063 |
| IntegrationDatabaseAccessPolicyTest | noImplicitOrSelfDescribedTestTargetIsAuthorizedInF0(String)[2] | APROBADA | 0.008 |
| IntegrationDatabaseAccessPolicyTest | noImplicitOrSelfDescribedTestTargetIsAuthorizedInF0(String)[3] | APROBADA | 0.009 |
| IntegrationDatabaseAccessPolicyTest | noImplicitOrSelfDescribedTestTargetIsAuthorizedInF0(String)[4] | APROBADA | 0.0 |
| IntegrationDatabaseAccessPolicyTest | noImplicitOrSelfDescribedTestTargetIsAuthorizedInF0(String)[5] | APROBADA | 0.004 |
| IntegrationDatabaseAccessPolicyTest | noImplicitOrSelfDescribedTestTargetIsAuthorizedInF0(String)[6] | APROBADA | 0.012 |
| IntegrationDatabaseAccessPolicyTest | noImplicitOrSelfDescribedTestTargetIsAuthorizedInF0(String)[7] | APROBADA | 0.0 |
| IntegrationDatabaseAccessPolicyTest | noImplicitOrSelfDescribedTestTargetIsAuthorizedInF0(String)[8] | APROBADA | 0.016 |
| IntegrationDatabaseAccessPolicyTest | noImplicitOrSelfDescribedTestTargetIsAuthorizedInF0(String)[9] | APROBADA | 0.0 |
| IntegrationDatabaseAccessPolicyTest | sqlServerDriverIsUnavailableToTheUnitTestRuntime | APROBADA | 0.016 |
| MonetaryPrecisionTest | partialAmountsReconcileWithoutFloatingPointResidue | APROBADA | 0.013 |
| MonetaryPrecisionTest | fractionalCentCannotBeSilentlyConvertedToTwoDecimals | APROBADA | 0.0 |
| MonetaryPrecisionTest | decimalAmountsAddExactlyToOneSol | APROBADA | 0.004 |
| ResolverValidacionVendedorTest | warnYDebugNoRecibenValoresArgumentosMensajesNiExcepcionOriginal | APROBADA | 0.21 |
| ResolverValidacionVendedorTest | extensionMantieneOrdenYResolversOriginalesConUnaSolaProteccion | APROBADA | 0.021 |
| ResolverValidacionVendedorTest | excepcionesAjenasNoSeResuelvenNiModifican | APROBADA | 0.008 |
| ResolverValidacionVendedorTest | camposYCodigosDesconocidosYErroresGlobalesNoIntroducenEntradaEnLogs | APROBADA | 0.012 |
| ResolverValidacionVendedorTest | respuestaComprometidaConservaEstadoCabecerasYCuerpoSinFiltrar | APROBADA | 0.013 |
| ResolverValidacionVendedorTest | fallbackDebugSinCategoriaWarnTambienUsaLaCopiaSegura | APROBADA | 0.003 |

## Integración — evidencia individual anterior a la interrupción

No hay XML final de esta ejecución. Las siguientes etiquetas no sustituyen el resumen JUnit.

| Método | Evidencia disponible |
|---|---|
| flywayMigratesV1AndV2AndHibernateValidatesOnlyActiveSlice | Sin resultado individual final de C8; no se declara aprobado |
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | Sin resultado individual final de C8; no se declara aprobado |
| correctIncorrectMissingAndInactiveAuthentication | Sin resultado individual final de C8; no se declara aprobado |
| administratorAllowedSellerDeniedAndCsrfRequired | Sin resultado individual final de C8; no se declara aprobado |
| arbitraryAdministratorRoleAndInvalidInputAreRejected | Sin resultado individual final de C8; no se declara aprobado |
| legacyFinancialEndpointsAndServicesAreAbsent | Sin resultado individual final de C8; no se declara aprobado |
| identidadPreservaContratoBytesUtf8YPermisosPorInterfaz | Sin resultado individual final de C8; no se declara aprobado |
| driverRejectsAnyUnregisteredDestinationBeforeConnecting | Sin resultado individual final de C8; no se declara aprobado |
| validacionPasswordNoSeRegistraYConservaHttp | Sin resultado individual final de C8; no se declara aprobado |
| secondBootPreservesUsersAndDoesNotRecreateTables | Interrumpida: última pila en reapertura de contexto, consulta de metadatos de Flyway (antes estuvo en scalar) |
| customersCrudPermissionsValidationAndCanonicalReplay | Sin resultado individual final de C8; no se declara aprobado |
| auditFailureRollsBackCustomerOperationAndKeyReservation | Sin resultado individual final de C8; no se declara aprobado |
| concurrentSameKeyAndDifferentContentUsePersistentUniqueness | Assertion de sincronización incumplida en la segunda carrera; códigos HTTP esperados |
| concurrentEditsSerializeAndRejectStaleVersion | Sin resultado individual final de C8; no se declara aprobado |
| migrationConstraintsAndExactKeysAreEnforcedBySqlServer | Sin resultado individual final de C8; no se declara aprobado |
| editAndStateReplayRemainOriginalAndDoNotChangeCurrentVersion | Sin resultado individual final de C8; no se declara aprobado |
| busquedasNombreDocumentoAndIncluyenInactivosYRespetanPermisos | Sin resultado individual final de C8; no se declara aprobado |
| busquedasPaginadasYListadoSinFiltrosConservanElContrato | Sin resultado individual final de C8; no se declara aprobado |
| busquedasTratanTextoEspecialYDocumentosComoLiterales | Sin resultado individual final de C8; no se declara aprobado |
| officialDisposableSqlServerStartsAndAcceptsJdbc (smoke) | No ejecutado: no inició antes de la interrupción |

## Detención controlada autorizada y diagnóstico final

### Evidencia y cierre de recursos

Antes de interrumpir se copiaron logs Maven/unitarias, reportes Failsafe existentes, diagnósticos SQL y reporte de carreras a `target/c8-stop-evidence/`. Se guardó un volcado completo de hilos en `thread-before-stop.txt`; no se imprimen valores sensibles. Las copias posteriores están en c8-integration-after-interrupt.log y failsafe-reports-after-stop.

Árbol identificado antes de intervenir: PowerShell 23800 → cmd 21088 → JVM Maven 15104 → cmd del fork 17600 → JVM Failsafe 23056. La última pila (13:03:20) situaba main en SQLServerPreparedStatement.executeQuery → Flyway JdbcTemplate.queryForString → SQLServerConnection.rdsAdminExists, dentro de secondBootPreservesUsersAndDoesNotRecreateTables, línea 362 (boot). No se recuperó el texto exacto de esa consulta de metadatos; las fuentes Flyway correspondientes no estaban disponibles localmente. No se inventa el SQL. El cierre Tomcat/JPA/Hikari de las 13:01:35 correspondía al primer contexto dentro de este test, no al cierre final de la suite: a las 13:01:37 ya se estaba creando el segundo contexto.

Se envió una interrupción Ctrl+C a la sesión original 73604. La sesión retornó código 1. La comprobación inmediatamente posterior no encontró ninguno de los cinco procesos identificados y Docker no mostró contenedores activos. No fue necesario taskkill, Stop-Process, docker stop/rm, prune ni borrado de volúmenes. No se tocaron procesos o contenedores ajenos. La interrupción no produce un BUILD SUCCESS ni constituye un resumen de fallos de assertions.

Comprobación final a las 13:04:39: cero procesos propios restantes y cero coincidencias para el ID exacto del contenedor SQL de C8, incluso incluyendo contenedores detenidos. Se registró en final-resource-state.txt y remaining-processes.json. El SQL y Ryuk dejaron de aparecer activos. La evidencia confirma cierre/retirada, pero no demuestra que @AfterAll alcanzara a completar cada llamada de cleanup: no hay un log final de ello. No se prolongó la recogida con más consultas SQL tras los intentos anteriores fallidos.

Duración aproximada desde inicio de Maven (12:02:53) hasta interrupción (entre 13:03:20 y 13:03:51): unos 61 minutos. No se registra una duración Maven final inexistente. Los XML de aplicación (11:34:41, seis métodos) y smoke (día anterior) y failsafe-summary.xml (11:34:42) son anteriores a C8; están preservados, pero se excluyen de su contabilización.

### Hallazgos priorizados: hechos y límites

1. **Criterio de concurrencia incumplido.** En concurrentSameKeyAndDifferentContentUsePersistentUniqueness, la segunda llamada a competing espera `bothWaiting=true`: que el conteo de sesiones distintas en dm_os_waiting_tasks, con bloqueo y espera LCK, alcance dos en la ventana de 20 s. Observó `false`; se escribió el reporte y se ejecuta assertTrue sobre ese valor. Los códigos 409/201 son compatibles con el negocio esperado pero no salvan la prueba. El snapshot posterior mostró una cadena de esperas; no hay captura atómica que explique la discrepancia con el conteo anterior. No se debilita esta assertion.
2. **Timeouts y espera JDBC transversal.** Las pilas de los tres HY008 pasan por ClienteController.crear → ClienteServiceImpl.crear → EjecutorOperacion.execute: reserva de operación/saveAndFlush (INSERT operacion, línea 55), consulta de replay (SELECT operacion, línea 43) y efecto de crear cliente (INSERT cliente, lambda crear línea 64, invocada desde execute línea 57). No son servicios financieros. Finalmente el segundo arranque queda leyendo metadatos de Flyway, fuera del caso de uso de clientes. Esto hace plausible investigar disponibilidad/planificación/conexiones como factor transversal; no demuestra una causa de infraestructura ni excluye un defecto de código.
3. **Pool y planificación temporal.** Además de conexiones cerradas y avisos de retraso, a las 12:26:35.795 Hikari informa adquisición fallida tras 361943 ms, con total=2, active=0, idle=2 y waiting=0 en ese snapshot. Existe un fallo de adquisición, pero esos valores no prueban saturación por todas las conexiones ocupadas ni fuga. La validación de conexiones cerradas complica interpretar idle como capacidad utilizable. El tiempo registrado supera ampliamente el intervalo habitual; no se atribuye automáticamente a una configuración de timeout modificada, reloj, suspensión o memoria.
4. **Bloqueos y transacciones.** Hay esperas SQL demostradas durante las carreras artificialmente bloqueadas por el fixture. No se capturaron DMV válidas durante los HY008 ni en la espera final. No hay deadlock 1205 registrado en el log inspeccionado ni un ciclo de bloqueo capturado, y no se puede afirmar ausencia global de deadlocks. Tampoco se demostró transacción abandonada o conexión filtrada. La falta de respuesta no es prueba de deadlock.
5. **Resultados parciales.** Las 38 unitarias terminaron aprobadas. La pila en el último test de aplicación demuestra avance más allá de los 18 métodos anteriores según su orden, pero no conserva su clasificación individual final. Hay al menos el fallo de assertion de carreras demostrado y tres errores JDBC no esperados en solicitudes de creación; no se equiparan tres solicitudes fallidas a tres resultados JUnit sin reporte. El test de segundo arranque quedó interrumpido en boot. Smoke no se ejecutó; no es una prueba omitida por @Disabled, sino no alcanzada por la interrupción. No se fabrican totales de IT aprobadas/fallidas/errores/omitidas.
6. **Recursos.** Los snapshots documentados muestran CPU SQL 49–83%, memoria SQL 1.045–1.162 GiB/3 GiB y OOMKilled=false. La captura previa a detener registra Windows 833092 KiB libres de 8041336 KiB visibles, SQL CPU 79.32%. Son puntos temporales: no miden pico, paginación, presión global de CPU, latencia de disco ni suspensión del host. No hay base para concluir OOM o memoria como causa exclusiva. Los timeouts y pausas pertenecen a una misma ejecución y se solapan temporalmente con el deterioro de conexiones; correlación no prueba una causa común única.

### Revisión de posibles regresiones C1–C7

Comparación directa contra F2 (0ab3141): los cuerpos de OperationExecutor/EjecutorOperacion y CanonicalCommand/ComandoCanonico son iguales después de sustituir únicamente nombre de clase y retirar package/imports/espacios para comparar. Se conserva frontera de transacción, timeout 30, reserva con flush, rollback y replay. V1/V2 idénticas. Esta evidencia no apoya una alteración de ese protocolo causada por C2.

C3 extrajo DTO/mappers y C4 añadió LOCATE/filtros/paginación a lecturas; requieren considerar sus posibles diferencias si un caso mínimo reproduce, pero no explican por sí solas un prelogin fallido o espera en Flyway. C5 agregó también pruebas de logging con más solicitudes y uso temporal de DEBUG; esa carga puede influir en tiempos, pero el primer gran retraso Hikari ocurrió durante el arranque, antes de esa prueba. No se establece causalidad. C6/C7 retiran/mueven componentes financieros inactivos y actualizan imports; no cambian configuración activa ni lógica financiera. Las pruebas previas satisfactorias aportan antecedentes, no descartan una regresión bajo la suite conjunta. No se identificó una diferencia funcional concreta que explique todos los fallos.

### GlobalExceptionHandler: alcance mínimo de retirada

Realmente inactivo por composición: scanBasePackages solo identidad e imports explícitos sin ese handler; no hay un escaneo raíz que lo registre. Tiene @RestControllerAdvice sin restricción, por lo que sería peligroso ampliar el scan sin retirarlo: podría modificar errores ajenos. La configuración actual y los contratos comprobados antes del deterioro son consistentes con su exclusión. No se atribuyen a él los timeouts SQL.

Alcance mínimo propuesto para autorización separada: eliminar solo src/main/java/com/lionsun/exception/GlobalExceptionHandler.java, comprobar cero consumidores, compilar y conservar las comprobaciones de aislamiento/contratos. No moverlo a un módulo escaneado ni reemplazarlo por un advice global. No cambiar ExcepcionNegocio ni handlers activos. Su retirada no resolvería por sí misma la disponibilidad JDBC; no se ha ejecutado aquí.

### Propuesta mínima de reproducción — no ejecutada

1. Una ejecución nueva dirigida, con fixture efímero existente y mismos límites: flywayMigratesV1AndV2AndHibernateValidatesOnlyActiveSlice, bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt, administratorAllowedSellerDeniedAndCsrfRequired, customersCrudPermissionsValidationAndCanonicalReplay y concurrentSameKeyAndDifferentContentUsePersistentUniqueness. Los cuatro primeros preparan esquema, actores y cliente sin repetir toda la suite. Conservar ambas carreras del quinto; no reducir sus assertions ni aumentar la ventana de 20 s.
2. Autorizar antes una captura diagnóstica acotada que mida en la misma ventana sesiones/esperas/transacciones, estado y uso de conexiones, latencia de las consultas de observación, recursos host/contenedor y desfases temporales. No registrar parámetros sensibles ni abrir un segundo SQL Server. Si no puede consultarse el motor, registrar esa imposibilidad sin afirmar deadlock.
3. Si reproduce, comparar la cronología del conteo y snapshot con los dos contendientes y el lock del fixture; obtener la evidencia antes de liberar los recursos. Si pasa, informar que no reproduce y no dar por resuelta C8. Acordar una segunda selección específica para segundo arranque antes de volver a la suite completa: su caso existente depende del estado ordenado de varios tests y no puede seleccionarse solo sin preparar sus prerrequisitos o autorizar una prueba diagnóstica independiente.
4. Acordar previamente cómo cancelar una nueva espera indefinida y, si se desea añadir límites exclusivamente diagnósticos a fixtures, hacerlo como cambio separado autorizado; no se introdujeron límites nuevos en esta intervención.

Sin reejecuciones, cambios de código/pruebas/configuración, migraciones, commit/push o inicio de F3. Se detiene el trabajo y se espera autorización para cualquier reproducción o corrección.

## Reproducción dirigida de concurrencia — autorización posterior

### Análisis previo a ejecutar

Se autoriza exclusivamente concurrentSameKeyAndDifferentContentUsePersistentUniqueness y cuatro prerrequisitos: flywayMigratesV1AndV2AndHibernateValidatesOnlyActiveSlice (orden 1), bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt (2), administratorAllowedSellerDeniedAndCsrfRequired (4) y customersCrudPermissionsValidationAndCanonicalReplay (8). El método afectado tiene orden 10. Los prerrequisitos preparan esquema vacío, administrador/vendedores y el estado cliente/operaciones necesario para usar las mismas llamadas y claves del fixture existente. No se ejecutan los otros métodos, incluido segundo arranque.

La carrera conserva dos subescenarios del mismo método: misma clave/contenido (201/201, recibos iguales y una única operación/cliente) y misma clave con distinto contenido (201/409, una única operación). No se separan, simplifican ni modifican.

Antes de cada carrera, una conexión del fixture abre transacción y mantiene SELECT id FROM dbo.operacion WITH (TABLOCKX,HOLDLOCK). Cada contendiente tiene HttpClient/cookies propios; obtiene CSRF antes de que se tome el lock. Tras enviar las dos solicitudes asíncronas, el fixture espera contar al menos dos session_id distintos bloqueados por esperas LCK. Se espera una sesión retenedora y dos sesiones de trabajo del producto; estas últimas pueden formar una cadena de bloqueo, no necesariamente tener el mismo bloqueador directo. La consulta de conteo no filtra por base ni acredita por sí sola la identidad de las solicitudes; el entorno aislado y las capturas ayudan a interpretar su alcance.

El criterio es una prueba de solapamiento SQL, adicional a los resultados de negocio; respuestas correctas también serían posibles con ejecución secuencial. El helper consulta el conteo y un snapshot de dm_exec_requests por separado. Repite con pausa de 100 ms y deadline de System.nanoTime de 20 s, libera el lock mediante rollback en finally y espera después los resultados HTTP con get de 30 s. La ventana no es un timeout JDBC de las propias consultas de observación; una lectura lenta puede prolongar una iteración. Estas son dependencias temporales comprobadas en código, no una conclusión de que el test sea incorrecto.

ClienteServiceImpl.crear normaliza datos, obtiene actor autenticado y calcula huella; EjecutorOperacion abre la transacción de 30 s, consulta replay, reserva operación con saveAndFlush, ejecuta alta/auditoría y guarda recibo. La UNIQUE(actor_id,tipo,clave_idempotencia) arbitra la colisión. Tras rollback, el perdedor consulta en una transacción limpia: misma huella conserva recibo; distinta huella retorna 409. No se identifica un cambio en esos contratos para esta reproducción.

La selección conserva el código exacto de la carrera, pero no toda la carga ni los registros auxiliares de los métodos excluidos de la suite fallida. Que pase la selección no demostraría por sí solo que la suite completa sea correcta o que su carga no influya.

### Instrumentación externa permitida

Sin modificar fuentes o pruebas: un observador de solo lectura, en job PowerShell propio, detecta el arranque del contexto y consulta el mismo contenedor efímero mediante sqlcmd. Muestrea cada 500 ms, con duración máxima de 180 lotes, y emite filas solo si detecta bloqueos de base de usuario. Recoge session_id/bloqueador/espera/contador de transacción, transacciones de usuario y ámbito de consulta (operacion/cliente/other), sin imprimir texto SQL ni parámetros de solicitudes. También registra CPU/memoria de contenedor y memoria libre del host. La credencial temporal solo se usa dentro del entorno del contenedor, sin imprimirla. La observación no consume el pool Hikari del producto ni abre otro SQL Server; sí añade una conexión/carga diagnóstica que limita la comparación con una ejecución sin observador.

Cada ejecución usa un directorio target/c8-concurrency-repro-N para log, reportes anteriores/posteriores, carreras y métricas. Se preserva la evidencia histórica de C8 en c8-stop-evidence. Los límites, locks, assertions, base efímera y código de pruebas se conservan. Los resultados se completarán al terminar; no se autoriza una tercera ejecución ni repetir después de un fallo/timeout.

### Resultados de las dos ejecuciones autorizadas

Ambas terminaron BUILD SUCCESS y código Maven 0, cada una con cinco métodos ejecutados, cero fallos/errores/omisiones. Se habilitó la segunda solo tras revisar éxito y ausencia de nuevos timeouts en la primera. No se ejecutaron unitarias, smoke, segundo arranque, una tercera reproducción ni la suite completa. El selector, objetivos Maven, código y observador fueron idénticos; solo cambió el directorio de evidencia y los identificadores aleatorios del fixture nuevo. Java JBR 21.0.8 y Maven Wrapper; ejecución Maven secuencial y un SQL Server a la vez.

| Evidencia | Ejecución 1 | Ejecución 2 |
|---|---|---|
| Directorio | target/c8-concurrency-repro-1 | target/c8-concurrency-repro-2 |
| Duración Maven | 2 min 39 s | 2 min 6 s |
| Duración clase IT | 149.893 s | 118.063 s |
| Método de concurrencia | 9.574 s | 8.875 s |
| race-same: bothWaiting / HTTP | true / 201,201 | true / 201,201 |
| race-different: bothWaiting / HTTP | true / 201,409 | true / 409,201 |
| Nuevos HY008, QueryTimeoutException o fallos de adquisición de pool | Ninguno registrado | Ninguno registrado |
| Avisos Hikari de retraso | Ninguno registrado | Ninguno registrado |
| Base nueva | lionsun_f1_a3dd1099a7dc49b0a767e45c10fad2e4 | lionsun_f1_5cd38b7c999545359e9b6c20d85a7de8 |

Las bases se crearon desde vacío en contenedores distintos de la misma imagen SQL Server 2022 CU20, sin reutilización ni volúmenes. Cada método afectado aprobó además igualdad de recibos de race-same, un solo cliente/operación de esa clave y una sola operación para race-different. El orden de llegada 201/409 puede invertirse entre contendientes y el test lo compara ordenado: no hay diferencia funcional por ese orden.

| Método | Resultado 1 / s | Resultado 2 / s |
|---|---|---|
| flywayMigratesV1AndV2AndHibernateValidatesOnlyActiveSlice | APROBADO / 0.829 | APROBADO / 0.983 |
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | APROBADO / 3.862 | APROBADO / 4.020 |
| administratorAllowedSellerDeniedAndCsrfRequired | APROBADO / 10.303 | APROBADO / 9.801 |
| customersCrudPermissionsValidationAndCanonicalReplay | APROBADO / 44.151 | APROBADO / 45.368 |
| concurrentSameKeyAndDifferentContentUsePersistentUniqueness | APROBADO / 9.574 | APROBADO / 8.875 |

Estos son diez resultados aprobados correspondientes a cinco métodos repetidos dos veces, no diez métodos distintos. Las duraciones de clase incluyen preparación/cierre y no equivalen a sumar solo los cinco cuerpos de método.

### Qué evidencia SQL se obtuvo y qué no

El reporte original del helper, copiado a f2-concurrency-report.txt de cada directorio, prueba que el conteo en dm_os_waiting_tasks llegó a dos sesiones distintas con bloqueo LCK en ambas carreras de ambas ejecuciones. Las assertions originales quedaron intactas y aprobaron.

Los campos observed contienen un snapshot anterior al conteo que logró el éxito: enumeran sesiones pero no bloqueos de contendientes en ese instante anterior. No identifican los SPID de las dos solicitudes justo al aprobar bothWaiting. En el primer reporte aparecen, entre otras, sesiones 51–81 y una sesión 81 en master/WAITFOR, compatible con el observador; no se atribuyen esos números a actores del producto sin una correlación capturada. No existe un snapshot válido de transacciones activas durante el momento de bloqueo en estas dos reproducciones.

El observador externo no conservó filas en sql-observations.log (tamaño cero en ambas ejecuciones). Registró samplingExit=137 al finalizar, coincidente con el cierre del contenedor de pruebas. No hay evidencia para interpretar esa captura incompleta como ausencia de bloqueos, como OOM o como fallo de la aplicación. Su utilidad quedó limitada a métricas y presencia de una conexión de observación; no se inventan IDs de contendientes, transacciones ni consultas pendientes. La propia prueba aporta el conteo de espera y el lockSql conocido; las consultas del producto esperadas se identificaron estáticamente, no mediante filas externas de DMV.

Así, la garantía funcional y el criterio de solapamiento **sí se demostraron en los dos escenarios dirigidos por sus assertions**, pero no se obtuvo la trazabilidad independiente y detallada de SPID/transacciones que permitiría explicar el fallo histórico. La lectura no atómica de count y observed está confirmada por el código y por snapshots que no coinciden con el flag final. Esto explica por qué no debe compararse el texto observed como si fuera simultáneo; no determina por sí solo por qué el conteo original no alcanzó dos en su ventana.

### Recursos y cierre

Mediciones puntuales durante la primera ejecución: CPU SQL 102.44%, memoria SQL 1.043 GiB/3 GiB, Windows 931096 KiB libres de 8041336 KiB visibles (antes: 789952 KiB). Segunda: CPU SQL 16.25%, memoria SQL 727.8 MiB/3 GiB, Windows 600836 KiB libres de 8041336 KiB visibles. Los snapshots no representan picos ni necesariamente el instante exacto de las carreras. Que ambas pasen con métricas diferentes no demuestra que los recursos sean irrelevantes; tampoco permite atribuir el fallo anterior a memoria. La segunda tiene memoria libre cercana a la captura del C8 fallido y aun así aprobó, lo que desaconseja una explicación basada únicamente en esa cifra.

resources-after.txt de cada ejecución confirma ausencia de SQL activo al finalizar Maven, aunque Ryuk aún aparecía brevemente. Antes de iniciar la segunda se comprobó Docker sin contenedores activos. La comprobación final posterior a ambas volvió a mostrar cero contenedores activos. No se reinició ni detuvo manualmente ningún recurso ajeno. Los errores SQL 2627 de colisión son esperados y sus casos aprobaron; no se confunden con timeouts o fallos del build.

Los logs y XML de cada ejecución quedaron conservados en maven.log y reports-after. Los reports-before son solo respaldo, no resultados de esa ejecución. El archivo compartido target/f2-concurrency-report.txt y Failsafe actuales se regeneraron por los fixtures existentes; para el incidente original se usa exclusivamente la copia preservada en target/c8-stop-evidence, donde permanece el flag=false. La reproducción no borra ni convierte en aprobada la suite C8 interrumpida.

### Conclusiones, certeza y recomendación mínima

- **Hecho, certeza alta:** no se reprodujo el fallo en dos bases limpias con la selección autorizada. Se cumplieron respuestas, unicidad, replay y observación de al menos dos esperas SQL según el conteo original. No hay evidencia nueva de una regresión determinista de producto en este escenario.
- **Hecho, certeza alta:** la observación tiene una ventana temporal y count/snapshot no son atómicos. La selección no reproduce toda la historia/carga de la suite completa. No se ha demostrado que la prueba esté mal ni se justifica cambiar su assertion o aumentar su ventana.
- **Hipótesis, certeza baja sobre causa:** retrasos en llegada de un contendiente, autenticación/adquisición/validación de conexiones, ejecución de las consultas de observación o planificación del host/motor podrían impedir que el conteo alcance dos antes del deadline. El C8 anterior mostró síntomas transversales de respuesta JDBC, pero sin las DMV contemporáneas no se demuestra que expliquen el flag=false.
- **Clasificación prudente:** el patrón no aporta evidencia de fallo funcional del producto en las dos reproducciones; conserva como sospecha la interacción temporal entre entorno y observación. No permite elegir con certeza entre infraestructura, prueba o una condición del producto dependiente del estado/carga. No se atribuye al GlobalExceptionHandler, que no se modificó ni activó.
- **Continuación mínima propuesta, no ejecutada:** conservar este resultado como evidencia de no reproducción y mantener C8 pendiente. Autorizar después un análisis/reproducción acotada del segundo arranque con sus prerrequisitos válidos y un mecanismo diagnóstico que conserve muestras antes del teardown; esa parte continúa sin demostrar tras los timeouts del C8 original. No repetir inmediatamente toda la suite ni introducir una tercera carrera para buscar un resultado distinto. Si se autoriza instrumentación adicional, debe correlacionar count, SPID, transacción y tiempo sin debilitar la garantía existente.

Solo se actualiza este informe; no hay modificaciones de fuentes/pruebas/configuración, timeouts, locks, transacciones, migraciones ni GlobalExceptionHandler. HEAD 3476565, sin commit/push ni F3. Se detiene el trabajo y se espera autorización.

## Diagnóstico dirigido de segundo arranque — autorización posterior

### Análisis previo

Método: secondBootPreservesUsersAndDoesNotRecreateTables, orden 20. Selección de preparación: flywayMigratesV1AndV2AndHibernateValidatesOnlyActiveSlice (1, invariantes de esquema/contexto inicial), bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt (2, administrador/seller/inactivo), administratorAllowedSellerDeniedAndCsrfRequired (4, new.seller), customersCrudPermissionsValidationAndCanonicalReplay (8, customerId/originalCustomerReceipt y sus datos persistidos). Los tres últimos son prerrequisitos de estado; el primero comprueba el contexto base. BeforeAll crea contenedor, base aleatoria vacía, capacidad JDBC y primer contexto. No requiere ejecutar las carreras, búsquedas ni demás métodos: captura los conteos y estado actuales, sin exigir la versión final de la suite completa.

El método lee conteos de cliente/operacion/historial y estado de cliente/usuarios, cierra context, lo pone null y llama boot sobre la misma base y capacidad JDBC, con el mismo SQL Server vivo. Luego compara conteos, JSON del cliente, usuarios/ID, login y recibo original de create-one; comprueba una sola aplicación de V1 y V2. El éxito demuestra persistencia y no recreación del esquema en ese escenario, no funcionamiento de recuperación ante caída ni idéntica carga a la suite original.

Recursos compartidos dentro del fixture PER_CLASS: contenedor, base, capacidad ContainerOnlyDriver, HttpClient y cookies, JsonMapper, customerId y originalCustomerReceipt. Cambian puerto, contexto, EntityManagerFactory y pool Hikari al reabrir. El helper HTTP vuelve a obtener CSRF en la URL/puerto actual. ContainerOnlyDriver conserva autorización y contador entre contextos; en AfterAll se revoca la capacidad y se cierra el contenedor. No hay autorización para bases persistentes.

Las lecturas scalar abren conexión/statement/resultset en try-with-resources; no declaran transacción propia. Las escrituras HTTP terminan la TransactionTemplate del ejecutor antes de retornar. El método no tiene una transacción de test que abarque el cierre/reapertura. context.close cierra servidor/JPA y el HikariDataSource registrado con destroyMethod=close. Flyway usa la URL/capacidad explícita de prueba y puede abrir conexiones propias para metadatos e historial; no se presupone que toda conexión Flyway pertenezca al pool de aplicación. La base/servidor siguen vivos entre contextos y no se ejecuta clean ni DDL nuevo de aplicación.

### Consulta pendiente identificada con mayor precisión

La última pila conservada del C8 interrumpido sitúa main en SQLServerConnection.rdsAdminExists → JdbcTemplate.queryForString durante la construcción de conexión Flyway, al segundo boot. El artefacto local utilizado es flyway-sqlserver 11.14.1. No hay fuentes locales de esa versión y el JBR no incluye javap.exe; se inspeccionó la tabla de constantes de SQLServerConnection.class dentro del JAR, sin modificarlo. Contiene rdsAdminExists y la cadena exacta `SELECT name FROM sys.databases WHERE name = 'RDSAdmin'`. Esa lectura comprueba la existencia de la base de metadatos nombrada, no inserta operaciones ni clientes. Se distingue de las esperas anteriores en scalar y de los HY008 del producto. No se equiparan por defecto sus causas.

### Captura de reproducción

Mismo conjunto de cinco métodos y configuración existente; compilación de pruebas y objetivos Failsafe, sin unitarias/smoke/suite completa. Un SQL Server 2022 CU20 efímero por ejecución, Maven secuencial y Java 21 explícito. Segunda ejecución solo si la primera aprueba sin bloqueos o timeouts nuevos.

Observador externo de solo lectura: snapshots tras detectar primer contexto iniciado, cierre de HikariPool-1 y segundo contexto iniciado. SQL por stdin con credencial solo en entorno; sin imprimir texto SQL ni parámetros de solicitudes. Recoge sesiones, bloqueadores, esperas, transacciones y clasificación segura del ámbito de consultas, además de recursos. Las capturas se disparan por logs, por lo que no son atómicas con el evento observado; una apertura/cierre rápido puede terminar antes de la captura. Si la consulta diagnóstica no responde se conserva su fallo, sin modificar timeouts del producto. Directorios target/c8-secondboot-repro-N, separados de reproducciones de concurrencia y del C8 interrumpido.

Los resultados de las dos ejecuciones autorizadas se detallan a continuación. Ningún cambio de código, prueba, conexión, pool, locks, transacciones o migraciones.

### Resultados de las dos ejecuciones de segundo arranque

Ambas finalizaron BUILD SUCCESS, código Maven 0, cinco métodos ejecutados, cero fallos/errores/omisiones. Se hizo la segunda solo tras comprobar éxito de la primera, capturas SQL con exit 0 y ausencia de nuevos timeouts/bloqueos observados. Se utilizaron contenedores y bases nuevos, mismo selector y misma configuración. No se ejecutaron las carreras, el smoke ni la suite completa, ni hubo tercera ejecución.

| Medida | Ejecución 1 | Ejecución 2 |
|---|---|---|
| Evidencia | target/c8-secondboot-repro-1 | target/c8-secondboot-repro-2 |
| Maven total | 2 min 16 s | 1 min 53 s |
| Clase IT, incluidos setup/teardown | 128.892 s | 105.135 s |
| Cuerpo completo del test de segundo arranque | 17.135 s | 8.799 s |
| Primer contexto, duración declarada por Spring | 37.846 s | 32.073 s |
| Segundo contexto, duración declarada por Spring | 12.048 s | 4.087 s |
| Flyway validación inicial | 0.148 s | 0.193 s |
| Flyway ejecución inicial V1+V2 | 0.050 s | 0.099 s |
| Flyway validación en reapertura | 0.055 s | 0.028 s |
| Migraciones en reapertura | Ninguna necesaria | Ninguna necesaria |
| Hibernate/JPA: intervalo inicial Processing PersistenceUnitInfo → Initialized JPA | 21.722 s | 8.428 s |
| Hibernate/JPA: mismo intervalo en reapertura | 8.548 s | 0.675 s |

Los intervalos JPA incluyen trabajo asociado de conexión/pool e inicialización; no son perfiles de una consulta Hibernate aislada. No se midió por separado la duración exacta de rdsAdminExists ni se habilitó tracing SQL con valores. Los tiempos del método completo incluyen lecturas previas, cierre/reapertura y comprobaciones posteriores; no equivalen a la duración de boot únicamente.

| Método | Resultado 1 / s | Resultado 2 / s |
|---|---|---|
| flywayMigratesV1AndV2AndHibernateValidatesOnlyActiveSlice | APROBADO / 0.659 | APROBADO / 0.507 |
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | APROBADO / 3.554 | APROBADO / 3.077 |
| administratorAllowedSellerDeniedAndCsrfRequired | APROBADO / 8.440 | APROBADO / 8.084 |
| customersCrudPermissionsValidationAndCanonicalReplay | APROBADO / 39.488 | APROBADO / 37.777 |
| secondBootPreservesUsersAndDoesNotRecreateTables | APROBADO / 17.135 | APROBADO / 8.799 |

Son diez resultados aprobados de cinco métodos repetidos dos veces, no diez métodos distintos. Las bases aleatorias fueron distintas; el contenedor se mantuvo vivo solo entre los dos contextos de su propia ejecución. El reporte f2-auth-report.txt nuevo de cada directorio confirma SQL Server 16.0.4205.1 Developer, collation SQL_Latin1_General_CP1_CI_AS, V1/V2, Hibernate validate y secondBoot=OK. Ambos registran connectionsViaGuard=23; es un contador acumulativo de la barrera de pruebas, no el número de conexiones abiertas ni las conexiones adicionales del observador.

### Apertura/cierre y capturas SQL

Ejecución 1: el cierre observable del primer contexto empieza en Tomcat a las 13:37:12.755 y HikariPool-1 termina a las 13:37:12.833. El segundo contexto anuncia inicio a las 13:37:13.055 y queda listo a las 13:37:24.926. HikariPool-2 arranca y completa apertura a las 13:37:15.662, y se cierra al terminar la clase a las 13:37:28.980. Ejecución 2: Tomcat inicia cierre a las 13:40:11.359 y HikariPool-1 termina a las 13:40:11.414; el segundo contexto anuncia inicio a las 13:40:11.647 y queda listo a las 13:40:15.546; HikariPool-2 completa apertura a las 13:40:14.033 y cierre final a las 13:40:19.231. Son eventos del log, no una medición exhaustiva de cada callback de context.close.

En ambas reaperturas Flyway valida las dos migraciones, informa versión v2 y No migration necessary. Hibernate crea un EntityManagerFactory nuevo en modo validate. Las assertions verifican que conteos de clientes/operaciones/historial, vista actual, usuarios/ID, autenticación y replay original se conservan, y que V1/V2 tienen una aplicación exitosa cada una. No se ejecutó clean ni se modificó el esquema.

Los seis snapshots externos completaron con sqlExit=0 y conservaron sus filas. En ninguno se observaron solicitudes con blocking_session_id>0 o contadores de transacción positivos en dm_exec_requests, ni filas de esperas con bloqueador. La consulta separada de dm_tran_session_transactions sí encontró una transacción de usuario en la fase inicial de cada ejecución: sesión 67, transacción 20345 en la primera, 18426 en la segunda. Ambas capturas coinciden con preparación activa; no se identificó una transacción abandonada. En las fases de reapertura y segundo contexto listo no aparecen transacciones de usuario. Las observaciones son secuenciales y no atómicas, por lo que los contadores de requests y el listado de transacciones no deben interpretarse como simultáneos.

Tiempos/SPID del observador: ejecución 1, 18:36:20.398 UTC sesión 73; 18:37:13.268 sesión 67; 18:37:25.382 sesión 73. Ejecución 2, 18:39:21.827 UTC sesión 70; 18:40:12.081 sesión 67; 18:40:15.918 sesión 71. Los SPID pueden reutilizarse después de cerrar una conexión: el número 67 de una fase no prueba que sea la misma conexión de una fase posterior. No se atrapó una solicitud rdsAdminExists pendiente, consistente con aperturas rápidas, pero el muestreo no descarta esperas breves entre snapshots. Tampoco proporciona una atribución de cada sesión inactiva a una instancia Hikari concreta; los logs sí confirman los ciclos separados de pool 1 y 2.

No hubo HY008, QueryTimeoutException, timeout de adquisición de conexión, validaciones de conexiones cerradas ni avisos Hikari de retraso en estas dos ejecuciones. Las capturas no prueban ausencia universal de fugas; no hay una fuga o transacción residual demostrada en el cierre/reapertura observado.

### Recursos y diferencias frente al C8 interrumpido

Snapshots del contenedor en ejecución 1: CPU 60.64–68.85%, memoria 1.053–1.059 GiB/3 GiB; Windows libre 898300–943912 KiB sobre 8041336 KiB visibles. Ejecución 2: CPU 2.13–8.60%, memoria 802.2–803.7 MiB/3 GiB; Windows libre 844608–944744 KiB. Son muestras puntuales, no picos ni prueba de causalidad. No se capturó un perfil independiente de CPU/heap de las JVM ya terminadas; sus PID y tiempos de vida de proceso están en los logs. No se modificaron recursos ni configuración para conseguir éxito.

A diferencia del C8 completo, esta selección no ejecuta el test de logging intensivo, carreras, fallos inducidos de auditoría, constraints ni búsquedas antes del segundo arranque. Conserva la garantía de persistencia, pero no reproduce toda la historia de carga/estado del contenedor anterior. En C8 la espera de metadatos fue precedida por timeouts en INSERT/SELECT y problemas de adquisición/validación de conexiones; aquí no se observaron esos síntomas y Flyway finalizó normalmente. La ausencia de reproducción no demuestra una causa compartida ni independiente: simplemente no se reprodujo ninguno de ambos problemas en estas condiciones.

### Hipótesis ordenadas por evidencia y recomendación

1. **Comprobado, certeza alta:** el cierre/reapertura funciona dos veces desde bases limpias y con la preparación mínima; no aparece un fallo determinista e incondicional en ese método o en la comprobación Flyway identificada.
2. **Hipótesis prioritaria, causa no demostrada:** el estado/carga temporal de la ejecución completa o la degradación de respuesta JDBC que la precedió pudo condicionar el segundo arranque. La cronología del C8 anterior y la variedad de consultas afectadas lo hacen investigable; no establecen que el timeout de operaciones causara la espera Flyway.
3. **Hipótesis no acreditada:** transacciones/conexiones residuales de métodos excluidos podrían influir. Las capturas de estas selecciones no muestran residuos al reabrir y no hay DMV contemporánea del bloqueo original para confirmarlo. No se atribuye un leak a la prueba ni al producto sin esa evidencia.
4. **No demostrado:** bug específico de Flyway, deadlock, agotamiento de memoria o regresión funcional de C1–C7. No hay datos suficientes para asignar causa a esas categorías; no se propone actualizar dependencias ni cambiar pool/aislamiento/timeouts por conjetura.

Recomendación mínima para completar C8: solicitar autorización separada para una nueva suite conjunta secuencial, con preservación de evidencia/capturas SQL que ya funcionaron y un criterio de detención acordado si reaparecen pausas/timeouts, sin alterar assertions ni parámetros actuales. No se puede sustituir esa suite por la suma de las selecciones dirigidas. Si reaparece el fallo, capturar sesiones/transacciones mientras sucede y comparar la cronología con el prefijo de métodos ejecutados; no repetir para buscar un BUILD SUCCESS. El GlobalExceptionHandler continúa como pendiente estructural separado, sin cambios en este trabajo.

Docker se comprobó vacío entre las dos ejecuciones y al final; cierre normal de fixtures, sin parada forzada ni recursos persistentes. Logs, XML, snapshots y f2-auth-report.txt propios de cada ejecución permanecen en sus directorios; los reports-before y auth-report-before.txt son respaldo histórico, no resultados de la nueva ejecución. La evidencia del C8 fallido y de concurrencia anterior se conserva aparte. No se ejecutó una tercera prueba ni se eliminó GlobalExceptionHandler.

Estado final: solo RESULTADO_C8_LIONSUN.md nuevo/actualizado, índice vacío, HEAD 3476565, sin cambios de código/pruebas/configuración/migraciones, commit/push o F3. C8 sigue no aprobada; se detiene el trabajo y se espera autorización.

## Nueva ejecución única autorizada — 13 de noviembre de 2026

### Comprobaciones previas y plan de ejecución

Se retoma desde auditoria-lionsun, HEAD 643bfbc, árbol e índice limpios. Lectura de AGENTS.md, arquitectura e informe histórico. Java OpenJDK JBR 21.0.8 explícito, Maven Wrapper y Docker Desktop motor 29.7.2 disponibles. No había procesos Java Maven/Failsafe ni contenedores activos en la comprobación previa. No se identificaron archivos inesperados ni dependencias faltantes.

Inventario: nueve clases unitarias (38 casos), LionsunSystemV1ApplicationIT (19 casos) y SqlServerContainerSmokeIT (un caso). Se planifican tres etapas secuenciales: unitarias completas; clase de aplicación completa, sin selector de métodos; smoke únicamente si la etapa de aplicación aprueba. Se mantienen configuración y parámetros originales. No se ejecutan dos Maven simultáneamente ni se comparten contenedores persistentes.

Criterio comunicado de detención: ante espera sin avance, capturar evidencia breve y confirmar persistencia mediante dos pilas separadas antes de interrumpir. Es un criterio externo de cancelación, no un cambio de timeout, locks, transacciones o assertions. No hubo necesidad de aplicarlo: la sesión quedó interrumpida por la recuperación del servidor antes de disponer de una espera persistente del producto demostrada.

### Resultados reales

| Etapa | Resultado | Fallos/errores/omisiones | Duración Maven |
|---|---|---|---|
| Unitarias completas | 38/38 aprobadas, BUILD SUCCESS | 0 / 0 / 0 | 17.498 s |
| Integración de aplicación completa | Iniciada, interrumpida durante preparación del contenedor; sin resultados JUnit nuevos | No contabilizables sin reporte final; no se declaran 19 aprobadas ni 19 omitidas | Sin duración final disponible |
| Smoke | No ejecutado: no se cumplió la condición de integración satisfactoria | No alcanzado; no es @Disabled ni un resultado JUnit skipped | No aplica |

Comando unitario: Maven Wrapper -B -ntp test. Evidencia preservada en target/c8-final-20261113/unit.log y unit-reports. Se verificó el ciclo de compilación sin cambiar exclusiones o fuentes. La validación unitaria cubre bootstrap no web, configuración técnica, contratos, normalización/huellas y logging seguro; no sustituye los casos HTTP/SQL de integración.

Comando de aplicación: Maven Wrapper -B -ntp -Pintegration -Dit.test=LionsunSystemV1ApplicationIT test-compile failsafe:integration-test failsafe:verify. Se ejecutó una sola vez. No se seleccionó un subconjunto de sus métodos ni se repitió Surefire. Estaba previsto un observador externo de solo lectura de sesiones, esperas, transacciones y recursos tras detectar el contexto iniciado, sin texto SQL ni parámetros sensibles. No llegó a producir snapshots: falta en el log el evento Started ForkedBooter.

El log application.log registra creación/inicio del contenedor mcr.microsoft.com/mssql/server:2022-CU20-ubuntu-22.04 a las 09:20:29.591, ID 00b8a282f4fe6284f52b202db2221b3dbee56c7d7601c6866de0f7405975e7ee. No registra SQL Server listo, arranque de Spring, migraciones ni resultado de los cuerpos de test. El último tramo (09:20:34) contiene avisos de prelogin: Unexpected end of prelogin response after 0 bytes read. Son observaciones durante la espera inicial de Testcontainers; no permiten atribuir una regresión ni afirmar recurrencia del HY008 histórico. No se registran HY008, QueryTimeoutException o avisos Hikari de retraso en este log parcial; tampoco se interpreta su ausencia como aprobación, porque no se alcanzó el contexto de aplicación.

### Recuperación y preservación

El servidor de Codex notificó un reinicio que interrumpió el turno. Al recuperar se comprobaron procesos y Docker antes de cualquier acción: no había Maven/Failsafe ni contenedores activos. No se lanzó otra integración ni smoke. No hay un código de salida final Maven ni un BUILD FAILURE/SUCCESS que pueda atribuirse a una assertion de esta integración; no se inventa su causa de terminación más allá de la interrupción conocida y el estado observado.

Se preservó application-interrupted-copy.log y failsafe-after-recovery dentro del directorio de esta ejecución. Los reportes Failsafe globales presentes son anteriores (aplicación del 12/11 a las 13:40, cinco métodos; smoke del 11/11) y se excluyen de la contabilización actual. Las capturas históricas y reproducciones dirigidas anteriores se conservan sin presentarlas como resultados de la nueva suite.

Comprobación final registrada en resource-state-after-recovery.txt a las 09:32:14: matchingMavenProcesses=0 y sqlContainerMatchesIncludingStopped=0 para el ID concreto. No se reinició, eliminó ni detuvo manualmente ningún recurso ajeno. No se accedió a bases persistentes ni se modificó configuración para recuperar la ejecución. No hay evidencia de nuevas sesiones, transacciones abiertas o deadlock que pueda recogerse después del cierre del contenedor.

### Estado de cierre y pendientes

La prueba conjunta de contratos HTTP/JSON, seguridad, auditoría, idempotencia, rollback, concurrencia, búsquedas, cuatro entidades/repositorios y aislamiento financiero no queda renovada por esta ejecución interrumpida. Se conservan las evidencias anteriores con sus límites, pero no se las suma como si fueran la suite completa actual. V1/V2 siguen idénticas a F2 mediante comparación de blobs actuales; no hay cambios de esquema, código, pruebas, POM o propiedades.

GlobalExceptionHandler permanece como pendiente de retirada estructural **separado del incidente de ejecución**: sigue inactivo y no se eliminó. No se ha autorizado F3, commit ni push. C8 continúa pendiente; una nueva ejecución tras esta interrupción requeriría autorización expresa, no se repite automáticamente.

Solo se modifica RESULTADO_C8_LIONSUN.md, sobre HEAD 643bfbc. Índice vacío, sin cambios funcionales, commit o push. Se informa de la interrupción y se detiene el trabajo.

### Unitarias del 13/11 — resultados por clase

| Clase | Ejecutadas | Fallos | Errores | Omitidas | Tiempo s |
|---|---:|---:|---:|---:|---:|
| com.lionsun.unit.BootstrapActivationTest | 4 | 0 | 0 | 0 | 2.064 |
| com.lionsun.unit.CanonicalCommandTest | 3 | 0 | 0 | 0 | 1.007 |
| com.lionsun.unit.ClienteBusquedaTest | 4 | 0 | 0 | 0 | 0.609 |
| com.lionsun.unit.ClienteContratoTest | 3 | 0 | 0 | 0 | 1.355 |
| com.lionsun.unit.ConfiguracionTecnicaTest | 2 | 0 | 0 | 0 | 3.8 |
| com.lionsun.unit.IdentidadContratoTest | 2 | 0 | 0 | 0 | 0.063 |
| com.lionsun.unit.IntegrationDatabaseAccessPolicyTest | 11 | 0 | 0 | 0 | 0.167 |
| com.lionsun.unit.MonetaryPrecisionTest | 3 | 0 | 0 | 0 | 0.023 |
| com.lionsun.unit.ResolverValidacionVendedorTest | 6 | 0 | 0 | 0 | 0.291 |

## Continuación autorizada del 13/11/2026 — integración completa y smoke

### Preparación y alcance

Rama auditoria-lionsun, HEAD 643bfbc. El único cambio preexistente era este informe; se preservó íntegramente y se guardó una copia en target/c8-continuation-20261113/report-before.md. Java explícito: JetBrains OpenJDK 21.0.8. Docker Desktop, contexto desktop-linux, motor 29.7.2. Antes de ejecutar no había procesos Maven/Failsafe ni contenedores activos. No se modificaron Java, pruebas, propiedades, POM, assertions, timeouts, locks, transacciones ni migraciones. No se repitieron las unitarias.

Se realizó una única ejecución de los 19 métodos de LionsunSystemV1ApplicationIT y, después de su éxito y cierre de recursos, una única ejecución de SqlServerContainerSmokeIT. Comandos: Maven Wrapper -B -ntp -Pintegration -Dit.test=<clase> test-compile failsafe:integration-test failsafe:verify. Esta selección abarca las dos clases de integración, de forma secuencial; no selecciona métodos parciales ni ejecuta Surefire. No hubo repetición automática.

### Resultados por conjunto

| Conjunto | Aprobadas | Fallos | Errores | Omitidas | Duración Maven |
|---|---:|---:|---:|---:|---|
| Unitarias anteriores, sin repetir | 38 | 0 | 0 | 0 | 17.498 s |
| Integración completa de aplicación | 19 | 0 | 0 | 0 | 10 min 1 s |
| Smoke SQL Server | 1 | 0 | 0 | 0 | 46.660 s |

Ambas ejecuciones nuevas terminaron BUILD SUCCESS y código de salida 0. Tiempo JUnit del conjunto de aplicación: 582.5 s; smoke: 29.99 s. Los tiempos Maven incluyen preparación y cierre, por lo que difieren de los tiempos de métodos. Las 58 pruebas acumuladas corresponden a las 38 unitarias previas y las 20 de esta continuación; no se suman reproducciones históricas.

### Resultados individuales nuevos

Todos los métodos siguientes aprobaron, con cero fallos, errores y omisiones. Tiempos extraídos de sus XML nuevos, no de reportes históricos.

| Método | Tiempo s |
|---|---:|
| flywayMigratesV1AndV2AndHibernateValidatesOnlyActiveSlice | 0.874 |
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | 4.145 |
| correctIncorrectMissingAndInactiveAuthentication | 6.944 |
| administratorAllowedSellerDeniedAndCsrfRequired | 10.149 |
| arbitraryAdministratorRoleAndInvalidInputAreRejected | 3.917 |
| identidadPreservaContratoBytesUtf8YPermisosPorInterfaz | 5.529 |
| legacyFinancialEndpointsAndServicesAreAbsent | 6.077 |
| validacionPasswordNoSeRegistraYConservaHttp | 63.406 |
| driverRejectsAnyUnregisteredDestinationBeforeConnecting | 0.052 |
| customersCrudPermissionsValidationAndCanonicalReplay | 52.199 |
| auditFailureRollsBackCustomerOperationAndKeyReservation | 7.284 |
| concurrentSameKeyAndDifferentContentUsePersistentUniqueness | 10.376 |
| concurrentEditsSerializeAndRejectStaleVersion | 6.454 |
| migrationConstraintsAndExactKeysAreEnforcedBySqlServer | 9.169 |
| editAndStateReplayRemainOriginalAndDoNotChangeCurrentVersion | 19.018 |
| busquedasNombreDocumentoAndIncluyenInactivosYRespetanPermisos | 44.516 |
| busquedasPaginadasYListadoSinFiltrosConservanElContrato | 46.175 |
| busquedasTratanTextoEspecialYDocumentosComoLiterales | 47.034 |
| secondBootPreservesUsersAndDoesNotRecreateTables | 156.284 |
| officialDisposableSqlServerStartsAndAcceptsJdbc | 29.943 |

### Evidencia de seguridad, contratos y aislamiento

Los métodos aprobados verifican HTTP Basic, credenciales incorrectas/ausentes y usuarios inactivos; roles y CSRF; BCrypt y bootstrap sin recreación; contratos HTTP/JSON, límites UTF-8 y protección de password en eventos completos de logging en WARN/DEBUG. Las unitarias previas conservan la evidencia del bootstrap no web. No se expone ningún marcador sensible en este informe.

También aprobaron CRUD/estado, documentos duplicados, validaciones, búsquedas por nombre y documento, filtros AND, paginación y texto especial; auditoría y rollback por fallo forzado, idempotencia/replay, unicidad persistente y concurrencia/versionado. El reporte f2-concurrency-report.txt registra twoDistinctSessionsBlocked=true en las tres carreras, con respuestas [201,201], [409,201] y [200,409]. Esto renueva la observación temporal que falló históricamente, sin demostrar por qué falló entonces.

La verificación del contexto real confirmó exactamente Usuario, Cliente, Operacion e HistorialCambio y los cuatro repositories correspondientes. Venta, Ajuste, Pago y AplicacionPago y sus servicios/repositorios no se registran; las rutas financieras antiguas continúan ausentes. No se implementó F3.

Testcontainers inició realmente mcr.microsoft.com/mssql/server:2022-CU20-ubuntu-22.04, SQL Server 16.0.4205.1 Developer Edition. Contenedor de aplicación: f5cc545ea9741bf54e3e9ce145b72331be1ea112ffa1ddf92874ccec00ff1abf; base aleatoria temporal lionsun_f1_926afef56ba342d086b7014a27fd7434. El smoke utilizó después otro contenedor, e25a9cdd26e65fd8242b806a139ff126fdcf0c08f4ed85d6f2b48e6050d29968, sin Spring ni migraciones. No coexistieron dos SQL Server; Ryuk es el recolector auxiliar de Testcontainers. No se accedió a bases persistentes ni hubo sustitución del motor por mocks.

Flyway aplicó V1/V2 en la base nueva; en el segundo contexto validó ambas y encontró versión 2, sin migración necesaria. HikariPool-1 cerró a las 10:02:26.817; segundo contexto iniciado a las 10:03:56.050, tras 88.979 s; HikariPool-2 cerró a las 10:05:01.519. El método completo de segundo arranque duró 156.284 s y preservó usuarios, clientes, auditoría, operaciones y recibos. Los blobs de V1/V2 siguen siendo 3d436e2fc11bd80f549251629cbf31416ab34dd6 y 9515f89a7c64fa01d88a15d125063bb486542221, iguales a la referencia F2 documentada. Las únicas migraciones ejecutadas fueron las existentes sobre la base efímera.

### Incidencias y límites de la evidencia

No se encontraron HY008, QueryTimeoutException ni avisos Thread starvation en el log de aplicación de esta continuación. Sí reapareció una advertencia de Hikari: a las 10:04:42.976, HikariPool-2 no pudo validar ConnectionID:110 porque estaba cerrada. A las 10:04:42.972 JDBC registró Command could not be timed out, Reason: Socket closed, para SQLServerStatement:991. El aviso no contiene la consulta concreta; no permite afirmar qué SQL ejecutaba ni equipararlo a los HY008 históricos. La prueba continuó y aprobó. No se cambió maxLifetime ni ningún timeout.

Durante el segundo arranque, una captura a las 10:02:30 mostró el hilo main RUNNABLE evaluando condiciones de beans Spring, no esperando una lectura JDBC. En esa observación Docker stats informó SQL CPU 48.63% y memoria 1.152 GiB de 3 GiB. Son muestras puntuales, no una serie de presión de recursos ni prueba de causa. No se recogieron nuevos snapshots DMV de transacciones/esperas fuera de la evidencia que generan las carreras; no se infiere ausencia universal de bloqueos o conexiones problemáticas. Los avisos por restricciones CHECK y UNIQUE corresponden a escenarios negativos de rollback/unicidad que aprobaron. El smoke tuvo avisos prelogin durante la preparación y después conectó satisfactoriamente.

La aprobación actual no explica la causa del fallo de la suite del 12/11 ni la de la advertencia de conexión cerrada. No se demuestra una regresión concreta del código ni una causa definitiva de infraestructura. Tampoco se declara resuelta esa observación Hikari por el solo BUILD SUCCESS.

### Evidencia conservada y cierre

Directorio target/c8-continuation-20261113: application.log, application-reports, f2-concurrency-report.txt, f2-auth-report.txt, smoke.log, smoke-reports y f1-stage1-report.txt. Los XML pertinentes son TEST-com.lionsun.integration.LionsunSystemV1ApplicationIT.xml dentro de application-reports y TEST-com.lionsun.integration.SqlServerContainerSmokeIT.xml dentro de smoke-reports; otras copias en esos directorios pueden ser anteriores y no se contabilizan. Evidencia unitaria previa en target/c8-final-20261113. Estos artefactos locales no se incorporan a Git ni se vuelcan valores sensibles al informe.

Tras el smoke, a las 10:10:23, docker ps no mostró contenedores activos y la búsqueda de procesos Maven/Failsafe no devolvió resultados. El contenedor de aplicación tampoco figuraba en docker ps -a por su ID. El cierre se realizó mediante los ciclos normales de prueba/Testcontainers, sin detener recursos ajenos ni borrar volúmenes persistentes.

GlobalExceptionHandler antiguo sigue inactivo y pendiente de retirada estructural, separado de los incidentes de ejecución. No se eliminó. C8 queda con las verificaciones ejecutadas para revisión del responsable; no se declara aprobado automáticamente. Pendientes: decisión de cierre de C8, tratamiento autorizado del componente obsoleto y valoración de la advertencia Hikari antes de nuevas actuaciones. No se inicia F3.

Estado Git: rama auditoria-lionsun, HEAD 643bfbc; únicamente RESULTADO_C8_LIONSUN.md modificado, sin cambios preparados, commit ni push. Se preservaron las anotaciones previas de la interrupción. No hay cambios de código, pruebas, configuración o migraciones.

## Limpieza estructural final autorizada — 13/11/2026

El responsable aprobó expresamente la verificación funcional de C8 (38 unitarias, 19 integraciones y 1 smoke, 58 aprobadas sin fallos ni omisiones) y autorizó únicamente retirar el GlobalExceptionHandler antiguo. Esta sección actualiza el estado vigente; las referencias anteriores a su retirada pendiente se conservan como historial.

Se eliminó exclusivamente src/main/java/com/lionsun/exception/GlobalExceptionHandler.java. Antes de eliminarlo se confirmó que no estaba registrado: el único escaneo de componentes de LionsunSystemV1Application se limita a com.lionsun.identidad, la composición restante usa imports explícitos y ninguno incorpora el handler antiguo. No existían imports, referencias, registros Bean, configuraciones ni pruebas consumidoras. Las menciones encontradas fuera de la propia clase corresponden a documentación histórica y arquitectura, no a consumidores ejecutables. Tras eliminarla, la búsqueda en src no devuelve referencias al handler ni al paquete com.lionsun.exception.

No se creó reemplazo. ManejadorErroresIdentidad, ManejadorErroresCliente, ConfiguracionErroresValidacion y su resolver siguen intactos. Al retirar una clase fuera de la composición del contexto, no cambia la resolución vigente de errores ni códigos HTTP, cabeceras o JSON. No se tocaron reglas, seguridad, componentes financieros, pruebas, configuración o migraciones.

Verificación adicional con Java 21.0.8 explícito y Maven Wrapper: test con selección ConfiguracionTecnicaTest, ResolverValidacionVendedorTest, IdentidadContratoTest y ClienteContratoTest. Maven recompiló las 73 fuentes productivas y las 16 fuentes de prueba, release 21. Resultado BUILD SUCCESS, 29.623 s; 13 pruebas aprobadas, 0 fallos, 0 errores y 0 omitidas. Distribución: contratos cliente 3, configuración/seguridad no web 2, contratos identidad 2 y resolver de validación 6. Evidencia local: target/c8-cleanup/verification.log y reportes Surefire. El primer intento no pudo iniciar Java por una restricción de acceso y no ejecutó pruebas; la ejecución posterior autorizada fue la única que ejecutó Maven correctamente.

No se ejecutó clean: se conservaron los logs y reportes previos de target, retirando únicamente el bytecode obsoleto del handler. No se repitió integración ni smoke: no hay modificación de componentes activos o riesgo funcional concreto que justifique levantar SQL Server de nuevo. Los 13 resultados adicionales se registran por separado y no se presentan como casos nuevos de la suite de 58. No se utilizó Docker ni ninguna base de datos para esta limpieza.

Las advertencias Hikari/JDBC descritas anteriormente permanecen como observaciones sin causa demostrada; la retirada del handler no pretende resolverlas. Tampoco se determina retrospectivamente la causa del incidente histórico de C8. Riesgo residual: estos avisos de conexión requieren conservar su contexto para una investigación expresamente autorizada si procede. Las futuras reglas y el tratamiento de excepciones financieras pertenecen a fases todavía no autorizadas.

Estado final de esta actuación: verificación funcional aprobada por el responsable y retirada estructural ejecutada. Rama auditoria-lionsun, HEAD 643bfbc; únicos archivos afectados: eliminación del handler y actualización de este informe, conservando los cambios documentales previos. Sin commit, push ni inicio de F3.
