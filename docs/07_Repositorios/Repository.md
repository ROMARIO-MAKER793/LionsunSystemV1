# Repository.md

# Introducción

En esta etapa del proyecto empezamos a trabajar con la capa `repository`.

Esta capa es una de las más importantes dentro de una arquitectura backend profesional porque se encarga del acceso a datos.

Aquí empezamos a trabajar con:
- Spring Data JPA
- JpaRepository
- consultas derivadas
- Optional
- relaciones automáticas
- convenciones de nombres
- navegación entre entidades
- IoC
- Inyección de dependencias
- arquitectura limpia

---

# Arquitectura del proyecto

```text
com.lionsun
│
├── config
├── controller
├── dto
├── entity
├── enums
├── repository
├── service
├── service.impl
├── exception
└── util
```

---

# Flujo correcto de una petición

```text
Controller
    ↓
Service
    ↓
Repository
    ↓
Base de Datos
```

---

# ¿Qué es un Repository?

Un Repository es la capa encargada de:
- consultar datos
- guardar datos
- actualizar datos
- eliminar datos

de la base de datos.

---

# Responsabilidad del Repository

El repository NO debe:
- validar negocio
- calcular totales
- tomar decisiones del sistema

El repository SOLO accede a datos.

---

# ¿Dónde va la lógica de negocio?

La lógica de negocio va en:
- Service
- ServiceImpl

NO en Repository.

---

# ¿Qué es JpaRepository?

`JpaRepository` es una interfaz de Spring Data JPA.

Nos permite obtener automáticamente:
- CRUD
- paginación
- sorting
- consultas
- persistencia

sin escribir SQL manual.

---

# Ejemplo básico

```java
public interface ClienteRepository
        extends JpaRepository<Cliente, Integer> {

}
```

---

# ¿Qué significa esto?

```java
JpaRepository<Cliente, Integer>
```

## Cliente
Es la entidad que administrará el repository.

## Integer
Es el tipo de dato del ID.

Porque en nuestro proyecto:

```java
private Integer id;
```

---

# Métodos automáticos que obtenemos

Spring genera automáticamente:

```java
save()
findById()
findAll()
deleteById()
existsById()
count()
```

sin escribir implementación.

---

# ¿Qué significa "Spring genera automáticamente"?

Significa que:
nosotros declaramos métodos,
pero Spring crea la implementación internamente.

---

# Ejemplo

```java
Optional<Cliente> findByDocumento(String documento);
```

Nosotros NO implementamos eso.

Spring genera automáticamente:
- el SQL
- el query
- la ejecución

---

# ¿Cómo sabe Spring qué hacer?

Por el nombre del método.

---

# Naming Convention

Spring interpreta nombres como:

```java
findBy...
existsBy...
countBy...
deleteBy...
```

y genera consultas automáticamente.

---

# Ejemplo

```java
findByDocumento(String documento)
```

Spring entiende:

```sql
SELECT *
FROM Cliente
WHERE documento = ?
```

---

# Otro ejemplo

```java
existsByUsername(String username)
```

Spring entiende:

```sql
SELECT COUNT(*)
FROM Usuario
WHERE username = ?
```

---

# ¿Qué son Derived Queries?

Son consultas derivadas a partir del nombre del método.

---

# Ejemplo

```java
findByActivoTrue()
```

Spring genera:

```sql
WHERE activo = true
```

---

# Consultas compuestas

Podemos combinar múltiples condiciones.

---

# Ejemplo

```java
findByClienteIdAndProductoId(
    Integer clienteId,
    Integer productoId
)
```

Spring interpreta:

```sql
WHERE cliente_id = ?
AND producto_id = ?
```

---

# Operadores que Spring entiende

Spring entiende muchísimos operadores automáticamente.

---

# Ejemplos

## And

```java
findByNombreAndActivo()
```

---

## Or

```java
findByNombreOrDocumento()
```

---

## Between

```java
findByFechaOperacionBetween(
    LocalDateTime inicio,
    LocalDateTime fin
)
```

---

## LessThan

```java
findByTotalLessThan(BigDecimal total)
```

---

## GreaterThan

```java
findByTotalGreaterThan(BigDecimal total)
```

---

## Like

```java
findByNombreContaining(String nombre)
```

---

## OrderBy

```java
findByActivoTrueOrderByNombreAsc()
```

---

# ¿Qué es Optional?

`Optional` representa:
un valor que puede existir o no existir.

---

# ¿Por qué usamos Optional?

Porque evita:

```text
NullPointerException
```

---

# Problema clásico sin Optional

```java
Cliente cliente =
        clienteRepository.findByDocumento(doc);

System.out.println(cliente.getNombre());
```

Si no existe:
👉 revienta el sistema.

---

# Solución con Optional

```java
Optional<Cliente> clienteOpt =
        clienteRepository.findByDocumento(doc);
```

---

# Uso correcto de Optional

```java
if(clienteOpt.isPresent()) {

    Cliente cliente = clienteOpt.get();

}
```

---

# Otra forma moderna

```java
Cliente cliente = clienteOpt.orElseThrow(
        () -> new RuntimeException("Cliente no encontrado")
);
```

---

# ¿Cuándo usar Optional?

Usamos Optional cuando:
- puede no existir un registro
- la búsqueda no garantiza resultado

---

# Ejemplos reales

```java
findByDocumento()
findByUsername()
findByCodigo()
findByNumeroGuia()
```

---

# ¿Cuándo NO usar Optional?

Cuando devolvemos listas.

---

# Correcto

```java
List<Cliente> findByActivoTrue();
```

---

# Incorrecto

```java
Optional<List<Cliente>>
```

No tiene sentido.

---

# Navegación automática de relaciones

Spring puede navegar relaciones JPA automáticamente.

---

# Ejemplo

Entidad:

```java
private Cliente cliente;
```

Repository:

```java
findByClienteId(Integer clienteId)
```

Spring entiende:

```text
cliente.id
```

---

# Otro ejemplo

```java
findByVentaId(Integer ventaId)
```

Spring interpreta:

```text
venta.id
```

---

# ¿Por qué esto es importante?

Porque ahora trabajamos:
- orientado a objetos
- orientado a entidades

NO pensando directamente en foreign keys.

---

# Relaciones JPA usadas en el proyecto

## ManyToOne

Muchos registros pertenecen a uno.

Ejemplo:
- muchas ventas → un cliente

---

## OneToMany

Uno tiene muchos.

Ejemplo:
- un cliente → muchas ventas

---

# ¿Qué es FetchType.LAZY?

```java
fetch = FetchType.LAZY
```

Significa:
NO cargar relaciones automáticamente.

---

# ¿Por qué usamos LAZY?

Porque mejora muchísimo el rendimiento.

---

# Problema de EAGER

Si todo carga automáticamente:
- más memoria
- queries gigantes
- lentitud
- sobrecarga

---

# ¿Qué es el problema N+1?

Es un problema clásico de JPA.

---

# Ejemplo

Traes:
- 100 ventas

Luego cada venta trae:
- cliente
- detalles
- pagos

Resultado:
👉 cientos de queries innecesarios.

---

# Solución

Usar:
- LAZY
- DTOs
- JOIN FETCH
- consultas optimizadas

---

# ¿Qué es @Query?

`@Query` permite escribir JPQL manual.

---

# Ejemplo

```java
@Query("""
    SELECT v
    FROM Venta v
    WHERE v.total > :monto
""")
List<Venta> buscarVentas(BigDecimal monto);
```

---

# ¿Cuándo usar @Query?

Cuando:
- la consulta es compleja
- hay joins avanzados
- subqueries
- agregaciones
- reportes complejos

---

# ¿Cuándo NO usar @Query?

Cuando Spring puede generar la consulta automáticamente.

---

# Regla importante

Primero:
👉 intentar Derived Query.

Solo usar `@Query`
si realmente es necesario.

---

# ¿Qué es IoC?

IoC significa:

```text
Inversion of Control
```

---

# ¿Qué significa eso?

Spring controla la creación de objetos.

---

# Antes (sin Spring)

```java
ClienteRepository repo =
        new ClienteRepository();
```

Nosotros creábamos manualmente.

---

# Ahora con Spring

Spring:
- crea objetos
- administra objetos
- conecta objetos
- controla ciclo de vida

---

# ¿Qué es Inyección de Dependencias?

Spring inyecta automáticamente
las dependencias necesarias.

---

# Ejemplo

```java
@Service
public class ClienteServiceImpl
        implements ClienteService {

    private final ClienteRepository clienteRepository;

    public ClienteServiceImpl(
            ClienteRepository clienteRepository) {

        this.clienteRepository = clienteRepository;
    }
}
```

---

# ¿Qué hace Spring aquí?

Spring:
- crea ClienteRepository
- crea ClienteServiceImpl
- conecta ambos automáticamente

---

# Beneficios de IoC y DI

## Menos acoplamiento

Las clases dependen menos entre sí.

---

## Código más limpio

Menos código manual.

---

## Más mantenible

Más fácil modificar.

---

## Más testeable

Más fácil hacer pruebas.

---

## Arquitectura profesional

Así trabajan proyectos enterprise reales.

---

# Buenas prácticas usadas en este proyecto

## Sí usamos

- Optional
- enums
- BigDecimal
- relaciones JPA
- FetchType.LAZY
- BaseEntity
- naming convention
- soft delete
- repositories limpios

---

# NO hacemos

- lógica de negocio en repository
- SQL innecesario
- queries redundantes
- duplicación de código
- EAGER innecesario

---

# ¿Por qué usamos BigDecimal?

Porque:
- Double pierde precisión
- dinero necesita exactitud

---

# Incorrecto

```java
Double total;
```

---

# Correcto

```java
BigDecimal total;
```

---

# ¿Por qué usamos enums?

Porque:
- evitamos strings mágicos
- evitamos números mágicos
- el código es más legible
- más mantenible
- más seguro

---

# Incorrecto

```java
estado = 1
```

No sabemos qué significa.

---

# Correcto

```java
EstadoVenta.BORRADOR
```

---

# ¿Por qué usamos BaseEntity?

Para evitar repetir:
- id
- fechaCreacion
- fechaActualizacion

en todas las entidades.

---

# ¿Qué es Soft Delete?

En vez de eliminar registros:

```sql
DELETE FROM Cliente
```

usamos:

```text
activo = false
```

---

# ¿Por qué?

Porque:
- mantenemos historial
- auditoría
- relaciones
- integridad del sistema

---

# Estado actual del proyecto

## Completado

### Entidades
- Cliente
- Producto
- Venta
- DetalleVenta
- Pago
- AplicacionPago
- PrecioCliente
- Usuario
- Ajuste

---

### Enums
- EstadoVenta
- EstadoPago
- RolUsuario
- TipoProducto
- CategoriaProducto
- ProcesoProducto
- TipoAjuste

---

### Repositories
- ClienteRepository
- ProductoRepository
- VentaRepository
- DetalleVentaRepository
- PagoRepository
- AplicacionPagoRepository
- PrecioClienteRepository
- UsuarioRepository
- AjusteRepository

---

# Próxima etapa

La siguiente capa será:

```text
service/
service/impl/
```

Ahí trabajaremos:
- lógica de negocio
- validaciones
- reglas del sistema
- cálculos
- transacciones
- coordinación entre repositories
- manejo de errores
- DTOs
- respuestas del sistema

---

# Objetivo del proyecto

El objetivo NO es solo hacer CRUD.

El objetivo es:
- aprender arquitectura profesional
- entender backend empresarial real
- escribir código limpio
- entender lógica de negocio
- construir un sistema mantenible
- trabajar como en un entorno real