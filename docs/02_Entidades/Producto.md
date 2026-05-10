# Producto

## ¿Qué es?
Representa los tipos de medias que vende la empresa.

## Datos principales
- codigo (ej: TB-VAR-FEL)
- nombre (ej: Tobillera Varón Felpa)
- tipo (TOBILLERA / TALONERA)
- categoria (VARON / DAMA / NIÑO)
- proceso (FELPA / LISO)
- precioBase
- activo

## Relación con el sistema
Un producto puede:
- estar en muchas ventas (a través de DetalleVenta)
- tener precios personalizados por cliente

## En base de datos
Tabla: Producto

## En el backend
Entidad JPA que representa los productos disponibles para venta.

## Uso en el sistema
- Se selecciona al crear una venta
- Se usa para calcular subtotales
- Se combina con cliente para obtener precio final

## Reglas importantes
- No se permite duplicar combinaciones de tipo + categoria + proceso
- Puede tener precio base, pero puede cambiar por cliente
- No se elimina (solo se desactiva)

## Relación con otras entidades
- DetalleVenta → OneToMany
- PrecioCliente → OneToMany

## Beneficios de este diseño
- Permite manejar productos estructurados
- Evita duplicados
- Permite precios personalizados
- Escalable para nuevos tipos de productos