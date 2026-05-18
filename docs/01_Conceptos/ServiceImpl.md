# SERVICE IMPLEMENT (Spring Boot - Capa de Negocio)

## 🎯 ¿Qué es el Service Implementation?

El `ServiceImpl` es la capa donde vive la **lógica de negocio real** del sistema.

Aquí NO se expone la base de datos directamente ni las entidades al frontend.

---

## 🧠 RESPONSABILIDADES DEL SERVICE

En esta capa se realiza:

- Validaciones de negocio
- Control de flujo del sistema
- Coordinación entre Repository y Mapper
- Manejo de excepciones
- Aplicación de reglas del dominio
- Transacciones seguras

---

## 🔥 ANOTACIONES CLAVE

### @Service
Define la clase como componente de Spring.

### @Transactional
Garantiza consistencia de datos:

- Si algo falla → ROLLBACK automático
- Si todo va bien → COMMIT

📌 Uso:
Se coloca a nivel de clase para aplicar a todos los métodos.

---

### @RequiredArgsConstructor (Lombok)

Genera automáticamente el constructor para:

- dependencias `final`
- inyección por constructor

📌 Ejemplo:

```java
private final ClienteRepository clienteRepository;
private final ClienteMapper clienteMapper;