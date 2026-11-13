# LionsunSystemV1 — Arquitectura y plan definitivo incremental

Fecha: 10 de noviembre de 2026. Revisión: Java 21 y SQL Server nuevo. Estado: diseño documental; implementación pendiente de aprobación.

## 1. Precedencia y decisiones que sustituyen el plan anterior

Se leyeron completamente [REQUISITOS_LIONSUN_MVP.md](REQUISITOS_LIONSUN_MVP.md), [DIAGNOSTICO_LIONSUN_V1.md](DIAGNOSTICO_LIONSUN_V1.md) y la versión anterior de este plan. Se contrastaron POM, wrapper, entidades, repositorios, servicios, mappers, seguridad, endpoints y prueba de contexto.

Las reglas funcionales consolidadas conservan prioridad. Las decisiones técnicas posteriores del propietario sustituyen las menciones a Java 17, conservación de esquema y conciliación de datos de desarrollo:

| Tema | Decisión vigente |
|---|---|
| Java | 21 LTS para compilar, probar y ejecutar |
| Spring Boot | Mantener 4.0.6 salvo incompatibilidad reproducida |
| Proyecto | Conservar repositorio, historial Git y refactorizar progresivamente |
| Base | SQL Server nuevo y limpio; no migrar esquema ni datos de desarrollo |
| Históricos reales | Importación futura de deudas físicas conciliadas, separada de migraciones de esquema |
| Esquema | SQL versionado; Hibernate siempre con `ddl-auto=validate` en contextos JPA |
| Ejecución | Funcionalidades verticales: SQL + JPA + repository + servicio + API + pruebas |
| Arquitectura | Monolito por capas, transacciones locales, sin infraestructura distribuida |

No es necesario exportar el esquema antiguo, transformar ADMIN persistido, rellenar columnas legacy ni decidir qué datos de desarrollo preservar. Tampoco se autoriza borrar la base anterior: simplemente queda fuera del nuevo camino.

Se mantienen intactos requisitos y diagnóstico histórico; las referencias técnicas superadas de esos documentos se interpretan con esta tabla. El diseño físico objetivo está en [DISENO_BD_LIONSUN_V1.md](DISENO_BD_LIONSUN_V1.md).

Esta ejecución solo actualiza este Markdown y crea el diseño de BD. No se modificó Java, POM, configuración, dependencias o datos; no se crearon scripts SQL, bases ni conexiones; no se compilaron ni ejecutaron pruebas. No se hizo commit o push.

## 2. Inspección del proyecto y cambio a Java 21

### 2.1 Estado comprobado

- [pom.xml](pom.xml): parent Spring Boot 4.0.6; `java.version=17`; starters JPA, Security, Validation, Web MVC y sus starters de pruebas; driver Microsoft SQL Server runtime; Lombok opcional y DevTools.
  - `maven-compiler-plugin` configura procesamiento Lombok en compile y testCompile, sin versión ni source/target/release locales. El parent aporta gestión; no suponer la configuración efectiva sin obtenerla.
  - `spring-boot-maven-plugin` conserva exclusión de Lombok del artefacto final.
  - [.mvn/wrapper/maven-wrapper.properties](.mvn/wrapper/maven-wrapper.properties): distribución Maven 3.9.15 y wrapper 3.3.4. No se ejecutó ni descargó.
  - No se encontraron usos de APIs internas `sun.*`/`jdk.*`, SecurityManager, finalize ni Thread.stop/suspend/resume en la búsqueda estática dirigida. Predominan APIs Java estándar, Jakarta y Spring. Esto no certifica binarios transitivos.
  - El código ya usa Jakarta; no es una migración adicional de Spring Boot 3 a 4.
  - [LionsunSystemV1ApplicationTests.contextLoads()](src/test/java/com/lionsun/LionsunSystemV1ApplicationTests.java) es un `@SpringBootTest` sin aislamiento visible. Ejecutarlo ahora podría utilizar configuración real.
  - `BaseEntity` usa `LocalDateTime.now()` del sistema, sin reloj Lima/UTC explícito. Esto es una refactorización de negocio/auditoría, no un requisito de sintaxis Java 21.
  - Existen cambios locales previos de formato en `VentaController.java` y `Pago.java`; no se tocaron. Su presencia no autoriza descartarlos.

### 2.2 Compatibilidad contrastada con fuentes oficiales

La documentación del tag exacto 4.0.6 admite Java 17–26 y Maven desde 3.6.3: Java 21 y el wrapper configurado están dentro del rango. No hay incompatibilidad comprobada que justifique cambiar Boot. [Requisitos del tag 4.0.6](https://raw.githubusercontent.com/spring-projects/spring-boot/v4.0.6/documentation/spring-boot-docs/src/docs/antora/modules/ROOT/pages/system-requirements.adoc).

El catálogo oficial del tag declara Maven Compiler 3.14.1, Surefire/Failsafe 3.5.5, Lombok 1.18.46, Hibernate 7.2.12.Final, JDBC Microsoft 13.2.1.jre11 y Flyway 11.14.1, incluido su módulo SQL Server. Son referencias de la plataforma, no un árbol local resuelto ni un ensayo de conexión. No actualizar a las últimas versiones por iniciativa. [Gestión de dependencias 4.0.6](https://raw.githubusercontent.com/spring-projects/spring-boot/v4.0.6/platform/spring-boot-dependencies/build.gradle).

Lombok documenta soporte inicial de JDK 21 desde 1.18.30; mantener la versión gestionada y comprobar que el processor efectivo coincide con la dependencia. [Changelog Lombok](https://projectlombok.org/changelog).

### 2.3 Cambios futuros mínimos

| Área | Cambio propuesto | Verificación |
|---|---|---|
| POM | `java.version` de 17 a 21; mantener parent 4.0.6 | POM efectivo muestra compilación release 21 |
| Compilador | Conservar plugin gestionado y processor Lombok; si release no hereda correctamente, explicitarlo sin source/target contradictorios | Compila producción y tests con JDK 21 |
| Maven | Usar wrapper actual; JVM de Maven 21, no solo Project SDK de IntelliJ | java/javac y wrapper informan misma familia |
| IDE | SDK, language level y Maven runner/importer en 21, sin versionar rutas personales | Misma compilación desde terminal y luego IDE |
| Tests | Unitarias sin Spring/BD por defecto; integración explícita y aislada | Ningún contexto de BD se inicia en la primera fase |
| Codificación | Mantener fuentes UTF-8; revisar NIÑO/NIÑA, JSON y futuras fuentes de importación | Pruebas de caracteres españoles |
| Ejecución | JVM de despliegue 21; no habilitar preview, virtual threads ni native image sin necesidad | Artefacto arrancará con JDK 21 cuando exista slice integrado |

`--release` limita lenguaje, bytecode y API de destino; preferirlo a source/target independientes. [Guía Maven](https://maven.apache.org/guides/mini/guide-java-target.html). Java 18+ adopta UTF-8 por defecto, aspecto relevante al pasar desde Java 17 en Windows. [Guía Oracle Java 21](https://docs.oracle.com/en/java/javase/21/migrate/preparing-migration.html).

No se afirma que JDK 21 esté instalado. En una revisión precedente la terminal tenía Java 17.0.12; comprobar instalación/JAVA_HOME/PATH al iniciar F0. Si falta, informar y pedir autorización de instalación separada, no instalar automáticamente. No añadir Enforcer/Toolchains por costumbre: el wrapper y validación del JDK pueden bastar; incorporarlos solo si la reproducibilidad lo requiere.

## 3. Refactorización del backend existente

### 3.1 Clasificación por componente

| Clasificación | Componentes | Tratamiento |
|---|---|---|
| Reutilizar sin cambios importantes | Clase principal, separación por capas, wrapper, BCrypt, excepción base y tipos BigDecimal | Mantener proyecto e historia; cambios de bootstrap solo para activación incremental |
| Refactorizar | Cliente/Usuario, Venta/Pago/AplicacionPago/Ajuste, DTOs, mappers, interfaces y repositories | Adaptar reglas, nulabilidad, fechas, operaciones y consultas, conservando nombres de dominio útiles |
| Reemplazar comportamiento | SecurityConfig.permitAll; handler 500 universal; duplicidad de pago; edición directa de estados/montos; sumas con activo; creación obligatoria con detalles | Sustituir por autenticación, errores tipados, idempotencia y movimientos netos |
| Conservar temporalmente | Catálogo, PrecioCliente, DetalleVenta y servicios aún no integrados; contratos legacy con dependientes | Mantener fuentes compilables pero inactivas en camino nuevo |
| Retirar cuando haya reemplazo probado | confirmarVenta como requisito, anular/cancelar sin control, actualizarEstadoPago arbitrario, PUT financiero libre, soft-delete financiero y dependencias obligatorias del detalle | Tests y búsqueda de referencias antes de retirar; no borrar solo por no usarse inicialmente |

No se necesita compatibilidad de datos antiguos. Compatibilidad de código temporal sí: quitar un getter o relación requiere actualizar todos sus consumidores aunque todavía no se habilite su funcionalidad.

### 3.2 Dependencias comprobadas

- `VentaController → VentaService → VentaServiceImpl`: usa Cliente/Usuario/Venta/Producto/DetalleVenta/PrecioCliente repositories y VentaMapper.
  - `VentaMapper → DetalleVentaMapper`; Venta tiene asociaciones hacia Cliente, Usuario, DetalleVenta y AplicacionPago.
  - Cliente tiene colecciones hacia Venta, Pago, PrecioCliente y Ajuste; Usuario tiene colección de Venta. Estas relaciones hacen que activar Usuario/Cliente sin reducir el grafo arrastre entidades no migradas.
  - `PagoServiceImpl → PagoRepository + ClienteRepository + PagoMapper`; falta asignar usuario obligatorio. No confiar actor del request.
  - `AplicacionPagoServiceImpl → PagoRepository + VentaRepository + AplicacionPagoRepository + mapper`; faltan límites, igualdad de cliente y actualización coherente.
  - `AjusteServiceImpl → Cliente/Venta/Ajuste repositories + mapper`; mapper falla con venta opcional y las sumas no distinguen vigencia.
  - `PrecioClienteController → PrecioClienteServiceImpl → Cliente/Producto/PrecioCliente repositories`.
  - UsuarioServiceImpl ya usa PasswordEncoder; su registro con BCrypt se conserva, controlando rol y actor.
  - Las interfaces JpaRepository heredan operaciones destructivas: no exponerlas por API ni utilizarlas para borrar historia financiera.

Los hallazgos financieros del diagnóstico siguen vigentes: no se han corregido. Conservar código no significa habilitarlo ni declararlo verificado.

## 4. Diseño general e invariantes

El diseño de dominio se acuerda antes de escribir SQL; el archivo de BD describe el objetivo completo, pero cada tabla/columna solo se implementa junto al caso de uso correspondiente.

Núcleo: Usuario y Cliente; Venta como guía; Ajuste como movimiento de deuda; Cobranza/Pago como dinero original; AplicacionPago y compensaciones como imputación; ReversionPago; Operacion, historial y solicitudes; lote/fila de importación futura.

No almacenar en la base nueva `totalPagado`, `estadoPago`, `saldo`, `creditoDisponible` ni un total mutable paralelo a movimientos. Derivarlos en consultas/DTOs. No se necesita guardar simultáneamente estado de pago revertido y evento de reversión: su existencia define vigencia. La anulación se referencia desde guía y no se duplica como flag incongruente.

Invariantes:
1. Todos los importes son PEN/centavos exactos, positivos donde corresponde.
   2. Aplicado neto nunca excede deuda de guía ni monto vigente de pago.
   3. Aplicaciones nuevas/netas vigentes solo entre el mismo cliente.
   4. Crédito solo de pagos reales vigentes, consumido expresamente y por pago más antiguo.
   5. Correcciones/liberaciones/reversiones conservan originales y tienen actor/motivo.
   6. Antecedente de pago nunca desaparece para permisos.
   7. Solicitud pendiente no modifica saldos; aprobación y efectos una sola vez.
   8. Cambio de cliente libera primero al original y traslada deuda sin mover pagos.
   9. Un reintento no repite dinero ni recalcula distribución ya confirmada.
   10. Fechas efectivas no futuras; registro técnico automático y zona Lima para negocio.

Concurrencia: transacción de caso de uso, bloqueo de clientes en orden ascendente antes de sumar/FIFO; releer pertenencias; locks adicionales en orden uniforme; versiones BIGINT en agregados editables. Todas las rutas, incluidas importación y aprobación, obedecen protocolo o se ejecutan con escritores detenidos. `@Version` no protege por sí solo inserciones hijas.

Fronteras atómicas: guía+emisión+auditoría; corrección+compensación; cobranza+pagos+distribución; crédito explícito; aprobación+efectos; reversión; anulación; cambio de cliente. No fragmentarlas en llamadas HTTP independientes ni REQUIRES_NEW para efectos que deban revertir juntos.

## 5. Evolución coordinada y control del escaneo JPA

Problema concreto: Hibernate valida todas las entidades gestionadas y Spring instancia servicios/repositorios mediante escaneo. Una migración solo de Usuario fallará si siguen activos Venta, Pago y catálogo con tablas inexistentes. Deshabilitar validación o crear todo el esquema viejo para evitarlo incumple la estrategia.

Propuesta temporal, a probar en F1:
- Mantener fuentes legacy compilables, pero activar explícitamente el conjunto de beans/repositories del slice implementado. No dejar escaneo automático amplio que cree dependientes inactivos.
  - Definir conjunto exacto de tipos JPA gestionados por etapa mediante configuración central. Boot 4.0.6 admite `PersistenceManagedTypes` personalizado. No usar un marcador en `com.lionsun.entity` creyendo que selecciona una sola clase: el escaneo por paquete incluiría todas.
  - Refactorizar solo las colecciones inversas que enlazan con tipos inactivos en la entidad que se activa. JPA no acepta asociación hacia entidad no gestionada; usar relaciones unidireccionales del lado hijo cuando el slice aparezca.
  - Desactivar coherentemente controller, service y repository antiguos de una función hasta que sus migraciones estén listas; API inexistente/denegada es preferible a camino antiguo inseguro.
  - Cada commit integrado incluye migración y modelo activo completos. Tests verifican lista de entidades gestionadas y ausencia de rutas legacy.
  - Esta configuración solo organiza una transición; no crea módulos distribuidos ni cambia arquitectura. Al completar MVP simplificarla si deja de aportar valor, manteniendo catálogo inactivo hasta su propia integración.

La personalización de tipos está respaldada por el bootstrap de [JPA en Boot 4.0.6](https://raw.githubusercontent.com/spring-projects/spring-boot/v4.0.6/module/spring-boot-jpa/src/main/java/org/springframework/boot/jpa/autoconfigure/JpaBaseConfiguration.java). Es una propuesta de integración aún no probada localmente. Si resulta más simple agrupar clases por subpaquetes activos, evaluar ese cambio localizado en F1, sin duplicar todo el dominio ni rehacer el proyecto.

## 6. Flyway: evaluación y estrategia

### 6.1 Dependencias futuras necesarias

| Dependencia | Uso |
|---|---|
| `org.springframework.boot:spring-boot-starter-flyway` | Integración de Boot 4 y motor transitivo; no basta asumir auto-configuración antigua de Boot 3 |
| `org.flywaydb:flyway-sqlserver` | Soporte específico SQL Server, alineado por gestión de Boot |
| `com.microsoft.sqlserver:mssql-jdbc` | Driver ya declarado; conservar |
| `org.flywaydb:flyway-core` | Esperado transitivamente; verificar árbol, no duplicarlo sin razón |
| `org.flywaydb:flyway-maven-plugin` | Solo si se elige como ejecutor de despliegue; versión explícita alineada a flyway.version y módulo/driver accesibles al plugin |

Usar BOM 4.0.6 y comprobar POM/árbol efectivos. No elegir Flyway 13 solo porque aparece como último. Verificar SQL Server exacto, edición y nivel de soporte/licencia para la versión gestionada antes de certificar el entorno. El artefacto `.jre11` del driver no significa ejecutar obligatoriamente Java 11; verificar matriz del fabricante para la versión resuelta y JDK 21.

Fuentes: [starter 4.0.6](https://raw.githubusercontent.com/spring-projects/spring-boot/v4.0.6/starter/spring-boot-starter-flyway/build.gradle), [módulo SQL Server de Redgate](https://documentation.red-gate.com/flyway/reference/database-driver-reference/sql-server-database). La existencia de ambos módulos prueba soporte de integración documentado, no una conexión ensayada.

### 6.2 Ejecución recomendada

- Ubicación futura `src/main/resources/db/migration`; migraciones versionadas inmutables desde V1, sin baseline del esquema anterior.
  - Base vacía se aprovisiona explícitamente por operación autorizada; Flyway crea el esquema de aplicación, no el servidor ni automáticamente cualquier base mencionada en URL.
  - Desarrollo/integración: migrar únicamente destino nuevo aislado antes de inicializar JPA, y después `validate`.
  - Operación: un paso de migración de despliegue con identidad DDL separada, luego aplicación con identidad de mínimo privilegio y migración automática deshabilitada. Usar mismo juego de scripts y versión del motor.
  - Sin `schema.sql`/`data.sql` paralelos, generación Hibernate ni import.sql automático. Fixtures solo en tests.
  - No baselineOnMigrate sobre cualquier destino; no `clean`, `repair` rutinario, out-of-order o edición de versiones ya aplicadas. Una corrección es una nueva migración revisada.
  - Validate/checksum de Flyway no es lo mismo que validación JPA: usar ambas y tests de constraints/índices.
  - No adjuntar contraseñas/URL de producción en POM o scripts. Verificar destino y permisos antes de migrar.
  - Fallo de migración detiene despliegue; no continuar con esquema parcialmente aplicado. Revisar transaccionalidad de cada DDL; respaldo/restauración para bases con datos reales.

La documentación de inicialización del [tag 4.0.6](https://raw.githubusercontent.com/spring-projects/spring-boot/v4.0.6/documentation/spring-boot-docs/src/docs/antora/modules/how-to/pages/data-initialization.adoc) describe el orden de inicialización y los módulos específicos. La separación de identidades/ejecutor es una decisión propuesta para Lionsun.

## 7. Fases verticales y migraciones previstas

Los números de migración son orientativos y se fijarán al implementar; no hay scripts SQL creados. No migrar tablas/desarrollos antiguos. Cada fase incluye tests y validación de esquema desde vacío hasta su versión.

### F0 — Java 21 y pruebas sin acceso a BD: primera ejecución pequeña

**Objetivo:** build reproducible con JDK 21, ninguna prueba puede caer accidentalmente en conexión real.
**Dependencias:** aprobación de esta fase y JDK 21 disponible; si falta, autorización separada para instalar. No depende de SQL Server, Docker, talonarios ni fecha de corte.

**Alcance futuro concreto:**
1. Registrar estado Git y preservar cambios locales; no resetear ni hacer commits ajenos.
   2. Verificar `java -version`, `javac -version` y `.\\mvnw.cmd -v`; los tres deben usar 21. Wrapper puede requerir descarga: solicitar permisos si corresponde.
   3. Cambiar solo `java.version` a 21 y comprobar release efectivo; conservar versiones/plugins salvo fallo demostrado.
   4. Separar `contextLoads` de las unitarias: convertirlo en prueba de integración explícita que no sea descubierta por el build por defecto, conservar su intención y documentar que aún no se ejecuta. No usar un skip global para aparentar éxito.
   5. Preparar barrera de tests de contexto antes de crear DataSource/Flyway: debe faltar o fallar cerradamente si no se proporciona el destino aislado. Los tests unitarios no usan Spring.
   6. Establecer grupo unitario por defecto, y perfil explícito de integración reservado para fase posterior; evitar que un `verify` normal ejecute el contexto viejo.
   7. Obtener POM efectivo y árbol de dependencias; compilar main y tests; ejecutar al menos una prueba pura relevante de centavos PEN, sin conexión.
   8. Revisar cambios y registrar comandos, versiones, número de tests y exclusión explícita de integración.

**Archivos:** `pom.xml`, `src/test/java/com/lionsun/LionsunSystemV1ApplicationTests.java` (reclasificación/traslado a IT), configuración/test support estrictamente de pruebas y test puro de importes. No entidades ni endpoints.
**Migraciones:** ninguna. No crear/arrancar/migrar BD.
**Pruebas:** unitarias sin contexto; prueba de la barrera ante falta de destino y overrides de entorno, sin abrir sockets.
**Aceptación:** release y JVM 21, build y unitarias pasan, integración queda visiblemente no ejecutada, configuración real no se usa, Boot 4.0.6 intacto.
**Riesgos:** JAVA_HOME/IDE divergentes, wrapper no disponible, processor Lombok, dependencias heredadas, test de contexto descubierto por error.
**Avance:** evidencia revisable de lo anterior y aprobación de F1; un build con tests omitidos no demuestra integración.

### F1 — Primer slice persistente: usuario y autenticación

**Objetivo:** comprobar Flyway + JPA validate + Security con esquema mínimo desde cero.
**Dependencias:** F0, SQL Server de pruebas aislado autorizado con versión definida, consumidor/HTTPS/método de autenticación y primer administrador acordados.
**Java:** Usuario/BaseEntity/RolUsuario, UsuarioRepository/Service/Mapper/DTO, SecurityConfig, configuración de tipos/beans activos y pruebas IT. Adaptar colección inversa Usuario.ventas para no arrastrar Venta inactiva. Activar solo API de usuarios/auth necesaria.
**SQL:** V1 `usuario` con roles definitivos, fechas y versión; no datos ADMIN legacy ni contraseñas seed. No bootstrap por Flyway con hash fijo.
**Pruebas:** migrar vacío, JPA validate, login/usuario inactivo, actor autenticado y denegación de rutas no habilitadas, segundo arranque sin DDL adicional.
**Aceptación:** consulta/autenticación de usuario real de pruebas funciona y esquema se reproduce en otra BD vacía. Primer administrador por procedimiento controlado fuera de scripts versionados de contraseñas.
**Riesgos:** auto-scan legacy, CSRF según consumidor, permisos excesivos, URL heredada.
**Avance:** tipos gestionados exactos, configuración aislada y tests de integración aprobados.

### F2 — Clientes, operación idempotente y auditoría mínima

**Objetivo:** mantenimiento de clientes autenticado y base de operación auditada utilizable.
**Dependencias:** F1.
**Java:** Cliente y sus DTOs/Mapper/Service/Repository/Controller; Operacion/HistorialCambio y sus servicios/repos; reloj. Quitar dependencias JPA inversas hacia funciones aún inactivas.
**SQL:** V2 cliente; V3 operación e historial. FKs hacia usuario; restricciones de clave idempotente y JSON válidos.
**Pruebas:** registro/consulta/edición, lector de cualquier cliente, duplicado de comando, motivo/historial atómico, null/longitudes.
**Aceptación:** slice completo sin saldos manuales; auditoría no contiene secretos.
**Riesgos:** documento opcional no debe bloquear clientes sin DNI/RUC ni asumir unicidad comercial no confirmada.
**Avance:** APIs y auditoría probadas y migraciones acumuladas reproducibles.

### F3 — Guías entregadas y movimientos de deuda

**Objetivo:** guía nueva sin productos, deuda desde entrega y corrección propia sin pagos.
**Dependencias:** F2; número global sigue provisional, verificar talonarios antes de habilitación real.
**Java:** Venta/Ajuste, EstadoVenta/TipoAjuste, DTOs/Mapper/Repository/Service/Controller correspondientes y cálculo de saldo. Desacoplar detalle y campos monetarios derivados; actualizar dependientes para mantener compilación.
**SQL:** V4 venta; V5 movimiento de deuda (Ajuste); constraints número/origen y vínculos. Importación todavía no se habilita, aunque el origen histórico está previsto.
**Pruebas:** 000123 manual, seis dígitos, duplicación concurrente, PEN positivo, fecha antigua/no futura, permisos y emisión/corrección+historial atómicos.
**Aceptación:** saldo coincide con movimientos; sin borrador obligatorio, 24 horas ni edición arbitraria de estadoPago.
**Riesgos:** mantener getters legacy no debe mantener columnas duplicadas; referenciar entidad inactiva rompe validación.
**Avance:** esquema y entidad validados, tests API/servicio/BD aprobados.

### F4 — Cobranza mixta, aplicaciones y crédito explícito

**Objetivo:** dinero real distribuido FIFO/manual, excedente reutilizable sin otro ingreso.
**Dependencias:** F3; protocolo de locks probado.
**Java:** Cobranza/Pago/AplicacionPago y servicios/repos/DTOs/mappers/controllers, MetodoPago y queries de netos/FIFO. Sin PUT financiero libre.
**SQL:** V6 cobranza/pago; V7 aplicación. Unicidad código/ítem, fechas/montos y relaciones.
**Pruebas:** pago parcial, FIFO/manual exacto, mezcla de métodos, exceso, selección de crédito, fuentes antiguas, no consumo automático, carreras y reintentos.
**Aceptación:** cobranza completa o rollback; no negativo/cruce de clientes ni duplicación; reutilización no eleva ingreso.
**Riesgos:** idempotencia solo del pago no cubre distribución; sumas por joins pueden duplicarse.
**Avance:** tests concurrentes en SQL Server y reconciliación por guía/pago/cliente pasan.

### F5 — Correcciones con pagos, aprobación y compensaciones

**Objetivo:** reducir/anular/revertir/reasignar con historial sin borrar originales.
**Dependencias:** F4; casos temporales y estados de solicitud acordados antes de implementarlos.
**Java:** CompensacionAplicacion/ReversionPago/SolicitudOperacion, servicios y endpoints específicos; Venta/Pago/Ajuste/AplicacionPago y permisos. Administrador directo con motivo o resolución de solicitud; vendedor solicita.
**SQL:** V8 compensaciones/reversión; V9 solicitud y vínculo de anulación en venta. Introducir cada operación con SQL+Java+tests, no dejar fase como lote monolítico.
**Pruebas:** liberación reciente, parcial exacta, antecedente aunque revertido, doble aprobación, admin directo vs solicitud, reversión de pago mixto y crédito reutilizado, cambio de cliente con dos locks.
**Aceptación:** guías y pagos originales preservados, solicitud pendiente sin efecto, crédito original no transferido, operaciones atómicas/idempotentes.
**Riesgos:** FK que prohíba cliente histórico, doble liberación, cronología retroactiva.
**Avance:** tests de fallos intermedios y concurrencia aprobados; caminos legacy inseguros retirados de ejecución.

### F6 — Estados de cuenta y reportes

**Objetivo:** consultas confiables de deuda/crédito e ingresos sin duplicación.
**Dependencias:** F5.
**Java:** proyecciones/DTOs, repositories, servicios/controllers de estado de cuenta y reportes; no necesitan nuevas entidades de totales.
**SQL:** V10 índices medidos y, si aporta claridad, vistas no materializadas de netos. JPA validate se mantiene.
**Pruebas:** bruto/reversión/neta por fechas distintas; neta negativa de período válida; vendedores separados; último pago vs aplicación; 0–30/31–60/61–90/>90, días exactos Lima.
**Aceptación:** concilia movimientos y no vende deuda histórica ni cuenta crédito como ingreso.
**Riesgos:** estados retrospectivos sin conocimiento técnico, joins multiplicativos, última fecha desconocida.
**Avance:** reportes aceptados con ejemplos financieros y paginación.

### F7 — Importación futura y preparación operativa

**Objetivo:** introducir deudas físicas reales sin importar esquema anterior ni inventar pagos.
**Dependencias:** F3–F6, fuente conciliada y corte fijado cuando se esté listo.
**Java:** LoteImportacion/FilaImportacion, validación/conciliación e integración de origen histórico en Venta/Ajuste. Scripts SQL controlados ejecutan la carga; no crear API de importación innecesaria.
**SQL:** V11 lote/fila, FK de venta a fila y constraints histórico; carga real separada de migración de esquema, con autorización y bloqueo de escritores.
**Pruebas:** vendedor/original desconocidos, apertura por saldo conocido, mismas filas sin duplicar, fila alterada en conflicto, solapamiento de números, conciliación por cliente/lote; pagos posteriores son ingresos.
**Aceptación:** reproducción de esquema desde cero independiente de archivos privados; importación repetible y corte aceptado, respaldo/restauración ensayados.
**Riesgos:** talonarios, fuente incorrecta, reimportación distinta y datos privados en Git.
**Avance:** aceptación operativa y despliegue explícitamente autorizado; no se presume autorización de publicación.

## 8. Aislamiento y reproducibilidad

Unitarias puras por defecto, sin `@SpringBootTest`. Integración solo por perfil/comando explícito y destino creado para esa ejecución: contenedor SQL Server si está disponible/autorizado o instancia dedicada aislada. F0 no necesita instalar Docker ni servidor.

El guard de integración debe ejecutarse antes de DataSource/Flyway/JPA y validar procedencia del destino, no solo que el nombre contenga “test” o host sea localhost. Revisar también URL propia de Flyway, env vars, system properties y configuraciones de IDE; no permitir fallback hacia datasource real. Si no hay destino aislado confiable, fallar antes de conectar.

No usar H2 ni Hibernate create-drop para certificar integración. Se conserva `validate` también en tests JPA; esquema se genera solo con migraciones. Un entorno efímero puede descartarse por su ciclo de vida autorizado, no mediante Flyway clean en un servidor compartido.

Reproducción en otra computadora: checkout/commit → JDK21 y wrapper → destino nuevo explícito/seguro → mismas migraciones versionadas con mismas versiones → bootstrap seguro → arranque validate → tests unitarios/integración. Documentar versión/edición SQL Server, collation, zona, driver y comandos. La creación de base/usuario SQL es un paso de aprovisionamiento separado y autorizado, no SQL en esta entrega.

## 9. Matriz de pruebas de aceptación

| Nivel | Casos obligatorios |
|---|---|
| Java/build | release21, processor Lombok, compilación main/tests, UTF-8, sin preview ni versiones cambiadas sin causa |
| Sin BD | Unitarias de centavos, orden, huella, permisos puros, reloj; test de barrera sin sockets |
| Migración/JPA | Desde vacío y acumulativo por fase; checksum; tipos/null/FK/índices; lista exacta de entidades activas; fallo si falta migración |
| API/seguridad | 400/401/403/404/409, usuario inactivo, actor no falsificable, lectura global, propiedad y antecedente histórico |
| Financiero | 100−40−60, exceso, crédito explícito, reducción 100→80, liberación al cliente original y reversión individual |
| Idempotencia | Reintento idéntico, contenido distinto, dos simultáneos, respuesta perdida, fallo antes de commit y clave reservada tras reversión |
| Auditoría | Antes/después, actor/motivo, efecto y registro juntos; fallo de auditoría revierte efecto |
| Concurrencia | Dos pagos a guía, dos consumos de crédito, aplicación vs anulación/reducción/reversión, doble aprobación, cambio de cliente concurrente y timeout/deadlock |
| Reportes | Antigüedad fronteras, neta de período negativa legítima, último pago/aplicación separados, sin sumar doble por joins |
| Importación real futura | Sin pagos/originales ficticios, fila repetida/cambiada, corte, desconocidos y conciliación |

Concurrencia exige transacciones independientes y barreras para solapamiento real; no secuencias de llamadas que nunca compiten. Las pruebas no cambian la BD de desarrollo anterior ni producción.

## 10. Riesgos y pendientes reales

| Riesgo/pendiente | Momento y mitigación |
|---|---|
| JDK21 no instalado o Maven/IDE usa17 | F0: comprobar; instalación solo con autorización; no tocar Boot por este motivo |
| POM efectivo difiere de plataforma consultada | F0: resolver y registrar árbol; no asumir que lectura equivale a build |
| Test actual inicia datasource real | F0: aislar antes de ejecutar cualquier suite; no confiar solo en perfil |
| Falta destino SQL Server de pruebas y versión/edición | Bloquea F1 integrada, no F0 sin BD; no autoaprovisionar |
| Flyway starter/módulo/driver o versión servidor incompatibles | F1: ensayo vacío con versión gestionada y matriz de soporte; evidencia antes de cualquier override |
| Entidades/beans legacy arrastran tablas futuras | F1: tipos y beans activos explícitos, asociaciones inversas refactorizadas; nunca desactivar validate |
| Nuevo esquema no reproduce deudas por sí solo | F7: distinguir migraciones de carga de físicos reales |
| Cambios locales ajenos/historia Git | Preservarlos; no reset/borrado ni commits automáticos |
| Número global provisional/talonarios reiniciados | Antes de operar guías reales, confirmar continuidad; no inventar serie o número |
| Consumidor/autenticación/HTTPS/primer administrador | Antes de cerrar F1; no contraseñas seed versionadas |
| Corrección retroactiva y causalidad | Antes de F5/F6; los hechos funcionales confirmados no se reabren |
| Importación sin corte/fuente conciliada | Solo bloquea F7 productiva; no pedir corte hoy |
| Redundancia de totales o soft-delete financiero | Esquema nuevo derivado de movimientos y constraints más protocolo |

**Siguiente ejecución propuesta: aprobar únicamente F0 (Java21 + Maven + barrera de pruebas + compilación y unitarias sin BD).** Es pequeña, reversible y no necesita SQL Server. F1 será una aprobación posterior para el primer slice integrado. Ninguna fase de implementación se ejecutó en esta entrega.


## Actualización autorizada F3.1 — 13/11/2026

F3.1 se limita al alta de guía entregada y movimiento INICIAL atómicos con
auditoría y recibo. La migración real siguiente es V3, pues operación/historial ya
se incorporaron en V2; los números del plan original eran orientativos.
POST /api/guias recibe cliente, número global, entrega, docenas enteras positivas,
importe y observaciones; vendedorId está reservado al administrador.
No incluye precio promedio, correcciones, pagos, aplicaciones, reportes o importación.
Las decisiones anteriores de numeración provisional quedan sustituidas por un
único talonario global confirmado. Futuras correcciones de docenas serán
independientes del importe, auditadas y administrativas si hubo pagos.
Validar con unitarias dirigidas y SQL Server efímero; no repetir C8 sin riesgo concreto.

Esta actualización prevalece dentro de F3.1; el resto del documento conserva el diseño histórico/futuro sin autorizar su implementación.
