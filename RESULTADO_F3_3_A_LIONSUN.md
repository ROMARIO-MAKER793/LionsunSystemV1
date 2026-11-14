# F3.3-A — Corrección básica auditada de guías

Base: auditoria-lionsun, f3816227334d7e88ad7931f977a311e9662a1edd.
Árbol limpio al iniciar. Sin commit/push ni inicio de F3.3-B/F4.

## Contrato y flujo

PATCH /api/guias/{id}, Basic y CSRF, cabecera Idempotency-Key obligatoria.
CorregirGuiaBasicaRequest exige version no negativa y motivo no vacío de hasta
1000 caracteres. Los setters registran presencia diferenciada:

- Campo ausente: conservar.
- cantidadDocenas o fechaEntrega null: 400.
- Docenas: Integer positivo, sin coerción de fracciones a enteros.
- Fecha: LocalDate no futura según Clock en America/Lima.
- observaciones null: limpiar; texto opcional hasta 1000 caracteres.
- Sin campos corregibles o sin cambio efectivo normalizado: 400.

No se enlaza JSON a Venta. Campos no autorizados se rechazan mediante la política
vigente de propiedades desconocidas. No se cambian cliente, número, vendedor,
origen, importe, operación de alta ni movimientos monetarios.
La fecha efectiva del INICIAL original se conserva como dato histórico;
la fechaEntrega corregida se audita en Venta.

GuiaController.corregir delega en GuiaService.corregir/GuiaServiceImpl.corregir.
El actor activo deriva de autenticación. EjecutorOperacion reserva/reproduce
CORREGIR_GUIA_BASICA; su hash incluye ID, versión, motivo normalizado,
presencias y valores. Ausencia y null explícito no se confunden.
Dentro de la transacción del ejecutor: barrera de fase, lockById de Venta,
permiso, comparación de versión, snapshot anterior, modificación de campos,
flush de Venta, historial antes/después y recibo. No hay transacción exterior,
REQUIRES_NEW ni otra infraestructura idempotente.

VENDEDOR solo corrige su propia guía; ADMINISTRADOR cualquiera. Ajena 403,
inexistente 404, versión antigua 409. @Version de Venta incrementa al guardar.
El bloqueo pesimista y la comparación siguen el enfoque existente de clientes;
el handler traduce también OptimisticLockingFailureException a 409 vacío.
Replay idéntico devuelve 200 y recibo original sin duplicar auditoría;
misma clave con contenido distinto conserva 409.
Un fallo interno de integridad devuelve 500 seguro y revierte versión, campos,
historial y reserva/recibo, según el manejador de F3.1.

## Barrera explícita de fase sin pagos

BarreraFaseSinPagos es soporte técnico, no un servicio financiero ni una consulta
ficticia tienePagos. No tiene property/flag para desactivarla.
En cada ejecución nueva de corrección exige:

1. Los seis tipos JPA de F3 actuales exactamente.
2. Los seis repositories activos actuales exactamente.
3. Ausencia de beans identificables del paquete cobranzas.
4. Visibilidad de metadatos mediante permiso VIEW DEFINITION de la base.
5. Solo las siete tablas actuales (seis de aplicación y Flyway), en dbo;
   se revisan tablas de usuario de todos los esquemas de esa base.

Si difiere la composición, falta permiso, falla la consulta o aparece una tabla
inesperada, responde 503 sin razón interna, para ambos roles, y no confirma
efectos. No se crean pagos, aplicaciones, entidades o repositories anticipados.
La introspección SQL usa JdbcTemplate con la transacción vigente.
No se conceden permisos automáticamente; en un entorno sin visibilidad suficiente
la corrección queda bloqueada. El replay ya confirmado no modifica datos.

**Requisito obligatorio de F4:** sustituir esta barrera por una consulta real de
antecedentes de aplicaciones/pagos y el protocolo concurrente correspondiente,
incluidos antecedentes compensados/revertidos. Activar F4 sin esa sustitución
debe bloquear las correcciones; no se debe ampliar listas ni añadir un flag para
eludirla. Nuevas tablas incluso no financieras requieren revisión explícita de
esta barrera conservadora, no una relajación automática.

## Migración y archivos

V4__habilitar_correccion_basica_guia.sql solo amplía ck_operacion_tipo,
conservando los tipos previos e incorporando CORREGIR_GUIA_BASICA.
No altera el CHECK de motivo ni tablas/columnas. V1/V2/V3 intactas.
HistorialCambio y EjecutorOperacion se reutilizan sin modificaciones.

Creados: CorregirGuiaBasicaRequest, BarreraFaseSinPagos, V4,
CorreccionGuiaContratoTest, BarreraFaseSinPagosTest y este informe.
Modificados: GuiaController, GuiaService, GuiaServiceImpl, VentaRepository
(lockById), ManejadorErroresGuia, ConfiguracionSeguridad (solo PATCH),
LionsunSystemV1Application (import explícito de barrera), prueba de integración
y constructores de GuiaConsultaTest/GuiaListadoTest por la dependencia añadida.
No se eliminaron clases ni se activó cobranzas.

## Verificación

Java 21 explícito, Maven Wrapper, ejecución secuencial.
Unitarias: CorreccionGuiaContratoTest 2, BarreraFaseSinPagosTest 3,
GuiaConsultaTest 4 y GuiaListadoTest 4: 13 aprobadas,
0 fallos/errores/omisiones, Maven 58.294 s.
Cubren presencia/JSON, motivo/versión, fase válida, composición/metadata no
verificables y consultas existentes.

Integración dirigida en SQL Server 2022 Testcontainers efímero:
esquema/metamodelo actualizado a V4, bootstrap y correccionBasicaGuiasAuditada.
No se ejecuta C8 ni suites completas anteriores.
Se comprueban docenas propias, ajena denegada, administrador sobre guía de otro,
fecha/observaciones, limpieza null, entradas inválidas/campos prohibidos,
sin efecto, versión antigua, replay, conflicto de contenido, historial,
rollback de auditoría y reutilización de clave fallida, carrera de versiones
y bloqueo con una tabla de prueba incompatible.
La tabla sintética solo existe en la base efímera y se retira en finally;
no es una tabla financiera anticipada ni forma parte de V4.

Evidencia local: target/f33a/unit.log e integration.log con reportes.
Integración final: 3 métodos aprobados, 0 fallos/errores/omisiones,
BUILD SUCCESS, Maven 2 min 40 s, JUnit clase 133.5 s.
Esquema/metamodelo: 1.150 s; bootstrap: 3.518 s; corrección: 51.105 s.
La carrera observó twoDistinctSessionsBlocked=true y respuestas [409,200]:
una corrección se confirmó y la otra rechazó la versión obsoleta.
No hubo fallos ni reejecuciones de conjuntos en esta actuación.
La compilación completa de producción/pruebas se realizó con release 21.
No aparecen HY008, QueryTimeoutException, Thread starvation o
Failed to validate connection en el log de esta ejecución.
No se atribuye por ello una causa a avisos históricos.
Tras finalizar no había contenedores activos ni procesos Maven/Failsafe.
git diff --check correcto; AGENTS.md, cobranzas y V1/V2/V3 sin diferencias.
Git: diez archivos modificados y seis nuevos, sin staging, commit ni push.

## Límites

Mientras F4 no exista, esta garantía es de composición de fase, no una consulta
por guía a pagos inexistentes. No se certifican antecedentes de una base externa
o un sistema de cobros ajeno. No hay correcciones monetarias, pagos, aplicaciones,
anulaciones, reportes o precios promedio.
La corrección no cambia ni crea Ajuste: importe inicial y saldo inicial permanecen.
