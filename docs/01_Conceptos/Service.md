# 🔥 SERVICE LAYER - ARQUITECTURA DEL SISTEMA

## 📌 Objetivo de la capa Service

La capa Service contiene la lógica de negocio del sistema.

No es CRUD puro, sino que representa reglas reales del negocio como:

- validaciones
- procesos transaccionales
- cálculos
- flujo de operaciones
- reglas entre entidades

---

## 🧠 Principio clave

> El Service NO debe exponer la base de datos directamente  
> El Service NO debe contener lógica de presentación  
> El Service SÍ contiene la lógica del negocio

---

## 📦 Estructura de paquetes

---

## 🧩 Organización de Services

Cada entidad principal tiene su Service:

### 👤 Cliente
- Registro de clientes
- Activación / desactivación
- Consultas

### 📦 Producto
- Registro de productos
- Consulta por tipo, categoría
- Activación / desactivación
- Búsqueda

### 👨‍💻 Usuario
- Gestión de usuarios del sistema
- Roles
- Activación / desactivación

### 🧾 Venta
- Registro de ventas (core del sistema)
- Estados de venta
- Cálculo de totales
- Relación con cliente, usuario y productos

### 💰 Pago
- Registro de pagos
- Control de montos
- Consultas por cliente y fechas

### 🔗 AplicacionPago
- Relación entre pago y venta
- Distribución de montos
- Control de deuda

### 💵 PrecioCliente
- Precio personalizado por cliente y producto
- Reglas de prioridad sobre precio base

### ⚙️ Ajuste
- Correcciones de ventas
- Descuentos
- Devoluciones
- Ajustes manuales

---

## 🔥 Reglas importantes de diseño

### ✔️ Separación de responsabilidades
- Service = lógica de negocio
- Repository = acceso a datos
- Controller = entrada/salida HTTP

---

### ✔️ No lógica en Controller
El controller solo debe:
- recibir request
- llamar service
- devolver response

---

### ✔️ Service no debe exponer entidades directamente (ideal)
Se recomienda trabajar con DTOs para evitar acoplamiento.

---

## 🔥 Flujo general del sistema

---

## ⚠️ Reglas de negocio importantes

- No borrar datos físicos (soft delete con `activo`)
- Validar existencia antes de operar
- Usar enums para estados
- Evitar strings mágicos (1,2,3, etc.)
- Mantener consistencia entre entidades relacionadas

---

## 🚀 Beneficio del diseño Service

- Código más limpio
- Fácil mantenimiento
- Escalable
- Separación clara de responsabilidades
- Menos errores en lógica de negocio