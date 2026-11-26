# Angular 04.2 — Detalle individual de guía

Rama `feature/frontend-angular`. Se conserva el trabajo pendiente de Clientes y Guías. Solo GET; sin modificaciones Java, SQL, Flyway, autenticación, datos UX021-01 o reglas financieras. Sin commit ni push. Diseño corporativo existente, sin rediseño general.

## Inspección y contratos utilizados

| GET | Información y permisos |
|---|---|
| `/api/guias/{id}` | GuiaResponse completo: ID estable, número físico, clienteId, entrega, importes inicial/vigente, saldo, estado, origen, observaciones y anulación. ADMINISTRADOR, VENDEDOR, LECTOR |
| `/api/clientes/{id}` | Nombre real del cliente, sin deducirlo de su identificador. Los tres roles |
| `/api/clientes/{id}/credito?page=0&size=20` | CreditoResponse.creditoDisponibleTotal: saldo actual del cliente, separado del saldo de la guía. Los tres roles |
| `/api/clientes/{id}/cobranzas?page=n&size=20` | PaginaCobranzasResponse con pago, método, aplicaciones identificadas por guiaId, importe original/neto, compensaciones y reversión. Los tres roles |
| `/api/admin/clientes/{id}/movimientos-guias?guiaId=g&page=n&size=20` | MovimientosGuiasClienteResponse: ajustes de esa guía, actor, motivo, variación de obligación, fecha efectiva y registro. Solo ADMINISTRADOR y LECTOR |

GET `/api/guias?numero=NNNNNN` sigue siendo la búsqueda física de 04.1. La ruta nueva `/app/guias/:id` utiliza el ID de la respuesta, no convierte el número físico a identificador. Los seis dígitos permanecen visibles.

Relaciones inspeccionadas: Venta representa la guía y referencia Cliente/Usuario; Cobranza representa el ingreso de origen por cliente; Pago pertenece a Cobranza e informa método/fecha/monto; AplicacionPago vincula Pago con Venta y registra su operación/fecha efectiva. Compensaciones y reversiones se exponen en las consultas de cobranzas. Ajuste aporta los movimientos de obligación y se une con Operacion/Usuario para su registro y actor. HistorialCambio almacena antes/después, pero no dispone de un endpoint de auditoría completa por guía.

## Navegación y carga

- Enlaces desde el número de Guías 04.1 y desde las guías de la ficha de cliente.
- Regresar a Guías conserva su búsqueda/página aplicada en el servicio existente; al volver se consultan datos actuales. El detalle no sobrescribe ese contexto.
- Acceso a la ficha del cliente mediante su ruta ya implementada.
- Primero se lee la guía. Luego se consultan cliente, crédito, cobranzas y, cuando el rol lo permite, ajustes en paralelo. Son cinco GET iniciales para ADMINISTRADOR/LECTOR y cuatro para VENDEDOR, sin contar una eventual restauración inicial de sesión.
- Cargas y errores independientes. Un error de aplicaciones o ajustes no bloquea importe/saldo. Reintentar afecta únicamente a la sección. Actualizar ficha cancela/limpia secciones y vuelve a cargar desde la guía; reinicia sus páginas.
- Páginas independientes de cobranzas y ajustes; no hay recorridos automáticos de todas las páginas, consultas por aplicación ni sumas financieras en Angular.
- Cambio de guía, destrucción y logout cancelan peticiones. Logout y aviso de otra pestaña eliminan todos los datos. No se persisten resultados financieros.

## Resumen financiero y límites

Importe vigente y saldo pendiente proceden directamente de GuiaResponse y se muestran en PEN con dos decimales. El importe inicial se identifica como tal en Datos de registro. No se calcula aplicado mediante una resta. Saldo cero no se convierte en un estado Saldada inventado: se conserva Vigente/Anulada del backend.

El crédito se obtiene por cliente y se identifica expresamente como disponible, sin atribuirlo a la guía ni descontarlo del saldo. Un pago original de 170, una aplicación de 120 y un crédito de cliente de 50 siguen siendo tres conceptos diferentes.

### Aplicaciones

No existe endpoint de aplicaciones filtradas por guía. Se utiliza una página de cobranzas del cliente y se muestran solamente sus aplicaciones cuyo guiaId coincide. Esto es una vista parcial por página, no un historial global de la guía. Una página sin coincidencias no significa que nunca existieran pagos o aplicaciones: la interfaz lo explica y conserva Siguiente según hasNext.

El pago se muestra una vez por cobranza, con monto original, método, fecha y estado del pago. Debajo aparecen sus aplicaciones a esta guía con original/neto proporcionados por el servidor. Las compensaciones y la reversión se identifican de acuerdo con sus DTO. No se añaden ingresos por cada aplicación ni se computan totales de páginas.

No hay un estado independiente de aplicación en AplicacionConsultaResponse: no se inventa Activa, Revertida o Compensada. Se distingue el estado del pago de los importes y compensaciones de sus aplicaciones. El responsable de la cobranza no se presenta como autor supuesto de una aplicación posterior; cuando solo hay actorId se identifica como ID.

### Ajustes y auditoría

El repositorio de movimientos consulta Ajuste y Operacion: INICIAL, CORRECCION_CARGO, CORRECCION_ABONO y ANULACION. No incluye pagos/aplicaciones, snapshots antes/después ni correcciones básicas de fecha/docenas/observaciones. No se reconstruyen cambios de cliente ni auditoría a partir de saldos. VENDEDOR no envía la solicitud administrativa y ve una explicación del alcance de su perfil.

Fecha efectiva usa la fecha de negocio; fecha de registro usa el instante devuelto, presentado en Lima (UTC−05:00). Los nombres de actor/motivos proceden de la respuesta, no de la identidad autenticada como suposición.

Para una ficha completa se necesitarían contratos adicionales aprobados: aplicaciones paginadas por guiaId con información del pago, netos, compensaciones y reversiones; y eventos de auditoría de la guía que incluyan correcciones básicas/cambios disponibles con actor, motivo y fechas. Un aplicado consolidado requeriría una proyección backend explícita con semántica acordada. Esos contratos deben definir permisos, especialmente para VENDEDOR. No se han creado URLs, servicios ni cambios Java para simularlos.

## Archivos de este incremento

Nuevos: `frontend/src/app/guias/guia-detalle.ts`, `.html`, `.css`, `.model.ts`, `.spec.ts`; este informe.

Modificados:

- `guias.service.ts`: GET individual y consulta de ajustes con autorización específica.
- `guias.html`, `guias.spec.ts`: enlaces por ID y expectativas de navegación.
- `clientes/ficha-cliente.html`, `.model.ts`, `.spec.ts`: enlace a guía y proyección de metadatos de registro ya existentes en los DTO.
- `app.routes.ts`, `layout.ts`: ruta/título del detalle.
- `dev/clientes-chrome.tests.mjs`: modo `--detalle-guias` y adaptación de los selectores al enlace de guía ahora válido.

No se eliminan archivos ni se modifica el comportamiento de escrituras de Clientes.

## Verificación ejecutada

```powershell
# Desde frontend
npm.cmd run build
npm.cmd test
# Desde la raíz, con Angular local disponible
node dev/clientes-chrome.tests.mjs --detalle-guias
```

- Compilación de producción aprobada en 34.313 s, 446.54 kB iniciales, sin errores TypeScript.
- Suite completa: 210 pruebas aprobadas, cero fallos y cero omitidas, en 40.24 s. Incluye 30 nuevas de detalle y las suites previas de Inicio, Clientes, autenticación y Guías.
- Chrome aprobado en 1280, 375 y 320 px: apertura por ID desde Guías y Clientes, ceros iniciales, ocho importes/saldos simulados, pago/aplicación/crédito separados, actor/registro de ajustes, regreso con búsqueda, navegación móvil y ausencia de formularios/almacenamiento persistente.
- Todas las solicitudes API de Chrome se interceptan con fixtures. Cero escrituras simuladas; ningún acceso al backend o SQL. No confundir esa prueba con validación de datos persistentes.
- `git diff --check` y sintaxis del ensayo Chrome aprobados. Sin modificaciones en backend ni autenticación.

## Comprobación real UX021-01

El propietario confirmó previamente las búsquedas reales de 04.1. La nueva ficha y sus asociaciones no se han comprobado automáticamente contra el backend real: las herramientas no disponen de la sesión de Chrome del propietario. No se solicitaron credenciales en el chat y no se realizaron escrituras.

| Guía | Importe esperado | Saldo esperado | Aplicaciones representativas a verificar |
|---|---:|---:|---|
| 970001 | 100.00 | 100.00 | Sin pagos del cliente |
| 970002 | 200.00 | 120.00 | Aplicación 80.00 |
| 970003 | 150.00 | 0.00 | Guía saldada sin reinterpretar estado |
| 970004 | 300.00 | 0.00 | Dos pagos, 100.00 y 200.00 |
| 970005 | 120.00 | 0.00 | Pago original 170.00, aplicado 120.00, crédito del cliente 50.00 |
| 970006 | 40.00 | 40.00 | Sin nuevas aplicaciones |
| 970007 | 60.00 | 60.00 | Sin nuevas aplicaciones |
| 970008 | 80.00 | 80.00 | Sin nuevas aplicaciones |

Son valores esperados del escenario aprobado, no nuevas mediciones reales. La confirmación de la ficha real permanece pendiente de revisión del propietario.

## Prueba manual en Chrome

1. Iniciar sesión normalmente. Abrir Guías, buscar cada número y pulsarlo. En Network: GET de guía por ID, cliente, crédito, cobranzas y ajustes solo si el rol lo permite. No debe haber POST/PUT/PATCH desde la ficha.
2. Contrastar los ocho casos de la tabla. Revisar especialmente 970002, 970004 y 970005 sin sumar pago/aplicaciones/crédito entre sí.
3. Distinguir fecha efectiva de registro. Las reversiones/compensaciones solo aparecen si las devuelve la API; no generarlas para esta prueba.
4. Probar páginas de cobranzas sin coincidencias; avanzar manualmente cuando hasNext lo permita. Revisar que no se afirme ausencia global de aplicaciones.
5. Volver a Guías y comprobar su criterio/página; abrir también desde la ficha de cliente y usar el acceso al cliente asociado.
6. Probar ADMINISTRADOR, LECTOR y VENDEDOR. Para este último no debe existir un GET administrativo de movimientos.
7. Usar 1280/375/320 px, teclado, errores/reintentos de lectura y logout. No editar las guías ni ejecutar el generador.

04.3 permanece sin implementar. Creación/corrección/anulación y pagos requieren autorización y revisión específica de sus reglas; esta ficha no ofrece dichas acciones.
