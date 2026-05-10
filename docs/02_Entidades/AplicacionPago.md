# AplicacionPago

## ¿Qué es?

Representa la aplicación de un pago sobre una venta.

Permite distribuir un pago entre múltiples ventas.

---

## Datos principales

- montoAplicado

---

## Relación con el sistema

Una aplicación:
- pertenece a un pago
- pertenece a una venta

---

## En base de datos

Tabla: AplicacionPago

---

## En el backend

Entidad JPA conectada con la tabla AplicacionPago.

Hereda:
- id
- fechaCreacion
- fechaActualizacion

desde BaseEntity.

---

## Uso en el sistema

- Aplicar pagos a ventas
- Controlar deuda restante
- Permitir pagos parciales
- Permitir historial financiero

---

## Reglas importantes

- Un pago puede aplicarse a muchas ventas
- Una venta puede recibir muchos pagos
- montoAplicado representa cuánto dinero del pago fue usado en esa venta

---

## Relación con otras entidades

- Pago → ManyToOne
- Venta → ManyToOne

---

## Beneficios de este diseño

- Permite pagos parciales
- Permite múltiples pagos por venta
- Permite múltiples ventas por pago
- Mantiene consistencia financiera
- Escalable para ERP real