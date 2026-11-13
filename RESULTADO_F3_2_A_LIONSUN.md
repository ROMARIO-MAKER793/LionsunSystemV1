# F3.2-A — Consultas individuales de guías

Base: auditoria-lionsun, HEAD 6d2b1f4b4a835c9e6d52cebec311b28e10cc9089.
Inicio con árbol limpio. Sin commit/push.

## Implementación

GuiaController agrega obtener(id) para GET /api/guias/{id} y buscarPorNumero(numero)
para GET /api/guias?numero=000123. El parámetro numero es obligatorio: no se
implementa un listado al omitirlo. Ambas rutas devuelven GuiaResponse directamente,
sin envoltorio de recibo ni entidades JPA.

GuiaService/GuiaServiceImpl incorporan los mismos dos métodos. Ambos usan
@Transactional(readOnly=true) y la autorización por roles ya existente.
La búsqueda por número valida exactamente seis dígitos ASCII sin trim/padding.
Inexistencia por ID/número devuelve 404, formato inválido 400.

respuestaConsulta(Venta) consulta los importes INICIAL mediante
AjusteRepository.importesPorVentaYTipo(ventaId, tipo), una proyección BigDecimal.
Exige exactamente uno y que sea positivo/no nulo; en otro caso lanza
ResponseStatusException(500) sin razón ni detalles internos.
No suma iniciales duplicados, no devuelve cero ni lee el recibo.
GuiaMapper.toResponse existente construye importeInicial y saldoInicial con ese
importe. No hay cálculo de precio promedio o consultas de pagos.
No se recorren colecciones de entidades: consulta individual de Venta más
proyección de importes, dentro de la transacción de lectura. No se añadió un
servicio, controller, infraestructura de transacciones o dependencia.

ConfiguracionSeguridad habilita exclusivamente los GET de guía individual y
búsqueda numérica para VENDEDOR/ADMINISTRADOR. Basic y rechazo de usuarios
inactivos permanecen; no hay filtro por propietario o cliente activo para leer.
POST/CSRF y el flujo de escritura no cambian.

## Archivos

Modificados: GuiaController.java, GuiaService.java, GuiaServiceImpl.java,
AjusteRepository.java, ConfiguracionSeguridad.java y LionsunSystemV1ApplicationIT.java.
Creados: GuiaConsultaTest.java y este informe.
VentaRepository y GuiaMapper se reutilizan sin cambios.
No se modificaron entidades ni V1/V2/V3 ni se crearon migraciones.

La prueba previa que esperaba GET /api/guias denegado ahora espera 400 por
numero ausente. Su fixture usa 000321 para no colisionar con 000123 del caso
nuevo al compartir contexto en futuras ejecuciones conjuntas.

## Verificación

Java 21 explícito, Maven Wrapper. Unitarias GuiaConsultaTest (4) y
ManejadorErroresGuiaTest (2): 6 aprobadas, 0 fallos/errores/omisiones, 51.492 s.
Cubren formato sin acceso a repositorios, 404, cardinalidad del inicial y
uso de su importe por ambas consultas; conservan clasificación HTTP de integridad.

Integración dirigida: solo bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt
y consultasIndividualesGuias, usando SQL Server 2022 Testcontainers efímero.
El caso crea una guía responsable del administrador y la lee como vendedor;
compara ambas rutas, importe, ceros iniciales, acceso anónimo/inactivo, 400 y 404.
En la base descartable elimina el inicial para comprobar 500; luego inserta
un importe diferente y comprueba que se lee desde Ajuste en vez del recibo.
Para simular corrupción duplicada retira temporalmente el índice único solo en
esa base, comprueba 500 y restaura el índice en finally. No cambia el script V3.
No se ejecutan C8 ni la suite F3.1.

Evidencia local: target/f32a/unit.log, integration.log e integration-reports.
Integración final: 2 aprobados, 0 fallos/errores/omisiones, BUILD SUCCESS,
3 min 9 s Maven, 156.6 s JUnit de clase. Bootstrap: 5.684 s; consulta: 21.533 s.
La compilación completa de producción y pruebas usa release 21.
No se repitió ningún conjunto por fallo: no hubo fallos en esta actuación.
No se encontraron HY008, QueryTimeoutException, Thread starvation o Failed to
validate connection en el log de esta integración. No demuestra la causa de
advertencias históricas de C8/F3.1.
Cierre verificado: sin contenedores activos ni procesos Maven/Failsafe.
git diff --check correcto. Se mantienen seis entidades y seis repositories activos.
No hay cambios de entidades, migraciones, cobranzas, recibos o ejecutor de operaciones.
Git: seis archivos modificados y dos nuevos, sin staging, commit ni push.

## Límites

SaldoInicial sigue siendo igual al importe inicial porque este incremento no
habilita correcciones o pagos. No representa el futuro saldo vigente calculado.
El número sigue siendo String y no hay búsquedas parciales ni listados por cliente.
No se implementaron F3.2-B, reportes, correcciones, anulaciones o cobranzas.
Las simulaciones de corrupción solo verifican la respuesta ante inconsistencias;
la unicidad del inicial sigue protegida normalmente por V3.
