# LionsunSystemV1 — Arquitectura definitiva y plan de consolidación

Fecha: 11 de noviembre de 2026.

Estado: decisiones arquitectónicas aprobadas; consolidación pendiente de autorización expresa por incremento. Esta entrega crea exclusivamente este documento. No autoriza refactorización, eliminación de fuentes, pruebas, migraciones, contenedores, conexiones persistentes, commit, push ni inicio de F3.

## 1. Alcance, precedencia y resultado esperado

La arquitectura aprobada es un monolito modular Spring Boot con capas dentro de cada módulo. Los servicios de negocio usan interfaz Service e implementación ServiceImpl. Las clases de negocio tienen nombres en español. Se mantiene una sola implementación por funcionalidad y se eliminan f1/f2 al trasladar sus responsabilidades.

Se conserva el comportamiento funcional vigente de F1/F2, sin recuperar reglas antiguas incompatibles. El catálogo queda fuera de V1: retirar Producto, PrecioCliente y DetalleVenta y todas sus piezas exclusivas. No introducir inventario ni un módulo de catálogo.

Las decisiones de esta aprobación sustituyen las propuestas anteriores de conservar temporalmente el catálogo. Los requisitos funcionales de REQUISITOS_LIONSUN_MVP.md, el modelo objetivo de DISENO_BD_LIONSUN_V1.md y PLAN_IMPLEMENTACION_LIONSUN.md siguen siendo referencia para fases futuras; este documento no implementa esas fases. RESULTADO_F0_LIONSUN.md, RESULTADO_F1_LIONSUN.md y RESULTADO_F2_LIONSUN.md son evidencia histórica, no garantía de ejecución en esta PC.

El cierre de la consolidación debe dejar identidad y clientes operativos con sus garantías actuales; soporte de operaciones/auditoría ubicado claramente; fuentes financieras conservadas solo donde aporten una base útil, inactivas y sin dependencias de catálogo; ninguna implementación ficticia para satisfacer compilación.

La retirada del código Java no implica eliminar tablas ni datos. No se modifica V1__crear_usuario.sql ni V2__clientes_operaciones_historial.sql, ni se añade una migración como parte de esta consolidación. Java 21 y las dependencias actuales se conservan.

## 2. Estructura definitiva

```text
com.lionsun
├── LionsunSystemV1Application
├── identidad
│   ├── controller
│   │   ├── UsuarioController
│   │   └── ManejadorErroresIdentidad
│   ├── dto
│   │   ├── CrearVendedorRequest
│   │   └── UsuarioResponse
│   ├── entity
│   │   ├── Usuario
│   │   └── RolUsuario
│   ├── repository
│   │   └── UsuarioRepository
│   ├── service
│   │   ├── UsuarioService
│   │   ├── PrimerAdministradorService
│   │   └── impl
│   │       ├── UsuarioServiceImpl
│   │       └── PrimerAdministradorServiceImpl
│   ├── mapper
│   │   └── UsuarioMapper
│   └── bootstrap
│       ├── BootstrapActivation
│       └── BootstrapRunner
├── clientes
│   ├── controller
│   │   ├── ClienteController
│   │   └── ManejadorErroresCliente
│   ├── dto
│   │   ├── CrearClienteRequest
│   │   ├── EditarClienteRequest
│   │   ├── CambiarEstadoClienteRequest
│   │   ├── ClienteResponse
│   │   └── ReciboClienteResponse
│   ├── entity
│   │   └── Cliente
│   ├── repository
│   │   └── ClienteRepository
│   ├── service
│   │   ├── ClienteService
│   │   └── impl
│   │       └── ClienteServiceImpl
│   └── mapper
│       └── ClienteMapper
├── guias
│   ├── entity
│   │   ├── Venta
│   │   ├── Ajuste
│   │   ├── EstadoVenta             [temporal, inactivo]
│   │   ├── EstadoPago              [temporal, inactivo]
│   │   └── TipoAjuste              [inactivo, adaptación futura]
│   ├── dto                        [solo contratos retenidos]
│   ├── repository
│   ├── service
│   │   └── impl
│   ├── mapper
│   └── exception
├── cobranzas
│   ├── dto
│   ├── entity
│   │   ├── Pago
│   │   ├── AplicacionPago
│   │   └── MetodoPago
│   ├── repository
│   ├── service
│   │   └── impl
│   ├── mapper
│   └── exception
├── auditoria
│   ├── entity
│   │   └── HistorialCambio
│   └── repository
│       └── HistorialCambioRepository
├── operaciones
│   ├── entity
│   │   └── Operacion
│   ├── repository
│   │   └── OperacionRepository
│   └── service
│       ├── EjecutorOperacion
│       └── ComandoCanonico
├── configuracion
│   ├── ConfiguracionSeguridad
│   ├── ConfiguracionPersistencia
│   └── ConfiguracionReloj
└── compartido
    ├── entity
    │   └── BaseEntity              [temporal, sin nuevos consumidores]
    └── exception
        └── ExcepcionNegocio
```

El árbol expresa destinos, no componentes que deban activarse. Guías y cobranzas siguen inactivas. No crear paquetes vacíos ni controllers/servicios de relleno. Los subpaquetes se materializan solo si reciben clases reales. bootstrap contiene soporte técnico del arranque, no otro módulo. Los enums se ubican con el modelo que los usa; no habrá un paquete global de enums.

Venta conserva su nombre técnico español y su identidad de entidad. No se renombra automáticamente a Guia ni se cambia JPQL por razones estéticas. Su adaptación financiera pertenece a F3. BaseEntity es soporte temporal del modelo antiguo: no se obliga a Usuario, Cliente, Operacion o HistorialCambio a heredar de ella.

## 3. Responsabilidades y dependencias

| Módulo | Responsabilidad | Límites |
|---|---|---|
| identidad | Usuarios, autenticación, roles, vendedor autenticado y bootstrap. | Sin registro público, edición libre o rol elegido por request. |
| clientes | Alta, lectura, listado, edición, estado y búsquedas autorizadas. | Sin saldos editables, crédito ni catálogo; documentos duplicados permitidos. |
| guias | Futuro registro de guías entregadas y movimientos de deuda. | Inactivo durante consolidación; no productos, borrador obligatorio ni deuda nueva implementada aquí. |
| cobranzas | Futuras cobranzas, pagos y aplicaciones. | Inactivo; no activar servicios financieros antiguos. |
| auditoria | Evidencia de cambios vinculada a operaciones. | No fuente de cálculo de saldos; sin secretos ni API de edición del historial. |
| operaciones | Idempotencia, huellas, recibos y frontera transaccional de comandos. | No incorporar reglas específicas de FIFO, clientes o guías al ejecutor. |
| configuracion | Composición explícita, seguridad, persistencia y reloj. | No lógica de negocio ni escaneo indiscriminado de la raíz. |
| compartido | Elementos mínimos realmente comunes. | No depósito de servicios de negocio ni duplicación de entidades. |

| Capa | Responsabilidad | Restricción |
|---|---|---|
| controller | Entrada/salida HTTP, validación del request y delegación al Service. | No queries, autorización financiera improvisada ni transacciones partidas por entidad. |
| dto | Contratos de entrada/salida específicos del caso de uso. | No entidades JPA como respuesta ni actor/rol técnico confiado al cliente. |
| entity | Mapeo persistente y estado del modelo. | No dependencia de controller, DTO, mapper o servicio. |
| repository | Acceso a datos, consultas parametrizadas y bloqueos requeridos. | No exposición directa por HTTP ni operaciones destructivas sobre historia. |
| service | Interfaz del caso de uso de negocio. | No recuperar automáticamente contratos CRUD antiguos. |
| service/impl | Reglas, permisos y coordinación transaccional. | Una implementación mantenida y registrada por funcionalidad. |
| mapper | Conversión explícita entre modelo y DTO. | No autoriza, no persiste, no calcula dinero ni copia campos sensibles libremente. |
| exception | Errores específicos del módulo cuando sean necesarios. | No uniformar códigos/cuerpos HTTP durante un traslado mecánico. |

Los controllers dependen de interfaces Service. Las implementaciones consumen repositories, mappers y soporte de operaciones/auditoría. Para consumir casos de uso de otro módulo se prefieren sus interfaces; las relaciones JPA y dependencias entre repositories existentes pueden mantenerse durante el traslado cuando sean necesarias y estén identificadas. No se introduce una interfaz por cada clase técnica.

La resolución del actor de clientes consulta hoy UsuarioRepository. Puede mantenerse inicialmente para preservar comportamiento. Extraer una consulta de identidad por interfaz será un cambio separado si aporta claridad; no es condición para mover paquetes.

## 4. Convenciones de nombres y contratos

- Clase de negocio en español: ClienteController, ClienteService, ClienteServiceImpl, ClienteRepository, ClienteMapper.
- Paquetes en minúsculas; service en singular; implementación en service.impl. Eliminar los paquetes técnicos globales antiguos al resolver sus consumidores, sin crear una segunda generación paralela.
- DTO específicos: CrearClienteRequest, EditarClienteRequest, CambiarEstadoClienteRequest, ClienteResponse, ReciboClienteResponse. Se pueden usar records; no duplicar record y clase para el mismo contrato.
- Los tipos activos extraídos de F1/F2 conservan campos, validaciones, normalización y serialización. CrearVendedorRequest conserva su representación redactada para no revelar contraseña.
- Reutilizar UsuarioMapper y adaptar ClienteMapper al mapeo completo F2; retirar sus métodos antiguos cuando no tengan consumidores. No añadir un framework de mapeo.
- Mantener nombres de frameworks, anotaciones, librerías y estándares: Spring, Service, Repository, DTO, BCrypt, CSRF, HTTP, JSON, Flyway, bootstrap, etc.
- El cambio de nombre Java no autoriza cambiar tablas, columnas, nombres JPA, endpoints, claves JSON, códigos HTTP, tipos de operación ni valores de enums persistidos.
- Los nombres de beans utilizados por configuraciones/tests se revisan como dependencias internas; no mantener dos beans para conservar un nombre anterior.

Contratos activos que deben preservarse: GET /api/auth/me, GET /api/auth/csrf, GET/POST /api/admin/usuarios, GET/POST /api/clientes, GET/PUT /api/clientes/{id} y PATCH /api/clientes/{id}/estado. Las escrituras de clientes conservan Idempotency-Key, el recibo y sus códigos HTTP; no convertirlas automáticamente a otra respuesta. Las rutas financieras antiguas siguen ausentes/denegadas.

## 5. Seguridad, persistencia y atomicidad

1. Conservar Basic sin sesión, BCrypt con coste 12, CSRF, roles VENDEDOR/ADMINISTRADOR y denegación por defecto. No incorporar SecurityConfig antiguo. El mecanismo de autenticación no se cambia aquí.
2. Mantener autorización por método en las implementaciones concretas y validar llamadas a través de proxies Spring al extraer interfaces. Solo administrador cambia estado del cliente. Vendedores conservan lectura global y edición general autorizada.
3. Actor derivado de autenticación, no del request. No exponer hashes, contraseñas o secretos en respuestas, snapshots, recibos o mensajes.
4. Bootstrap conserva activación por entorno del proceso, ejecución no web, rechazo de contextos web antes de secretos/JDBC y bloqueo TABLOCKX/HOLDLOCK para tabla de usuarios vacía. PrimerAdministradorServiceImpl mantiene su transacción.
5. Mantener selección explícita de componentes, repositories y PersistenceManagedTypes. Tras los movimientos, el conjunto gestionado sigue siendo exactamente Usuario, Cliente, Operacion e HistorialCambio. Catálogo, Venta, Ajuste, Pago y AplicacionPago no se activan.
6. ConfiguracionPersistencia selecciona repositories concretos habilitados. No basta moverlos a módulos ni añadir un marcador en un paquete que contenga tipos inactivos. La composición debe impedir registrar componentes financieros incluso si están anotados.
7. Conservar ddl-auto=validate, open-in-view=false, configuración externa, SQL init deshabilitado y Flyway deshabilitado por defecto en runtime. No usar Hibernate DDL, Flyway clean, baseline automático o nuevas restricciones SQL para facilitar refactorización.
8. ClienteServiceImpl no recibe @Transactional de clase ni una transacción exterior para escrituras: EjecutorOperacion establece la transacción completa y rechaza una ya existente. Mantener transacciones readOnly de consultas.
9. Reserva de operación con flush antes del efecto; cliente, historial y recibo juntos antes del commit. Un fallo revierte también la clave reservada. No separar auditoría con REQUIRES_NEW.
10. Conservar unicidad por actor/tipo/clave, huella SHA-256 canónica versión 1, comparación de contenido y consulta en transacción limpia tras rollback por colisión. Replay retorna recibo original incluso después de cambios posteriores; no reconstruirlo con el cliente actual.
11. Edición/estado mantienen bloqueo de fila y comprobación de versión. No sustituir protocolo SQL por locks en memoria. Las reglas financieras futuras no se implementan ni se cambian en esta entrega.
12. Las pruebas futuras solo podrán usar contenedores efímeros propios con la barrera JDBC existente; nunca bases persistentes. Los permisos operativos SQL y TLS de despliegue requieren su preparación específica, sin presumir una infraestructura no inspeccionada.

## 6. Inventario de producción y correspondencia

Inventario basado en las fuentes actuales: 111 archivos Java, incluida la clase principal, y seis records anidados. Rutas actuales relativas a src/main/java/com/lionsun; destinos relativos a com.lionsun. A = participa en el camino activo; I = inactivo; S = soporte de fuentes inactivas, no entidad gestionada. Un DTO o excepción puede tener consumidores de compilación aunque no exista un endpoint activo.

Conservar significa mismo comportamiento, aunque cambien paquete/imports. Adaptar significa reutilizar explícitamente. Eliminar requiere resolver referencias. Las adaptaciones financieras se indican como posteriores a la consolidación; no se implementan anticipadamente.

### 6.1 Arranque, configuración y F1

| Ubicación/clase actual | Estado | Responsabilidad/dependencias | Destino y acción |
|---|---|---|---|
| LionsunSystemV1Application.java | A | Arranque, scan F1/F2, BootstrapActivation. | Misma clase raíz; adaptar composición explícita. |
| config/SecurityConfig.java | I | CSRF desactivado, permitAll y encoder antiguo. | Eliminar; reemplazo funcional: ConfiguracionSeguridad desde F1. |
| f1/IdentityConfiguration.java | A | Encoder, method security, repositories, cuatro tipos JPA. | Separar en configuracion.ConfiguracionPersistencia/ConfiguracionSeguridad; retirar original. |
| f1/IdentitySecurity.java | A | UserDetailsService y cadena HTTP; UsuarioRepository. | configuracion.ConfiguracionSeguridad; adaptar nombre, preservar políticas. |
| f1/IdentityController.java | A | Auth y usuarios; IdentityService. | identidad.controller.UsuarioController; adaptar a interfaz. |
| f1/IdentityService.java | A | Alta de vendedor, listado y me; repository/mapper/encoder. | identidad.service.impl.UsuarioServiceImpl; reutilizar comportamiento F1. |
| f1/IdentityErrors.java | A | Integridad 409 y argumentos 400. | identidad.controller.ManejadorErroresIdentidad; conservar respuestas y alcance. |
| f1/FirstAdministrator.java | A | Administrador inicial; EntityManager/repository/encoder. | identidad.service.impl.PrimerAdministradorServiceImpl + interfaz; preservar bloqueo/transacción. |
| f1/BootstrapActivation.java | A | Entorno del proceso y rechazo web. | identidad.bootstrap.BootstrapActivation; conservar soporte técnico. |
| f1/BootstrapRunner.java | A condicional | Credenciales externas y llamada de bootstrap. | identidad.bootstrap.BootstrapRunner; adaptar inyección a interfaz. |

### 6.2 F2 y soporte compartido

| Ubicación/clase actual | Estado | Responsabilidad/dependencias | Destino y acción |
|---|---|---|---|
| f2/CustomerConfiguration.java | A | Repositories F2 y reloj. | Separar en ConfiguracionPersistencia/ConfiguracionReloj; retirar original. |
| f2/CustomerController.java | A | HTTP de clientes y cabecera de idempotencia. | clientes.controller.ClienteController; adaptar nombres/inyección. |
| f2/CustomerService.java | A | Clientes, actor, locks, historial/recibo; repositories, ejecutor, Clock. | clientes.service.impl.ClienteServiceImpl; conservar F2, extraer DTO y mapper. |
| f2/CustomerErrors.java | A | Integridad/concurrencia 409. | clientes.controller.ManejadorErroresCliente; conservar. |
| f2/CustomerRepository.java | A | Cliente y lock pesimista. | clientes.repository.ClienteRepository; única implementación de persistencia de clientes. |
| f2/CanonicalCommand.java | A | Texto normalizado y hash posicional JSON. | operaciones.service.ComandoCanonico; conservar algoritmo y bytes. |
| f2/OperationExecutor.java | A | Transacción, reserva, efecto, replay; repository/Clock/transaction manager. | operaciones.service.EjecutorOperacion; conservar clase técnica concreta. |
| f2/Operacion.java | A | Operación persistida/recibo. | operaciones.entity.Operacion; conservar mapeos. |
| f2/OperacionRepository.java | A | Búsqueda por actor/tipo/clave. | operaciones.repository.OperacionRepository; conservar. |
| f2/HistorialCambio.java | A | Snapshots por operación y objetivo. | auditoria.entity.HistorialCambio; conservar. |
| f2/HistorialRepository.java | A | Persistencia de historial. | auditoria.repository.HistorialCambioRepository; renombrar sin cambiar atomicidad. |

| Record anidado actual, todos activos | Destino | Tratamiento |
|---|---|---|
| IdentityService.CreateSeller | identidad.dto.CrearVendedorRequest | Extraer; mismos campos/validación y toString redactado. |
| CustomerService.Create | clientes.dto.CrearClienteRequest | Extraer; mismo contrato. |
| CustomerService.Edit | clientes.dto.EditarClienteRequest | Extraer; preservar versión y motivo. |
| CustomerService.State | clientes.dto.CambiarEstadoClienteRequest | Extraer; preservar permiso separado. |
| CustomerService.View | clientes.dto.ClienteResponse | Reutilizar vista F2 completa, incluida versión/fechas. |
| CustomerService.Receipt | clientes.dto.ReciboClienteResponse | Preservar contrato, operacionId y cliente. |

### 6.3 Entidades

| Clase actual en entity/ | Estado | Responsabilidad/dependencias | Destino y acción |
|---|---|---|---|
| Usuario | A | Identidad, rol, versión y callbacks temporales. | identidad.entity.Usuario; conservar V1. |
| Cliente | A | Maestro versionado sin colecciones financieras. | clientes.entity.Cliente; conservar V2. |
| BaseEntity | S | ID/fechas para siete entidades antiguas. | compartido.entity.BaseEntity; conservar temporalmente; tras catálogo aún la usan Venta/Ajuste/Pago/AplicacionPago. |
| Venta | I | Totales/estados, cliente/usuario, detalles/aplicaciones. | guias.entity.Venta; retirar solo asociación a DetalleVenta y sus imports al quitar catálogo; resto inactivo para F3. |
| Ajuste | I | Monto/tipo/activo, Cliente/Venta, BaseEntity. | guias.entity.Ajuste; mover sin activar; modelo de deuda en F3. |
| Pago | I | Monto/método/fecha, Cliente/Usuario/aplicaciones. | cobranzas.entity.Pago; mover; adaptación en F4. |
| AplicacionPago | I | Pago/Venta/monto/activo y BaseEntity. | cobranzas.entity.AplicacionPago; mover; adaptación futura. |
| Producto | I | Clasificación/precio y relaciones con detalles/precios. | Eliminar con catálogo; resolver consumidores de Venta antes. |
| PrecioCliente | I | Precio por Cliente/Producto. | Eliminar; quitar dependencia de servicio antiguo de ventas. |
| DetalleVenta | I | Cantidad/precio/subtotal por Venta/Producto. | Eliminar; resolver Venta, DTO y mapper/servicio de ventas. |

### 6.4 Servicios antiguos: interfaz e implementación

Todas las filas son I. Las interfaces están en services/ y las implementaciones en service/impl/.

| Clase actual | Responsabilidad/dependencias | Destino y acción |
|---|---|---|
| services/UsuarioService | CRUD amplio; DTO/rol antiguos. | identidad.service.UsuarioService; reemplazar contrato por operaciones F1. |
| service/impl/UsuarioServiceImpl | Repository/mapper/encoder; rol y edición libres. | Eliminar cuerpo antiguo; reemplazo: IdentityService adaptado como implementación única. |
| services/ClienteService | CRUD, búsquedas y estado sin contratos F2. | clientes.service.ClienteService; reemplazar por F2 y búsquedas aprobadas según contrato pendiente. |
| service/impl/ClienteServiceImpl | Repository/mapper; presupone documento único y mezcla estado. | Eliminar; reemplazo: CustomerService adaptado. |
| services/VentaService | Venta por productos, cambios de estados y consultas. | Eliminar contrato antiguo con su controller/impl/DTO; futuro servicio F3 requiere aprobación propia. |
| service/impl/VentaServiceImpl | Cliente/Usuario/Venta/Producto/Detalle/Precio repositories y mapper. | Eliminar como orquestación obsoleta de catálogo; no sustituir por creación de guía ni stubs. |
| services/AjusteService | Registro, consulta, suma y baja de ajustes. | guias.service.AjusteService; mover inactivo, adaptar en F3. |
| service/impl/AjusteServiceImpl | Repositories Ajuste/Cliente/Venta y mapper. | guias.service.impl.AjusteServiceImpl; conservar inactivo; no certificar suma antigua como deuda. |
| services/PagoService | Alta, edición, consultas/sumas. | cobranzas.service.PagoService; mover inactivo, adaptar en F4. |
| service/impl/PagoServiceImpl | PagoRepository, ClienteRepository, PagoMapper. | cobranzas.service.impl.PagoServiceImpl; preservar inactivo. |
| services/AplicacionPagoService | Aplicar, listar, sumar y desactivar. | cobranzas.service.AplicacionPagoService; mover inactivo; no activar límites incompletos. |
| service/impl/AplicacionPagoServiceImpl | Repositories Pago/Venta/Aplicacion y mapper. | cobranzas.service.impl.AplicacionPagoServiceImpl; mover inactivo. |
| services/ProductoService | Consulta de catálogo; DTO/enums. | Eliminar: funcionalidad excluida de V1. |
| service/impl/ProductoServiceImpl | ProductoRepository/Mapper y validaciones. | Eliminar con catálogo. |
| services/PrecioClienteService | Precio particular; DTO. | Eliminar con catálogo. |
| service/impl/PrecioClienteServiceImpl | Repositories Precio/Cliente/Producto y mapper. | Eliminar con catálogo. |
| services/DetalleVentaService | Consulta/edición de cantidad; DTO. | Eliminar con catálogo/detalles. |
| service/impl/DetalleVentaServiceImpl | DetalleRepository/Mapper y subtotal. | Eliminar con catálogo/detalles. |

### 6.5 Controladores antiguos

| Clase en controller/ | Estado | Responsabilidad/dependencias | Acción |
|---|---|---|---|
| VentaController | I | /api/ventas, VentaService, DTO y estados. | Eliminar junto con contrato por productos; mantener ruta ausente/denegada. F3 tendrá contrato aprobado aparte. |
| PrecioClienteController | I | Alta de precio, Service y DTO. | Eliminar con catálogo. |

### 6.6 Repositories antiguos

| Clase en repository/ | Estado | Responsabilidad/dependencias | Destino y acción |
|---|---|---|---|
| UsuarioRepository | A | Username/rol/activo; F1 y actor F2. | identidad.repository.UsuarioRepository; conservar. |
| ClienteRepository | I | Documento único Optional, activos y nombre. | Eliminar duplicado; sustituir consumidores por repository F2 consolidado, sin copiar supuesto de unicidad. |
| VentaRepository | I | Número/cliente/estados/fecha de Venta. | guias.repository.VentaRepository; conservar inactivo, revisar queries en F3. |
| AjusteRepository | I | Cliente/venta/tipo y suma de montos. | guias.repository.AjusteRepository; conservar inactivo; suma no equivale a deuda neta. |
| PagoRepository | I | Código/fechas/cliente y suma recibida. | cobranzas.repository.PagoRepository; conservar inactivo. |
| AplicacionPagoRepository | I | Aplicaciones por pago/venta. | cobranzas.repository.AplicacionPagoRepository; conservar inactivo. |
| ProductoRepository | I | Código/clasificación/nombre. | Eliminar con catálogo. |
| PrecioClienteRepository | I | Pareja cliente/producto. | Eliminar con catálogo. |
| DetalleVentaRepository | I | Detalles por venta/producto. | Eliminar con catálogo. |

### 6.7 Mappers

| Clase en mapper/ | Estado | Responsabilidad/dependencias | Destino y acción |
|---|---|---|---|
| UsuarioMapper | A parcial | toResponse usado por F1; creación/edición por servicios antiguos. | identidad.mapper.UsuarioMapper; conservar respuesta, retirar métodos obsoletos tras sus consumidores. |
| ClienteMapper | I | DTO/entity antiguos. | clientes.mapper.ClienteMapper; adaptar al mapeo completo CustomerService.View y retirar contratos antiguos. |
| VentaMapper | I | DetalleVentaMapper, DTO de venta y copia de estados. | Eliminar con cadena de venta por catálogo; futuro mapper F3 no se implementa aquí. |
| AjusteMapper | I | Ajuste/Cliente/Venta y DTO; venta opcional mal manejada. | guias.mapper.AjusteMapper; conservar inactivo; corrección funcional en su fase. |
| PagoMapper | I | Pago/Cliente y DTO; edición de originales. | cobranzas.mapper.PagoMapper; conservar inactivo; adaptar en F4. |
| AplicacionPagoMapper | I | Pago/Venta/Aplicacion y DTO. | cobranzas.mapper.AplicacionPagoMapper; conservar inactivo. |
| ProductoMapper | I | Producto y DTO de catálogo. | Eliminar. |
| PrecioClienteMapper | I | PrecioCliente y DTO. | Eliminar. |
| DetalleVentaMapper | I | DetalleVenta y DTO; consumidor VentaMapper. | Eliminar una vez resuelta esa cadena. |

### 6.8 Los 27 DTO de archivos independientes

Todos son I excepto dto/response/UsuarioResponse, usado activamente por F1. Los destinos son internos; no autorizan cambios en JSON activo.

| Clase y ubicación actual | Responsabilidad/consumidores | Destino y acción |
|---|---|---|
| dto/request/ClienteCreateRequest | Alta antigua; ServiceImpl/Mapper antiguos. | Eliminar; equivalente vigente: CrearClienteRequest extraído de F2. |
| dto/request/ClienteUpdateRequest | Edición con activo, sin versión/motivo. | Eliminar; equivalentes F2 separados EditarClienteRequest/CambiarEstadoClienteRequest. |
| dto/response/ClienteResponse | Vista antigua incompleta. | clientes.dto.ClienteResponse; reemplazar por vista completa F2. |
| dto/request/UsuarioCreateRequest | Alta con rol elegido; impl/mapper antiguos. | Eliminar; equivalente permitido: CrearVendedorRequest de F1. |
| dto/request/UsuarioUpdateRequest | Edición libre de usuario/rol/contraseña. | Eliminar; no hay equivalente autorizado V1. |
| dto/response/UsuarioResponse | Vista pública sin hash; F1/mapper. | identidad.dto.UsuarioResponse; conservar. |
| dto/request/VentaCreateRequest | Cliente/usuario/número/detalles; controller/servicio/mapper antiguos. | Eliminar con cadena de venta por catálogo; contrato F3 pendiente, sin sustituto ficticio. |
| dto/request/VentaUpdateRequest | Estados y detalles; controller/servicio/mapper. | Eliminar con cadena antigua; no implementar correcciones F3 ahora. |
| dto/response/VentaResponse | Vista de venta con DetalleVentaResponse. | Eliminar con cadena antigua; ninguna respuesta activa depende de ella. |
| dto/request/AjusteCreateRequest | Registro de ajuste; servicio/mapper. | guias.dto.CrearAjusteRequest; mover inactivo, adaptar en F3. |
| dto/request/AjusteUpdateRequest | Monto/tipo/descripción; mapper. | guias.dto.EditarAjusteRequest temporal inactivo; retirar con método mutable al adaptar F3. |
| dto/response/AjusteResponse | Vista de ajuste; servicio/mapper. | guias.dto.AjusteResponse; mover inactivo. |
| dto/request/PagoCreateRequest | Pago individual; servicio/mapper. | cobranzas.dto.CrearPagoRequest; mover inactivo, adaptar en F4. |
| dto/request/PagoUpdateRequest | Importe/método/fecha; servicio/mapper. | cobranzas.dto.EditarPagoRequest temporal inactivo; retirar al reemplazar edición financiera. |
| dto/response/PagoResponse | Vista de pago; servicio/mapper. | cobranzas.dto.PagoResponse; mover inactivo. |
| dto/request/AplicacionPagoCreateRequest | Pago/venta/monto; servicio/mapper. | cobranzas.dto.CrearAplicacionPagoRequest; mover inactivo. |
| dto/request/AplicacionPagoUpdateRequest | Cambia monto; mapper. | cobranzas.dto.EditarAplicacionPagoRequest temporal inactivo; retirar con actualización del original en su fase. |
| dto/response/AplicacionPagoResponse | Vista de aplicación; servicio/mapper. | cobranzas.dto.AplicacionPagoResponse; mover inactivo. |
| dto/request/ProductoCreateRequest | Alta de producto; mapper. | Eliminar con catálogo. |
| dto/request/ProductoUpdateRequest | Edición de producto; mapper. | Eliminar con catálogo. |
| dto/response/ProductoResponse | Vista de catálogo; servicio/mapper. | Eliminar con catálogo. |
| dto/request/PrecioClienteCreateRequest | Cliente/producto/precio; controller/servicio/mapper. | Eliminar con catálogo. |
| dto/request/PrecioClienteUpdateRequest | Cambio de precio; servicio/mapper. | Eliminar con catálogo. |
| dto/response/PrecioClienteResponse | Vista de precio; controller/servicio/mapper. | Eliminar con catálogo. |
| dto/request/DetalleVentaCreateRequest | Cantidad/producto; requests/servicio de venta y mapper. | Eliminar con cadena de ventas/detalles. |
| dto/request/DetalleVentaUpdateRequest | Cantidad/producto; servicio/mapper de detalle. | Eliminar con detalles. |
| dto/response/DetalleVentaResponse | Vista de detalle; VentaResponse/Mapper y servicio de detalle. | Eliminar tras retirar consumidores de venta. |

### 6.9 Enums y excepciones

| Clase en enums/ | Estado | Dependencias/responsabilidad | Destino y acción |
|---|---|---|---|
| RolUsuario | A | Usuario, autenticación, respuesta. | identidad.entity.RolUsuario; conservar valores. |
| EstadoVenta | I | Venta y VentaRepository; además cadena antigua a retirar. | guias.entity.EstadoVenta temporal; retirar solo con adaptación de entidad/queries en F3. |
| EstadoPago | I | Venta y VentaRepository; además cadena antigua. | guias.entity.EstadoPago temporal; eventual clasificación derivada en DTO, no cambiar ahora. |
| TipoAjuste | I | Ajuste y sus contratos/queries. | guias.entity.TipoAjuste; conservar valores durante traslado; reemplazo funcional en F3. |
| MetodoPago | I | Pago y DTO. | cobranzas.entity.MetodoPago; no traducir/cambiar TRANSFERENCIA en esta consolidación. |
| CategoriaProducto | I | Producto, DTO, consultas. | Eliminar con catálogo. |
| ProcesoProducto | I | Producto, DTO, consultas. | Eliminar con catálogo. |
| TipoProducto | I | Producto, DTO, consultas. | Eliminar con catálogo. |

| Clase en exception/, todas I | Responsabilidad/consumidores | Destino y acción |
|---|---|---|
| BusinessException | Base de fallos antiguos. | compartido.exception.ExcepcionNegocio; renombrar, sin activar un handler universal nuevo. |
| ClienteNotFoundException | Cliente inexistente; servicios financieros antiguos y clientes. | clientes.exception.ClienteNoEncontradoException; conservar para consumidores retenidos; uso para duplicado desaparece con impl antiguo. |
| UsuarioNotFoundException | Usuario inexistente; VentaServiceImpl antiguo. | Eliminar si queda sin referencias al retirar ese servicio; un error futuro se definirá con el caso de uso. |
| VentaNotFoundException | Venta inexistente; ajuste/aplicación y venta antigua. | guias.exception.VentaNoEncontradaException; conservar para consumidores retenidos. |
| PagoNotFoundException | Pago inexistente y uso incorrecto para duplicado. | cobranzas.exception.PagoNoEncontradoException; conservar inactivo; corregir semántica en F4. |
| ProductoNotFoundException | Catálogo y venta antigua. | Eliminar después de retirar todos esos consumidores. |
| GlobalExceptionHandler | Negocio y excepciones generales a 500. | Eliminar; no está activo. Handlers vigentes mantienen respuestas; futuras excepciones requieren tratamiento explícito. |

### 6.10 Duplicaciones que se resuelven

| Función | Antiguo | Vigente/equivalente | Resultado |
|---|---|---|---|
| Seguridad | SecurityConfig | IdentitySecurity | Solo ConfiguracionSeguridad proveniente de F1. |
| Usuarios | UsuarioServiceImpl con rol/edición libres | IdentityService | Interfaz/impl únicas con operaciones F1; eliminar capacidades antiguas no autorizadas. |
| Clientes | ClienteServiceImpl sin garantías F2 | CustomerService | Interfaz/impl únicas sobre F2. |
| Repository cliente | Documento Optional único | CustomerRepository con lock | Un repository; búsquedas como colección paginada, no unicidad. |
| Mapper/respuesta cliente | Vista sin versión/fechas | CustomerService.View/view | Una vista completa y un mapper. |
| Venta por catálogo | Controller/service/mapper/DTO antiguos | Ninguno activo; F3 aún pendiente | Retirar cadena obsoleta, mantener entidad/repository útiles e inactivos. |

## 7. Retirada del catálogo: dependencias y resolución concreta

No basta borrar clases con nombres de catálogo. La dependencia comprobada es:

```text
VentaController → VentaService → VentaServiceImpl
                                  ├─ ProductoRepository → Producto
                                  ├─ PrecioClienteRepository → PrecioCliente
                                  ├─ DetalleVentaRepository → DetalleVenta
                                  └─ VentaMapper → DetalleVentaMapper
VentaCreateRequest / VentaUpdateRequest → DetalleVentaCreateRequest
VentaResponse → DetalleVentaResponse
Venta.detalles → DetalleVenta
Producto → enums de catálogo / PrecioCliente / DetalleVenta
```

Resolución propuesta, en un incremento coherente autorizado:

1. Retirar controller, interfaz, implementación, mapper y tres DTO de la venta por productos: son una cadena inactiva y obsoleta, sin equivalente vigente que deba simularse. Registrar que se retira creación/edición antigua, no que se ha implementado registro de guía.
2. Quitar únicamente la colección Venta.detalles y sus imports/anotaciones exclusivos. Venta no está gestionada por JPA activo: no ejecutar DDL ni modificar tablas por este cambio de fuente. Conservar relaciones de Venta con Cliente, Usuario y aplicaciones para adaptación futura.
3. Retirar las tres funcionalidades de catálogo completas: entidades, seis clases de servicios, tres repositories, tres mappers, nueve DTO, PrecioClienteController, tres enums y ProductoNotFoundException.
4. Revisar UsuarioNotFoundException: su consumidor identificado es VentaServiceImpl; si no queda otro uso real, eliminarla. No sustituirla por un stub.
5. Conservar VentaRepository porque AjusteServiceImpl y AplicacionPagoServiceImpl lo usan. Conservar Venta porque Ajuste, AplicacionPago y ese repository la necesitan. No borrar el modelo financiero completo por una dependencia de catálogo.
6. Mantener BaseEntity mientras existan sus cuatro subclases financieras retenidas. No migrar sus timestamps a otro esquema como efecto colateral.
7. Buscar referencias residuales en producción y pruebas, revisar JPQL, firmas, imports y anotaciones. Compilar todas las fuentes en la ejecución futura autorizada; no ocultar errores excluyendo clases del compilador.

La alternativa de borrar solo los bucles de productos y dejar un registro vacío, importe cero, UnsupportedOperationException, retorno null o servicio ficticio no es aceptable. Crear una venta por importe en su lugar sería empezar F3 y queda prohibido en la consolidación.

Otras dependencias que deben resolverse:

- Al eliminar repository.ClienteRepository, los consumidores retenidos AjusteServiceImpl y PagoServiceImpl pasan al repository consolidado; VentaServiceImpl, ClienteServiceImpl y PrecioClienteServiceImpl antiguos se retiran. No se registra un segundo repository para satisfacer imports.
- Al eliminar usuarios antiguos, quitar primero consumidores de UsuarioMapper.toEntity/updateEntity y sus DTO; mantener toResponse usado por F1.
- Tests actuales importan F1/F2 y comprueban nombres de beans/mappings; deben actualizarse a módulos/clases habilitados, conservando la fuerza de la comprobación de aislamiento.
- Los advice activos se trasladan con alcance controlado. No registrar GlobalExceptionHandler antiguo al mover excepciones.

## 8. Plan de incrementos y aceptación

Todos los incrementos requieren autorización posterior. El primer incremento propuesto es C0; este documento no ejecuta ninguno. Los checks se aplican al alcance de cada paso, con suite conjunta al cierre; repetir pruebas completas solo por cambios o riesgos que lo justifiquen.

| Incremento | Cambio futuro acotado | Pruebas necesarias y aceptación |
|---|---|---|
| C0 — Línea base | Sin refactorización: verificar F2 actual en esta PC con JDK21 y barrera existente. | Unitarias e integración conjunta en SQL efímero; reportes actuales. El informe F2 cita 20 unitarias/15 IT, pero los artefactos locales inspeccionados antes de este documento corresponden a F1: no asumir éxito de F2 en esta PC. Si falla, diagnosticar antes de mover clases. |
| C1 — Composición central | Separar persistencia/seguridad/reloj y eliminar configuración antigua insegura; mantener aún F1/F2 donde sea útil. | Mismo conjunto de cuatro entidades y repositories activos; Basic/BCrypt/roles/CSRF, bootstrap no web, rutas financieras ausentes; mismos mapeos SQL. Configuración explícita sin escaneo raíz. |
| C2 — Operaciones/auditoría | Mover entidades, repositories, ComandoCanonico y EjecutorOperacion. | Huellas conocidas idénticas; replay y distinto contenido; rollback de historial/clave; carreras SQL; segundo arranque. Ninguna transacción exterior nueva. |
| C3 — Clientes únicos | Extraer DTO, adaptar interfaz/impl/mapper y consolidar repository sobre F2; retirar clientes antiguos y actualizar consumidores retenidos. | CRUD/estado, permisos, CSRF, versión, documentos duplicados, normalización, recibos originales, rollback y concurrencia. Comparación de JSON/códigos existentes. Búsquedas no se añaden hasta resolver C4. |
| C4 — Búsquedas | Implementar nombre/DNI en la arquitectura consolidada solo con contrato aprobado. | Ambos roles autorizados; sin autenticación denegado; paginación con límites vigentes, orden estable, varias coincidencias del mismo DNI, sin duplicar filas ni cambiar restricciones SQL. Probar decisiones de coincidencia/normalización y compatibilidad del listado sin filtros. |
| C5 — Identidad única | Extraer CrearVendedorRequest, interfaz/impl de usuario y primer administrador, mover seguridad asociada y retirar contratos/impl antiguos. | Login válido/inválido/inactivo; rol arbitrario rechazado; permisos/CSRF; ninguna contraseña/hash en respuestas; validación en bytes UTF-8; bootstrap protegido y rechazo repetido. Preservar callbacks y contratos HTTP. |
| C6 — Retirar catálogo/cadena de venta | Aplicar resolución completa de sección 7; retirar solo código aprobado y dependencias obsoletas. | Compilación main/tests; ninguna referencia residual a Producto/PrecioCliente/DetalleVenta, sus enums/excepción; Venta y repository retenidos compilables; mismo metamodelo activo; rutas financieras siguen ausentes. Sin servicio ficticio ni comportamiento F3 nuevo. |
| C7 — Reubicar finanzas inactivas | Mover fuentes retenidas a guias/cobranzas y soporte mínimo a compartido; actualizar referencias. | Compilación; mismas reglas antiguas inactivas sin exposición; solo cuatro entidades gestionadas; no repository/controlador financiero registrado. V1/V2 sin cambios. |
| C8 — Cierre | Retirar paquetes vacíos antiguos y referencias F1/F2; revisión de una implementación por funcionalidad. | Suite conjunta secuencial, contratos HTTP/JSON preservados, búsquedas aprobadas, metamodelo y esquema de prueba esperado, checksums V1/V2 intactos, sin catálogo ni código inseguro activo. Ningún inicio de F3. |

La separación por incrementos no obliga a dejar una clase con referencias rotas entre cambios: cada incremento debe ser compilable y revisable. Si C3 necesita actualizar imports de consumidores financieros inactivos, se hace dentro del mismo incremento. La eliminación de directorios vacíos no implica borrar documentación histórica F0/F1/F2 ni sus informes.

Infraestructura futura de verificación: un fork, JUnit secuencial, @Isolated y un contenedor SQL a la vez; conservar límites actuales 3 GiB/2 CPU y pool de pruebas pequeño. No arrancar un contenedor por método ni dos procesos Maven simultáneos. Mantener capacidad JDBC ligada al contenedor vivo y su revocación. No modificar Docker Desktop ni usar una base persistente para ahorrar tiempo. Los tests que comparten estado ordenado pueden mejorarse aparte; no multiplicar infraestructura durante el traslado.

## 9. Búsquedas aprobadas y decisiones funcionales pendientes

La capacidad de buscar por nombre y DNI está aprobada y debe conservarse en el resultado. F2 vigente no la expone todavía: recuperar métodos antiguos no constituye por sí solo un contrato válido. El repository antiguo devuelve Optional para documento y no es compatible con duplicados.

Antes de C4, el responsable debe confirmar un contrato concreto y revisable:

| Pendiente | Propuesta para revisión, no decisión automática |
|---|---|
| Transporte HTTP | Ampliar GET /api/clientes con filtros opcionales, conservando resultado actual cuando no existen; confirmar nombres de parámetros. No crear rutas por documento que presupongan un resultado único. |
| Nombre | Confirmar coincidencia parcial o exacta y sensibilidad a mayúsculas/acentos. No asumir que collation actual equivale a la regla comercial deseada. |
| DNI/documento | Confirmar si se busca coincidencia exacta en documento y si DNI es solo una etiqueta del filtro o exige clasificación documental. No imponer ocho dígitos a todos los documentos ni borrar ceros iniciales sin decisión. |
| Filtros combinados | Confirmar si nombre+DNI combinan con AND, se excluyen o tienen otra semántica. |
| Vacíos/espacios | Confirmar rechazo o ausencia de filtro; preservar normalización documentada para escrituras. |
| Paginación | Propuesta: page>=0, size 1–100 y orden ID estable, devolviendo lista como el GET vigente. Cambiar a sobre con total requiere aprobación. |
| Inactivos | Propuesta: incluirlos como el listado vigente, sin alterar permisos. Confirmar cualquier filtro adicional. |

Las búsquedas son de solo lectura: no necesitan clave idempotente ni escritura de auditoría por defecto. No añadir índices, unicidad documental, nuevas columnas o clasificación de documentos dentro de esta consolidación.

Otras decisiones/trabajos separados que no deben implementarse automáticamente:

- Auditoría de altas de usuarios y registro especial del bootstrap: V2 limita tipos de operación a clientes. Cerrar esa brecha requiere diseño y migración nueva autorizada; nunca modificar V1/V2 ni introducir un tipo que SQL rechace.
- Recuperación de administrador, cambio de contraseña/rol, activación de usuarios y gestión de sesiones: no recuperar capacidades del servicio antiguo como parte del traslado.
- Uniformar errores HTTP, añadir un handler global nuevo, cambiar Basic por sesión/JWT o configurar despliegue/TLS: alcances separados.
- Ampliar protecciones SQL de auditoría o restringir permisos de una identidad persistente: requiere aprovisionamiento autorizado; no conectado en este trabajo.
- Comportamientos de guías, movimientos de deuda, métodos financieros, cobros, compensaciones, solicitudes, reportes e importación: pertenecen a F3–F7. No completar entidades ni migraciones por anticipación.
- No cambiar valores persistidos como TRANSFERENCIA o CORRECION por una traducción/corrección de nombre durante el movimiento.

## 10. Criterio de cierre y control del responsable

La consolidación estará terminada cuando no existan paquetes f1/f2 ni implementaciones duplicadas de identidad/clientes; el catálogo y la orquestación antigua de venta por productos estén retirados sin referencias rotas; las búsquedas aprobadas estén implementadas con su contrato confirmado; y las garantías activas de seguridad, auditoría, idempotencia y concurrencia se mantengan verificadas.

V1/V2 y el esquema activo deben permanecer iguales. Las finanzas retenidas seguirán inactivas, sin F3 ni sustitutos ficticios. Cada incremento presentará archivos afectados, comportamiento preservado o cambio aprobado, pruebas realizadas y límites; ningún commit o push se presume autorizado.

Próxima acción propuesta: solicitar aprobación de C0 para obtener evidencia de F2 en esta PC. La creación de este documento no autoriza esa ejecución.

## 11. Seguimiento requerido en C8 — timeout JDBC de C2

C2 aprobado por el responsable tras dos reproducciones controladas satisfactorias, con la siguiente observación pendiente. La ejecución inicial de integración de C2 del 11 de noviembre de 2026 falló en editAndStateReplayRemainOriginalAndDoNotChangeCurrentVersion: la reutilización de state-one con contenido distinto devolvió HTTP 500 en lugar de 409. La excepción raíz fue SQLServerException «The query has timed out» (SQLState HY008), durante el SELECT de operacion por actor/tipo/clave, antes de comparar huellas. La conexión ya estaba adquirida; no se demostró agotamiento del pool ni se capturaron bloqueos de esa consulta. La causa subyacente sigue sin confirmarse; no atribuirla automáticamente a memoria.

Las dos reproducciones posteriores ejecutaron los cuatro prerrequisitos y el caso afectado, sin modificar fuentes, límites ni configuración, con Java 21 y SQL Server efímero nuevo en cada ejecución. Ambas aprobaron 5/5 métodos y devolvieron el 409 esperado; Maven informó 1 min 25 s y 1 min 51 s. No demostraron por sí solas la ausencia de interferencias de otros casos omitidos.

En C8 se debe revisar esta observación con la evidencia de regresión acumulada y conservar cualquier nuevo timeout con su contexto. Si reaparece, obtener esperas SQL, transacciones y métricas del intervalo afectado antes de atribuir una causa o proponer correcciones. No aumentar timeouts ni alterar locks, aislamiento, pool o assertions automáticamente. Evidencia local no versionada: target/c2-integration-build.log, target/c2-original-failure-reports, target/c2-repro-1-build.log y target/c2-repro-2-build.log. Esta observación no autoriza pruebas adicionales fuera del incremento aprobado.

Evolución en C3: la clase de integración relevante completa aprobó 14/14 casos en una única ejecución SQL efímera (Maven: 2 min 23 s), incluido el conflicto state-one, sin repetir pruebas ni modificar límites. No reapareció el timeout; esto no confirma su causa original. Evidencia local: target/c3-integration-build.log y target/c3-integration-reports.

## 12. Observación de seguridad pendiente — validaciones del campo password

Revisar posible exposición del valor rechazado del campo password durante validaciones. Se detectó un valor ficticio en un log de integración. No hay evidencia de exposición de contraseñas reales. Identificar la ruta de registro y corregirla mediante un cambio autorizado y pruebas específicas.


## Actualización autorizada F3.1 — 13/11/2026

C8 cerrado. F3.1 habilita solo POST /api/guias con GuiaController,
GuiaService/GuiaServiceImpl y GuiaMapper. Venta/Ajuste y sus repositories se
registran explícitamente: seis entidades y seis repositories activos.
EjecutorOperacion conserva la frontera transaccional y de idempotencia.
Las seis piezas antiguas de ajustes se retiran con autorización expresa:
AjusteService, AjusteServiceImpl, AjusteMapper y sus tres DTO.
No se crea API genérica de ajustes ni se amplía el component scan.
Cobranzas sigue inactiva. EstadoVenta/EstadoPago quedan sin uso activo, sin
eliminar otras clases. BaseEntity permanece para sus consumidores de cobranzas.
Docenas positivas obligatorias en NUEVA, sin cálculo de precio promedio.

Esta actualización prevalece dentro de F3.1; el resto del documento conserva el diseño histórico/futuro sin autorizar su implementación.
