#Mapper Layer - Lionsun Backend

¿Qué es la capa Mapper?

La capa Mapper se encarga de transformar datos entre:

- DTOs (Request / Response)
- Entities (JPA)

Su objetivo es separar:

- la lógica de persistencia
- la lógica de transporte de datos
- la lógica de negocio

---

#Flujo general

Frontend
   ↓
Request DTO
   ↓
Mapper
   ↓
Entity
   ↓
Service / Repository

Y de regreso:

Entity
   ↓
Mapper
   ↓
Response DTO
   ↓
Frontend

---

Responsabilidades del Mapper

✔ Convertir DTO → Entity

Ejemplo:

Producto producto = mapper.toEntity(request);

---

✔ Convertir Entity → Response DTO

Ejemplo:

ProductoResponse response = mapper.toResponse(producto);

---

✔ Actualizar entidades existentes

Ejemplo:

mapper.updateEntity(request, producto);

---

Lo que un Mapper NO debe hacer

❌ No valida negocio

Eso pertenece al ServiceImpl.

---

❌ No consulta base de datos

Eso pertenece al Repository.

---

❌ No maneja seguridad

Ejemplo:

- JWT
- PasswordEncoder
- autenticación

Eso pertenece a Security / Service.

---

❌ No calcula lógica compleja

El mapper solo transforma.

---

Arquitectura usada

Cada entidad principal tiene:

- CreateRequest
- UpdateRequest
- Response DTO
- Mapper dedicado

Ejemplo:

Producto
├── ProductoCreateRequest
├── ProductoUpdateRequest
├── ProductoResponse
└── ProductoMapper

---

Mappers implementados

✔ ClienteMapper

Transforma:

- ClienteCreateRequest
- ClienteUpdateRequest
- ClienteResponse

---

✔ ProductoMapper

Transforma:

- ProductoCreateRequest
- ProductoUpdateRequest
- ProductoResponse

Uso de enums:

- CategoriaProducto
- TipoProducto
- ProcesoProducto

---

✔ VentaMapper

Transforma:

- VentaCreateRequest
- VentaUpdateRequest
- VentaResponse

Uso de enums:

- EstadoVenta
- EstadoPago

---

✔ PagoMapper

Transforma:

- PagoCreateRequest
- PagoUpdateRequest
- PagoResponse

Uso de:

- MetodoPago
- BigDecimal

---

✔ AplicacionPagoMapper

Relaciona:

- Pago
- Venta

Maneja:

- montoAplicado

Representa:

- pagos parciales
- múltiples aplicaciones de pago

---

✔ AjusteMapper

Maneja:

- ajustes financieros
- correcciones
- compensaciones

Uso de:

- TipoAjuste

---

✔ UsuarioMapper

Transforma:

- UsuarioCreateRequest
- UsuarioUpdateRequest
- UsuarioResponse

Importante:

- NO expone passwordHash
- usa RolUsuario
- usa boolean activo

---

✔ DetalleVentaMapper

Maneja:

- cantidad
- precioUnitario
- subtotal

Importante:

- subtotal se calcula en backend
- precioUnitario viene del producto
- frontend NO envía subtotal

---

Conceptos importantes aprendidos

1. Separación de responsabilidades

Cada capa tiene una función específica:

- Controller → HTTP
- Service → lógica negocio
- Repository → BD
- Mapper → transformación

---

2. DTO ≠ Entity

El frontend nunca debe manipular directamente las entidades JPA.

---

3. Uso correcto de Enums

Los DTOs deben usar enums reales:

private RolUsuario rol;

NO:

private String rol;

Esto mejora:

- seguridad
- tipado fuerte
- validación automática

---

4. Uso de BigDecimal

Todo valor monetario usa:

BigDecimal

Para evitar errores de precisión financiera.

---

5. Relaciones JPA

Los DTOs envían IDs:

clienteId
productoId
ventaId

Pero las entities usan objetos reales:

Cliente cliente
Producto producto
Venta venta

Por eso:

- Service busca entidades
- Mapper recibe objetos reales

---

Estado actual del backend

Completado

- Entities
- Enums
- DTOs
- Repositories
- Services (interfaces)
- Exceptions
- Mappers

---

Próximos pasos

1. ServiceImpl

Aquí irá:

- lógica negocio
- validaciones
- cálculos
- stock
- pagos
- transacciones

---

2. Controllers

Exposición de APIs REST.

---

3. Security / JWT

Autenticación y autorización.

---

4. Angular Frontend

Consumo de APIs REST desde Angular.