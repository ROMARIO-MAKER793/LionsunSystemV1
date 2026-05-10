# Cliente

## ¿Qué es?
Representa a un cliente de la empresa que compra productos.

## Datos principales
- documento (DNI o RUC)
- nombre
- telefono
- direccion
- activo

## Relación con el sistema
Un cliente puede:
- tener muchas ventas (1:N)
- tener muchos pagos (1:N)
- tener precios personalizados por producto

## En base de datos
Tabla: Cliente

## En el backend
Entidad JPA que se conecta con la tabla Cliente.

## Uso en el sistema
- Se selecciona al crear una venta
- Se usa para calcular deuda
- Se usa para registrar pagos

## Reglas importantes
- No se elimina (solo se desactiva)
- Puede tener múltiples guías (ventas)
- Puede tener deuda acumulada

## Relación con otras entidades
- Venta → ManyToOne
- Pago → ManyToOne
- PrecioCliente → OneToMany

## Beneficios de este diseño
- Permite controlar deuda por cliente
- Permite historial completo
- Evita pérdida de información