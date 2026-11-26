# Angular 03.2 — Ficha de cliente

Incremento de lectura en `feature/frontend-angular`. Conserva los cambios locales de Angular 03.1. No modifica Java, SQL, Flyway, autenticación ni datos comerciales. Sin commit ni push.

## Contratos inspeccionados

Todos los endpoints son GET y admiten ADMINISTRADOR, VENDEDOR y LECTOR conforme a los servicios vigentes. La autorización efectiva sigue en Spring Security.

| Ruta | Contrato utilizado |
|---|---|
| `/api/clientes/{id}` | `ClienteResponse`: nombre, documento, teléfono, dirección, estado y fechas administrativas |
| `/api/clientes/{id}/estado-cuenta` | `EstadoCuentaResponse`: deuda, crédito, guías pendientes, importe vigente, total aplicado y último pago vigente |
| `/api/clientes/{id}/guias?page=0&size=20` | `PaginaGuiasResponse`: `content`, `page`, `size`, `hasNext`; numeración textual, fecha, importe vigente, saldo y estado |
| `/api/clientes/{id}/cobranzas?page=0&size=20` | `PaginaCobranzasResponse`: pago original, método, aplicaciones, compensaciones y reversión |
| `/api/clientes/{id}/credito?page=0&size=20` | `CreditoResponse`: saldo total y pagos fuente con original, aplicado neto y disponible |
| `/api/clientes/{id}/credito/movimientos?page=0&size=20` | `MovimientosCreditoResponse`: eventos originales paginados, no deltas de crédito |

Se conserva `/api/clientes` para el listado, con `nombre` parcial y `dni` exacto.

## Comportamiento

- El nombre de cada fila abre `/app/clientes/:id`; no se crean enlaces a detalles de guía inexistentes.
- Datos, resumen y primera página de guías se consultan en paralelo: tres GET iniciales.
- Pagos añade un GET al visitarlo; Crédito añade dos GET independientes. Datos reutiliza la consulta inicial.
- Volver a una pestaña conserva su respuesta durante la vida de la ficha. No existe caché persistente ni reutilización entre clientes.
- Actualizar ficha vuelve a consultar las secciones ya visitadas. Cada error recuperable permite reintentar únicamente su sección.
- La paginación usa `hasNext`, sin inventar totales. Las fuentes de crédito y sus eventos tienen páginas independientes.
- Cambiar de ID cancela peticiones y borra datos anteriores. Logout, expiración y aviso de otra pestaña limpian toda la ficha y los filtros recordados.
- Los filtros y la página del listado se recuerdan solo en memoria durante la navegación Angular. Una recarga completa no conserva esa preferencia.
- Fechas de negocio sin conversión de día; fechas administrativas en UTC−05:00. Importes PEN con dos decimales, sin cálculos de saldo en Angular.

## Límites del contrato

- `GuiaResponse` no incluye total aplicado por guía. Se muestran importe vigente y saldo, y se informa de la ausencia del aplicado individual. No se calcula una resta alternativa ni se suman aplicaciones de páginas incompletas.
- Los totales vigente/aplicado de estado de cuenta corresponden a la cuenta completa, no a la página de guías visible.
- El último pago excluye pagos revertidos y se ordena por fecha de pago e ID según el backend. No es una aplicación de crédito.
- El historial de crédito incluye ingresos, aplicaciones, compensaciones y reversiones originales. Sus importes no se suman como ingresos ni como cambios de saldo.
- Los eventos de crédito exponen `guiaId`, pero no `numeroGuia`. Se identifica explícitamente como ID; la pestaña Guías sí utiliza la numeración real con sus ceros. No se añaden consultas por cada movimiento para completar ese campo.
- Los GET independientes no constituyen una instantánea transaccional conjunta. Actualizar permite renovar la información tras cambios externos.
- No se encontró el prototipo HTML original de Clientes; se utiliza el diseño corporativo existente, sin afirmar una reproducción exacta.

## Verificación reproducible

Desde `frontend`:

```powershell
npm.cmd run build
npm.cmd test
```

Desde la raíz, con Angular ya disponible en localhost:4200:

```powershell
node dev/clientes-chrome.tests.mjs
```

El ensayo de Chrome crea un perfil aislado e intercepta todas las solicitudes API con respuestas simuladas. Comprueba escritorio y 375/320 px, teclado, pestañas, filtros y ausencia de almacenamiento persistente. No valida por sí mismo los datos de SQL ni escribe en el backend.

## Validación real UX021-01

En Chrome, iniciar sesión normalmente, abrir Clientes y buscar `UX021-01`. Abrir cada nombre y contrastar las pestañas con Network. No volver a ejecutar el generador.

| Cliente | Comprobación contra API real |
|---|---|
| A | Deuda S/ 100.00; Pagos vacío |
| B | Deuda S/ 120.00; pago original S/ 80.00 |
| C | Saldo de guía S/ 0.00; sin guías pendientes. El estado contractual puede seguir siendo VIGENTE: no se inventa SALDADA como estado del backend |
| D | Dos pagos originales, Efectivo y Yape; no contar aplicaciones como nuevos pagos |
| E | Crédito S/ 50.00 en resumen y fuentes; deuda y crédito separados |
| F | Tres guías pendientes; deuda S/ 180.00 |

Resultados ejecutados el 26/11/2026:

- Compilación de producción aprobada: 386.90 kB iniciales, sin errores TypeScript; última compilación en 25.766 s.
- Suite completa: 110 pruebas aprobadas, cero fallos y cero omitidas, en 30.42 s; incluye 32 pruebas de ficha. Hubo un intento previo que no llegó a iniciar el worker de Vitest; la repetición por separado pasó sin ampliar timeouts ni cambiar recursos.
- Chrome headless aprobado en 1280, 375 y 320 px con HTTP completamente simulado: ficha desde listado, cuatro pestañas, teclado/foco, ceros iniciales, deuda/crédito separados, regreso con filtros y sin solicitudes repetidas ni almacenamiento persistente.
- La comprobación de los saldos reales A–F está pendiente de confirmación del propietario. No se dispuso de una sesión HTTP autenticada reutilizable por las herramientas y no se solicitaron credenciales en el chat. La confirmación previa de seis filas en Angular 03.1 no equivale a validar los seis estados de cuenta de Angular 03.2.

Probar también volver al listado, recargar una ficha por URL, cambiar de cliente, menú móvil, pestañas con flechas/Home/End, desconexión con reintento y cierre de sesión. En Network, volver a una pestaña ya cargada no debe repetir su GET; no debe haber escrituras comerciales.

## Fuera del incremento

Creación/edición de clientes quedan para un incremento expresamente autorizado, como Angular 03.3. Registro de pagos, aplicaciones de crédito y módulos completos Guías/Cobranzas/Reportes permanecen pendientes; no se implementan aquí.
