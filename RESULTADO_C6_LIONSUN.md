# C6 — Retirada del catálogo y de la venta antigua por productos

Fecha: 12 de noviembre de 2026. Alcance: exclusivamente C6 autorizado.

## Inicio y objetivo

Rama auditoria-lionsun; HEAD c769b96, coincidente con origin/auditoria-lionsun según el estado de seguimiento local; árbol e índice inicialmente limpios. Revisados AGENTS.md y las secciones 7/8 de ARQUITECTURA_LIONSUN.md, con los antecedentes de requisitos, diseño y F0/F1/F2 utilizados en los incrementos previos.

Se retira código antiguo inactivo de catálogo y de venta por productos. No se sustituye por registro de guías, servicios vacíos ni lógica ficticia. No se implementa F3 ni se inicia C7.

## Inventario de eliminaciones

37 archivos eliminados. Todas las rutas siguientes son relativas a src/main/java/com/lionsun/.

| Directorio | Archivos eliminados |
|---|---|
| entity/ | Producto.java, PrecioCliente.java, DetalleVenta.java |
| controller/ | PrecioClienteController.java, VentaController.java |
| services/ | ProductoService.java, PrecioClienteService.java, DetalleVentaService.java, VentaService.java |
| service/impl/ | ProductoServiceImpl.java, PrecioClienteServiceImpl.java, DetalleVentaServiceImpl.java, VentaServiceImpl.java |
| repository/ | ProductoRepository.java, PrecioClienteRepository.java, DetalleVentaRepository.java |
| mapper/ | ProductoMapper.java, PrecioClienteMapper.java, DetalleVentaMapper.java, VentaMapper.java |
| dto/request/ | ProductoCreateRequest.java, ProductoUpdateRequest.java, PrecioClienteCreateRequest.java, PrecioClienteUpdateRequest.java, DetalleVentaCreateRequest.java, DetalleVentaUpdateRequest.java, VentaCreateRequest.java, VentaUpdateRequest.java |
| dto/response/ | ProductoResponse.java, PrecioClienteResponse.java, DetalleVentaResponse.java, VentaResponse.java |
| enums/ | CategoriaProducto.java, ProcesoProducto.java, TipoProducto.java |
| exception/ | ProductoNotFoundException.java, UsuarioNotFoundException.java |

No existían otros controllers de catálogo en las fuentes inspeccionadas; no se crean piezas para completar una estructura ficticia.

## Archivos conservados y adaptaciones

Modificados:

- src/main/java/com/lionsun/entity/Venta.java: se retiran únicamente detalles, sus anotaciones exclusivas y el import de ArrayList. OneToMany y List se conservan porque los necesita aplicacionesPago. Se mantienen Cliente, Usuario y aplicacionesPago, importes, estados, fechas, tabla y herencia.
- src/test/java/com/lionsun/integration/LionsunSystemV1ApplicationIT.java: se amplía la comprobación de ausencia de beans financieros a los cuatro repositories retenidos y las tres interfaces de servicios financieros; se comprueban más rutas financieras denegadas. Se conserva la comprobación exhaustiva de los tipos de controllers registrados.

Creado: este informe RESULTADO_C6_LIONSUN.md. Sin traslados de paquetes.

Retenidos sin cambios: VentaRepository; Ajuste, Pago, AplicacionPago y BaseEntity; sus repositories, servicios e implementaciones, mappers y nueve DTO. También EstadoVenta, EstadoPago, TipoAjuste, MetodoPago y las excepciones financieras/comunes todavía necesarias. GlobalExceptionHandler permanece inactivo y fuera del alcance de esta retirada; no se registra ni se modifica.

Los componentes financieros retenidos siguen siendo fuentes antiguas inactivas, no una implementación aprobada para producción. Se conserva su lógica para adaptación posterior autorizada.

## Dependencias resueltas

La búsqueda previa de referencias identificó la cadena VentaController → VentaService → VentaServiceImpl → repositories de catálogo y VentaMapper → DetalleVentaMapper, junto con DTO de venta dependientes de DTO de detalle. Todos esos consumidores se retiran conjuntamente.

Venta.detalles era la única referencia al catálogo desde las fuentes retenidas. Se quita esa asociación sin modificar las otras relaciones. UsuarioNotFoundException tenía como único consumidor externo VentaServiceImpl y se retira al desaparecer este; ProductoNotFoundException queda sin consumidores al retirar el catálogo.

VentaRepository se mantiene porque AjusteServiceImpl y AplicacionPagoServiceImpl lo consumen. Venta conserva consumidores en Ajuste, AplicacionPago y ese repository. BaseEntity conserva cuatro subclases legítimas: Venta, Ajuste, Pago y AplicacionPago.

La búsqueda posterior en todo src, sin distinguir mayúsculas, no encuentra referencias a Producto, PrecioCliente, DetalleVenta, sus enums/excepciones ni a la cadena de venta retirada. La documentación histórica se conserva deliberadamente como antecedente; no representa código activo.

## Verificación

Compilación de todas las fuentes: 74 archivos Java de producción y 16 de pruebas, release 21, sin exclusiones nuevas. Java explícito: OpenJDK JBR 21.0.8 de IntelliJ, mediante JAVA_HOME/PATH locales al proceso; Maven Wrapper existente.

Unitarias dirigidas: `./mvnw.cmd -B -ntp -Dtest=ConfiguracionTecnicaTest,BootstrapActivationTest,ResolverValidacionVendedorTest test`. BUILD SUCCESS, 12/12 aprobadas, cero fallos/errores/omisiones, Maven 44.929 s. Incluyen cuatro de bootstrap, dos de configuración técnica y seis del resolver seguro post-C5. Evidencia: target/c6-unit-build.log.

Integración dirigida: BUILD SUCCESS, 5/5 aprobadas, cero fallos/errores/omisiones; Maven 2 min 15 s, clase IT 120.495 s. Comando: Maven Wrapper con perfil integration, objetivos `test-compile failsafe:integration-test failsafe:verify` y selección de cinco métodos de LionsunSystemV1ApplicationIT: flywayMigratesV1AndV2AndHibernateValidatesOnlyActiveSlice, bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt, correctIncorrectMissingAndInactiveAuthentication, administratorAllowedSellerDeniedAndCsrfRequired y legacyFinancialEndpointsAndServicesAreAbsent. Evidencia: target/c6-integration-build.log y reportes Failsafe.

Resultados: metamodelo exacto Usuario/Cliente/Operacion/HistorialCambio; cuatro repositories activos y únicamente las cinco tablas previstas incluyendo historial Flyway; V1/V2 desde vacío y Hibernate validate. Las consultas de beans para VentaRepository, AjusteRepository, PagoRepository, AplicacionPagoRepository y los tres servicios financieros están vacías. Todos los handlers HTTP pertenecen a identidad/clientes o al soporte de errores de Boot. Las rutas financieras comprobadas retornan 403 para administrador; no existen controllers financieros registrados, cualquiera que sea el método HTTP. Basic válido/inválido/ausente/inactivo, roles, BCrypt coste 12, CSRF, alta/duplicado y bootstrap inicial/repetido preservados.

Se utilizó un único SQL Server efímero 2022 CU20, sin reutilización ni volúmenes, con ContainerOnlyDriver y límites existentes de 3 GiB/2 CPU y pool 3. Ningún Maven simultáneo. Docker sin contenedores activos al inicio y al cierre. El arranque de aplicación tomó 52.585 s. Avisos prelogin durante el arranque del contenedor, seguidos de conexión y suite satisfactorias; sin fallo, timeout JDBC ni aviso de Hikari de retraso de hilo en esta ejecución. No se modificaron límites ni se midió consumo máximo.

Total: 17 pruebas aprobadas (12 unitarias y cinco IT), sin ejecuciones fallidas ni pruebas omitidas dentro de las selecciones. No se ejecutaron las unitarias ajenas al cambio, los catorce métodos IT restantes ni SqlServerContainerSmokeIT. No se repitió la suite completa de clientes/concurrencia: no se modificó su implementación ni la frontera transaccional. La evidencia de incrementos anteriores no se presenta como una nueva ejecución.

Se eliminan únicamente target/classes y target/test-classes, comprobando previamente que sus rutas absolutas están dentro de target del repositorio, para evitar clases antiguas en el classpath. Se conservan logs e informes históricos. No se excluyen fuentes del compilador ni se cambian POM o dependencias.

La búsqueda de referencias residuales en src no devuelve coincidencias, y target/classes tampoco contiene clases de las cadenas retiradas después de compilar. `git diff --check` aprobado. Sin cambios en AGENTS.md, ARQUITECTURA_LIONSUN.md, recursos/migraciones ni módulos/configuración activos. Las únicas fuentes retenidas modificadas son Venta y la prueba IT indicada.

## Garantías, riesgos y límites

Los contratos activos de identidad/clientes, Basic, BCrypt, CSRF, permisos, bootstrap y la corrección post-C5 no se modifican. Tampoco se alteran Flyway V1/V2, configuración de persistencia o esquema, ni se accede a bases persistentes. Quitar fuentes Java inactivas no elimina tablas ni datos.

La lógica financiera antigua permanece inactiva y requerirá adaptación explícita en F3/F4. C7 será el traslado de fuentes retenidas y no se inicia en C6. La observación histórica del timeout C2 conserva su seguimiento en C8; no se cambian límites o locks para ocultarla.

## Estado Git

Rama auditoria-lionsun, HEAD c769b96 conservado. Índice vacío; árbol con 37 eliminaciones, dos modificaciones y este informe nuevo sin seguimiento. `git diff --check` aprobado; AGENTS.md, ARQUITECTURA_LIONSUN.md, POM y recursos/migraciones intactos. Sin commit ni push. C6 terminado; se espera autorización para cualquier siguiente incremento.
