# Usuario

## ¿Qué es?
Representa a una persona que puede ingresar al sistema.

## Tipos de usuario
- ADMIN
- VENDEDOR

## Datos principales
- nombre
- username
- passwordHash
- rol
- activo

## Relación con el sistema
Un usuario:
- puede registrar muchas ventas

## Tipo de relación
- Usuario → OneToMany
- Venta → ManyToOne

## En base de datos
Tabla: Usuario

## En el backend
Entidad JPA utilizada para autenticación y control de acceso.

## Uso en el sistema
- iniciar sesión
- registrar ventas
- controlar permisos
- auditoría de operaciones

## Seguridad
La contraseña:
- NO se guarda directamente
- se almacena usando hash BCrypt

## Reglas importantes
- username único
- usuario puede desactivarse
- no se eliminan usuarios por auditoría

## Beneficios de este diseño
- seguridad
- trazabilidad
- control de acceso
- auditoría de operaciones