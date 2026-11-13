# LionsunSystemV1 — Diseño de SQL Server nuevo

Fecha: 10 de noviembre de 2026. Estado: diseño objetivo; sin SQL ejecutable ni implementación.

## 1. Alcance y precedencia

Base SQL Server nueva y limpia. No importar ni transformar el esquema de desarrollo anterior: el propietario confirmó que no tiene datos que conservar. No se elimina esa base, no se conecta a ella y no se cambia configuración en esta entrega.

Conservar proyecto e historial Git; refactorizar por funcionalidad junto con SQL versionado, JPA, repositories, servicios, endpoints y pruebas. Este documento diseña el objetivo general, pero no autoriza crear todas las tablas primero.

Java objetivo 21 LTS; Spring Boot 4.0.6; Maven, JPA y monolito por capas. Hibernate siempre con `ddl-auto=validate` en contextos JPA. No usar `update`, `create` ni `create-drop`, tampoco como atajo de integración.

Contrato funcional: [REQUISITOS_LIONSUN_MVP.md](REQUISITOS_LIONSUN_MVP.md). Las decisiones técnicas posteriores sustituyen sus referencias a Java17 y conservación del esquema. Implementación y revisión de compatibilidad: [PLAN_IMPLEMENTACION_LIONSUN.md](PLAN_IMPLEMENTACION_LIONSUN.md). [DIAGNOSTICO_LIONSUN_V1.md](DIAGNOSTICO_LIONSUN_V1.md) permanece histórico e intacto.

No se crearon scripts, tablas, bases o clases; no se instalaron dependencias ni se ejecutaron migraciones, pruebas o conexiones. Los nombres nuevos siguientes son diseño revisable.

## 2. Convenciones físicas y JPA

| Aspecto | Propuesta |
|---|---|
| Esquema | `dbo`; identidades distintas para migrador y runtime |
| Nombres | snake_case explícito en SQL y JPA, sin depender de naming strategy implícita |
| IDs | `int IDENTITY`, Java Integer, PK clustered por ID salvo evidencia contraria |
| Versiones editables | `bigint NOT NULL`, Java Long `@Version`, inicial cero; no confundir con SQL rowversion |
| Montos | `decimal(19,2)`, BigDecimal; validar rango y centavos antes de JDBC |
| Agregados | SUM decimal amplio/BigDecimal; nunca double/float; controlar rango al escribir |
| Textos humanos | `nvarchar(n)` para acentos/caracteres españoles |
| Códigos | `varchar(n)` con comparación exacta cuando importe |
| Número guía | `varchar(6)`, seis dígitos ASCII exactos, sin padding, generación ni conversión a entero |
| Fechas efectivas | `date`, Java LocalDate; hoy y antigüedad en America/Lima |
| Instantes técnicos | `datetime2(6)` UTC, Java Instant con mapeo JDBC explícito y probado |
| Activo | `bit` en maestros; no soft-delete de dinero |
| JSON auditable | `nvarchar(max)`, CHECK JSON válido; sin secretos |
| Borrado | FK NO ACTION, sin cascadas; originales financieros se compensan |

El rango de decimal19,2 admite 17 dígitos enteros; los importes de entrada deben estar dentro de ese rango. No redondear silenciosamente fracciones que no son centavos. Moneda PEN es constante de negocio: no repetir una columna editable en todas las filas.

Validar mapeo Instant/datetime2 con Hibernate y driver reales: `validate` debe detectar diferencias de tipo, no ocultarlas. Generar instante técnico automáticamente con Clock UTC del servidor; no aceptar ese dato del request. No se cambia ahora BaseEntity.

La validación SQL del número debe comprobar longitud de bytes y dígitos bajo collation binaria adecuada: LEN aislado ignora espacios finales. Unicidad global provisional incluyendo anuladas. Confirmar talonarios antes de habilitación real; una colisión se rechaza, no inventa números o series.

NN indica NOT NULL; N indica nullable. En todas las tablas ID es PK y todas las FK apuntan a PK existentes salvo indicación expresa. Los enums STRING se coordinan con CHECK y Java.

## 3. Modelo y relaciones

```mermaid
erDiagram
    USUARIO ||--o{ OPERACION : ejecuta
    USUARIO o|--o{ VENTA : responsable
    USUARIO ||--o{ COBRANZA : cobra
    CLIENTE ||--o{ VENTA : titular_actual
    CLIENTE ||--o{ COBRANZA : entrega_dinero
    OPERACION ||--o{ HISTORIAL_CAMBIO : audita
    OPERACION ||--o{ AJUSTE : origina
    VENTA ||--|{ AJUSTE : deuda
    COBRANZA ||--|{ PAGO : agrupa
    PAGO ||--o{ APLICACION_PAGO : financia
    VENTA ||--o{ APLICACION_PAGO : recibe
    APLICACION_PAGO ||--o{ COMPENSACION_APLICACION : libera
    PAGO ||--o| REVERSION_PAGO : invalida
    OPERACION ||--o{ SOLICITUD_OPERACION : registra_o_resuelve
    LOTE_IMPORTACION ||--o{ FILA_IMPORTACION : contiene
    FILA_IMPORTACION o|--o| VENTA : origina_historica
```

El vendedor de guía solo puede ser desconocido en histórica. El diagrama resume vínculos; el diccionario precisa las FK opcionales. No hay tabla de saldo, crédito o promesas. Catálogo/detalle queda fuera del núcleo obligatorio.

## 4. Diccionario de tablas

### 4.1 usuario — reutilizar Usuario

| Columna | Tipo | Null / integridad |
|---|---|---|
| id | int IDENTITY | PK NN |
| nombre | nvarchar(100) | NN, no vacío |
| username | nvarchar(50) | NN, UQ, normalización coherente con autenticación |
| password_hash | varchar(255) | NN, BCrypt |
| rol | varchar(20) | NN, VENDEDOR / ADMINISTRADOR |
| activo | bit | NN |
| version | bigint | NN, >=0 |
| creado_en | datetime2(6) | NN, UTC |
| actualizado_en | datetime2(6) | N, UTC |

No migrar ADMIN antiguo: no se importan usuarios. Bootstrap del primer administrador por procedimiento seguro separado de migraciones, secreto externo, sin hash fijo versionado. No exigir operación de actor preexistente para crear al primero. Registrar bootstrap y auditar cambios posteriores.

La colección inversa Usuario.ventas no es necesaria para autenticación; refactorizarla evita arrastrar entidades futuras durante activación incremental.

### 4.2 cliente — reutilizar Cliente

| Columna | Tipo | Null / integridad |
|---|---|---|
| id | int IDENTITY | PK NN |
| nombre | nvarchar(100) | NN, no vacío |
| documento | nvarchar(20) | N |
| telefono | nvarchar(20) | N |
| direccion | nvarchar(150) | N |
| activo | bit | NN |
| version | bigint | NN, >=0 |
| creado_en | datetime2(6) | NN |
| actualizado_en | datetime2(6) | N |

No asumir unicidad de nombre/documento sin regla comercial; un cliente puede no tener documento. Ajustar búsquedas que hoy devuelven Optional único si el esquema no lo garantiza. La fila coordina locks de la cuenta; no guarda saldo o crédito. No necesita colecciones JPA inversas hacia módulos inactivos.

### 4.3 operacion — idempotencia y auditoría local nueva

| Columna | Tipo | Null / integridad |
|---|---|---|
| id | int IDENTITY | PK NN |
| actor_id | int | NN FK usuario |
| tipo | varchar(40) | NN, lista de comandos habilitados |
| clave_idempotencia | varchar(100) | NN, no vacía, comparación exacta |
| huella_comando | binary(32) | NN, SHA-256 de comando canónico |
| motivo | nvarchar(1000) | N en altas; servicio lo exige en correcciones/anulación/reversión |
| registrado_en | datetime2(6) | NN, UTC automático |
| recibo_json | nvarchar(max) | NN, JSON válido, versión de contrato |

UQ `(actor_id,tipo,clave_idempotencia)`. Hash de comando no es hash de contraseña. No añadir columnas de saldo al recibo como fuente de verdad: es resultado original inmutable e identidades, no cuenta editable.

Una operación financiera exitosa y sus efectos se confirman en la misma transacción. Insertar/reservar clave y completar recibo dentro de ella; ningún estado intermedio se publica. Los intentos fallidos no son movimientos confirmados. Las solicitudes tienen ciclo propio.

No FK circular obligatoria desde operación hacia todas las entidades: los efectos referencian operación y el recibo identifica resultado. Un reintento devuelve el recibo sin recalcular FIFO; estado actual posterior a reversión se informa aparte.

### 4.4 historial_cambio — auditoría inmutable nueva

| Columna | Tipo | Null / integridad |
|---|---|---|
| id | int IDENTITY | PK NN |
| operacion_id | int | NN FK operacion |
| usuario_id / cliente_id / venta_id / pago_id / solicitud_id | int cada una | N FK a cada tabla; exactamente un objetivo informado |
| antes_json | nvarchar(max) | N; JSON si existe |
| despues_json | nvarchar(max) | N; JSON si existe; al menos uno entre antes/después |

Actor/motivo/instante derivan de operación, no se duplican. Incorporar columnas/FK de objetivos al aparecer sus tablas en cada slice. No crear todas las tablas futuras por historial. Alta puede tener antes null.

No guardar password_hash, tokens ni secretos en snapshots. No calcular dinero leyendo JSON de auditoría: los movimientos estructurados son autoritativos.

### 4.5 venta — reutilizar Venta como guía

| Columna | Tipo | Null / integridad |
|---|---|---|
| id | int IDENTITY | PK NN |
| numero_guia | varchar(6) | NN, seis dígitos, UQ global provisional |
| cliente_id | int | NN FK cliente; titular actual |
| vendedor_id | int | N FK usuario; NN para NUEVA |
| fecha_entrega | date | NN |
| observaciones | nvarchar(1000) | N |
| origen | varchar(12) | NN, NUEVA / HISTORICA |
| operacion_alta_id | int | NN FK operacion |
| operacion_anulacion_id | int | N FK operacion; se incorpora en slice de anulación |
| fila_importacion_id | int | N FK fila_importacion; se incorpora con importación |
| version | bigint | NN, >=0 |

CHECK final de origen: NUEVA con vendedor y sin fila; HISTORICA con fila identificada y vendedor opcional. Antes de implementar importación solo habilitar NUEVA y ampliar CHECK con Java/SQL de F7. UQ filtrada de fila_importacion no nula; reserva de número incluye anuladas.

La existencia de operacion_anulacion identifica anulación, sin flag/estado duplicado. El servicio valida tipo de operación y ejecución única. La fecha futura se valida con reloj Lima, no CHECK dinámico contra reloj de SQL Server.

**No hay total mutable, total_pagado, saldo, estado_pago, editable_hasta o borrador.** Importe de emisión sale de Ajuste INICIAL. Importe vigente deriva de movimientos. El importe original documentado de histórica permanece en fuente si existe; no se inventa.

Actor/fecha técnica derivan de operación_alta. Vendedor desconocido histórico no se sustituye por importador. Reutilizar nombre de clase no exige conservar columnas redundantes antiguas; actualizar consumidores al refactorizar.

### 4.6 ajuste — reutilizar Ajuste como movimiento de deuda

| Columna | Tipo | Null / integridad |
|---|---|---|
| id | int IDENTITY | PK NN |
| venta_id | int | NN FK venta |
| cliente_id | int | NN FK cliente al que se atribuye movimiento |
| operacion_id | int | NN FK operacion |
| tipo | varchar(30) | NN, lista cerrada |
| monto | decimal(19,2) | NN, >0 |
| fecha_efectiva | date | NN |
| secuencia | int | NN, >0 |

UQ `(operacion_id,secuencia)`. UQ filtrada por venta para tipo INICIAL asegura a lo sumo uno; el servicio exige exactamente uno al confirmar alta.

Tipos/signo: INICIAL, CORRECCION_CARGO y TRASLADO_CARGO suman; CORRECCION_ABONO, TRASLADO_ABONO y ANULACION restan. No guardar dirección independiente que pueda contradecir tipo. INICIAL de NUEVA significa emisión; INICIAL de HISTORICA significa apertura por saldo conciliado.

Sin activo, edición o borrado de movimientos. No habilitar BONIFICACION/DESCUENTO genéricos que creen crédito comercial. Ajustar deuda no crea dinero; solo liberar aplicaciones con pago fuente recupera disponible.

Al reasignar cliente: abono de traslado al anterior y cargo igual al nuevo, sin venta/ingreso nuevo. Cliente del ajuste es histórico, distinto del titular mutable de Venta. Emisión efectiva en entrega; apertura efectiva al corte; correcciones/traslados/anulaciones por fecha válida del evento.

### 4.7 cobranza — agrupador nuevo

| Columna | Tipo | Null / integridad |
|---|---|---|
| id | int IDENTITY | PK NN |
| cliente_id | int | NN FK cliente; inmutable |
| vendedor_id | int | NN FK usuario responsable de cobro |
| operacion_id | int | NN FK operacion, UQ |
| observaciones | nvarchar(1000) | N |

Al menos un pago por cobranza confirmada, validado transaccionalmente. Total y métodos derivan de pagos. Fecha de pago gobierna ingresos; no añadir una fecha de cabecera autoritativa contradictoria. Actor registrador deriva de operación y puede diferir del vendedor de cobranza.

### 4.8 pago — reutilizar Pago, ingreso original inmutable

| Columna | Tipo | Null / integridad |
|---|---|---|
| id | int IDENTITY | PK NN |
| cobranza_id | int | NN FK cobranza |
| posicion | int | NN, >0, UQ junto a cobranza |
| codigo_unico | varchar(100) | NN, UQ; permanece reservado tras reversión |
| monto | decimal(19,2) | NN, >0 |
| metodo | varchar(24) | NN, EFECTIVO/YAPE/PLIN/TRANSFERENCIA_BCP |
| fecha_pago | date | NN |
| referencia_externa | nvarchar(100) | N |
| imagen_url | nvarchar(255) | N |

Cliente de pago deriva de cobranza inmutable; responsable y actor también tienen fuente explícita. **No duplicar cliente_id/usuario_id en Pago si significan exactamente esos valores.** Refactorizar getters/consultas existentes a navegación/proyección. Reasignar una guía nunca cambia cobranza de un pago.

Código idempotente no es referencia bancaria. No imponer unicidad bancaria global no confirmada. Posición de ítem estable y clave de operación impiden repetir la cobranza.

No guardar disponible, total aplicado, activo o estado revertido: se derivan. No sobrescribir importe/método/fecha original por corrección financiera. La reversión prevista es completa del pago individual; reversión parcial de un pago no está confirmada.

### 4.9 aplicacion_pago — reutilizar AplicacionPago

| Columna | Tipo | Null / integridad |
|---|---|---|
| id | int IDENTITY | PK NN |
| pago_id | int | NN FK pago |
| venta_id | int | NN FK venta |
| operacion_id | int | NN FK operacion |
| secuencia | int | NN >0, UQ junto a operación |
| monto_aplicado | decimal(19,2) | NN >0 |
| fecha_aplicacion | date | NN |

No UQ pago/venta: múltiples aplicaciones legítimas pueden ocurrir en tiempos distintos. Sin activo, neto persistido ni modificación del original. Antecedente de pago para permisos es existencia histórica, no neto actual.

Cliente original deriva de pago→cobranza y nunca cambia; no hace falta tercera copia en aplicación. Una snapshot para display es evidencia, no otra columna monetaria mutable. Registro técnico/orden derivan de operación/ID; fecha efectiva se conserva individualmente.

Igual cliente se valida al aplicar y para neto vigente. Tras cambio de cliente, aplicaciones antiguas siguen apuntando a guía con nuevo titular pero quedan compensadas totalmente. No crear FK compuesta contra cliente actual de Venta que imposibilite esa regla.

### 4.10 compensacion_aplicacion — nueva liberación parcial/total

| Columna | Tipo | Null / integridad |
|---|---|---|
| id | int IDENTITY | PK NN |
| aplicacion_id | int | NN FK aplicacion_pago |
| operacion_id | int | NN FK operacion |
| monto | decimal(19,2) | NN >0 |
| fecha_efectiva | date | NN |

UQ `(operacion_id,aplicacion_id)`: consolidar liberación de aplicación dentro de un comando. SUM compensaciones no excede original, validado bajo locks. Causa/motivo/actor en operación. No compensar dos veces ni liberar importe ya compensado. Reducción, anulación, cambio de cliente y reversión utilizan esta misma entidad; nunca crean otro Pago.

### 4.11 reversion_pago — nueva invalidación monetaria

| Columna | Tipo | Null / integridad |
|---|---|---|
| id | int IDENTITY | PK NN |
| pago_id | int | NN FK pago, UQ |
| operacion_id | int | NN FK operacion, UQ para reversión individual |
| fecha_efectiva | date | NN |

Importe de reversión completa = monto original; no repetir columna monto que pueda diferir. La operación exige motivo y administrador directo/aprobación; fecha de ingreso original permanece. Misma transacción compensa todas las aplicaciones netas y registra reversión. Si pago no estaba aplicado, solo invalida su disponible.

No estado revertido paralelo. Reporte une evento con monto original y usa fecha de reversión. Hermanos de cobranza no cambian. Reintento o segunda solicitud no puede originar otra reversión.

### 4.12 solicitud_operacion — nueva autorización

| Columna | Tipo | Null / integridad |
|---|---|---|
| id | int IDENTITY | PK NN |
| tipo | varchar(30) | NN, ANULAR_GUIA / REVERTIR_PAGO |
| venta_id / pago_id | int cada una | N FK; exactamente uno y coherente con tipo |
| operacion_solicitud_id | int | NN FK operacion, UQ |
| propuesta_json | nvarchar(max) | NN JSON válido con propuesta/contexto |
| version_objetivo | bigint | N cuando objeto tiene versión; no sustituye revalidar netos |
| estado | varchar(12) | NN, PENDIENTE/APROBADA/RECHAZADA |
| operacion_resolucion_id | int | N FK operacion, UQ filtrada no nula |
| version | bigint | NN |

CHECK: pendiente sin resolución; aprobada/rechazada con resolución. Solicitante/motivo/fecha técnica derivan de operación de solicitud. Resolución requiere administrador, motivo y contexto actual; comprobar ejecución única real además de clave de idempotencia.

Administrador directo no requiere solicitud ficticia. Solicitud referencia ejecución, sin FK inversa obligatoria que cree ciclo. Rechazo es auditable sin efectos monetarios. Una solicitud pendiente no altera saldos. No imponer límite de una solicitud pendiente por objeto como nueva regla sin justificar; proteger siempre efecto único.

### 4.13 lote_importacion — futura carga física real

| Columna | Tipo | Null / integridad |
|---|---|---|
| id | int IDENTITY | PK NN |
| clave_lote | varchar(100) | NN UQ |
| fuente | nvarchar(255) | NN, referencia controlada sin secretos |
| fecha_corte | date | NN en lote final; ensayo no fija corte productivo |
| operacion_preparacion_id | int | NN FK operacion |
| estado | varchar(16) | NN, PREPARADO/VALIDADO/IMPORTADO/RECHAZADO |
| operacion_importacion_id | int | N FK operacion, UQ filtrada |
| version | bigint | NN |

No guardar totales editables de cartera. Conciliar por filas/movimientos; comprobante inmutable de aceptación en recibo no sustituye cálculo. Un lote IMPORTADO exige referencia a operación de importación; demás estados no la simulan.

### 4.14 fila_importacion — fuente trazable sin pagos inventados

| Columna | Tipo | Null / integridad |
|---|---|---|
| id | int IDENTITY | PK NN |
| lote_id | int | NN FK lote_importacion |
| clave_fuente | varchar(150) | NN, UQ con lote |
| huella_fuente | binary(32) | NN |
| contenido_fuente_json | nvarchar(max) | NN JSON válido; evidencia fuente |
| numero_guia | varchar(6) | N hasta validar |
| cliente_id | int | N FK cliente |
| fecha_entrega | date | N hasta validar |
| saldo_apertura | decimal(19,2) | N hasta validar |
| vendedor_original_id | int | N FK usuario; puede desconocerse |
| importe_original_documentado | decimal(19,2) | N, solo si se conoce con evidencia |
| estado | varchar(16) | NN, PENDIENTE/VALIDADA/RECHAZADA/IMPORTADA |
| errores_json | nvarchar(max) | N JSON válido cuando exista |

VALIDADA/IMPORTADA exigen número válido, cliente, fecha y saldo>0; invalidaciones conservan fuente sin obligarla a cumplir formato final. Si original conocido no concuerda con saldo, resolver incidencia antes de cargar, sin deducir pagos ficticios.

Venta.fila_importacion_id vincula resultado; no duplicar venta_id en fila. El histórico recibe apertura por saldo al corte y fecha de entrega original para antigüedad. Original/vendedor desconocidos permanecen null; importador es actor, no vendedor ficticio.

Misma clave/huella no duplica; misma clave con contenido distinto es conflicto. Número ya registrado se rechaza aunque cambien lote/clave. No empaquetar fuentes reales privadas en JAR ni como migración de esquema ejecutada en todas las computadoras.

## 5. Datos que no se duplican

| Dato | Fuente de verdad |
|---|---|
| Saldo guía | Ajustes netos menos aplicaciones netas |
| Total pagado / estado de pago | Aplicaciones netas y deuda reconocida |
| Disponible pago | Monto original menos reversión y aplicado neto |
| Crédito cliente | Disponibles de sus pagos reales |
| Total cobranza / métodos | Pagos de la cobranza |
| Cliente del pago/aplicación | Cobranza inmutable del pago |
| Estado revertido | ReversionPago existente |
| Dirección monetaria de ajuste | Mapa cerrado del tipo a cargo/abono |
| Antigüedad | Entrega real y hoy Lima |
| Actor/instante de efecto | Operacion referenciada |
| Original guía nueva | Movimiento INICIAL de emisión |
| Original histórico conocido | Fila fuente documentada; no saldo inferido |

Cliente actual de guía y cliente del movimiento no son redundantes: uno cambia y el otro conserva atribución. JSON de recibo/fuente/historial es evidencia intencional; no otra cuenta monetaria.

Optimizar primero mediante índices/proyecciones/vistas no materializadas. Cualquier caché futura debe ser reconstruible y no editable por API; no introducirla sin medición.

## 6. Restricciones de BD vs invariantes de servicio

**BD:** PK/FK, NO ACTION, positivos/longitudes, JSON/enums, formato de número, origen/vendedor, unicidad de usuario/número/pago/operación y referencias, versiones no negativas, objetivos de solicitudes/historial y estados de importación coherentes.

UNIQUE nullable requiere cuidado específico en SQL Server: usar índice único filtrado cuando se permiten varias filas sin referencia. PK/FK no generan todos los índices útiles de consultas. No intentar CHECK con SUM de otras tablas como garantía de saldos.

**Servicio transaccional:** exactamente un inicial por alta, al menos un pago por cobranza, igualdad de cliente vigente, dinero/deuda suficiente, suma de compensaciones dentro del original, reversión con neto cero, permiso/propiedad/antecedente, motivos, resolución única, fecha/causalidad y efectos íntegros.

No usar triggers financieros paralelos a servicios que dupliquen lógica. Identidad runtime no puede alterar esquema ni borrar historia; scripts de carga operan por procedimiento autorizado y consistente.

## 7. Índices iniciales propuestos

Crear índices con el slice que los usa, medir en SQL Server aislado y evitar INCLUDE extensos sin evidencia.

| Tabla | Columnas clave / objetivo |
|---|---|
| usuario | UQ username |
| cliente | nombre y documento no únicos según búsqueda; contiene no es necesariamente sargable |
| venta | cliente_id, fecha_entrega, id para FIFO; vendedor_id, fecha_entrega, id para responsable |
| ajuste | venta_id, cliente_id, fecha_efectiva, id; cliente_id, fecha_efectiva, id para cuenta histórica |
| cobranza | cliente_id, id; vendedor_id, id |
| pago | cobranza_id, fecha_pago, id; fecha_pago, metodo, id para reportes |
| aplicacion_pago | venta_id, id y pago_id, id con montos/fecha/operación si conviene |
| compensacion_aplicacion | aplicacion_id, id incluyendo monto si plan lo justifica |
| reversion_pago | UQ pago_id; fecha_efectiva, id |
| operacion | UQ idempotencia; registrado_en, id |
| historial_cambio | cada objetivo específico, id; operacion_id |
| solicitud_operacion | estado, id; índices de objetivo y UQ filtrada de resolución |
| fila_importacion | UQ lote/clave y lote/estado |

No duplicar índices equivalentes a prefijos de UQ. Pago→Cobranza es un join previsto, no razón para repetir vendedor/cliente en cada pago.

## 8. Saldos y casos de negocio

```text
NetoAplicacion = monto original − SUM(compensaciones)
AplicadoPago = SUM(netos de aplicaciones del pago)
MontoVigentePago = monto original − (reversión existe ? monto original : 0)
DisponiblePago = MontoVigentePago − AplicadoPago
CreditoCliente = SUM(disponibles por pago→cobranza del cliente)

DeudaGuia = SUM(cargos Ajuste) − SUM(abonos Ajuste)
SaldoGuia = DeudaGuia − SUM(aplicaciones netas de guía)
```

Reversión compensa aplicaciones y registra evento juntas: vigente/aplicado/disponible quedan0. No solo filtrar pago revertido y ocultar incoherencias. No usar max(0,saldo) para encubrir negativos.

Guía100/pago140: aplicar100, crédito40. Otra guía no consume40 automáticamente. Comando explícito por25 usa pago original y deja15, sin ingreso nuevo. Crédito se consume por fecha efectiva de pago ascendente e ID ascendente.

Reducción100→80 con aplicado100: abono20 y compensación20, saldo0/disponible20. Con aplicado50 no liberar: saldo30. Liberar desde aplicaciones de registro técnico más reciente e ID descendente, no desde pago más reciente. FIFO de guías usa entrega ascendente e ID ascendente. Conservar distribución de cobranza mixta y posiciones de ítems para reintentos.

### Cambio de cliente

A tiene guía100/pago80 aplicado. Administrador bloquea A/B en orden, revalida guía, libera80 al pago de A, abona100 por traslado a A y carga100 a B, cambia titular y audita todo junto. B debe100; A conserva crédito80. Pago/cobranza no cambian. No registrar otra venta o ingreso. Si había correcciones, trasladar deuda reconocida y no importe documental obsoleto.

Aplicaciones antiguas quedan totalmente compensadas; solo las nuevas/netas requieren igualdad con titular actual. Cuenta histórica agrupa movimientos por cliente histórico y aplicaciones por cliente del pago, no todo por dueño actual de guía. Sumatoria de par de traslado es0 globalmente.

### Anulación y reversión

Anular guía: abono por deuda reconocida, compensar todo neto y referenciar operación. Pago sigue vigente, crédito aumenta, número reservado. Solicitud pendiente no actúa.

Revertir pago: compensar sus aplicaciones netas donde estén, incluso crédito reutilizado; registrar evento de monto completo derivado del original. Reabrir deuda correspondiente y dejar disponible0. Hermanos de cobranza no cambian. No compensar otra vez lo ya liberado por cambio de cliente/anulación.

## 9. Concurrencia, idempotencia y tiempo

Transacción pública del caso de uso: clientes involucrados en ID ascendente → releer pertenencia → guías/pagos/aplicaciones/solicitud en orden uniforme → validar netos/versiones → persistir efectos/auditoría → commit. Si cambió cliente tras descubrimiento previo, abortar/reintentar con nuevo contexto.

Todas las rutas obedecen protocolo; importación final usa ventana sin escritores o protocolo compatible probado. No locks en memoria como única protección. Versiones en agregados editables detectan obsolescencia; no protegen por sí solas SUM de hijos.

Idempotencia por clave/actor/tipo y hash canónico, índice único y recibo. Igual contenido retorna original; distinto da409. Resolver carreras después de rollback en transacción limpia. Conservar clave tras reversión y proteger ejecución única aun si se usan claves nuevas. No ejecutar llamadas externas durante locks; timeouts/deadlocks y reintentos acotados.

Fecha efectiva no futura según Lima y sin límite fijo pasado. Esto no justifica reversión anterior al ingreso ni aplicación anterior al origen de guía/dinero. Conservar orden técnico y fecha efectiva; saldo actual usa estado confirmado, reportes de flujo usan fecha efectiva. Acordar ejemplos de retroactividad antes de F5/F6 sin inventar saldos anteriores al corte/conocimiento.

Bruto se reporta por fecha de pago original; reversión por fecha propia. Neta de período puede ser negativa legítimamente, no es saldo/crédito negativo. Histórico sin último pago conocido se muestra desconocido. Antigüedad desde entrega con tramos 0–30,31–60,61–90,>90 y días exactos.

## 10. Flyway y reproducción desde cero

Boot4.0.6 contiene starter Flyway y gestiona módulo SQL Server. Dependencias futuras: `org.springframework.boot:spring-boot-starter-flyway`, `org.flywaydb:flyway-sqlserver` y driver Microsoft ya declarado; core transitivo. Verificar resolución y compatibilidad con versión/edición exactas del servidor y JDK21, no elegir última versión por preferencia.

Fuentes: [starter exacto4.0.6](https://raw.githubusercontent.com/spring-projects/spring-boot/v4.0.6/starter/spring-boot-starter-flyway/build.gradle), [gestión de plataforma](https://raw.githubusercontent.com/spring-projects/spring-boot/v4.0.6/platform/spring-boot-dependencies/build.gradle), [módulo SQL Server de Flyway](https://documentation.red-gate.com/flyway/reference/database-driver-reference/sql-server-database). La integración documentada no equivale a conexión local probada.

Reproducción prevista:

1. Aprovisionar base nueva e identidades con autorización; documentar versión/edición/collation. No se hace aquí.
2. Checkout del mismo commit, JDK21 y wrapper.
3. Mismas migraciones SQL versionadas desde V1 en db/migration, sin baseline del esquema viejo.
4. Flyway valida/checksums y migra destino autorizado; integración antes de JPA, operación por migrador separado.
5. Backend arranca con entidades del slice y ddl-auto=validate; runtime no crea/altera tablas.
6. Tests adicionales validan constraints, índices, netos y concurrencia.
7. Bootstrap seguro sin contraseñas en scripts. Carga de deudas físicas es posterior e independiente.

No mezclar schema.sql/data.sql/Hibernate DDL. No clean/repair automático ni editar versiones aplicadas. Fixtures de pruebas separadas. Fuentes reales no se distribuyen dentro del artefacto. Driver/migrador/runtime mantienen versiones alineadas y no reutilizan permisos DDL innecesarios.

### Incrementos previstos

| Slice | Migraciones objetivo orientativas | Tablas/cambios |
|---|---|---|
| F0 | Ninguna | Java21, Maven y pruebas sin BD |
| F1 | V1 | usuario |
| F2 | V2–V3 | cliente, operacion, historial con objetivos existentes |
| F3 | V4–V5 | venta, ajuste, objetivo venta en historial; solo origen NUEVA |
| F4 | V6–V7 | cobranza, pago, aplicación y objetivo pago en historial |
| F5 | V8–V9 | compensación, reversión, solicitud, referencia de anulación e historial solicitud |
| F6 | V10 si se justifica | Índices/vistas sin columnas duplicadas de saldos |
| F7 | V11 | lote/fila, FK/origen histórico; carga real separada |

Crear SQL y modelo juntos con tests. Historial, anulación e importación incorporan FK solo al existir su tabla. No activar entidades JPA legacy que demanden tablas futuras; el plan define selección explícita y refactorización de relaciones inversas, sin desactivar validate.

## 11. Pruebas y pendientes

| Área | Evidencia requerida |
|---|---|
| Reproducción | Dos bases vacías con mismo commit producen mismo esquema/validate |
| Incremental | Cada slice inicia sin tablas futuras ni beans legacy activados accidentalmente |
| Integridad | Positivos, escala19,2, ASCII6, origen/vendedor, roles/JSON, FK/UQ y null opcional filtrado |
| Negocio | Parciales/FIFO/manual, crédito explícito, reducción/anulación/reversión individual y reasignación |
| Concurrencia | Misma guía/pago, doble aprobación, reintento, operaciones cruzadas y rollback real con barreras |
| Auditoría | Fallo intermedio no deja movimientos sin historia ni operación parcial |
| Reportes | Sumas sin joins multiplicativos, fechas de ingreso/reversión, tramos y último pago/aplicación |
| Históricos futuros | Original/vendedor desconocidos, saldo al corte, repetición/fila cambiada y conciliación por lote |

Pendientes operativos: JDK21 disponible; destino SQL Server aislado y versión/edición; consumidor/auth/HTTPS; primer administrador; talonarios antes de operación real; ejemplos temporales; fuente/corte al preparar importación. No se necesita exportar ni conciliar el esquema de desarrollo descartado.

Pendientes técnicos a comprobar en integración: Instant/datetime2, tipos JPA activos en Boot4, índices filtrados/collation, rango decimal y Flyway/driver/servidor concretos. Ninguno autoriza cambiar framework, migrar a MySQL o construir todo el esquema antes del primer slice.


## Actualización autorizada F3.1 — 13/11/2026

F3.1 usa V3__guias_movimientos_deuda.sql para venta/ajuste y ampliaciones de
operacion e historial_cambio; V1/V2 no cambian. Solo NUEVA e INICIAL están habilitados.
venta.cantidad_docenas es int nullable, positiva si se informa y obligatoria para
NUEVA: prepara históricas desconocidas sin habilitar importación.
Número global varchar(6) único, incluyendo futuras anuladas. El importe inicial
está en ajuste decimal(19,2), sin total/saldo/estado_pago/total_pagado en venta.
No se calcula ni persiste precio promedio. No se crean tablas de cobranzas.

Esta actualización prevalece dentro de F3.1; el resto del documento conserva el diseño histórico/futuro sin autorizar su implementación.
