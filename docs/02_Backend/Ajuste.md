# Ajuste

## ¿Qué es?
Representa movimientos correctivos o compensatorios dentro del sistema financiero.

## Problema que resuelve
En sistemas reales:
- ocurren devoluciones
- descuentos
- errores de registro
- saldos a favor

Modificar directamente ventas o pagos rompe:
- auditoría
- historial
- trazabilidad

Por eso se usan ajustes.

## Tipos de ajuste
- DEVOLUCION
- DESCUENTO
- SALDO_A_FAVOR
- CORRECCION

## Relación con el sistema
Un cliente:
- puede tener muchos ajustes

Una venta:
- puede tener ajustes asociados

## Tipo de relación
- Cliente → OneToMany
- Venta → OneToMany
- Ajuste → ManyToOne

## En base de datos
Tabla: Ajuste

## En el backend
Entidad JPA que representa movimientos financieros adicionales.

## Uso en el sistema
Se utiliza para:
- corregir deuda
- registrar devoluciones
- aplicar descuentos
- mantener historial consistente

## Reglas importantes
- no reemplaza pagos
- no modifica ventas originales
- mantiene historial financiero
- permite auditoría

## Beneficios de este diseño
- sistema más profesional
- evita pérdida de historial
- mantiene trazabilidad
- facilita auditoría contable
- evita inconsistencias