# DetalleVenta

## ¿Qué es?
Representa cada producto vendido dentro de una venta.

## Datos principales
- cantidad
- precioUnitario
- subtotal

## Relación con el sistema
Un detalle de venta:
- pertenece a una venta
- pertenece a un producto

## En base de datos
Tabla: detalle_venta

## En el backend
Entidad JPA conectada con la tabla detalle_venta.

Hereda:
- id
- fechaCreacion
- fechaActualizacion

desde BaseEntity.

## Uso en el sistema
- Registrar productos vendidos
- Calcular total de la venta
- Mantener historial de precios
- Consultar productos por guía

## Reglas importantes
- Una venta puede tener múltiples detalles
- Cada detalle representa un producto
- El precioUnitario se guarda históricamente
- subtotal = cantidad × precioUnitario

## Relación con otras entidades
- Venta → ManyToOne
- Producto → ManyToOne

## Beneficios de este diseño
- Permite múltiples productos por venta
- Mantiene historial real de precios
- Evita inconsistencias futuras
- Facilita reportes y auditoría