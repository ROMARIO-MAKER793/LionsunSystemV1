# PrecioCliente

## ¿Qué es?
Representa el precio personalizado que tiene un producto para un cliente específico.

## Problema que resuelve
No todos los clientes compran al mismo precio.

Esta entidad permite:
- precios especiales
- precios mayoristas
- descuentos personalizados
- mantener historial consistente

## Ejemplo real

| Cliente | Producto | Precio |
|---|---|---|
| Pedro | Tobillera Felpa | 32 |
| Juan | Tobillera Felpa | 30 |

## Relación con el sistema
Un cliente:
- puede tener muchos precios personalizados

Un producto:
- puede tener precios distintos según el cliente

## Tipo de relación
- Cliente → OneToMany
- Producto → OneToMany
- PrecioCliente → ManyToOne

## En base de datos
Tabla: PrecioCliente

## En el backend
Entidad JPA que conecta:
- Cliente
- Producto
- Precio personalizado

## Uso en el sistema
Cuando se crea una venta:
1. se selecciona el cliente
2. se selecciona el producto
3. el sistema busca automáticamente el precio correspondiente

## Reglas importantes
- un cliente no puede tener dos precios para el mismo producto
- el precio se guarda al momento de vender
- modificar precios futuros no altera ventas antiguas

## Beneficios de este diseño
- flexibilidad comercial
- historial consistente
- evita errores manuales
- permite automatización de precios