# F5-CREDITO / C1 — Consultas de crédito disponible

Base: auditoria-lionsun, HEAD 2e3873ffd7bf355c068159e4c00a6c8d7db74aa4.
Árbol inicial limpio. Incremento exclusivo de lectura; no comienza C2/C3/C4.
Estado: IMPLEMENTADO Y VERIFICADO mediante pruebas dirigidas. Observación de
timeout/Hikari de la primera integración permanece abierta, sin causa demostrada.

## Contratos HTTP

Basic y usuarios activos, roles VENDEDOR/ADMINISTRADOR en HTTP y servicio.
Lectura global según política existente; clientes activos e inactivos admitidos.
GET no requiere token CSRF. La protección de escrituras permanece intacta.

### GET /api/clientes/{clienteId}/credito?page=0&size=20

Respuesta 200:

```json
{
  "clienteId": 1,
  "creditoDisponibleTotal": 75.15,
  "content": [{
    "pagoId": 2,
    "codigoPago": "PAGO-10-1",
    "cobranzaId": 2,
    "operacionId": 10,
    "fechaPago": "2026-01-02",
    "montoOriginal": 100.25,
    "aplicadoNeto": 25.10,
    "disponible": 75.15
  }],
  "page": 0,
  "size": 20,
  "hasNext": false
}
```

Ejemplo ilustrativo, no una operación creada por C1. Content contiene únicamente
pagos con disponible positivo, por fechaPago ASC, pagoId ASC. El total incluye
TODOS los pagos del cliente, independientemente de la página. Cliente sin pagos,
o solo con pagos totalmente aplicados/revertidos válidos: total 0.00 y content [].
Página fuera de rango conserva el total y devuelve content [], hasNext false.

### GET /api/clientes/{clienteId}/credito/movimientos?page=0&size=20

Respuesta: clienteId, content, page, size, hasNext. Cada elemento contiene:

- tipo: INGRESO_PAGO, APLICACION_PAGO, COMPENSACION_APLICACION o REVERSION_PAGO.
- referenciaId: PK de la fila indicada por tipo; identidad del evento = tipo + referenciaId.
- pagoId, codigoPago, cobranzaId: origen monetario original.
- guiaId y aplicacionId: presentes para aplicación/compensación; null en ingreso/reversión.
- operacionId, tipoOperacion, actorId: operación real que produjo el evento.
- fechaEfectiva: fecha original del pago, aplicación, compensación o reversión.
- registradoEn: instante técnico UTC de la operación, con sufijo Z.
- importe: monto positivo del evento original; reversión usa el monto del pago completo.

Orden estable: registradoEn DESC, operacionId DESC, tipo ASC, referenciaId DESC.
La página SQL recupera size+1 para decidir hasNext, sin COUNT. Página vacía: [].

Son eventos de trazabilidad del dinero fuente, NO un extracto de deltas sumables de
crédito. Un ingreso completamente aplicado también muestra ingreso y aplicación.
Una reversión muestra el evento de reversión y sus compensaciones; sumar esos
importes como salidas duplicaría efectos. No se inventa un movimiento de remanente,
ni un saldo anterior/después cuya reconstrucción histórica no esté garantizada.
Cada aplicación conserva la operación que la creó, aunque difiera de la del pago;
tipoOperacion permite distinguir futuros consumos cuando se autoricen.

### GET /api/clientes/{clienteId}/estado-cuenta

Agrega creditoDisponible (BigDecimal, cero 0.00 cuando corresponde). Conserva
cliente, deudaPendienteTotal, cantidadGuiasPendientes, importeVigenteTotal,
totalAplicado y ultimoPago, con sus cálculos actuales. No netea deuda con crédito.
ultimoPago sigue significando último pago vigente; consumir crédito en el futuro
no debe crear un nuevo ingreso ni modificar la fecha del pago original.

Para ambas consultas nuevas: page >=0, size 1..100, defaults 0/20; entrada inválida
400, autenticación ausente/inactiva 401, rol no autorizado 403, cliente inexistente
404 e inconsistencia financiera 500 genérico, sin SQL. Integridad se valida también
con página vacía o fuera de rango. No se reciben actor, saldo o pago fuente del cliente HTTP.

## Fórmulas e integridad

NetoAplicacion = montoAplicado - SUM(compensaciones).
AplicadoNetoPago = SUM(NetoAplicacion).
MontoVigentePago = monto original si no existe reversión; cero si existe.
DisponiblePago = MontoVigentePago - AplicadoNetoPago.
CreditoDisponibleTotal = SUM(DisponiblePago).

Se agregan compensaciones por aplicación ANTES de unir originales y sumar por pago.
SQL usa decimal(37,2) para agregados/restas; Java BigDecimal y setScale(2, UNNECESSARY).
Ausencia legítima de aplicaciones/compensaciones vale cero; nunca se truncan errores.
Se rechazan montos originales no positivos, sobrecompensación de cualquier aplicación,
netos negativos, aplicado neto superior al monto del pago y pago revertido con neto
distinto de cero. También se rechazan aplicaciones netas entre clientes diferentes.
Una aplicación histórica totalmente compensada no aporta neto a otro cliente.

No se calcula crédito de un revertido ignorando sus aplicaciones: primero se exige
que estén compensadas. No hay Math.max financiero ni nueva tabla/columna editable.

## Responsabilidades y consistencia

CreditoController depende de CreditoConsultaService y CreditoConsultaServiceImpl
contiene validación y construcción de DTO. PagoRepository incorpora proyecciones
escalares y dos consultas nativas de lectura. Se importan explícitamente los nuevos
componentes; no se amplía el escaneo de entidades ni repositories.

Transacción readOnly con puerta S del cliente retenida hasta completar cálculo,
validación y paginación. Reutiliza el protocolo actual: cobranzas/reversiones toman
puerta X. Estado de cuenta conserva sus locks de guías y consulta crédito en la misma
transacción; su llamada al servicio vuelve a comprobar la puerta S.
No cambia aislamiento global, timeouts, ejecutor, huellas ni SNAPSHOT de deudores.

Consultas esperadas: crédito 2 (puerta + agregados), movimientos 3 (más UNION paginada),
estado de cuenta 7 (las cinco anteriores más puerta/agregados de crédito). Sin N+1
ni joins de colecciones que multipliquen dinero; sin índices o migraciones nuevas.

## Verificación

Java 21.0.8 explícito, Maven Wrapper offline. Primer intento dentro del sandbox:
java.exe rechazado por permisos y wrapper no iniciado. Reejecución autorizada fuera
del sandbox: compilación main/test correcta; 8 unitarias, 6 aprobadas y 2 errores de
fixture Mockito (stubbing anidado), cero fallos/omitidas; Maven 28.870 s.
Se prepararon los mocks antes del stubbing del repository, sin cambiar assertions.

Primera integración dirigida: 8 unitarias aprobadas; 5 métodos IT, 3 aprobados,
1 fallo y 1 error, sin omitidos. Maven 7 min 33 s; clase IT 420.0 s.
Bootstrap aprobó (3.955 s), estadoCuentaTotalesYUltimoPago aprobó (65.101 s),
creditoIntegridadFueraDePagina aprobó (20.016 s).

creditoContratoFuentesYMovimientos falló (27.304 s) al comparar BigDecimal 145.20
contra 145.2 del parser JSON: diferencia de escala del fixture, no diferencia
monetaria. Se comprueba la representación HTTP con dos decimales y se compara
valor decimal exacto con compareTo; las pruebas de DTO siguen comprobando escala.

creditoLecturasEsperanEscritor dio TimeoutException (177.542 s) en get(20 segundos)
DESPUÉS de observar bloqueo SQL y ejecutar rollback del escritor. El log registró
Hikari housekeeper delta 2 min 38 s. No demuestra deadlock, causa de memoria/CPU,
ni regresión monetaria. Una observación anterior mostró SQL Server 51.53% CPU y
1.047 GiB/3 GiB; tampoco identifica causa. El intento de jcmd encontró el proceso
ya cerrado, sin captura de hilos válida. No se cambian timeouts ni producción.
Se añade diagnóstico de ruta/etapa, hilos y esperas SQL si vuelve a vencer el GET,
sin adelantar señales, relajar assertions o alterar límites de espera.

Segunda integración, limitada a los casos pendientes más bootstrap indispensable:
BUILD SUCCESS; 8 unitarias repetidas y 3 métodos IT aprobados, cero fallos, errores
u omitidos. Maven 2 min 38 s; clase IT 119.9 s. CreditoConsultaTest: 5 casos, 1.712 s;
EstadoCuentaTest: 3 casos, 0.309 s.

| Método IT | Resultado | Segundos |
|---|---|---:|
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | Aprobado | 5.620 |
| creditoContratoFuentesYMovimientos | Aprobado | 39.063 |
| creditoLecturasEsperanEscritor | Aprobado | 8.141 |

Balance de casos distintos aprobados: 8 unitarias y 5 métodos IT, incluido bootstrap;
no sumar las repeticiones como casos nuevos. Estado de cuenta e integridad aprobaron
en la primera integración sobre el mismo código productivo; la segunda solo cambia
fixture decimal e instrumentación diagnóstica. No se repite la suite histórica.

Contrato verificó cero sin pagos, fuentes íntegramente aplicadas y revertidas excluidas,
parcial con dos compensaciones sin duplicación, pago sin aplicaciones con crédito
completo, total independiente de página, cliente inactivo, cliente inexistente,
ambos roles, credenciales ausentes/inactivas, parámetros inválidos, separación de
otro cliente y ausencia de secretos. Paginó 11 eventos sin duplicados con referencias
de los cuatro tipos. Hibernate Statistics confirmó 2 consultas en crédito y 3 en
movimientos para size=1/100; estado de cuenta confirmó 7 y recibos antiguos intactos.
La autorización de servicio rechazó autenticación sin rol.

Integridad rechazó sobreaplicación por pago, sobrecompensación por aplicación y
reversión incompletamente compensada también fuera de página, con errores genéricos.
Unitarias adicionales comprobaron centavos no representables, negativos y valores
inválidos. La concurrencia observó espera SQL ante puerta X de cliente y lectura
confirmada después del rollback en los tres endpoints; no se aumentaron esperas.

El timeout anterior no se reprodujo y no se generó credito-c1-diagnostico.txt.
Eso NO demuestra una corrección causal ni resuelve las observaciones históricas.
No hubo nueva señal Hikari de starvation ni SQL 1205 en el segundo log. Advertencias
de Mockito, prelogin y validación negativa se conservan sin atribuirles causalidad.
Contenedores y procesos Maven/Failsafe cerrados al final; git diff --check correcto.

Comandos: Java 21 explícito, Maven Wrapper -o -B -ntp -Pintegration,
-Dtest=CreditoConsultaTest,EstadoCuentaTest; objetivo verify. Primera selección IT:
bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt + estadoCuentaTotalesYUltimoPago
+ creditoContratoFuentesYMovimientos + creditoIntegridadFueraDePagina
+ creditoLecturasEsperanEscritor. Segunda selección: bootstrap y los dos casos de la tabla.
Los nombres se proporcionan con -Dit.test=LionsunSystemV1ApplicationIT# y separador +.

Evidencias ignoradas: target/credito-c1-verificacion.log, credito-c1-primera.xml,
credito-c1-diagnostico.log, credito-c1-final.xml y reportes Surefire/Failsafe.
No se ejecutó smoke ni benchmark, ni se certifica ausencia universal de deadlocks.

Fixtures de integración exclusivamente en base aleatoria efímera con ContainerOnlyDriver,
Testcontainers SQL Server y V1–V8 + JPA validate. Los pagos parcialmente aplicados,
sin aplicaciones y liberaciones parciales se insertan solo en esos fixtures, sin
rutas HTTP nuevas de escritura. Los fixtures no constituyen soporte productivo C2/C3/C4.

## Archivos

Creados: CreditoController, CreditoResponse, MovimientosCreditoResponse,
CreditoConsultaService, CreditoConsultaServiceImpl, CreditoConsultaTest y este informe.
Modificados: PagoRepository, EstadoCuentaResponse, EstadoCuentaServiceImpl,
LionsunSystemV1Application, EstadoCuentaTest y LionsunSystemV1ApplicationIT.
Sin traslados ni eliminaciones.

## Límites y siguientes dependencias

Las fuentes se paginan después de validar/cargar proyecciones de TODOS los pagos
del cliente: respuesta acotada, memoria/trabajo proporcional a pagos. Movimientos
se pagina en SQL, pero también valida previamente todos esos pagos. Los agregados
pueden explorar compensaciones de otras cuentas según el plan SQL. No se certifica
rendimiento para cuentas grandes; no se introducen índices sin medición.
Peticiones distintas no comparten snapshot y pueden desplazar páginas.

C1 permite observar fixtures con crédito, pero las escrituras actuales siguen
rechazando excedentes. El historial antiguo y la reversión aún conservan sus
limitaciones ante pagos sin aplicaciones o con liberaciones previas: adaptar en C2
antes de permitir generación productiva en C3. C4 deberá incorporar APPLICAR_CREDITO,
su migración desde V9 y consumo explícito bajo puerta X. No se inicia ninguno.
Crear guía sigue sin consumir crédito; los contratos de escritura no cambian.

Sin cambios V1–V8, V9, entidades, registro/reversión de cobros, recibos, auditoría
histórica, seguridad, deudores o frontend. Sin bases persistentes ni commit/push.
