# Diagnóstico técnico y plan del MVP — LionsunSystemV1

Fecha: 10 de noviembre de 2026.

## Alcance, evidencia y restricciones

Este documento recoge el diagnóstico del código existente y su contraste con las reglas funcionales confirmadas para el MVP de cuentas por cobrar. Las propuestas están pendientes de aprobación para su implementación.

La inspección fue estática: entidades, DTOs, mappers, repositories, interfaces de servicios, implementaciones, controllers, excepciones, enums, configuración, prueba automatizada y estructura del repositorio. No se ejecutaron la aplicación, pruebas, compilaciones, migraciones ni operaciones contra la base de datos. No se instalaron dependencias ni se cambiaron configuraciones. La creación de este documento es la única modificación autorizada en esta entrega.

No se inspeccionó el esquema real de SQL Server ni sus datos. Las anotaciones JPA describen el modelo esperado, pero no prueban la presencia de índices, constraints, triggers o procedimientos en la base. Los defectos descritos se derivan de caminos de código, no de reproducciones sobre datos reales.

Se observaron modificaciones locales de formato en `VentaController.java` y `Pago.java`; se dejaron intactas. No se incluyen contraseñas, tokens ni valores secretos.

### Reglas confirmadas que gobiernan el diseño

- Conservar el monolito Spring Boot y SQL Server.
- Registrar guías después de entregar mercadería, con cliente, identificador físico, fecha real de entrega, importe, vendedor y observaciones opcionales.
- No exigir detalles de productos. La deuda nace en la fecha real de entrega.
- Evitar duplicados físicos considerando serie o talonario cuando corresponda.
- Conservar historial y motivo de correcciones. Las anulaciones requieren solicitud del vendedor y aprobación administrativa.
- Admitir efectivo, Yape, Plin y transferencia BCP; una cobranza puede agrupar varios pagos.
- Un pago puede aplicarse a varias guías del mismo cliente. FIFO predeterminado y selección manual permitida.
- Admitir parciales y conservar excedentes como crédito. Reutilizar crédito no crea otro pago.
- Las reversiones requieren solicitud y aprobación; preservar pagos originales y permitir revertir un pago individual de una cobranza mixta.
- El vendedor puede corregir observaciones, fechas e importes de guías sin pagos, con historial y motivo cuando corresponda. Cambios de cliente, número o importe con pagos requieren administrador.
- Reducir una guía con pagos libera el excedente como crédito, sin perder historia financiera.
- Todos los vendedores consultan las deudas de todos los clientes.
- Mostrar estados de cuenta, último pago, fechas reales, importes, días desde el último pago, deuda, crédito, antigüedad e historial. Reportar cobranza por fecha, vendedor y método.
- Importar guías físicas con saldo pendiente mediante SQL Server, conservando identificador, fecha original y saldo conocido. No inventar pagos históricos ni importes originales desconocidos; no contarlas como ventas nuevas.
- Excluir inventario, producción, pedidos previos a entrega, facturación electrónica, arqueo, entrega física de efectivo, verificación bancaria formal, promesas de pago y devoluciones completas de mercadería.

Estas reglas sustituyen las suposiciones anteriores sobre obligatoriedad de productos, nacimiento de deuda por confirmación y motor MySQL.

## 1. Estado actual del backend

### Evaluación general

El monolito puede adaptarse al MVP sin reconstruirlo. La base reutilizable es `Cliente → Venta → AplicacionPago → Pago`. El cambio central consiste en convertir el registro de venta en registro de guía entregada y completar las invariantes financieras.

Actualmente es un backend parcialmente implementado. No debe considerarse una fuente confiable de saldos hasta cerrar seguridad, aplicaciones, concurrencia, idempotencia, correcciones y reversiones. La presencia de una clase no certifica su comportamiento.

### Arquitectura y herramientas

```text
Controller → Service/Impl → Repository → SQL Server
                 ↕
              Mapper
                 ↕
                DTO
```

| Componente | Estado observado |
|---|---|
| Arquitectura | Monolito organizado por capas técnicas bajo `com.lionsun` |
| Java declarado | 17 |
| Java observado en terminal | 17.0.12 |
| Spring Boot declarado | 4.0.6 |
| Construcción | Maven |
| Maven configurado en wrapper | 3.9.15 |
| Persistencia | Spring Data JPA/Jakarta Persistence |
| Base de datos configurada | SQL Server |
| Seguridad | Spring Security; BCrypt disponible |
| Web | Spring Web MVC |
| Validación | Dependencia presente; restricciones de entrada insuficientes |
| Utilidades | Lombok; DevTools |
| Esquema | `ddl-auto=validate`; sin migraciones versionadas encontradas |
| Pruebas | Una clase con un `contextLoads()` y `@SpringBootTest` |

Referencias: [pom.xml](pom.xml), [wrapper Maven](.mvn/wrapper/maven-wrapper.properties), [configuración](src/main/resources/application.properties).

No se comprobó el árbol efectivo de dependencias ni las versiones resueltas de Hibernate, Spring Data o driver JDBC. No se propone actualizar versiones durante esta adaptación.

### Inventario

Existen nueve entidades de negocio, una clase base, nueve repositories, nueve mappers, nueve interfaces de servicio, nueve implementaciones y 27 DTOs: creación, actualización y respuesta por entidad. Hay ocho enums, dos controllers y siete clases de excepciones/handler.

| Entidad | Relaciones principales y restricciones declaradas |
|---|---|
| `Cliente` | 1:N con ventas, pagos, precios y ajustes; nombre y activo obligatorios; documento sin unicidad JPA |
| `Usuario` | 1:N con ventas; referenciado por pagos; username único; hash, rol y activo obligatorios |
| `Venta` | N:1 cliente y usuario; 1:N detalles y aplicaciones; número de guía único; estados, total y fecha obligatorios |
| `Pago` | N:1 cliente y usuario; 1:N aplicaciones; monto, método, fecha y usuario obligatorios; código único opcional |
| `AplicacionPago` | N:1 pago y venta; monto aplicado y activo obligatorios |
| `Ajuste` | N:1 cliente y venta opcional; monto, tipo y activo obligatorios |
| `Producto` | 1:N detalles y precios personalizados; código único; clasificación y precio obligatorios |
| `DetalleVenta` | N:1 venta y producto; cantidad, precio unitario y subtotal obligatorios |
| `PrecioCliente` | N:1 cliente y producto; pareja cliente/producto única; precio obligatorio |
| `BaseEntity` | ID `Integer` con `IDENTITY`; fechas técnicas mediante `@PrePersist` y `@PreUpdate` |

Los importes usan `BigDecimal`. La mayoría declara precisión y escala `12,2`; `Venta.total` y `totalPagado` no las declaran. No se encontraron `@Version`, bloqueos explícitos, cascadas u `orphanRemoval`. Las relaciones N:1 son `LAZY`. El indicador `activo` no tiene un filtro global.

Referencias: [entidades](src/main/java/com/lionsun/entity/), [DTOs](src/main/java/com/lionsun/dto/), [mappers](src/main/java/com/lionsun/mapper/), [repositories](src/main/java/com/lionsun/repository/), [interfaces](src/main/java/com/lionsun/services/), [implementaciones](src/main/java/com/lionsun/service/impl/).

### Verificaciones y límites

- `java -version` confirmó Java 17.0.12 en esta terminal; no demuestra el JDK configurado por IntelliJ para el proyecto.
- `git diff --check` no informó problemas de espacios; no valida compilación ni negocio.
- No se compiló: Maven generaría archivos y podría descargar dependencias, fuera del alcance de inspección sin modificaciones.
- No se ejecutó `contextLoads()`: no hay configuración de pruebas aislada visible que garantice que no acceda a la base real.
- No se certificaron arranque, compatibilidad del esquema ni saldos existentes.

## 2. Funcionalidades implementadas, incompletas y faltantes

### Matriz de cobertura

| Capacidad | Clasificación | Evidencia y límite |
|---|---|---|
| Consultar clientes | Implementada en servicios | No hay controller de clientes |
| Registrar/actualizar clientes | Parcial | Faltan validaciones consistentes y API |
| Registrar usuarios con BCrypt | Implementada en servicio | Sin autenticación integrada con estos usuarios |
| Consultar productos | Implementada en servicio | Mantenimiento incompleto |
| Asignar precio personalizado | Parcial | Servicio y POST existentes; filtros de activos incompletos |
| Registrar venta con productos | Implementada con brechas | Exige detalles y precio personalizado |
| Registrar guía por importe sin productos | Inexistente | Request y servicio no lo permiten |
| Fecha real de entrega y observaciones | Inexistente como contrato de guía | La fecha se toma del servidor |
| Identidad física por serie/talonario | Inexistente | Solo número de guía único |
| Registrar pago | Parcial y defectuoso | No asigna usuario obligatorio |
| Aplicar pago a una guía | Parcial | Solo valida existencia y monto positivo |
| FIFO | Inexistente | Sin consulta ordenada ni algoritmo |
| Cobranza con varios métodos | Inexistente | No hay agrupador de pagos |
| Crédito disponible reutilizable | No implementado como operación confiable | Puede derivarse de remanentes de pagos |
| Solicitudes y aprobaciones | Inexistentes | Cancelación directa |
| Historial de correcciones | Inexistente | Solo fechas técnicas |
| Estados de cuenta y reportes requeridos | Inexistentes | Hay consultas básicas y sumas aisladas |
| Migración histórica | Inexistente | Sin scripts, lote ni distinción de origen |
| Autorización real por roles | Inexistente | Todas las solicitudes permitidas |

“Implementada” significa presencia de código revisado, no comportamiento probado.

### Servicios existentes

| Implementación | Operaciones presentes |
|---|---|
| `ClienteServiceImpl` | Registro, actualización, consultas por ID/documento/nombre, listados, activar/desactivar |
| `UsuarioServiceImpl` | Registro con hash, actualización, consultas, listados, activar/desactivar |
| `ProductoServiceImpl` | Consultas por ID/código/nombre/tipo/categoría y listados |
| `PrecioClienteServiceImpl` | Asignar, actualizar, consultar y desactivar |
| `VentaServiceImpl` | Registrar, editar, consultar, cambiar estados, confirmar, cancelar y anular borradores |
| `DetalleVentaServiceImpl` | Consultar y actualizar cantidad |
| `PagoServiceImpl` | Registrar, actualizar, consultar y sumar recibido por cliente |
| `AplicacionPagoServiceImpl` | Aplicar individualmente, consultar, sumar y desactivar |
| `AjusteServiceImpl` | Registrar, consultar, sumar por cliente y desactivar |

### Endpoints existentes

| Método | Ruta | Método del controller |
|---|---|---|
| POST | `/api/ventas` | `VentaController.registrarVenta()` |
| GET | `/api/ventas/{id}` | `obtenerVentaPorId()` |
| GET | `/api/ventas` | `listarVentas()` |
| GET | `/api/ventas/cliente/{clienteId}` | `listarVentasPorCliente()` |
| GET | `/api/ventas/estado/{estado}` | `listarVentasPorEstadoVenta()` |
| GET | `/api/ventas/estado-pago/{estadoPago}` | `listarVentasPorEstadoPago()` |
| GET | `/api/ventas/fecha?inicio=...&fin=...` | `listarVentasPorFecha()` |
| PUT | `/api/ventas/{id}` | `actualizarVenta()` |
| GET | `/api/ventas/guia/{numeroGuia}` | `obtenerVentaPorNumeroGuia()` |
| PATCH | `/api/ventas/{id}/confirmar` | `confirmarVenta()` |
| PATCH | `/api/ventas/{id}/cancelar` | `cancelarVenta()` |
| POST | `/api/precios-cliente` | `PrecioClienteController.asignarPrecio()` |

Referencias: [VentaController](src/main/java/com/lionsun/controller/VentaController.java) y [PrecioClienteController](src/main/java/com/lionsun/controller/PrecioClienteController.java). Todos requieren verificación automatizada. No hay controllers de pagos, aplicaciones, cobranza, créditos, aprobaciones o estados de cuenta.

### Flujo actual reconstruido

`VentaServiceImpl.registrarVenta()` busca cliente y usuario enviados por ID, rechaza guía duplicada, exige detalles, crea `BORRADOR/PENDIENTE`, usa fecha actual y plazo de edición de 24 horas, guarda cabecera, obtiene precio personalizado por producto, calcula subtotales y actualiza total. Tiene una transacción de cabecera y detalles.

`actualizarVenta()` solo acepta una venta inicialmente en borrador. Permite guía y cliente nuevos; reemplaza detalles si la lista no es vacía. A diferencia del registro, permite precio base si no hay personalizado. Una lista vacía se ignora. El plazo de 24 horas no se comprueba. El mapper permite modificar estados, incluido el financiero.

`confirmarVenta()` y `cancelarVenta()` cambian directamente el estado de borradores. No hay solicitud ni aprobación. `anularVenta()` también se limita a borradores.

`PagoServiceImpl.registrarPago()` comprueba duplicidad del código, busca cliente y guarda el pago mapeado. No asigna usuario obligatorio. `PagoMapper.toEntity()` copia fecha nula si se omite, anulando el valor por defecto de la entidad.

`AplicacionPagoServiceImpl.aplicarPagoAVenta()` comprueba request no nulo, existencia de pago y venta y monto positivo; luego guarda. Distribuir un pago requiere varias llamadas independientes. No hay una transacción de cobranza completa.

`AjusteServiceImpl.registrarAjuste()` registra cliente, venta opcional, tipo y monto, sin definir un efecto de cargo o abono sobre la deuda. Devoluciones, descuentos, correcciones y bonificaciones son etiquetas, no flujos financieros completos.

### Idempotencia real de Pago.codigoUnico

Referencia: [Pago](src/main/java/com/lionsun/entity/Pago.java), [PagoRepository](src/main/java/com/lionsun/repository/PagoRepository.java), [PagoServiceImpl.registrarPago()](src/main/java/com/lionsun/service/impl/PagoServiceImpl.java).

Implementación observada:

1. Campo con `unique=true`, pero nullable.
2. Consulta `existsByCodigoUnico()`.
3. Si existe, lanza `PagoNotFoundException`.
4. Si no existe, intenta guardar.

Es una comprobación de duplicidad, no idempotencia completa. Falta exigir clave válida, comparar contenido, devolver el resultado original ante el mismo comando, rechazar reutilización con contenido diferente, resolver solicitudes simultáneas y evitar repetir aplicaciones al reintentar una cobranza. La clave debe permanecer reservada aunque se revierta el pago.

La referencia bancaria y la clave de idempotencia necesitan semánticas separadas, especialmente para efectivo. La unicidad declarada no prueba que el índice exista en la base real.

## 3. Problemas y riesgos detectados

| Criticidad | Riesgo | Clase y método/campo |
|---|---|---|
| Crítica | Todos los endpoints admiten acceso sin autenticación | `SecurityConfig.securityFilterChain()`: `anyRequest().permitAll()` |
| Crítica | Permite sobreaplicación y aplicaciones entre clientes distintos | `AplicacionPagoServiceImpl.aplicarPagoAVenta()` |
| Crítica | `totalPagado` no se actualiza; estado financiero editable independientemente | `AplicacionPagoServiceImpl`, `VentaMapper.updateEntity()`, `VentaServiceImpl.actualizarEstadoPago()` |
| Alta | Sin control explícito de concurrencia | Entidades sin `@Version`; repositories sin bloqueos |
| Alta | Pago sin usuario obligatorio | `PagoServiceImpl.registrarPago()` y `PagoMapper.toEntity()` |
| Alta | Aplicaciones desactivadas siguen sumándose | `obtenerTotalAplicadoPorVenta()` y `obtenerTotalAplicadoPorPago()` |
| Alta | Ajustes desactivados siguen sumándose | `AjusteRepository.sumMontoByClienteId()` |
| Alta | Cambiar cantidad no actualiza cabecera ni protege confirmadas | `DetalleVentaServiceImpl.actualizarCantidad()` |
| Alta | Cambios financieros sin autorización específica ni historial | `VentaServiceImpl.actualizarVenta()/cancelarVenta()`; `PagoServiceImpl.actualizarPago()` |
| Alta | Se puede reducir pago por debajo de lo aplicado | `PagoServiceImpl.actualizarPago()` |
| Alta | Ajuste sin venta falla al construir respuesta | `AjusteMapper.toResponse()`: `ajuste.getVenta().getId()` |
| Alta | Cantidades e importes inválidos pueden alcanzar operaciones financieras | DTOs sin constraints; validación incompleta en servicios |
| Media | Errores de negocio y fallos inesperados responden 500 | `GlobalExceptionHandler.handleBusinessException()/handleGeneralException()` |
| Media | Precisión/escala monetaria desigual | `Venta.total` y `totalPagado` |
| Media | Actor confiado al request, no a identidad autenticada | `VentaCreateRequest.usuarioId`; `registrarVenta()` |
| Media | Sin paginación ni proyecciones de reportes; posible exceso de consultas | Listados y `VentaMapper.toResponse()` |
| Media | Fin de rango excluye potencialmente fracciones del último segundo | `PagoServiceImpl.listarPagosPorFecha()` |
| Media | Precio inactivo utilizable; política diferente entre crear y editar | `PrecioClienteRepository`; `VentaServiceImpl` |
| Media | Documento de cliente sin unicidad JPA y sin control al actualizar | `Cliente.documento`; `ClienteServiceImpl.actualizarCliente()` |
| Media | Campos omitidos pueden sobrescribirse con null | `ClienteServiceImpl.actualizarCliente()`; `PagoMapper.updateEntity()` |
| Media | Configuración de credenciales y transporte requiere revisión operativa | `application.properties`; valores secretos omitidos |
| Baja | Nomenclatura/documentación desalineada y DTOs parcialmente utilizados | `TipoAjuste.CORRECION`, documentos y DTOs de actualización |

Referencias de código: [seguridad](src/main/java/com/lionsun/config/SecurityConfig.java), [excepciones](src/main/java/com/lionsun/exception/GlobalExceptionHandler.java), [servicios](src/main/java/com/lionsun/service/impl/), [mappers](src/main/java/com/lionsun/mapper/), [repositories](src/main/java/com/lionsun/repository/).

No se encontró borrado físico de pagos en los servicios revisados. Eso es favorable, pero no constituye una política completa de inmutabilidad y reversión.

No se encontró cálculo integrado de saldo: se suman pagos recibidos, aplicaciones y ajustes por separado. Sumar pagos de un cliente no equivale al total aplicado a sus guías. Los ajustes no distinguen efecto financiero y los indicadores de pago pueden divergir de movimientos.

## 4. Cambios necesarios por capa y componentes a conservar

### Entidades

- Reutilizar `Venta` como guía; conservar nombre técnico e IDs para reducir impacto. Añadir identidad física, fecha real, observaciones, origen y metadatos históricos.
- Completar `Pago` con agrupación de cobranza, actor, estado y referencias de reversión e idempotencia.
- Conservar `AplicacionPago` y añadir liberaciones/reversiones trazables, incluyendo parciales.
- Ampliar `Ajuste` a movimientos explícitos de deuda con dirección, motivo y origen.
- Mantener `Cliente` y `Usuario`; integrar autorización y bloqueo financiero por cliente.
- Añadir versiones donde protejan ediciones; no introducirlas indiscriminadamente en todas las tablas sin necesidad.
- Mantener `Producto`, `PrecioCliente` y `DetalleVenta` como información existente y opcional.

### Servicios

- `VentaServiceImpl`: registro por importe/entrega sin catálogo; correcciones específicas con historial; eliminar edición arbitraria de estados financieros; anulación por aprobación.
- `PagoServiceImpl`: registro completo e idempotente; dejar de sobrescribir libremente datos financieros; preservar pagos originales.
- `AplicacionPagoServiceImpl`: validaciones compartidas, FIFO, selección manual, reutilización, disponibilidad y bloqueos.
- `AjusteServiceImpl`: cargos/abonos claros y movimientos compensatorios; no desactivar silenciosamente historia financiera.
- Nuevo servicio de cobranza: unidad transaccional para todos los pagos y aplicaciones de una cobranza.
- Nuevos servicios de solicitudes/aprobaciones, auditoría, saldos y reportes.
- `DetalleVentaServiceImpl`: cerrar el camino que puede alterar deuda sin las reglas nuevas; no exponerlo como vía alternativa de modificación financiera.

### Repositories

- `VentaRepository`: identidad física compuesta, guías pendientes ordenadas por entrega e ID, proyecciones y consultas paginadas.
- `PagoRepository`: idempotencia, disponibles netos, estado de vigencia, reportes por fecha/método/actor y vínculo con cobranza.
- `AplicacionPagoRepository`: sumas netas considerando compensaciones y consultas de trazabilidad.
- `AjusteRepository`: cargos/abonos válidos, origen histórico y fecha efectiva; reemplazar sumas indiscriminadas.
- `ClienteRepository`: protocolo de bloqueo por cliente para todas las mutaciones financieras.
- Repositories de cobranza, solicitudes, historial y liberaciones, según modelo aprobado.

### DTOs y mappers

- Adaptar `VentaCreateRequest`, `VentaUpdateRequest`, `VentaResponse` y `VentaMapper` al contrato de guía.
- No aceptar `estadoPago` ni actor libre en comandos de negocio.
- Validar montos positivos, escala/límites, fechas, identificadores y elementos de listas.
- Separar corrección documental, corrección financiera, solicitud, aprobación y reversión.
- Ajustar `Pago*`, `AplicacionPago*` y `Ajuste*` para evitar mapeos financieros indiscriminados y nulabilidad inconsistente.
- Añadir respuestas de saldo, historial, crédito y reportes. El catálogo no debe ser requisito de registro de guía.

### Controllers y seguridad

- Adaptar `VentaController` conservando compatibilidad donde sea segura; cambiar o retirar operaciones directas incompatibles con aprobaciones.
- Añadir API de cobranza, aplicaciones/créditos, solicitudes/aprobaciones y estados de cuenta/reportes.
- Exponer mantenimiento mínimo de clientes y gestión controlada de usuarios según necesidades del MVP.
- Integrar autenticación real con `Usuario`; obtener actor del principal autenticado y comprobar permisos también en la capa de servicio.
- Permitir consulta global de deudas a todos los vendedores autenticados; diferenciar esta autorización de permisos de modificación.
- Sustituir `permitAll()` y definir manejo de sesión/credenciales acorde al cliente consumidor.
- `GlobalExceptionHandler`: distinguir validación, inexistencia, conflicto, falta de autenticación/autorización y error inesperado; no revelar secretos.

### Conservar sin cambios por esta adaptación

- Monolito, estructura general y `LionsunSystemV1Application`.
- SQL Server, enfoque JPA y versiones declaradas, sin actualización propuesta.
- IDs y relaciones principales existentes.
- Uso de `BigDecimal` y BCrypt.
- Catálogo y precios fuera del flujo obligatorio de cobranza.
- Datos y detalles existentes.

Conservar no equivale a certificar. Por ejemplo, el defecto de `DetalleVentaServiceImpl.actualizarCantidad()` exige cerrar ese acceso financiero aunque el detalle quede fuera del alcance funcional del MVP.

## 5. Propuesta de modelo de datos y reglas transaccionales

Los nombres nuevos son orientativos; no se crearon clases, tablas o endpoints.

### Venta como guía

Mantener `Venta` evita renombrar ahora todas sus referencias. Añadir o adaptar:

- Número físico y ámbito de serie/talonario acordado; unicidad compuesta y normalización explícita.
- Fecha real de entrega, separada de fecha técnica de registro.
- Observaciones.
- Vendedor responsable y actor registrador cuando puedan diferir.
- Origen: guía nueva o histórica.
- Lote, referencia de origen y fecha de corte para migración.
- Versión para correcciones concurrentes.
- Importe original conocido, nullable cuando se desconoce en histórico.
- Estado comercial separado del estado de deuda derivado.

Conservar detalles, pero sin obligatoriedad y sin que su edición pueda cambiar la deuda por una vía no controlada. No reutilizar el plazo de 24 horas como regla sin confirmación.

La identidad física permanece reservada al anular. Antes de reemplazar la unicidad actual, verificar datos y resolver duplicados o ámbitos desconocidos; no asignar series ficticias para hacer pasar restricciones.

### Cobranza y Pago

```text
Cliente → Cobranza → Pago efectivo
                   → Pago Yape
                   → Pago transferencia BCP

Pago → AplicacionPago → Venta/guía
```

Una `Cobranza` agrupa pagos del mismo cliente. Cada `Pago` conserva monto, método, fecha real, referencia y actor propios, permitiendo reversión individual.

Añadir estado de vigencia/reversión, relación con cobranza, clave de idempotencia y contenido identificable del comando, referencias de operación y aprobación. Precisar BCP mediante banco/destino de transferencia; no implementar verificación bancaria formal.

### Aplicaciones y liberaciones

Conservar la aplicación original. Para una liberación parcial no sobrescribir `montoAplicado`: registrar una compensación vinculada con monto, motivo, actor, fecha, operación y aprobación cuando corresponda. Evitar compensar más que el monto todavía vigente.

### Ajuste como movimiento de deuda

Reutilizar `Ajuste` para:

- Cargo inicial de guía nueva.
- Apertura de saldo histórico.
- Corrección de importe como cargo o abono.
- Compensación por anulación aprobada.

Cada movimiento lleva dirección, motivo, fecha efectiva, fecha técnica, actor y operación autorizada. Las correcciones se compensan; no se borra ni se desactiva historia arbitrariamente.

La deuda se obtiene de estos movimientos. El importe documental original no se vuelve a sumar, evitando duplicación. Los datos existentes requieren conciliación antes de producir movimientos iniciales; no convertir ciegamente totales posiblemente inconsistentes.

### Solicitud e historial

- `SolicitudOperacion`: tipo, objeto, solicitante, motivo, propuesta, estado, aprobador y fechas. La ejecución aprobada es única y atómica.
- `HistorialCambio`: anterior/nuevo, actor, fecha y operación. Debe conservar correcciones documentales y financieras.
- Liberación/reversión de aplicación: registro financiero vinculado al original y a su autorización.

La resolución revalida versiones, permisos y saldos actuales. Si la propuesta quedó obsoleta, no se aplica automáticamente.

### Fórmulas e invariantes

```text
Aplicado neto = aplicaciones − liberaciones válidas
Disponible de pago vigente = monto − aplicado neto
Crédito de cliente = suma de disponibles de pagos vigentes

Deuda reconocida de guía = cargos válidos − abonos válidos
Saldo de guía = deuda reconocida − aplicaciones netas
```

- Saldo de guía y disponible de pago nunca negativos.
- Aplicaciones netas no exceden deuda reconocida ni dinero vigente.
- Pago y guía pertenecen al mismo cliente.
- No aplicar a pago revertido o guía anulada.
- Reutilizar crédito crea aplicaciones al pago original, nunca otro ingreso.
- `totalPagado` y `estadoPago` se derivan. Si se conservan como compatibilidad, son proyecciones controladas, nunca campos editables por request.
- No crear un saldo manual paralelo en `Cliente` que pueda divergir de movimientos.
- No asumir créditos sin origen monetario; requerir definición si se necesitan.

### FIFO y selección manual

Ordenar guías con saldo por fecha real de entrega y desempate estable, propuesto por ID. La selección manual usa las mismas invariantes y bloqueos. Guardar la distribución resultante para que un reintento no ejecute FIFO de nuevo sobre una deuda que cambió.

### Reducción con pagos

Ejemplo: deuda 100, aplicado 100, nuevo importe 80. Registrar corrección de deuda y liberación de 20 para dejar saldo cero y crédito 20.

En una transacción: validar autorización/versión, registrar corrección, liberar aplicaciones por el excedente, guardar historial y resolución, comprobar invariantes. Acordar qué aplicaciones se liberan primero cuando hay varios pagos.

### Reversión individual

Al aprobar reversión de un pago:

- Preservar el original y registrar su reversión.
- Neutralizar sus aplicaciones netas actuales, incluso si el crédito fue reutilizado en otras guías.
- Reabrir deudas correspondientes.
- El monto revertido deja de estar disponible como crédito.
- Conservar los otros pagos de la cobranza.

Liberar una aplicación devuelve disponibilidad; revertir un pago invalida el ingreso. Son operaciones diferentes.

### Atomicidad, idempotencia y concurrencia

Propuesta inicial para el volumen de un MVP: serializar mutaciones financieras del mismo cliente mediante bloqueo transaccional de su fila, adquirido antes de consultar saldos. Todos los caminos de escritura deben obedecer el protocolo, incluidos correcciones, guías nuevas, aplicaciones y aprobaciones.

- Una cobranza con sus pagos y aplicaciones se confirma completa o revierte completa.
- Adquirir bloqueos en orden consistente y revalidar pagos/guías involucrados.
- Usar versiones para detectar edición obsoleta; añadir `@Version` no protege por sí solo sumas de entidades hijas insertadas.
- Usar constraints reales y claves de idempotencia en base, no solo consultas previas.
- Misma clave y mismo contenido: devolver resultado ya confirmado; misma clave y contenido distinto: conflicto.
- Cubrir cobranza, pagos y operaciones de reutilización/aprobación con identidades de operación; conservar la distribución original.
- Resolver colisiones concurrentes sin continuar una transacción inválida; consultar resultado confirmado en un límite transaccional apropiado.
- Definir timeouts y reintentos acotados, sin repetir efectos ya confirmados.
- No confiar en bloqueos en memoria de una sola instancia.
- Cambios de cliente requieren bloquear ambos ámbitos en orden y una política explícita de deshacer/reasignar aplicaciones; no trasladar relaciones dejando clientes distintos.

Referencias técnicas de soporte: [Jakarta Persistence 3.2, bloqueo y concurrencia](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2.html) y [SQL Server, transacciones y bloqueos](https://learn.microsoft.com/en-us/sql/relational-databases/sql-server-transaction-locking-and-row-versioning-guide?view=sql-server-ver15). La estrategia debe verificarse en la versión y configuración reales de SQL Server, no asumir equivalencia con otro motor.

### Migración histórica y esquema versionado

Ejemplo de guía histórica:

```text
Número físico:          conservado
Fecha de entrega:       original
Importe original:       desconocido si no existe evidencia
Saldo a fecha de corte: conocido
Origen:                 histórico
```

Registrar el saldo como apertura histórica, sin pagos inventados y sin llamarlo importe original. La antigüedad parte de entrega original; la apertura tiene fecha de corte distinta. Antes del corte, el sistema no puede reconstruir saldos ni pagos que desconoce.

Preparar scripts SQL Server versionados y un mecanismo de control de versiones del esquema, elegido y configurado solo tras aprobación. Mantener validación JPA y evitar generación automática de esquema en producción.

Proceso propuesto: inventario del esquema real → línea base verificada → expansiones aditivas → backfill con evidencia → conciliación → restricciones definitivas. No marcar una base como compatible sin comparar su esquema.

Importación mediante área de preparación, lote y clave de origen; validar clientes, identidad, fechas y saldos; detectar duplicados y solapamiento con operación existente; conciliar cantidades y sumas por cliente/lote. Reejecución sin duplicación, filas rechazadas identificables y recuperación ensayada sobre copia. No completar vendedor, fecha o importe original con datos ficticios.

No ejecutar DDL ni importación al iniciar la aplicación contra una base real sin el procedimiento de despliegue aprobado. Ensayar respaldo/restauración y cambios compatibles antes del corte; evitar basar recuperación en eliminaciones destructivas de movimientos.

### Reportes

- Estado de cuenta por cliente y guía: cargos, abonos, aplicaciones, liberaciones, saldos e historia.
- Deuda pendiente y crédito disponible separados; no ocultar guías pendientes por una compensación solo visual.
- Último pago real conocido, fecha efectiva, importe y días transcurridos; distinguir última aplicación de crédito.
- Antigüedad desde entrega; no denominarla mora sin regla de vencimiento.
- Cobranza por fecha real, vendedor que cobró y método; permitir separar vendedor de guía.
- Preservar ingreso bruto y reversión para no perder trazabilidad.
- Excluir aperturas históricas de ventas nuevas. Cobros nuevos aplicados a deuda histórica sí son cobranzas nuevas.
- Reutilizar crédito no aumenta ingresos ni se muestra como nuevo pago.
- Último pago histórico desconocido se muestra como desconocido, nunca como ausencia de pagos.
- Usar rangos de fechas con límites precisos y paginación; evitar consultas que dupliquen importes al unir múltiples colecciones.

## 6. Plan de implementación por fases

Todas las fases son propuestas pendientes de aprobación. Los nombres de migraciones y componentes son orientativos.

| Fase | Dependencia | Cambios y archivos afectados | Migraciones previstas | Criterio de salida |
|---|---|---|---|---|
| 0. Contrato y línea base | Aprobación del plan | Resolver decisiones; inventariar esquema/datos; revisar `pom.xml` y pruebas | Diseñar mecanismo versionado y línea base; ninguna aplicada todavía | Contrato acordado; compilación y pruebas seguras en entorno aislado; estado inicial documentado |
| 1. Seguridad y validación | Fase 0 | `SecurityConfig`, integración con `UsuarioRepository`, DTOs, controllers y `GlobalExceptionHandler` | Solo identidad/auditoría necesaria acordada | Roles reales, usuario activo, actor no falsificable y consulta global por vendedores |
| 2. Esquema financiero compatible | Fase 0; coordinar despliegue con fase 1 | `Venta`, `Pago`, `AplicacionPago`, `Ajuste`, repositories y nuevos componentes de cobranza/solicitud/historial/liberación | Línea base verificada, tablas/columnas aditivas, precisión, versiones, FKs y claves | Migraciones ensayadas sobre copia; datos preservados; conciliación antes de constraints |
| 3. Guías por importe | Fases 1 y 2 | `VentaCreateRequest`, `VentaUpdateRequest`, `VentaResponse`, `VentaMapper`, `VentaServiceImpl`, `VentaRepository`, `VentaController` | Identidad física, fecha real, origen, movimientos iniciales y backfill comprobable | Registro sin productos, deuda desde entrega, duplicados impedidos, corrección autorizada con historia |
| 4. Cobranza, pagos y crédito | Fase 3 | `Pago*`, `AplicacionPago*`, servicio/controller de cobranza, cálculo central | Relación cobranza/pagos, idempotencia e índices | Cobranza mixta atómica, FIFO/manual, parciales, excedentes y reutilización segura |
| 5. Aprobaciones y compensaciones | Fase 4 | Solicitudes, historial, ajustes, liberaciones; cerrar cancelación/edición financiera directa | Vínculos de aprobación y compensación; restricciones finales | Aprobación única, estado revalidado, reversión individual y reducción con liberación exacta |
| 6. Estados de cuenta y reportes | Fase 5 | DTOs/proyecciones, repositories, servicios y controllers de consulta | Índices justificados con consultas reales | Deuda/crédito separados, último pago/aplicación, antigüedad y reportes sin duplicación |
| 7. Importación y aceptación | Fases 3 a 6 | Scripts versionados de preparación/validación/importación y documentación operativa | Lotes, apertura histórica y conciliación | Ensayo repetible, sin pagos ficticios ni ventas históricas nuevas; recuperación comprobada |

Los caminos financieros nuevos no deben exponerse en producción hasta que sus dependencias, aprobaciones necesarias y pruebas estén completas. La división en fases permite entregar cambios revisables, no habilitar temporalmente operaciones inseguras.

## 7. Pruebas necesarias

### Evidencia existente

Solo se encontró [LionsunSystemV1ApplicationTests](src/test/java/com/lionsun/LionsunSystemV1ApplicationTests.java), con `@SpringBootTest` y `contextLoads()` vacío. No verifica reglas financieras. No se ejecutó. No se encontraron colecciones Postman ni resultados reproducibles de las pruebas manuales mencionadas.

### Estrategia

Pruebas unitarias para decisiones y cálculos, integración JPA/API contra SQL Server aislado, migraciones sobre copia controlada y concurrencia con transacciones independientes. La configuración de pruebas debe impedir conexión accidental a datos reales. Un motor alternativo en memoria no certifica bloqueos, precisión o constraints de SQL Server.

### Casos de aceptación

| Área | Casos mínimos |
|---|---|
| Guías | Registrar sin productos; entrega real distinta de registro; observaciones; duplicidad por ámbito físico; normalización y ceros iniciales; guía histórica diferenciada |
| Importes | Positivos, cero según decisión, negativos rechazados, precisión/escala/límites, suma exacta con `BigDecimal` |
| Parciales | Guía 100, pago 40: saldo 60; segundo pago 60: saldo cero; estado derivado coherente |
| Cobranza mixta | Varios métodos en una transacción; fallo en un pago/aplicación revierte toda la cobranza; importes reportados por método correctos |
| FIFO | Orden por entrega, desempate estable, solo pendientes válidas; selección manual usa las mismas restricciones |
| Aplicaciones | Rechazar sobrepago y cruce de clientes; no aplicar a anuladas o pagos revertidos; suma neta consistente |
| Crédito | Excedente disponible; reutilización a otra guía sin nuevo pago; no incremento del reporte de cobranza; consumo parcial y total |
| Idempotencia | Reintento idéntico devuelve original; clave con contenido distinto da conflicto; solicitudes simultáneas crean una sola operación; reintento no recalcula FIFO ni duplica aplicaciones |
| Correcciones | Campos permitidos por rol; motivo/historial; importe con pagos requiere administrador; corrección obsoleta rechazada |
| Reducción | Guía 100 pagada 100 pasa a 80: saldo cero y crédito 20; varios pagos; liberación parcial exacta; sin modificar originales |
| Anulación | Solicitud y aprobación; rechazo sin efecto financiero; aprobación única; tratamiento acordado de aplicaciones/crédito |
| Reversión | Pago individual de cobranza mixta; hermanos intactos; deuda reabierta; dinero revertido no disponible; rastreo de crédito ya reutilizado |
| Seguridad | Sin autenticar, rol insuficiente, usuario inactivo, actor falsificado; todos los vendedores consultan deudas de todos los clientes; restricciones de modificación |
| Concurrencia | Dos consumos del mismo pago; dos pagos a la misma guía; aplicación contra reducción/anulación/reversión; confirmaciones de aprobación simultáneas; reintentos por conflicto |
| Auditoría | Antes/después, actor, motivo, fecha efectiva/técnica y operación; sin borrado de historia; fallo al guardar auditoría impide confirmar operación |
| Reportes | Deuda y crédito, último pago vs aplicación, días/antigüedad, fecha/vendedor/método, reversión visible, joins sin duplicación, paginación y límites de fecha |
| Migración | Esquema previo válido/incompatible; importación repetida; duplicados y solapamientos; faltantes rechazados; saldo conocido sin original; no ventas nuevas ni pagos inventados |
| Conciliación | Por cliente/lote/guía: movimientos de deuda, aplicaciones netas, disponibles y reportes coinciden |

Las pruebas de concurrencia deben coordinar el solapamiento de transacciones y verificar resultados finales e invariantes; no basta repetir llamadas secuenciales. Los fallos intermedios deben demostrar rollback completo y ausencia de movimientos huérfanos.

## 8. Preguntas y decisiones pendientes

1. **Identidad física:** ¿serie, talonario, ambos o número global? ¿Qué normalización y preservación de ceros iniciales corresponde?
2. **Correcciones del vendedor:** ¿puede modificar todas las guías sin pagos o solo las suyas? ¿“Sin pagos” significa nunca tuvo pagos o no tiene aplicaciones vigentes?
3. **Cambio de cliente con pagos:** ¿deshacer aplicaciones antes de cambiar, o un procedimiento administrativo de reasignación? No conservar relaciones entre clientes diferentes.
4. **Reducción con varios pagos:** ¿liberar primero las aplicaciones más recientes? ¿Qué criterio de desempate?
5. **Selección manual:** ¿elegir guías e importes o solo guías y distribución automática dentro de ellas?
6. **Crédito previo:** ¿se consume automáticamente al registrar cobranza o solo mediante acción explícita? ¿De qué pagos originales primero?
7. **Aprobaciones:** ¿se permite autoaprobación administrativa? ¿El administrador puede actuar directamente o siempre requiere solicitud?
8. **Fechas:** ¿solo día o también hora real? ¿Límites de retroactividad y fechas futuras? ¿Usar explícitamente zona de negocio `America/Lima`?
9. **Último pago por guía:** ¿fecha del ingreso original o fecha de aplicación? Propuesta: mostrar ambas y diferenciarlas.
10. **Vendedor en reportes:** ¿quien cobró o responsable de guía? Propuesta: dimensiones separadas.
11. **Reversiones en reportes:** ¿impactar fecha de reversión o recalcular período original? Conservar ingreso bruto y reversión en cualquier caso.
12. **Importación:** fecha de corte, fuente del saldo, responsables, vendedores desconocidos, documentos incompletos y guías ya cargadas.
13. **Antigüedad:** sin vencimiento confirmado, calcular desde entrega y no etiquetar como mora. ¿Qué tramos necesita el reporte?
14. **Moneda e importes:** ¿solo soles y dos decimales? ¿Se admite importe de guía cero? ¿Qué límite monetario real se necesita?
15. **Créditos no monetarios:** si se requieren en el MVP, definir origen y autorización; no asumirlos a partir de etiquetas de ajustes existentes.

No requieren nueva confirmación SQL Server, FIFO predeterminado, pagos parciales, crédito reutilizable sin nuevo pago ni ausencia de detalle obligatorio: ya están establecidos.

La implementación debe comenzar solo después de aprobar el plan y resolver las decisiones que bloqueen cada fase. Este documento no autoriza cambios de código, esquema ni datos.
