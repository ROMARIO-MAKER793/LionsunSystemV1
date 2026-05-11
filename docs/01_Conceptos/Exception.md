#EXCEPTION GUIDE - LIONSUN

##¿Qué es una Exception?

Una Exception representa un error controlado dentro del sistema.

Ejemplos:

- cliente no encontrado
- venta inexistente
- pago inválido
- stock insuficiente

---

##¿Por qué usamos Exceptions?

Sin exceptions:

if(cliente == null){
    return null;
}

Problemas:

- código desordenado
- difícil mantenimiento
- errores silenciosos

---

Con Exceptions

throw new ClienteNotFoundException("Cliente no encontrado");

Ventajas:

- código limpio
- errores controlados
- mejor arquitectura
- mensajes claros

---

##Tipos de Exceptions

1. Técnicas

Errores del sistema:

- SQLException
- NullPointerException
- IOException

---

2. Business Exceptions

Errores del negocio:

- cliente no existe
- venta cerrada
- stock insuficiente

Estas son las que usamos principalmente.

---

BusinessException

Clase base de todas las exceptions del proyecto.

public class BusinessException extends RuntimeException

Objetivo:

- centralizar errores del negocio
- crear jerarquía limpia
- facilitar manejo global

---

Jerarquía usada

RuntimeException
      ↑
BusinessException
      ↑
ClienteNotFoundException

---

##¿Por qué RuntimeException?

Porque Spring Boot trabaja muy bien con unchecked exceptions.

Ventajas:

- menos código repetitivo
- mejor integración con Spring
- manejo global sencillo

---

serialVersionUID

private static final long serialVersionUID = 1L;

Se usa porque:

- Exception implementa Serializable
- elimina warnings del IDE
- mantiene compatibilidad de serialización

---

##¿Qué es serialización?

Proceso de convertir un objeto en:

- bytes
- JSON
- formato transportable

---

JSON Serialization

Muy usada en APIs REST.

Objeto Java ↔ JSON

Spring Boot usa Jackson automáticamente.

---

Objetivo del paquete exception

Centralizar:

- errores
- validaciones
- respuestas de fallo

---

Arquitectura usada

com.lionsun.exception

Actualmente contiene:

- BusinessException
- ClienteNotFoundException

Más adelante:

- ProductoNotFoundException
- VentaNotFoundException
- PagoNotFoundException
- GlobalExceptionHandler

---

GlobalExceptionHandler

Será el encargado de:

- capturar errores
- devolver respuestas limpias
- manejar códigos HTTP

Ejemplo:

{
  "message": "Cliente no encontrado",
  "status": 404
}

---

##Buenas prácticas usadas

- Exceptions específicas
- nombres claros
- herencia correcta
- manejo centralizado
- evitar RuntimeException genéricas

---

Objetivo arquitectónico

Lograr:

- backend profesional
- manejo robusto de errores
- arquitectura limpia
- mantenibilidad
- escalabilidad