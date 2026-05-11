#DTO GUIDE - LIONSUN

##¿Qué es un DTO?

DTO significa:

Data Transfer Object

Es un objeto que se utiliza para transportar información entre capas del sistema.

Principalmente:

Frontend ↔ Controller ↔ Service

---

##¿Por qué usamos DTOs?

NO es buena práctica exponer directamente las entidades ("Entity") al frontend.

Ejemplo incorrecto:

return cliente;

Problemas:

- Expones campos sensibles
- Acoplas la base de datos al frontend
- Riesgo de seguridad
- Difícil mantenimiento

---

Solución: DTO

Los DTOs permiten:

- controlar qué datos se envían
- controlar qué datos se reciben
- separar lógica de negocio de transporte de datos
- mejorar seguridad
- mantener arquitectura limpia

---

##Tipos de DTO usados en el proyecto

1. Request DTO

Representa datos que llegan desde el frontend.

Ejemplo:

ClienteCreateRequest

Uso:

- POST
- PUT
- PATCH

Ejemplo JSON:

{
  "nombre": "Robert",
  "numeroDocumento": "12345678"
}

---

2. Response DTO

Representa datos que el backend devuelve al frontend.

Ejemplo:

ClienteResponse

Ejemplo JSON:

{
  "id": 1,
  "nombre": "Robert"
}

---

##¿Por qué separar Create y Update?

CreateRequest

Se usa para registrar.

Ejemplo:

- NO necesita ID
- algunos campos pueden ser obligatorios

---

UpdateRequest

Se usa para actualizar.

Ejemplo:

- requiere ID
- validaciones distintas
- algunos campos opcionales

---

Arquitectura usada

com.lionsun.dto
   ├── request
   └── response

---

Flujo real en Spring Boot

Entrada

Frontend JSON
      ↓
Request DTO
      ↓
Controller
      ↓
Service

---

Salida

Entity
      ↓
Response DTO
      ↓
JSON
      ↓
Frontend

---

##¿Por qué NO devolver Entities?

Porque una Entity:

- representa base de datos
- tiene relaciones JPA
- puede provocar LazyInitializationException
- puede exponer información innecesaria

---

Conceptos importantes

Serialización

Proceso de convertir:

- Objeto Java → JSON

---

Deserialización

Proceso de convertir:

- JSON → Objeto Java

Spring Boot usa Jackson automáticamente para esto.

---

BigDecimal en DTOs

Todo valor monetario debe usar:

BigDecimal

NO usar:

Double

Porque Double produce errores de precisión decimal.

---

##Buenas prácticas usadas

- DTOs separados por responsabilidad
- nombres explícitos
- arquitectura limpia
- separación Request/Response
- uso de enums
- evitar exposición de Entities

---

Objetivo arquitectónico

Mantener:

- desacoplamiento
- seguridad
- mantenibilidad
- escalabilidad
- código limpio