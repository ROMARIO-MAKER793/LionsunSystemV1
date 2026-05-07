# Pago

## ¿Qué es?
Representa un pago realizado por un cliente.

El pago puede ser:
- efectivo
- yape
- transferencia

También puede tener evidencia (voucher o captura).

---

## Datos principales

- monto
- metodo
- imagenUrl
- codigoUnico
- fechaPago

---

## Relación con el sistema

Un pago:
- pertenece a un cliente
- puede registrarlo un usuario
- puede aplicarse a múltiples ventas

---

## En base de datos

Tabla: Pago

---

## En el backend

Entidad JPA conectada con la tabla Pago.

Hereda:
- id
- fechaCreacion
- fechaActualizacion

desde BaseEntity.

---

## Uso en el sistema

- Registrar pagos de clientes
- Registrar cobranzas
- Aplicar pagos a ventas pendientes
- Controlar deuda
- Guardar vouchers

---

## Reglas importantes

- Un pago puede pagar varias ventas
- Un pago puede ser parcial
- El código único evita duplicados
- fechaPago representa la fecha real del pago

---

## Relación con otras entidades

- Cliente → ManyToOne
- Usuario → ManyToOne
- AplicacionPago → OneToMany

---

## Beneficios de este diseño

- Permite pagos parciales
- Permite historial financiero
- Permite auditoría
- Evita pagos duplicados
- Permite evidencia de pago