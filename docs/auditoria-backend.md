# Auditoría de backend — LionsunSystemV1

Fecha: 9 de noviembre de 2026. Rama de trabajo: `auditoria-lionsun`.

## Alcance y límites

Auditoría estática del código y la configuración disponibles en el repositorio. No se ejecutaron la aplicación, compilaciones, pruebas, migraciones ni operaciones contra la base de datos. No se instalaron dependencias ni se modificó código como parte de la auditoría.

La revisión comprende entidades, DTOs, enums, mappers, repositories, interfaces de servicio, implementaciones, controllers, seguridad, excepciones, configuración, prueba automatizada y documentación relevante. Las restricciones JPA descritas no constituyen una inspección del esquema real.

El contenido de este documento se basa en el informe entregado en la conversación. Su posterior guardado y publicación fueron solicitados expresamente. No contiene valores de contraseñas, tokens ni secretos.

Había una modificación local de espaciado en `VentaController.java`; se revisó el contenido de trabajo y se dejó intacto. No se comprobó compilación, arranque ni compatibilidad con la base existente. Los ejemplos de fallos describen caminos permitidos por el código; no demuestran que ya existan datos afectados.

## A. Resumen ejecutivo

**El proyecto tiene una base de arquitectura aprovechable, pero todavía no constituye un MVP confiable de cuentas por cobrar.** El problema principal está en la integridad financiera: pagos, aplicaciones, ajustes y estados de venta existen como componentes separados, pero sus reglas no aseguran que los saldos sean coherentes.

- La separación entre controllers, services, repositories, entidades y DTOs está implementada.
- La creación de ventas calcula precios y subtotales en el servidor y tiene una transacción que abarca cabecera y detalles.
- El modelo `Pago → AplicacionPago → Venta` permite representar pagos parciales y distribuir un pago entre varias ventas.
- La distribución no valida disponibilidad del pago, saldo de la venta, coincidencia de cliente ni estado de la venta.
- `Venta.totalPagado` no se actualiza al aplicar pagos.
- Los ajustes se registran y suman, pero no participan en un cálculo integrado de cuentas por cobrar.
- Todos los endpoints están autorizados con `permitAll()`.
- Solo hay dos controllers y una prueba automatizada de carga de contexto.
- **La configuración actual utiliza SQL Server, no MySQL.**

Evaluación: **prototipo backend parcialmente implementado, con riesgos críticos antes de utilizarlo como fuente oficial de deuda y cobranza.** No hay evidencia suficiente para afirmar que ya existan datos inconsistentes; sí hay caminos de código que los permiten.

## B. Inventario de componentes implementados

### Arquitectura y versiones

Monolito organizado por capas técnicas bajo `com.lionsun`:

```text
Controller → Service/Impl → Repository → Base de datos
                 ↕
              Mapper
                 ↕
                DTO
```

| Elemento | Encontrado |
|---|---|
| Java declarado | 17 |
| Spring Boot declarado | 4.0.6 |
| Construcción | Maven |
| Maven configurado en wrapper | 3.9.15 |
| Persistencia | Spring Data JPA; entidades con Jakarta Persistence |
| Base configurada | Microsoft SQL Server |
| Seguridad | Spring Security y BCrypt |
| API web | Spring Web MVC |
| Validación | Dependencia de Bean Validation presente |
| Utilidades | Lombok |
| Desarrollo | DevTools |
| Gestión de esquema | `ddl-auto=validate` |

Referencias: [pom.xml](../pom.xml), [application.properties](../src/main/resources/application.properties) y [maven-wrapper.properties](../.mvn/wrapper/maven-wrapper.properties).

Dependencias principales: `spring-boot-starter-data-jpa`, `spring-boot-starter-security`, `spring-boot-starter-validation`, `spring-boot-starter-webmvc`, `spring-boot-devtools`, `mssql-jdbc` y `lombok`. Para pruebas se declaran los starters de prueba de Data JPA, Security, Validation y Web MVC. El POM configura el plugin de Spring Boot y el procesamiento de anotaciones Lombok en Maven Compiler Plugin.

Las versiones concretas resueltas de Hibernate, Spring Data, Lombok y el driver JDBC no están fijadas directamente en el POM. No se comprobó el árbol efectivo de dependencias ni las versiones instaladas de Java y Maven.

No se encontró driver MySQL, migraciones Flyway/Liquibase ni scripts SQL del esquema. No se verificaron índices, triggers, restricciones ni procedimientos existentes en la base real.

### Entidades y relaciones JPA

Hay **9 entidades de negocio**, más `BaseEntity`, en [entity](../src/main/java/com/lionsun/entity/).

| Entidad | Relaciones | Restricciones declaradas destacables |
|---|---|---|
| `Cliente` | 1:N con ventas, pagos, precios y ajustes | Nombre y activo obligatorios; documento sin `unique` |
| `Usuario` | 1:N con ventas; referenciado por pagos | Username único; nombre, hash, rol y activo obligatorios |
| `Producto` | 1:N con detalles y precios de cliente | Código único; clasificación, precio base y activo obligatorios |
| `PrecioCliente` | N:1 con cliente y producto | Pareja cliente/producto única; precio obligatorio |
| `Venta` | N:1 con cliente y usuario; 1:N con detalles y aplicaciones | Guía única y obligatoria; estados, total y fecha obligatorios |
| `DetalleVenta` | N:1 con venta y producto | Cantidad, precio y subtotal obligatorios |
| `Pago` | N:1 con cliente y usuario; 1:N con aplicaciones | Monto, método, fecha y usuario obligatorios; código único opcional |
| `AplicacionPago` | N:1 con pago y venta | Monto aplicado y activo obligatorios |
| `Ajuste` | N:1 con cliente y, opcionalmente, venta | Monto, tipo y activo obligatorios |

Características comunes:

- `BaseEntity`: ID `Integer` con estrategia `IDENTITY`, fecha de creación mediante `@PrePersist` y actualización mediante `@PreUpdate`, usando `LocalDateTime.now()`.
- Relaciones N:1 declaradas como `LAZY`.
- No se encontraron `@Version`, bloqueos explícitos ni restricciones declaradas que impidan montos negativos.
- No hay cascadas ni `orphanRemoval` declarados; la gestión de detalles es explícita.
- Los importes usan `BigDecimal`.
- Precio base, precio personalizado, subtotales, pagos, aplicaciones y ajustes declaran precisión `12,2`.
- `Venta.total` y `Venta.totalPagado` no declaran precisión y escala; `totalPagado` tampoco declara `nullable=false`.
- La eliminación lógica mediante `activo` existe en cliente, usuario, producto, precio, aplicación y ajuste. No hay un filtro global de activos.

Estas son restricciones del mapeo, no una comprobación del esquema real.

Enums implementados en [enums](../src/main/java/com/lionsun/enums/):

- `EstadoVenta`: `BORRADOR`, `CONFIRMADA`, `CANCELADA`.
- `EstadoPago`: `PENDIENTE`, `PARCIAL`, `PAGADO`.
- `MetodoPago`: `EFECTIVO`, `YAPE`, `PLIN`, `TRANSFERENCIA`.
- `RolUsuario`: `ADMIN`, `VENDEDOR`.
- `TipoAjuste`: `DEVOLUCION`, `DESCUENTO`, `CORRECION`, `BONIFICACION`.
- `TipoProducto`: `TOBILLERA`, `TALONERA`.
- `CategoriaProducto`: `VARON`, `DAMA`, `NIÑO`, `NIÑA`.
- `ProcesoProducto`: `FELPA`, `LISO`.

### Capas de aplicación

| Capa | Cantidad | Evaluación |
|---|---:|---|
| DTOs de creación | 9 | Presentes, sin restricciones Bean Validation |
| DTOs de actualización | 9 | Algunos sin operación de servicio que los utilice |
| DTOs de respuesta | 9 | Separan entidades de la API |
| Mappers manuales | 9 | Presentes; problemas concretos de nulabilidad y coherencia |
| Repositories | 9 | CRUD JPA, búsquedas derivadas y dos sumas JPQL |
| Interfaces de servicio | 9 | Presentes |
| Implementaciones | 9 | Cobertura funcional desigual |
| Controllers | 2 | Venta y asignación de precio |
| Excepciones | 7 clases | Excepciones de negocio, especializadas y handler global |
| Pruebas | 1 clase / 1 método | Solo carga de contexto |

Los nueve grupos de DTO, mapper, repository y servicio corresponden a `Cliente`, `Usuario`, `Producto`, `PrecioCliente`, `Venta`, `DetalleVenta`, `Pago`, `AplicacionPago` y `Ajuste`.

Referencias: [DTOs](../src/main/java/com/lionsun/dto/), [mappers](../src/main/java/com/lionsun/mapper/), [repositories](../src/main/java/com/lionsun/repository/), [interfaces](../src/main/java/com/lionsun/services/) e [implementaciones](../src/main/java/com/lionsun/service/impl/).

| Servicio | Implementado |
|---|---|
| `ClienteServiceImpl` | Registro, actualización, búsquedas, listado, activación y desactivación |
| `UsuarioServiceImpl` | Registro con BCrypt, actualización, consultas, activación y desactivación |
| `ProductoServiceImpl` | Solo consultas; faltan operaciones de mantenimiento |
| `PrecioClienteServiceImpl` | Asignación, actualización, consultas y desactivación |
| `VentaServiceImpl` | Registro, edición, consultas, confirmación, cancelación y cambios de estados |
| `DetalleVentaServiceImpl` | Consultas y actualización de cantidad |
| `PagoServiceImpl` | Registro, actualización, consultas y suma recibida por cliente |
| `AplicacionPagoServiceImpl` | Registro individual, consultas, sumas y desactivación |
| `AjusteServiceImpl` | Registro, consultas, suma por cliente y desactivación |

Las implementaciones declaran transacciones a nivel de clase; varias consultas usan `readOnly=true`. `ClienteServiceImpl` utiliza la anotación de Jakarta y las demás implementaciones revisadas utilizan la de Spring. Las excepciones de negocio heredan de `RuntimeException`. Esta estructura aporta límites transaccionales, pero no resuelve las invariantes financieras ni la concurrencia.

## C. Flujo de negocio reconstruido

### 1. Configuración de precios

`PrecioClienteServiceImpl.asignarPrecioCliente()`:

1. Busca cliente.
2. Busca producto.
3. Comprueba si ya existe la pareja.
4. Guarda el precio personalizado.

Hay restricción única declarada para esa pareja, que complementa la comprobación previa.

### 2. Registro de venta

`VentaServiceImpl.registrarVenta()`:

1. Busca cliente y usuario mediante los IDs enviados.
2. Comprueba duplicidad de guía.
3. Exige al menos un detalle.
4. Crea la venta en `BORRADOR` y `PENDIENTE`.
5. Establece fecha actual y `editableHasta = ahora + 24 horas`.
6. Guarda la cabecera con total cero.
7. Por cada detalle, busca producto, exige precio personalizado, calcula `subtotal = precio × cantidad` y guarda precio y subtotal históricos.
8. Suma subtotales y actualiza la venta.

La operación está cubierta por una transacción. Es un punto favorable: cabecera y detalles forman una unidad transaccional en el código.

### 3. Edición y confirmación

`VentaServiceImpl.actualizarVenta()` solo admite una venta que inicialmente esté en `BORRADOR`. Permite cambiar guía y cliente. Si llegan detalles no vacíos, elimina los existentes y los reemplaza.

- En creación se exige precio personalizado.
- En actualización se usa precio personalizado o, si no existe, precio base.
- Una lista vacía no elimina detalles: se ignora.
- `editableHasta` se informa, pero no se comprueba.
- `VentaMapper.updateEntity()` también acepta cambios de estado de venta y de pago.
- Cambiar el cliente sin enviar nuevos detalles conserva los precios anteriores; debe definirse si es el comportamiento esperado.

`confirmarVenta()` cambia de `BORRADOR` a `CONFIRMADA`. `cancelarVenta()` cambia de `BORRADOR` a `CANCELADA`. `anularVenta()` también cancela únicamente borradores y tiene un comentario que indica que no se utilizará en V1.

`actualizarEstadoVenta()` impide modificar una cancelada y pasar de confirmada a borrador o cancelada. Las ventas confirmadas no tienen un flujo implementado de cancelación con compensación financiera.

### 4. Registro de pago

`PagoServiceImpl.registrarPago()` comprueba código único, busca cliente, mapea y guarda el pago.

El flujo está incompleto: `Pago.usuario` es obligatorio, pero ni `PagoCreateRequest`, ni `PagoMapper.toEntity()`, ni el servicio lo asignan.

Además, `PagoMapper.toEntity()` asigna directamente la fecha recibida. Si viene nula, reemplaza el valor por defecto de la entidad por `null`.

### 5. Aplicación de un pago a varias ventas

`AplicacionPagoServiceImpl.aplicarPagoAVenta()`:

1. Comprueba request no nulo.
2. Busca pago.
3. Busca venta.
4. Comprueba monto aplicado mayor que cero.
5. Guarda una aplicación.

Distribuir un pago entre varias ventas requiere invocar este método varias veces con el mismo `pagoId`. No hay una operación de distribución conjunta que valide y guarde todas las aplicaciones como una sola unidad. Cada llamada es transaccional por separado.

Ejemplo de un caso que el código no impide:

```text
Pago registrado:                 100
Aplicación a venta A:              80
Aplicación a venta B:              80
Total aplicado:                  160
```

Tampoco impide aplicar un pago del cliente A a una venta del cliente B, sobrepagar una venta o aplicar a una venta borrador/cancelada. No hay evidencia de ejecución de estos escenarios.

### 6. Ajustes, devoluciones, descuentos y correcciones

`AjusteServiceImpl.registrarAjuste()` busca cliente y, opcionalmente, venta, y guarda monto y tipo.

No se encontró lógica diferenciada para:

- Devolución de productos y cantidades.
- Descuento que reduzca deuda.
- Corrección que aumente o reduzca deuda.
- Bonificación.
- Compensación de una venta ya pagada.
- Devolución de dinero.
- Reversión trazable de un ajuste.

Actualmente son registros tipificados; su efecto financiero no está definido en el código. `TipoAjuste` contiene `DEVOLUCION`, `DESCUENTO`, `CORRECION` y `BONIFICACION`. La documentación menciona otros nombres, como `SALDO_A_FAVOR` y `CORRECCION`.

### 7. Cálculo actual de saldos

No se encontró un cálculo integrado de saldo pendiente por venta o cuenta corriente por cliente.

| Dato | Cálculo actual |
|---|---|
| Total de venta | Suma de subtotales |
| `Venta.totalPagado` | Inicializado en cero; no actualizado por aplicaciones |
| Total aplicado a venta | Suma de aplicaciones, incluidas inactivas |
| Total aplicado de pago | Suma de aplicaciones, incluidas inactivas |
| Total recibido por cliente | Suma de montos de pagos |
| Total de ajustes por cliente | Suma de montos, incluidos inactivos y sin distinguir efecto por tipo |
| Estado de pago | Campo editable; no derivado de movimientos |

Referencias: `AplicacionPagoServiceImpl.obtenerTotalAplicadoPorVenta()`, `obtenerTotalAplicadoPorPago()`, `PagoServiceImpl.obtenerTotalPagadoCliente()`, `PagoRepository.sumMontoByClienteId()`, `AjusteServiceImpl.obtenerTotalAjustesPorCliente()` y `AjusteRepository.sumMontoByClienteId()`.

Para un MVP habría que acordar y centralizar, como mínimo:

```text
Disponible del pago =
    monto recibido − aplicaciones vigentes

Saldo de venta =
    importe exigible + ajustes de cargo
    − ajustes de abono − aplicaciones vigentes
```

Son fórmulas propuestas para discutir, no funcionalidad existente. También debe definirse cómo se presentan anticipos y créditos no aplicados para no descontar dos veces un mismo pago.

## D. Hallazgos por criticidad

La criticidad considera el uso previsto como sistema interno de cobranza. Los defectos se identifican por lectura; los fallos de ejecución y las condiciones reales de exposición no fueron reproducidos.

### Crítica

| ID | Hallazgo y consecuencia | Archivo, clase y método |
|---|---|---|
| C1 | Todos los endpoints admiten acceso sin autenticación. Se pueden consultar y modificar ventas y asignar precios sin control de rol. | [SecurityConfig.java](../src/main/java/com/lionsun/config/SecurityConfig.java), `SecurityConfig.securityFilterChain()`, línea 15; `anyRequest().permitAll()` |
| C2 | La aplicación no comprueba monto disponible, saldo pendiente, cliente coincidente ni estado de venta. Permite movimientos financieros inválidos. | [AplicacionPagoServiceImpl.java](../src/main/java/com/lionsun/service/impl/AplicacionPagoServiceImpl.java), `aplicarPagoAVenta()`, línea 38 |
| C3 | Aplicar o desactivar aplicaciones no actualiza `totalPagado` ni `estadoPago`. El PUT de venta acepta `estadoPago`; una venta puede mostrar `PAGADO` sin pagos que lo respalden. | [VentaMapper.java](../src/main/java/com/lionsun/mapper/VentaMapper.java), `updateEntity()`, línea 64; `AplicacionPagoServiceImpl.aplicarPagoAVenta()` y `eliminarAplicacion()` |

C2 afecta a un servicio aún no expuesto por controller. Sigue siendo un bloqueo crítico antes de habilitar la cobranza.

### Alta

| ID | Hallazgo y consecuencia | Archivo, clase y método |
|---|---|---|
| A1 | El registro de pagos deja `usuario` nulo pese a su obligatoriedad JPA. El camino normal de creación no satisface el modelo. | [PagoMapper.java](../src/main/java/com/lionsun/mapper/PagoMapper.java), `toEntity()`, línea 20; [PagoServiceImpl.java](../src/main/java/com/lionsun/service/impl/PagoServiceImpl.java), `registrarPago()`; [Pago.java](../src/main/java/com/lionsun/entity/Pago.java), relación `usuario` |
| A2 | Actualizar cantidad recalcula el subtotal, pero no el total de la venta ni comprueba que siga en borrador. Permite desalinear cabecera y detalle y alterar una venta confirmada. | [DetalleVentaServiceImpl.java](../src/main/java/com/lionsun/service/impl/DetalleVentaServiceImpl.java), `actualizarCantidad()`, línea 107 |
| A3 | Las aplicaciones y ajustes desactivados siguen participando en las sumas. La eliminación lógica no revierte su efecto en los totales consultados. | `AplicacionPagoServiceImpl.obtenerTotalAplicadoPorVenta()` y `obtenerTotalAplicadoPorPago()`; [AjusteRepository.java](../src/main/java/com/lionsun/repository/AjusteRepository.java), `sumMontoByClienteId()`, línea 21 |
| A4 | Los ajustes no se integran al saldo; tampoco se comprueba que la venta pertenezca al cliente indicado. | [AjusteServiceImpl.java](../src/main/java/com/lionsun/service/impl/AjusteServiceImpl.java), `registrarAjuste()`, línea 41 |
| A5 | Un ajuste sin venta es permitido por entidad y servicio, pero su respuesta desreferencia `venta`. Produce un fallo de nulabilidad y puede impedir completar el registro transaccional. | [AjusteMapper.java](../src/main/java/com/lionsun/mapper/AjusteMapper.java), `toResponse()`, línea 41; acceso a `ajuste.getVenta().getId()` en línea 50 |
| A6 | No hay restricciones Bean Validation en los requests; VentaController tampoco usa `@Valid`. Cantidades negativas o cero pueden alcanzar el cálculo de venta. | [DTOs request](../src/main/java/com/lionsun/dto/request/); [VentaController.java](../src/main/java/com/lionsun/controller/VentaController.java), `registrarVenta()`, línea 33, y `actualizarVenta()` |
| A7 | No hay control explícito de concurrencia. Edición, confirmación, cancelación y futuras comprobaciones de disponibilidad necesitan protección frente a operaciones simultáneas. | [BaseEntity.java](../src/main/java/com/lionsun/entity/BaseEntity.java), `Venta`, `Pago` y repositories; métodos de modificación de los servicios |
| A8 | Se puede reducir el monto de un pago sin contrastarlo con lo aplicado. | `PagoServiceImpl.actualizarPago()`, línea 95; `PagoMapper.updateEntity()` |
| A9 | Hay una contraseña literal en configuración, una cuenta de conexión administrativa y cifrado de conexión deshabilitado. Deben revisarse credenciales, privilegios y transporte antes del uso operativo. No se comprobó si la credencial sigue vigente y su valor se omite. | [application.properties](../src/main/resources/application.properties), configuración datasource |

Sobre concurrencia: tener `@Transactional` no demuestra que dos operaciones simultáneas preserven las reglas financieras. No se reprodujeron carreras ni se inspeccionaron bloqueos o triggers de la base.

### Media

| ID | Hallazgo | Archivo, clase y método |
|---|---|---|
| M1 | Todas las excepciones de negocio se devuelven como HTTP 500, igual que los fallos inesperados. El cliente no puede distinguir validación, inexistencia y conflicto. | [GlobalExceptionHandler.java](../src/main/java/com/lionsun/exception/GlobalExceptionHandler.java), `handleBusinessException()`, línea 21, y `handleGeneralException()` |
| M2 | La política de precio cambia entre creación y edición. Las búsquedas de precio no filtran `activo`. Un precio desactivado sigue utilizándose y bloquea una nueva asignación de la misma pareja. | `VentaServiceImpl.registrarVenta()` y `actualizarVenta()`; [PrecioClienteRepository.java](../src/main/java/com/lionsun/repository/PrecioClienteRepository.java); `PrecioClienteServiceImpl.asignarPrecioCliente()` y `eliminarPrecioCliente()` |
| M3 | La fecha límite de edición se guarda pero nunca se aplica. | [VentaServiceImpl.java](../src/main/java/com/lionsun/service/impl/VentaServiceImpl.java), `registrarVenta()` y `actualizarVenta()` |
| M4 | El usuario de la venta lo decide el request; no se obtiene de una identidad autenticada. Las fechas técnicas no registran quién hizo cada cambio ni por qué. | `VentaCreateRequest`, `VentaServiceImpl.registrarVenta()`, `BaseEntity` |
| M5 | Cliente valida documento duplicado solo al crear, sin unicidad JPA; al actualizar no lo valida. | [ClienteServiceImpl.java](../src/main/java/com/lionsun/service/impl/ClienteServiceImpl.java), `validarDocumentoDuplicado()` y `actualizarCliente()`; `Cliente.documento` |
| M6 | Actualizaciones de cliente y pago sobrescriben campos con valores nulos si se omiten. Falta definir reemplazo completo frente a edición parcial. La fecha nula de creación de pago también anula su valor por defecto. | `ClienteServiceImpl.actualizarCliente()`; `PagoMapper.updateEntity()` y `toEntity()` |
| M7 | No hay política explícita de escala, redondeo y límites monetarios. `Venta.total/totalPagado` difieren de los demás mapeos. | [Venta.java](../src/main/java/com/lionsun/entity/Venta.java), DTOs monetarios y métodos de cálculo |
| M8 | No se comprueba el estado activo de cliente, usuario, producto o precio en los flujos principales. | `VentaServiceImpl`, `PagoServiceImpl`, [PrecioClienteServiceImpl.java](../src/main/java/com/lionsun/service/impl/PrecioClienteServiceImpl.java) |
| M9 | Listados sin paginación; mapear ventas carga detalles y puede generar muchas consultas. Es un riesgo de rendimiento, no una medición comprobada. | `VentaServiceImpl.listarVentas()` y `VentaMapper.toResponse()` |
| M10 | El rango de pagos termina a las `23:59:59`, por lo que puede excluir fracciones del último segundo. El rango de ventas no valida orden de fechas. | `PagoServiceImpl.listarPagosPorFecha()`; `VentaServiceImpl.listarVentasPorFecha()` |

### Baja

- `TipoAjuste.CORRECION` tiene una inconsistencia de nombre frente a la documentación.
- `docs/README.md` está vacío; la documentación describe capacidades que el código todavía no garantiza.
- `ProductoCreateRequest`, `ProductoUpdateRequest` y `ProductoMapper` permiten representar creación/actualización, pero `ProductoService` y `ProductoServiceImpl` no ofrecen esas operaciones.
- `DetalleVentaUpdateRequest.productoId` no se utiliza en `DetalleVentaServiceImpl.actualizarCantidad()` ni en `DetalleVentaMapper.updateEntityFromRequest()`.
- `PrecioClienteResponse`, `AplicacionPagoResponse` y `AjusteResponse` omiten `activo`, dificultando distinguir registros desactivados.
- `VentaController.registrarVenta()` responde HTTP 200; sería más claro un contrato de creación consistente con el 201 de `PrecioClienteController.asignarPrecio()`.
- Los paquetes `services` y `service.impl` usan una nomenclatura desigual.

## E. Funcionalidades completas, incompletas y no verificadas

### Endpoints encontrados

Todos los siguientes tienen implementación en controller y servicio, pero ninguno quedó verificado por ejecución durante esta auditoría.

| Método | Ruta | Método del controller | Observación |
|---|---|---|---|
| POST | `/api/ventas` | `VentaController.registrarVenta()` | Registra cabecera y detalles; requiere validaciones |
| GET | `/api/ventas/{id}` | `obtenerVentaPorId()` | Consulta individual |
| GET | `/api/ventas` | `listarVentas()` | Lista sin paginación |
| GET | `/api/ventas/cliente/{clienteId}` | `listarVentasPorCliente()` | Consulta por cliente |
| GET | `/api/ventas/estado/{estado}` | `listarVentasPorEstadoVenta()` | Filtra estado comercial |
| GET | `/api/ventas/estado-pago/{estadoPago}` | `listarVentasPorEstadoPago()` | Depende de un estado financiero no sincronizado |
| GET | `/api/ventas/fecha?inicio=...&fin=...` | `listarVentasPorFecha()` | Consulta por rango |
| PUT | `/api/ventas/{id}` | `actualizarVenta()` | Edita borrador; admite cambios de estados |
| GET | `/api/ventas/guia/{numeroGuia}` | `obtenerVentaPorNumeroGuia()` | Consulta por guía |
| PATCH | `/api/ventas/{id}/confirmar` | `confirmarVenta()` | Confirma borrador |
| PATCH | `/api/ventas/{id}/cancelar` | `cancelarVenta()` | Cancela borrador |
| POST | `/api/precios-cliente` | `PrecioClienteController.asignarPrecio()` | Asigna precio; `@Valid` sin restricciones en DTO |

Referencias: [VentaController.java](../src/main/java/com/lionsun/controller/VentaController.java) y [PrecioClienteController.java](../src/main/java/com/lionsun/controller/PrecioClienteController.java).

Faltan endpoints para:

- Clientes, usuarios y productos.
- Registro y consulta de pagos.
- Aplicación y reversión de pagos.
- Registro y consulta de ajustes.
- Consulta y actualización independiente de detalles.
- Consulta, actualización y desactivación de precios personalizados.
- Estado de cuenta, saldo por venta, deuda por cliente y dinero no aplicado.
- Autenticación de usuarios de negocio.

Esto no significa que deban exponerse todos los métodos existentes: primero deben definirse las operaciones autorizadas del MVP.

### Clasificación funcional

| Funcionalidad | Estado |
|---|---|
| Arquitectura por capas y DTOs | Implementada |
| Registro transaccional de venta y detalle | Implementado con brechas |
| Conservación del precio en el detalle | Implementada |
| Consulta de ventas | Implementada |
| Confirmar/cancelar borradores | Implementado con controles incompletos |
| Mantenimiento de clientes y usuarios | Implementado en servicios; falta API |
| Mantenimiento de productos | Incompleto |
| Precios personalizados | Parcialmente expuesto; política inconsistente |
| Registro de pagos | Incompleto por usuario obligatorio y validaciones |
| Pagos parciales y distribución | Representación implementada; reglas incompletas |
| Ajustes financieros | Registro implementado; efecto financiero pendiente |
| Saldos y cuentas por cobrar | No se encontró implementación integrada |
| Seguridad de negocio | No implementada |
| Auditoría de movimientos y reversiones | Insuficiente |

“Implementado” describe presencia de código, no una certificación de funcionamiento ni cobertura de pruebas.

### Pruebas y evidencia

Solo se encontró [LionsunSystemV1ApplicationTests.java](../src/test/java/com/lionsun/LionsunSystemV1ApplicationTests.java), con:

```java
@SpringBootTest
class LionsunSystemV1ApplicationTests {
    @Test
    void contextLoads() {}
}
```

Esta prueba declara una carga de contexto; no verifica cálculos ni reglas de negocio. No se ejecutó porque carga la configuración de la aplicación y no hay configuración de pruebas aislada visible.

No se encontraron pruebas automatizadas de servicios, repositories, controllers, seguridad, concurrencia o conciliación financiera, ni colecciones Postman en los archivos revisados.

Las pruebas manuales mencionadas por el propietario son un antecedente útil, pero sin casos, resultados y entorno documentados no se pueden tratar como evidencia reproducible de los comportamientos actuales. Tampoco se confirmó compilación, arranque ni compatibilidad contra el esquema existente.

## F. Plan priorizado para terminar un MVP de cuentas por cobrar

| Prioridad | Trabajo propuesto | Criterio de aceptación |
|---|---|---|
| P0 | Confirmar motor de base y reglas financieras | Decisiones explícitas sobre SQL Server/MySQL, deuda, ajustes y anticipos |
| P0 | Preparar un entorno de pruebas aislado | Ninguna prueba puede conectarse a datos reales |
| P0 | Proteger autenticación y autorización | Solo usuarios autorizados consultan o modifican; actor obtenido de sesión |
| P1 | Centralizar saldo y estado de pago | Todo saldo y estado coincide con movimientos vigentes |
| P1 | Completar registro de pagos | Usuario, fecha, monto, referencia y duplicidad controlados |
| P1 | Completar aplicación de pagos | No sobreaplica, no cruza clientes y respeta estados de venta |
| P1 | Definir distribución transaccional y concurrencia | Una distribución completa se acepta o revierte; operaciones simultáneas preservan límites |
| P1 | Unificar edición de ventas y detalles | Totales coherentes; reglas de precio y edición consistentes |
| P1 | Definir ajustes y reversiones trazables | Efecto de cargo/abono explícito; originales conservados |
| P2 | Exponer API mínima operativa | Clientes, catálogo, precios, ventas, pagos, aplicaciones y estado de cuenta |
| P2 | Homogeneizar validación y errores | Respuestas claras para entradas inválidas, inexistencia y conflicto |
| P2 | Verificar el flujo completo en entorno aislado | Pruebas financieras, API, persistencia y concurrencia aprobadas |
| P3 | Mejorar operación | Paginación, índices justificados, documentación y reportes |

Casos imprescindibles antes de declarar listo el MVP:

1. Venta de 100, pago de 40: saldo 60 y estado parcial.
2. Segundo pago de 60: saldo cero y estado pagado.
3. Pago distribuido entre varias ventas sin exceder su monto.
4. Rechazo de aplicación entre clientes distintos.
5. Reintento de una operación sin duplicar dinero.
6. Reversión de aplicación que restaure disponibilidad y saldo.
7. Ajustes antes y después del pago total.
8. Dos aplicaciones simultáneas sobre el mismo pago.
9. Edición y confirmación simultáneas.
10. Error en una distribución sin persistencia parcial.
11. Conciliación entre detalle, total, aplicaciones y estado de cuenta.

Este plan es una propuesta; no se ejecutó ninguna de sus acciones durante la auditoría.

## G. Preguntas de negocio antes de programar

1. **¿La base definitiva será SQL Server o MySQL?** El repositorio actual apunta a SQL Server.
2. **¿Cuándo nace la deuda:** al guardar borrador, confirmar o entregar la mercadería?
3. **¿La guía identifica toda la venta?** ¿Puede haber varias guías por venta o numeración por serie?
4. **¿En qué unidad se vende:** pares, docenas, paquetes o cajas? ¿Se permiten cantidades fraccionarias?
5. **¿Es obligatorio configurar precio por cliente/producto**, o debe existir precio base de respaldo?
6. **¿Qué significa el plazo de 24 horas?** ¿Aplica solo a borradores y puede ampliarlo un administrador?
7. **¿Se aceptan anticipos y pagos sin venta asignada?**
8. **¿La distribución de pagos será manual, automática por antigüedad o ambas?**
9. **¿Se permite sobrepago de una venta**, o el excedente queda como crédito del cliente?
10. **¿Cómo se anula una venta confirmada o ya pagada?** ¿Requiere autorización y documento compensatorio?
11. **¿Qué efecto tiene cada ajuste?** Una corrección puede aumentar o disminuir deuda; esto debe ser explícito.
12. **¿Una devolución controla cantidades/productos**, o el MVP solo registra su valor económico?
13. **¿Los descuentos se aplican a una venta o a la cuenta del cliente?**
14. **¿Cómo se devuelve dinero y cómo se anula un pago registrado por error?**
15. **¿Qué permisos tienen ADMIN y VENDEDOR** para cobrar, corregir precios, ajustar y cancelar?
16. **¿Habrá una sola moneda?** ¿Los precios incluyen impuestos y cuál es la regla de redondeo?
17. **¿Existen vencimientos y plazos de crédito?** Hoy no hay fecha de vencimiento modelada.
18. **¿Hay deuda histórica que deba cargarse como saldo inicial?**
19. **¿Qué identifica un pago duplicado?** ¿La referencia bancaria es única globalmente o por entidad/cuenta/fecha?
20. **¿Qué necesita mostrar el primer estado de cuenta:** movimientos, deuda exigible, anticipos, crédito disponible y vencimientos?

La base de código puede continuar evolucionando, pero la prioridad es cerrar las reglas e invariantes financieras antes de ampliar los endpoints de cobranza.
