# C7 — Reorganización financiera estructural

Fecha: 12 de noviembre de 2026. Exclusivamente C7 autorizado.

## Alcance y archivos

Inicio: auditoria-lionsun, HEAD 62dfc7e, árbol e índice limpios. Revisados AGENTS.md y la arquitectura aprobada. Se trasladan 35 clases; no se implementan F3/F4 ni se inicia C8.

Rutas relativas a src/main/java/com/lionsun/, con extensión .java:

| Origen | Destino |
|---|---|
| dto/request/AjusteCreateRequest | guias/dto/CrearAjusteRequest |
| dto/request/AjusteUpdateRequest | guias/dto/EditarAjusteRequest |
| dto/request/AplicacionPagoCreateRequest | cobranzas/dto/CrearAplicacionPagoRequest |
| dto/request/AplicacionPagoUpdateRequest | cobranzas/dto/EditarAplicacionPagoRequest |
| dto/request/PagoCreateRequest | cobranzas/dto/CrearPagoRequest |
| dto/request/PagoUpdateRequest | cobranzas/dto/EditarPagoRequest |
| dto/response/AjusteResponse | guias/dto/AjusteResponse |
| dto/response/AplicacionPagoResponse | cobranzas/dto/AplicacionPagoResponse |
| dto/response/PagoResponse | cobranzas/dto/PagoResponse |
| entity/Ajuste | guias/entity/Ajuste |
| entity/AplicacionPago | cobranzas/entity/AplicacionPago |
| entity/BaseEntity | compartido/entity/BaseEntity |
| entity/Pago | cobranzas/entity/Pago |
| entity/Venta | guias/entity/Venta |
| enums/EstadoPago | guias/entity/EstadoPago |
| enums/EstadoVenta | guias/entity/EstadoVenta |
| enums/MetodoPago | cobranzas/entity/MetodoPago |
| enums/TipoAjuste | guias/entity/TipoAjuste |
| exception/BusinessException | compartido/exception/ExcepcionNegocio |
| exception/ClienteNotFoundException | clientes/exception/ClienteNoEncontradoException |
| exception/PagoNotFoundException | cobranzas/exception/PagoNoEncontradoException |
| exception/VentaNotFoundException | guias/exception/VentaNoEncontradaException |
| mapper/AjusteMapper | guias/mapper/AjusteMapper |
| mapper/AplicacionPagoMapper | cobranzas/mapper/AplicacionPagoMapper |
| mapper/PagoMapper | cobranzas/mapper/PagoMapper |
| repository/AjusteRepository | guias/repository/AjusteRepository |
| repository/AplicacionPagoRepository | cobranzas/repository/AplicacionPagoRepository |
| repository/PagoRepository | cobranzas/repository/PagoRepository |
| repository/VentaRepository | guias/repository/VentaRepository |
| service/impl/AjusteServiceImpl | guias/service/impl/AjusteServiceImpl |
| service/impl/AplicacionPagoServiceImpl | cobranzas/service/impl/AplicacionPagoServiceImpl |
| service/impl/PagoServiceImpl | cobranzas/service/impl/PagoServiceImpl |
| services/AjusteService | guias/service/AjusteService |
| services/AplicacionPagoService | cobranzas/service/AplicacionPagoService |
| services/PagoService | cobranzas/service/PagoService |

guias contiene entity, repository, service/impl, mapper, dto y exception (14 clases). cobranzas contiene las capas equivalentes (18 clases). compartido recibe BaseEntity y ExcepcionNegocio; clientes.exception recibe ClienteNoEncontradoException. No se crean controllers ni paquetes ficticios.

Además de los traslados, se actualizan las referencias del GlobalExceptionHandler antiguo y de LionsunSystemV1ApplicationIT. El handler global sigue inactivo en su ubicación anterior: únicamente cambia su referencia a ExcepcionNegocio. Su eliminación queda fuera de este traslado. Este informe es nuevo.

## Equivalencia y dependencias

Comparación de las 35 clases con git show HEAD: cuerpos equivalentes tras aplicar únicamente los nombres Java previstos y retirar package/imports y espacios para comparar. Se conservan anotaciones, métodos, consultas SQL/JPQL, enums persistidos, tablas, columnas, transacciones y relaciones. No hay servicios vacíos ni implementaciones alternativas.

Venta y Ajuste comparten BaseEntity con Pago y AplicacionPago. Venta mantiene Cliente/Usuario y AplicacionPago; AplicacionPago referencia Pago y Venta. Los servicios de ajustes y aplicaciones siguen consultando VentaRepository en guias. Ajustes y pagos mantienen ClienteRepository consolidado y ClienteNoEncontradoException. Las excepciones de guías, cobranzas y clientes heredan de ExcepcionNegocio compartida.

La búsqueda en src de imports/referencias a com.lionsun.entity/enums/repository/services/service/mapper/dto/exception antiguos no devuelve coincidencias. Solo queda la declaración del handler global antiguo, deliberadamente sin trasladar ni activar. La configuración de composición, persistencia y seguridad no se modifica.

## Verificación

Compilaron 74 fuentes de producción y 16 de pruebas con release 21. Las 12 unitarias dirigidas aprobaron (cuatro BootstrapActivationTest, dos ConfiguracionTecnicaTest y seis ResolverValidacionVendedorTest), cero fallos/errores/omisiones; Maven 51.929 s. Java explícito OpenJDK JBR 21.0.8, Maven Wrapper, variables locales al proceso. Evidencia: target/c7-unit-build.log. Compilación desde target/classes y target/test-classes vacíos, conservando logs históricos, sin exclusiones de fuentes ni cambios de dependencias. Integración dirigida: seis casos aprobados, cero fallos/errores/omisiones; clase IT 189.815 s, Maven 3 min 27 s. Selección: flywayMigratesV1AndV2AndHibernateValidatesOnlyActiveSlice, bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt, correctIncorrectMissingAndInactiveAuthentication, administratorAllowedSellerDeniedAndCsrfRequired, legacyFinancialEndpointsAndServicesAreAbsent y customersCrudPermissionsValidationAndCanonicalReplay. Se usaron test-compile failsafe:integration-test failsafe:verify con perfil integration; no se repitieron las unitarias en esa ejecución. Evidencia: target/c7-integration-build.log y reportes Failsafe.

Se verificaron exactamente Usuario/Cliente/Operacion/HistorialCambio y cuatro repositories activos; cinco tablas incluyendo Flyway, migraciones V1/V2 desde vacío y Hibernate validate. Ningún repository financiero ni servicio financiero registrado; todos los handlers HTTP corresponden a identidad/clientes o errores Boot. Rutas financieras 403, sin controllers registrados. Basic, BCrypt coste 12, permisos, CSRF, bootstrap inicial/repetido y CRUD/estado/auditoría/replay de clientes aprobados. Las consultas financieras no se ejecutan: permanecen inactivas y no se certifican sus reglas.

Total: 18 pruebas aprobadas, sin ejecuciones fallidas. No se ejecutaron las unitarias ajenas al cambio, trece métodos IT restantes ni SqlServerContainerSmokeIT; no se repitió la suite completa. Solo un SQL Server 2022 CU20 efímero, sin volúmenes/reutilización, límites existentes 3 GiB/2 CPU y pool 3, barrera ContainerOnlyDriver. Testcontainers registró Docker Desktop Linux, motor 29.7.2; arranque del contenedor 24.983 s y de aplicación 66.614 s. Sin timeout JDBC ni aviso de retraso Hikari en esta ejecución. No se midió consumo máximo ni se alteraron límites. Comprobaciones Docker anterior y posterior sin contenedores activos. No se accedió a bases persistentes.

## Riesgos y límites

Los módulos financieros continúan siendo código antiguo inactivo. Permanecen las reglas y limitaciones antiguas, incluidos estados temporales y edición financiera: no quedan aprobadas para producción por este traslado. AjusteMapper, sumas y aplicaciones requieren revisión funcional en F3/F4; no se corrigen aquí. No cambian contratos activos, autenticación, CSRF, permisos, bootstrap ni protección de logs post-C5. V1/V2 y todo recurso/configuración persistente se conservan. No se usan bases persistentes.

## Git

Rama auditoria-lionsun, HEAD 62dfc7e conservado. Índice vacío, sin commit ni push. Git muestra 35 rutas originales eliminadas y 35 destinos nuevos (traslados sin staging), dos archivos modificados y el informe nuevo. git diff --check aprobado. AGENTS.md, ARQUITECTURA_LIONSUN.md, POM, recursos/Flyway y configuración activa intactos. C7 terminado; no se inicia C8 ni F3 y se espera autorización.
