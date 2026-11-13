# LionsunSystemV1 — Requisitos funcionales consolidados del MVP

Fecha: 10 de noviembre de 2026. Estado: cierre funcional y preparación; implementación pendiente de aprobación.

## 1. Propósito, precedencia y alcance

Sistema interno de guías físicas entregadas, cuentas por cobrar y cobranzas. Mantener Java 17, las versiones actuales del proyecto, Spring Boot, Spring Data JPA, SQL Server, Maven y monolito por capas.

Este documento consolida las decisiones definitivas del propietario. Prevalece sobre las alternativas y preguntas abiertas de [DIAGNOSTICO_LIONSUN_V1.md](DIAGNOSTICO_LIONSUN_V1.md), que permanece intacto como diagnóstico histórico. La arquitectura y ejecución propuestas se detallan en [PLAN_IMPLEMENTACION_LIONSUN.md](PLAN_IMPLEMENTACION_LIONSUN.md).

La entrega actual solo autoriza estos dos Markdown. No autoriza cambios de código, configuración, dependencias, esquema o datos ni acceso a bases reales.

Fuera del MVP: inventario, producción, colores/tallas/cantidades obligatorias, pedidos previos, facturación electrónica, arqueo, entrega física de efectivo, verificación bancaria formal, promesas de pago, morosidad por vencimientos inexistentes, devoluciones completas y créditos comerciales sin dinero de origen. No introducir microservicios, mensajería distribuida o CQRS complejo.

## 2. Matriz de decisiones confirmadas

| ID | Tema | Decisión definitiva | Consecuencia verificable |
|---|---|---|---|
| GUI-01 | Entidad | Reutilizar `Venta` como guía entregada | Conservar identidad técnica y relaciones útiles |
| GUI-02 | Registro | Después de entrega, sin borrador obligatorio | La guía nace con deuda, sin confirmación posterior requerida |
| GUI-03 | Número | Manual, cadena de seis dígitos; preservar ceros | `000123` válido; no generar ni convertir a entero |
| GUI-04 | Unicidad | Global provisional; verificar continuidad de talonarios antes de restricciones irreversibles | Sin duplicados nuevos; no resolver colisiones inventando números |
| GUI-05 | Anulación | El número anulado permanece reservado | No reutilizar número de guía anulada |
| GUI-06 | Datos | Cliente, número, entrega, importe y vendedor obligatorios en nuevas; observaciones opcionales | No depender del catálogo |
| GUI-07 | Importe | Nuevas mayores que cero; PEN, dos decimales | `BigDecimal`; sin saldos negativos ni redondeo silencioso de importes inválidos |
| GUI-08 | Deuda | Nace en entrega real | Antigüedad desde entrega, no desde registro técnico |
| SEG-01 | Roles | Solo `VENDEDOR` y `ADMINISTRADOR` | No mantener un tercer rol `ADMIN` como rol de negocio |
| SEG-02 | Consulta | Todos los vendedores autenticados ven deudas de todos los clientes | No filtrar lectura por propiedad de guía |
| SEG-03 | Actor | Obtener de autenticación | No confiar actor/rol enviado por request |
| COR-01 | Vendedor | Corrige sus guías sin pagos con motivo e historial | No corrige guías ajenas |
| COR-02 | Antecedente de pago | Si alguna vez hubo pagos, solo administrador corrige importe, aunque se hayan revertido | No decidir autorización mirando solo saldo o aplicaciones vigentes |
| COR-03 | Administrador | Corrige guías de cualquier vendedor con invariantes | El rol no omite validaciones financieras |
| CLI-01 | Cliente equivocado con pagos | Solo administrador; liberar vigentes al cliente original y reasignar guía | No mover pagos ni créditos al cliente nuevo; todo atómico |
| COB-01 | Métodos | Efectivo, Yape, Plin y transferencia BCP | Cada pago tiene un método y origen trazable |
| COB-02 | Cobranza | Puede agrupar varios pagos y métodos | Identificar cada pago para reversión individual |
| COB-03 | Parciales | Admitir pagos completos y parciales | Estado financiero derivado de movimientos |
| APL-01 | Distribución | Pago a varias guías del mismo cliente | Nunca aplicaciones vigentes entre clientes distintos |
| APL-02 | Predeterminada | FIFO por entrega real más antigua | Desempate determinista |
| APL-03 | Manual | Vendedor elige guías e importes exactos | No redistribuir silenciosamente una selección inválida |
| APL-04 | Límites | No exceder deuda ni disponible; prevenir carreras/reintentos | Validación, transacción, bloqueos e idempotencia |
| CRE-01 | Origen | Solo remanentes de pagos reales vigentes | No crear crédito por ajuste comercial |
| CRE-02 | Consumo | Nunca automático; guía e importe elegidos expresamente | Cobrar no consume créditos previos por sorpresa |
| CRE-03 | Orden | Pagos originales más antiguos primero; desempate estable | Conservar trazabilidad del pago fuente |
| CRE-04 | Contabilidad | Aplicar crédito no es otro pago ni ingreso | No aumentar cobranza bruta al reutilizar |
| COR-04 | Reducción con pagos | Liberar aplicaciones más recientes primero; compensar sin borrar | Exceso disponible al mismo cliente; operación atómica |
| AUT-01 | Solicitud | Pendiente o rechazada no modifica saldos | Separar solicitud de ejecución |
| AUT-02 | Administrador | Puede anular/revertir directamente con motivo y auditoría | No exigir solicitud ficticia de vendedor |
| AUT-03 | Vendedor | Solicita anulación/reversión y espera resolución | No ejecutar mediante rutas antiguas directas |
| ANU-01 | Efecto | Anular libera vigentes como crédito del mismo cliente | Guía sin deuda vigente; pago no invalidado |
| REV-01 | Efecto | Revertir invalida pago y sus aplicaciones vigentes | No dejar crédito procedente de pago revertido |
| REV-02 | Individualidad | Revertir un pago mixto no afecta hermanos | Cobranza conserva sus otros pagos |
| AUD-01 | Conservación | Mantener originales y movimientos compensatorios | Sin borrados físicos financieros |
| FEC-01 | Zona | `America/Lima` | Validación de hoy y días exactos en zona de negocio |
| FEC-02 | Separación | Fecha efectiva distinta de instante técnico automático | No confiar fecha técnica del cliente |
| FEC-03 | Pasado/futuro | Sin límite fijo de antigüedad; rechazar futuras | No imponer ventana artificial de 24 horas |
| REP-01 | Responsables | Separar vendedor de guía y de cobranza | Dos dimensiones, además del actor de cada cambio |
| REP-02 | Actividad | Separar último pago real y última aplicación | Reutilización no aparenta pago nuevo |
| REP-03 | Importes | Cobranza bruta, reversiones, neta; deuda y crédito separados | No ocultar deuda mediante neteo visual automático |
| REP-04 | Antigüedad | 0–30, 31–60, 61–90 y más de 90; días exactos | Sin vencimiento ni estado de mora inventado |
| REP-05 | Reversión | Se reporta en su fecha efectiva; ingreso conserva fecha | No borrar ni cambiar fecha del ingreso original |
| MIG-01 | Fuente | Scripts SQL Server, guías físicas con saldo pendiente | Importación validada, repetible y sin duplicados |
| MIG-02 | Conocimiento | Preservar número, entrega y saldo; no inventar importe original/pagos | Saldo de apertura no es venta original |
| MIG-03 | Vendedor | Histórico puede ser desconocido; nuevo siempre obligatorio | No asignar importador como vendedor histórico |
| MIG-04 | Reportes | Históricas no son ventas nuevas; pagos posteriores sí cobranzas | Clasificación por origen y evento |
| MIG-05 | Corte | Se define al estar listo y conciliado | No fijar hoy una fecha de corte ficticia |

## 3. Guías, permisos y correcciones

### 3.1 Registro

Recibir número como texto de exactamente seis dígitos ASCII, sin autocompletar ni generar. Entrega real no futura, importe positivo representable en centavos PEN, cliente y vendedor requeridos. Observaciones opcionales. No pedir detalles, inventario o precios de catálogo. Generar fecha técnica y actor en servidor.

La propiedad de guía determina permisos de corrección, no lectura. Al registrar una guía propia, el vendedor se deriva de autenticación. Si el administrador registra por otro vendedor, el responsable seleccionado es un dato de negocio validado; el actor registrador sigue siendo el administrador autenticado y queda separado.

Numeración global es la regla provisional vigente. Comprobar los nuevos talonarios antes de reducir columnas, eliminar información de ámbitos o dar por cerrada una restricción irreversible. Una colisión detiene la operación, no cambia automáticamente la regla a serie/talonario. Las guías anuladas nunca liberan su número.

### 3.2 Matriz de permisos

| Acción | VENDEDOR | ADMINISTRADOR |
|---|---|---|
| Consultar deudas/estado de cuenta de cualquier cliente | Sí | Sí |
| Registrar guía nueva | Sí, propia | Sí, actor y responsable separados si corresponde |
| Corregir guía propia sin antecedentes de pagos | Sí, motivo e historial | Sí |
| Corregir guía ajena | No | Sí |
| Corregir importe de guía que alguna vez tuvo pagos | No | Sí, con compensación necesaria |
| Cambiar cliente de guía con pagos | No | Sí, liberando aplicaciones del cliente original |
| Anular guía | Solicitar | Directo con motivo o resolver solicitud |
| Revertir pago individual | Solicitar | Directo con motivo o resolver solicitud |
| Registrar cobranza/aplicar crédito | Sí, con validaciones | Sí, con las mismas invariantes |

Conservar evidencia de cualquier aplicación histórica; no borrar el antecedente al liberar/revertir. Como implementación conservadora para el MVP, las correcciones de guías con antecedentes de pagos pasan por administrador, evitando que fechas o identidad se alteren por una ruta menos protegida que el importe. Esta es una propuesta de control, no una ampliación implícita de permisos del vendedor.

Toda corrección guarda motivo, actor, antes/después y fechas. No permitir cambios arbitrarios de `estadoPago` ni campos de saldo. No exponer las rutas antiguas como alternativa para eludir controles.

### 3.3 Cambio de cliente con pagos

Administrador identifica cliente original y destino, bloquea ambos y revalida guía. En una sola operación libera todo lo vigente de la guía al disponible de los pagos del cliente original, registra el traslado de responsabilidad de deuda y reasigna guía. Los pagos no cambian de cliente y no se crean pagos ficticios. La guía queda pendiente para el cliente correcto por su deuda reconocida.

Las aplicaciones históricas conservan identidad del cliente al momento de operar y quedan totalmente compensadas si ya no corresponden al propietario actual. La invariancia de igualdad de cliente rige las aplicaciones nuevas y netas vigentes; no exige reescribir registros históricos.

### 3.4 Reducción de importe

Calcular excedente como máximo entre cero y aplicado neto menos nuevo importe reconocido. Liberar únicamente ese excedente, desde la aplicación más reciente; último desempate por ID descendente. Preservar aplicaciones originales y añadir compensaciones parciales cuando sea necesario. El pago recupera disponible y no cambia de monto ni fecha. El importe corregido y la liberación se confirman junto con auditoría.

Ejemplo: deuda 100, aplicado 100, nuevo importe 80 → compensación de deuda 20, liberación 20, saldo de guía cero y crédito 20. Si solo había aplicado 50, reducir de 100 a 80 no libera dinero: queda saldo 30.

## 4. Cobranzas, distribución y crédito

Una cobranza es una unidad de registro con cliente, responsable de cobro y uno o más pagos positivos. Cada pago lleva método y fecha efectiva, conserva original y tiene identidad propia. No confundir una referencia bancaria con clave de idempotencia.

Registrar pagos y aplicaciones de la cobranza en una transacción. Un fallo en cualquier componente revierte el registro completo. En modo FIFO distribuir solo el dinero nuevo de esa cobranza a guías vigentes con saldo del mismo cliente, ordenadas por entrega real ascendente e ID ascendente. Ordenar los nuevos pagos de manera estable dentro del comando y conservar el resultado.

En modo manual el vendedor especifica importe exacto por guía; el servicio lo descompone de forma determinista entre los pagos nuevos sin exceder ninguno. Rechazar sobreasignación o guías inválidas. Los excedentes no aplicados quedan disponibles. No utilizar créditos previos automáticamente en ninguno de los modos.

El comando de crédito indica expresamente guía e importe. Consumir remanentes de pagos vigentes ordenados por fecha efectiva de pago ascendente e ID ascendente; si hace falta, varias aplicaciones apuntan a la misma guía. Si el disponible no alcanza, rechazar atómicamente, sin consumo parcial inesperado. No crear un nuevo `Pago` ni contabilizar ingreso por esta operación.

## 5. Solicitudes, anulaciones y reversiones

Solicitud pendiente/rechazada no altera dinero. Registrar solicitante, objeto, motivo, propuesta, fecha y versión del objeto. Al resolver, revalidar rol, versión, cliente, pagos y saldos; si cambió el contexto, rechazar conflicto o requerir nueva solicitud en lugar de ejecutar una propuesta obsoleta. Una aprobación ejecuta exactamente una vez y confirma resolución, movimientos y auditoría juntos.

El administrador puede ejecutar directamente sin simular solicitud; registrar una operación administrativa directa con motivo. Si responde a solicitud existente, vincular resolución y operación. Evitar doble ejecución entre aprobación y acción directa concurrentes.

Anular guía neutraliza deuda vigente y libera todas sus aplicaciones netas como crédito de los pagos fuente. Conserva número, originales y antecedentes. No revierte dinero recibido.

Revertir pago conserva ingreso original, registra reversión por su monto y neutraliza todas sus aplicaciones netas actuales, incluidas las creadas al reutilizar crédito. Reabre deudas donde corresponda. Su crédito disponible queda en cero; no descontar además ese monto de otros pagos. No afectar hermanos de cobranza mixta. Revertir dos veces no genera más movimientos.

## 6. Fechas, dinero e invariantes

- Moneda única PEN. `BigDecimal`, dos decimales y representación persistida decimal exacta. Importes con fracciones no representables en centavos se rechazan, no se redondean silenciosamente.
- Nuevas guías y pagos positivos; compensaciones positivas con dirección explícita, sin montos firmados ambiguos.
- Propuesta técnica: fechas efectivas de negocio como `LocalDate`; instantes técnicos UTC, presentados en `America/Lima`. Preservar horas reales ya existentes si las hubiera; no descartarlas en migración.
- Reloj controlado del servidor; validar hoy y antigüedad con `America/Lima`. No fijar retrospectividad de 24 horas ni límite arbitrario de días.
- No permitir saldo de guía, disponible de pago ni crédito negativo. No superar deuda o disponible. Solicitudes sin resolver no participan en sumas.
- Dinero y aplicaciones originales inmutables; correcciones y reversiones mediante operaciones/movimientos trazables. Si se conservan proyecciones, se actualizan atómicamente y se concilian con movimientos.

### 6.1 Consistencia temporal: interpretación técnica propuesta

Aceptar fechas antiguas no debe permitir que una reversión sea anterior al pago que revierte, o que una aplicación sea anterior a la existencia de su dinero/guía. Tampoco debe reconstruirse un historial de saldos negativos ordenando solo fechas efectivas retroactivas.

Propuesta previa a implementar: conservar dos ejes, fecha efectiva e instante/orden técnico. Los saldos operativos se validan contra el estado confirmado actual bajo bloqueo; los reportes de ingresos y reversiones usan sus fechas efectivas. Validar causalidad de operaciones vinculadas sin imponer un límite fijo de antigüedad. Los estados de cuenta explican efectos retroactivos y cuándo fueron registrados. No certificar un saldo histórico completo previo al corte ni presentar una reversión retroactiva como si ya fuera conocida entonces.

Antes de implementar operaciones retroactivas, aprobar ejemplos de aceptación y su presentación; las fechas ya confirmadas y la prohibición de futuras no se reabren como decisión. Para históricos anteriores al corte, mostrar saldo de apertura conocido, no una reconstrucción ficticia de pagos.

## 7. Reportes y definiciones

| Concepto | Definición |
|---|---|
| Cobranza bruta del período | Suma de pagos reales registrados con fecha efectiva de pago dentro del período, incluidos originales revertidos posteriormente |
| Reversiones del período | Suma de reversiones válidas por su propia fecha efectiva |
| Cobranza neta | Bruta menos reversiones del mismo período |
| Deuda pendiente | Suma de saldos de guías vigentes, sin consumir automáticamente crédito |
| Crédito disponible | Dinero vigente de pagos reales todavía no aplicado |
| Último pago real | Máxima fecha efectiva de ingreso conocido; indicar su estado si luego fue revertido y no confundirlo con disponibilidad |
| Última aplicación | Fecha efectiva y registro de aplicación de dinero o crédito; indicar compensaciones y conservar historia |
| Responsables | Vendedor de guía y de cobranza separados; actor de corrección/reversión también identificado |
| Antigüedad | Días calendario entre entrega real y fecha de consulta en Lima; tramos inclusivos 0–30, 31–60, 61–90 y >90 |

Una neta de período puede ser negativa si se revierten ingresos de períodos anteriores. Eso es un flujo neto legítimo y no un crédito o saldo negativo: no truncarlo a cero. Preservar las fechas de ingresos originales. El responsable que cobra y el administrador que revierte son dimensiones distintas.

Por cliente y guía mostrar movimientos, importes, saldo, crédito separado, días exactos y fechas efectivas/técnicas. Mostrar días desde último pago cuando se conoce; para histórico sin información usar “desconocido”, sin inventar último pago. Si varios pagos comparten fecha, mostrar los eventos o un agregado explícito; no elegir un importe arbitrario.

No introducir vencimientos, promesas de pago ni etiquetas de mora. Reutilizar crédito no afecta cobranza bruta. Excluir apertura histórica de ventas nuevas y cobranza; incluir cobros reales posteriores aunque cancelen deuda histórica.

## 8. Migración histórica

Importar guías con saldo pendiente mediante scripts SQL Server, de forma validada y repetible. Conservar número, entrega original y saldo conciliado a corte. No confundir saldo pendiente con importe original; permitir importe original desconocido y vendedor histórico desconocido. El actor importador existe y no se convierte en vendedor de la guía.

Registrar un movimiento de apertura histórica por saldo conocido. No inventar pagos de diferencia. Mantener origen, lote, fila fuente y evidencia de conciliación. Los pagos reales posteriores sí cuentan como cobranza nueva.

La fecha de corte se fija al estar listo el sistema y reconciliadas las deudas. Ensayar importación previamente sin fijarla en producción. Verificar duplicados físicos, solapamiento con guías existentes, filas inválidas, clientes y cronología. Reejecución idéntica no duplica; misma identidad fuente con contenido diferente exige resolución explícita, no sobrescritura silenciosa.

## 9. Cambios frente al diagnóstico histórico

| Diseño/pregunta anterior | Cierre vigente |
|---|---|
| Serie/talonario como identidad compuesta propuesta | Número global provisional de seis dígitos; verificar talonarios antes de cierre de esquema |
| Borrador y confirmación como posible flujo | Guía ya entregada, sin borrador obligatorio |
| Propiedad del vendedor y significado de “sin pagos” abiertos | Propias sin pagos; antecedente de pago persiste para control de importe |
| Cambio de cliente con pagos abierto | Liberar al original, no mover pagos, reasignar guía atómicamente |
| Crédito automático o manual abierto | Solo consumo explícito; pagos fuente más antiguos primero |
| Importes manuales abiertos | Guías e importes exactos elegidos por vendedor |
| Liberación de pagos abierta | Aplicaciones más recientes primero, desempate estable |
| Solicitud obligatoria para todos | Administrador directo con motivo; vendedor solicita |
| Moneda, futuros y retrospectividad abiertos | PEN/centavos, Lima, sin futuras ni límite fijo pasado |
| Vencimiento/antigüedad abiertos | Días desde entrega y cuatro tramos confirmados |
| Reversión por período abierta | Fecha efectiva propia; ingreso original no cambia |
| Posibles créditos comerciales | Fuera del MVP; todo crédito respaldado por pago real |

## 10. Pendientes operativos y aceptación

No quedan preguntas funcionales generales que impidan iniciar preparación documental de fase 0. Antes de ejecutar trabajo posterior se necesita aprobación y resolver solo dependencias reales:

- Entorno SQL Server de pruebas aislado y permisos de ejecución; acceso a base real requiere autorización separada.
- Inventario autorizado/exportación de esquema y clasificación de datos actuales para no convertir datos de prueba o inconsistentes en deuda real.
- Evidencia de continuidad de numeración de talonarios antes de constraints definitivos y carga productiva.
- Cliente consumidor y mecanismo de autenticación/despliegue HTTPS, y responsable del primer administrador, antes de fase de seguridad.
- Ejemplos de causalidad temporal y presentación retroactiva antes de fases de compensación/reportes.
- Fuente conciliada, responsables y fecha de corte antes de importación final, no antes de comenzar fase 0.

El plan técnico detalla restricciones, migraciones y pruebas por fase. La aprobación de estos documentos no autoriza por sí misma conexión a datos reales ni ejecución de migraciones.


## Actualización autorizada F3.1 — 13/11/2026

Actualización aprobada F3.1: un único talonario global de seis dígitos ASCII.
Toda guía NUEVA requiere cliente activo, cantidadDocenas entera positiva e importe
positivo en PEN. Docenas e importe son independientes: no se calcula ni almacena
precio promedio por docena. Detalles por modelo/precio quedan para V2.
VENDEDOR registra sus propias guías; ADMINISTRADOR puede seleccionar un vendedor
activo o registrarse a sí mismo. El actor se deriva siempre de autenticación.
Históricas podrán tener docenas desconocidas al habilitar su importación.
Correcciones de docenas requerirán motivo/auditoría, sin alterar automáticamente
el importe y con control administrativo si hubo pagos; no se implementan ahora.

Esta actualización prevalece dentro de F3.1; el resto del documento conserva el diseño histórico/futuro sin autorizar su implementación.
