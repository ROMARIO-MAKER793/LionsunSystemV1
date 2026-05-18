##🧩 4. FLUJO PROFESIONAL DE UN MÉTODO SERVICE
Todos los métodos siguen este orden:
#1. VALIDACIÓN
Se valida si los datos son correctos.
Ejemplos:
existe cliente
documento duplicado
producto válido
#2. CONSULTA A BASE DE DATOS
Uso de Spring Data JPA:
Java
repository.findById(id)
Con Optional:
Java
.orElseThrow(() -> new BusinessException("No encontrado"))
#3. REGLA DE NEGOCIO
Se aplican reglas del sistema antes de persistir.
#4. MAPEO REQUEST → ENTITY
Se convierte DTO a entidad:
Java
Entity entity = mapper.toEntity(request);
#5. PERSISTENCIA
Se guarda en base de datos:
Java
repository.save(entity);
#6. MAPEO ENTITY → RESPONSE
Se convierte la entidad a DTO de salida:
Java
return mapper.toResponse(entity);
⚠️ 5. REGLA FUNDAMENTAL
Nunca se debe devolver una ENTITY al frontend
Siempre usar:
Request DTO
Response DTO
🧠 6. OPTIONAL (JAVA)
Evita NullPointerException.
Java
repository.findById(id)
    .orElseThrow(() -> new BusinessException("No encontrado"));
📌 SIGNIFICADO:
Existe → continúa flujo
No existe → lanza excepción
#🚨 7. BUSINESS EXCEPTION
Excepción personalizada del sistema.
Se usa cuando:
entidad no encontrada
reglas de negocio inválidas
validaciones fallidas
Java
throw new BusinessException("Error de negocio");
#🧠 8. MAPPER (DTO CONVERSION)
Convierte entre capas:
Entity → Response DTO
Request DTO → Entity
Java
mapper.toEntity(request);
mapper.toResponse(entity);
📌 BENEFICIOS
✔ elimina set/get manual (boilerplate)
✔ centraliza transformaciones
✔ reduce errores
✔ código más limpio
#🧠 9. SPRING DATA JPA QUERY METHODS
Spring genera queries automáticamente desde el nombre del método.
Ejemplos:
Java
findByCodigo()
existsByDocumento()
findByActivoTrue()
findByTipo()
📌 CONCEPTO
No se escribe SQL
Spring interpreta el método
genera la query automáticamente
#🔄 10. FLUJO COMPLETO PROFESIONAL
Validación
Query repository
Regla de negocio
Mapper request → entity
Save en DB
Mapper entity → response
Return
#🏗️ 11. ARQUITECTURA LIMPIA
Controller → API
Service → lógica de negocio
Repository → acceso a datos
Mapper → transformación
DTO → comunicación
#🧠 12. REGLA DE ORO
El frontend nunca debe ver entidades
Solo DTOs:
Request DTO
Response DTO
#🚀 13. RESUMEN FINAL
El Service Implement es el cerebro del backend:
✔ organiza la lógica
✔ aplica reglas
✔ mantiene orden entre capas
✔ evita acoplamiento
✔ hace el sistema escalable y profesional