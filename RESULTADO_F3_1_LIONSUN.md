# F3.1 — Registro de guías y deuda inicial

## Corrección posterior autorizada — clasificación HTTP de integridad

Esta sección sustituye la clasificación general a 409 descrita en el informe
original, que se conserva como historial. ManejadorErroresGuia ahora responde
409 únicamente si la cadena contiene ConstraintViolationException de Hibernate
con nombre exacto uq_venta_numero, código SQL Server 2627/2601 y SQLState 23000.
No se analiza texto SQL ni se confía en un mensaje que solo mencione el nombre.
Si no puede comprobarse ese duplicado, responde 500 con cuerpo vacío.
El handler no registra la excepción ni devuelve detalles internos.
Los ResponseStatusException de negocio/replay conservan su código.
GuiaServiceImpl, EjecutorOperacion y V1/V2/V3 no se modificaron en esta corrección.

Pruebas adicionales: ManejadorErroresGuiaTest y GuiaContratoTest, 4 métodos
aprobados, 0 fallos/errores/omisiones, Maven 26.453 s. Compilación Java 21.
Integración dirigida: bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt y
registroGuiasAtomicoIdempotenteYAutorizado, 2 aprobados, 0 fallos/errores/omisiones,
Maven 4 min 29 s. Comprobó duplicado 409 real (incluida carrera), replay,
conflicto idempotente, errores forzados de auditoría/recibo 500 con cuerpo vacío,
rollback de todos los efectos y reutilización de clave fallida.
También se actualizó a 500 la expectativa de fallos internos forzados en venta/ajuste.
No se ejecutó C8 ni se cambiaron sus límites.

Evidencia local en target/f31-http/unit.log e integration.log y sus XML.
Se observó un aviso Hikari Thread starvation or clock leap, delta aproximado
2 min 12 s; el contexto tardó 167.018 s en iniciar y después completó las pruebas.
Su causa no está demostrada. El éxito no resuelve esa observación.
No hubo cambios financieros, de transacciones, idempotencia o migraciones.

Fecha: 13/11/2026. Rama auditoria-lionsun, base dc01c71fdb7ce1259abbf3422329140f55dbbd0c.
Al iniciar, árbol limpio. Sin commit/push ni continuación de F3.2/F4.

## Alcance y comportamiento

POST /api/guias recibe Idempotency-Key y JSON con clienteId, numeroGuia,
fechaEntrega, cantidadDocenas, importeTotal, observaciones opcionales y vendedorId
solo para administrador. Responde 201 application/json con recibo versionado:
version, operacionId y guia. La guía incluye id, numeroGuia, clienteId,
vendedorId, fechaEntrega, cantidadDocenas, importeInicial, saldoInicial,
observaciones, origen y version. Saldo inicial es el resultado original del alta,
no una proyección del saldo actual ni una columna persistida.

Número manual global de seis dígitos ASCII sin normalizar o completar.
Cliente existente y activo; cliente inexistente 404, inactivo 409.
VENDEDOR registra para sí mismo y no puede enviar vendedorId, ni siquiera el propio
(403). ADMINISTRADOR puede seleccionar un VENDEDOR activo o a sí mismo; no otro
administrador. Responsable inexistente 404; inactivo/no autorizado 403.
Actor siempre autenticado, nunca enviado por cliente.

Fecha entrega LocalDate no futura según America/Lima, sin límite artificial de
antigüedad. BigDecimal positivo, rango decimal(19,2), centavos sin redondeo.
Docenas Integer positivas obligatorias: deserializador local rechaza fracciones,
texto, booleanos y desbordamientos, sin cambiar coerciones de otros módulos.
Observaciones opcionales hasta 1000 caracteres, normalizadas mediante ComandoCanonico.
Entradas inválidas 400; conflictos de integridad/idempotencia 409.
Basic, BCrypt12, CSRF y roles existentes se conservan.

No hay precio promedio, detalle por modelos, catálogo, borrador, saldo mutable,
totalPagado o estadoPago. No hay GET/PUT/PATCH de guías ni API genérica de ajustes.

## Persistencia y flujo

1. Controller valida contrato y delega en la interfaz GuiaService.
2. GuiaServiceImpl valida fechas/importes, deriva actor y responsable y canoniza el comando.
3. EjecutorOperacion reserva/reproduce la clave por actor/tipo/clave en su transacción.
4. Dentro de los efectos se bloquea el cliente con lockById existente y se valida
   su estado y el responsable. Se guarda Venta NUEVA con docenas y operación de alta.
5. Se guarda Ajuste INICIAL positivo, fecha efectiva igual a entrega y secuencia 1.
6. Se registra HistorialCambio con venta_id y snapshot sin secretos.
7. Se completa el recibo y se confirma todo junto. El replay devuelve el original,
   sin repetir validaciones del efecto ni crear deuda adicional.

No se modificó EjecutorOperacion ni se añadió otra infraestructura transaccional.
GuiaServiceImpl no envuelve el ejecutor en una transacción externa.
Venta referencia Cliente y Usuario; Ajuste referencia Venta y Cliente, y conserva
operacion_id. Venta conserva operacion_alta_id. Historial agrega venta_id como
objetivo exclusivo. Se retira de Venta la asociación a AplicacionPago inactiva.
Venta/Ajuste dejan de heredar BaseEntity; no se cambia BaseEntity ni cobranzas.
La fecha técnica y actor derivan de Operacion; Venta usa @Version.

V3 crea únicamente venta/ajuste, índices, FK y CHECK; amplía el tipo/motivo de
Operacion y el objetivo de HistorialCambio. INICIAL único por guía y secuencia
única por operación. Solo NUEVA/INICIAL se admiten actualmente.
cantidad_docenas SQL int nullable, positiva cuando existe y obligatoria para NUEVA.
La nulabilidad prepara históricas desconocidas, pero no habilita su importación.
V1/V2 permanecen byte a byte intactas. Hibernate continúa en validate.

Registro explícito de seis entidades y seis repositories: Usuario, Cliente,
Operacion, HistorialCambio, Venta y Ajuste. No se amplió el component scan.
Solo se habilitó POST /api/guias en seguridad. Cobranzas sigue sin beans,
repositories, entidades gestionadas ni rutas activas.

## Archivos

Creados bajo src/main/java/com/lionsun/guias:

- controller/GuiaController.java y ManejadorErroresGuia.java.
- dto/RegistrarGuiaRequest.java, GuiaResponse.java, ReciboGuiaResponse.java y DocenasDeserializer.java.
- entity/OrigenVenta.java.
- mapper/GuiaMapper.java.
- service/GuiaService.java y service/impl/GuiaServiceImpl.java.

Modificados: guias/entity/Venta.java, Ajuste.java y TipoAjuste.java;
guias/repository/VentaRepository.java y AjusteRepository.java;
LionsunSystemV1Application.java, auditoria/entity/HistorialCambio.java,
configuracion/ConfiguracionPersistencia.java y ConfiguracionSeguridad.java.

Eliminadas exclusivamente las seis piezas autorizadas: AjusteService,
AjusteServiceImpl, AjusteMapper, CrearAjusteRequest, EditarAjusteRequest y AjusteResponse.
Sin consumidores activos; solo una prueba de ausencia referenciaba la interfaz.
Se actualizó esa comprobación a ausencia del bean antiguo.
EstadoVenta/EstadoPago y VentaNoEncontradaException se conservan; no se eliminaron
otras clases. Los enums antiguos ya no participan del modelo activo.

Pruebas: creado unit/GuiaContratoTest.java y actualizado
integration/LionsunSystemV1ApplicationIT.java para V3, seis tipos/repositorios,
ausencia de rutas/servicios antiguos y flujo dirigido F3.1.
Documentación: actualizaciones aditivas a ARQUITECTURA_LIONSUN.md,
REQUISITOS_LIONSUN_MVP.md, DISENO_BD_LIONSUN_V1.md y PLAN_IMPLEMENTACION_LIONSUN.md,
conservando decisiones históricas; creado este informe.

## Verificación e incidencias

Java explícito OpenJDK JBR 21.0.8, Maven Wrapper. Unitarias dirigidas:
GuiaContratoTest (2), ConfiguracionTecnicaTest (2), ResolverValidacionVendedorTest (6).
Primera ejecución: 10 aprobadas, 0 fallos/errores/omisiones, 23.939 s.
Tras completar el snapshot de guía, compilación y ejecución final:
10 aprobadas, 0 fallos/errores/omisiones, 32.502 s. No se contabilizan como 20 casos distintos.
Se compilan todas las fuentes productivas y las 17 fuentes de pruebas, release 21.

Integración dirigida en una sola clase y contenedor por ejecución, seleccionando:
flywayMigratesV1AndV2AndHibernateValidatesOnlyActiveSlice,
bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt,
legacyFinancialEndpointsAndServicesAreAbsent y registroGuiasAtomicoIdempotenteYAutorizado.
Los tres primeros verifican esquema/tipos, crean los usuarios necesarios y comprueban
aislamiento. No se ejecutó la suite completa C8 ni el smoke.

Primer intento: error de preparación, 0 fallos de assertions/1 error, 47.484 s.
SQL Server devolvió 207/S0001, columna venta_id inválida: el lote de V3 añadía la
columna y la usaba sin frontera de lote. Se investigó y añadió GO; V1/V2 intactas.
Evidencia preservada: target/f31/integration-attempt1.log y directorio de reportes homónimo.

Segundo intento: 4 métodos, 3 aprobados/1 fallo/0 errores/0 omisiones, 2 min 16 s.
Esperado [201,409] en carrera; observado [201,403]. La prueba nueva compartía
cookies CSRF, a diferencia del helper de concurrencia existente que usa clientes
independientes. Se sustituyó por ese helper sin cambiar protección CSRF ni la
assertion de unicidad. Hasta ese punto aprobaron alta, validaciones, replay y
rollback forzado en Venta, Ajuste, HistorialCambio y actualización del recibo.
Evidencia preservada: target/f31/integration-attempt2.log y sus reportes.

Verificación final: 4 aprobados, 0 fallos, 0 errores y 0 omisiones,
BUILD SUCCESS, 2 min 17 s Maven (131.7 s JUnit de clase).

| Método | Tiempo s |
|---|---:|
| flywayMigratesV1AndV2AndHibernateValidatesOnlyActiveSlice | 0.699 |
| bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt | 3.014 |
| legacyFinancialEndpointsAndServicesAreAbsent | 7.305 |
| registroGuiasAtomicoIdempotenteYAutorizado | 61.883 |

La carrera final registró twoDistinctSessionsBlocked=true y respuestas [201,409].
Se verificó también reutilizar satisfactoriamente la clave de una operación
revertida por fallo del recibo. Los CHECK forzados solo existen durante cada
escenario de prueba y se retiran mediante finally; no forman parte de V3.

La integración usa SQL Server 2022 CU20 en Testcontainers con el guard
ContainerOnlyDriver existente y base aleatoria nueva por ejecución, sin mocks de
persistencia. Flyway migró V1/V2/V3 y Hibernate validó los seis tipos.
Se conservan application/integration logs y XML en target/f31, fuera de Git.
Reportes finales: integration.log, integration-reports, unit-final.log,
unit-final-reports y concurrency-final.txt. Los reportes ajenos a las clases
seleccionadas que puedan permanecer en target no se contabilizan.

Balance final: 10 casos unitarios dirigidos y 4 de integración aprobados;
los intentos anteriores fallidos quedan registrados por separado, sin ocultarlos
ni sumarlos como casos adicionales. No hubo omisiones en los conjuntos finales.
En el log final no se encontraron HY008, QueryTimeoutException, Thread starvation,
Failed to validate connection ni Command could not be timed out. Esto no
determina la causa de las observaciones históricas de C8.

Comprobación de cierre a las 15:45:12: sin contenedores activos ni procesos
Maven/Failsafe. Un único SQL Server y Maven a la vez; cierre normal de recursos.
git diff --check correcto; únicamente cambios del incremento, sin staging,
commit ni push. AGENTS.md, cobranzas y V1/V2 sin diferencias.

## Límites y pendientes

No se implementaron correcciones de guías/docenas, pagos, aplicaciones, reportes,
importación histórica o nuevas reglas de F3.2/F4. La única deuda activa de este
slice es INICIAL. No interpretar saldoInicial del recibo como saldo vigente futuro.
Las futuras operaciones deben conservar la reserva global del número y la
inmutabilidad de los movimientos. No se reutiliza la suma antigua de ajustes.

La causa de advertencias Hikari/JDBC históricas de C8 no queda resuelta por F3.1.
No se aumentaron timeouts ni se modificaron locks/transacciones existentes.
No hubo conexión a bases persistentes, migraciones sobre datos reales, commit o push.
