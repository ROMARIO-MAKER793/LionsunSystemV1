# Venta

## ¿Qué es?
Representa una guía de venta registrada en el sistema.

## Datos principales
- numeroGuia
- estado
- estadoPago
- total
- totalPagado
- fechaOperacion
- editableHasta

## Relación con el sistema
Una venta:
- pertenece a un cliente
- pertenece a un usuario
- tendrá múltiples detalles de venta
- puede recibir múltiples pagos

## En base de datos
Tabla: Venta

## En el backend
Entidad JPA conectada con la tabla Venta.

Hereda:
- id
- fechaCreacion
- fechaActualizacion

desde BaseEntity.

## Uso en el sistema
- Registrar guías
- Controlar deuda
- Confirmar ventas
- Registrar pagos parciales
- Consultar historial

## Reglas importantes
- numeroGuia debe ser único
- La venta puede estar:
  - BORRADOR
  - CONFIRMADA
  - CANCELADA
- Puede editarse solo hasta cierto tiempo
- Puede tener deuda pendiente

## Relación con otras entidades
- Cliente → ManyToOne
- Usuario → ManyToOne
- DetalleVenta → OneToMany
- AplicacionPago → OneToMany

## Beneficios de este diseño
- Mantiene historial completo
- Permite pagos parciales
- Permite auditoría
- Permite control de deuda
- Evita pérdida de información