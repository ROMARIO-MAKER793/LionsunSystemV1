# BaseEntity

## ¿Qué es?
Es una clase base abstracta en JPA que permite reutilizar atributos comunes en todas las entidades.

## ¿Para qué sirve?
Evita repetir campos como:
- fecha_creacion
- fecha_actualizacion

## ¿Cómo funciona?
Se usa la anotación @MappedSuperclass para que las entidades hijas hereden sus atributos sin crear una tabla en la base de datos.

## ¿Por qué es abstract?
Porque no representa una entidad real, solo sirve como base para otras clases.

## Automatización
Se usan:
- @PrePersist → asigna fecha de creación automáticamente
- @PreUpdate → asigna fecha de actualización automáticamente

## En este proyecto
Se usa para:
- manejar auditoría básica
- evitar duplicación de código
- mantener consistencia en todas las tablas

## Beneficios
- Código limpio
- Menos errores
- Fácil mantenimiento