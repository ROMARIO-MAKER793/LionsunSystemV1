# F3.2-B — Guías paginadas por cliente

Rama auditoria-lionsun; base 6916699de6bcc18a6d64e930787aadcdce75269f.
Árbol limpio al iniciar. Sin commit/push ni inicio de F3.3/F4.

## Implementación y contrato

GET /api/clientes/{clienteId}/guias?page=0&size=20 se incorpora al GuiaController
existente. Sus mappings anteriores ahora indican la ruta completa para conservar
POST /api/guias y ambos GET individuales sin registrar otro controller.
GuiaService y GuiaServiceImpl incorporan listarPorCliente(clienteId,page,size).
Se ejecuta en transacción readOnly, sin EjecutorOperacion ni efectos de escritura.

La respuesta PaginaGuiasResponse contiene content (GuiaResponse), page, size y
hasNext. No devuelve totalElements, importes agregados ni estadísticas.
page>=0 y size entre 1 y 100, por defecto 20; inválidos producen 400.
Cliente inexistente 404; cliente existente sin guías o página fuera de contenido
devuelve content vacío y hasNext=false. No se filtra activo ni propietario.
La seguridad existente /api/clientes/** admite ambos roles autenticados; no se
cambió ConfiguracionSeguridad ni CSRF. No se exponen entidades JPA.

## Consultas y N+1

VentaRepository.findByClienteId(clienteId,Pageable) devuelve Slice<Venta>,
ordenado por fechaEntrega DESC e id DESC. EntityGraph carga las relaciones
to-one cliente/vendedor en la consulta, sin paginar colecciones.
Slice solicita como máximo size+1 para conocer hasNext, sin COUNT de totales.

AjusteRepository.importesPorVentasYTipo(ids,INICIAL) ejecuta:

select a.venta.id as ventaId, a.monto as monto
from Ajuste a where a.venta.id in :ids and a.tipo=:tipo

La proyección ImporteInicial solo trae ID e importe para toda la página.
El servicio indexa por ID y rechaza duplicados, ausencias o importes inválidos
con 500 sin razón interna. No se suma ni se completa con cero.
Luego reutiliza GuiaMapper. No se consultan recibos de idempotencia.

Hay una comprobación de existencia del cliente, una consulta paginada de guías
y una de iniciales por página no vacía, independientemente de su tamaño.
La página vacía no consulta iniciales. La autenticación puede añadir su consulta
habitual de usuario. No se instrumentó un benchmark de rendimiento; las unitarias
verifican una única invocación del repository de ajustes para varios IDs.

## Archivos

Modificados: GuiaController, GuiaService, GuiaServiceImpl, VentaRepository,
AjusteRepository y LionsunSystemV1ApplicationIT.
Creados: PaginaGuiasResponse, GuiaListadoTest y este informe.
GuiaMapper, DTO GuiaResponse, entidades, seguridad y migraciones permanecen intactos.

## Verificación

Java 21 explícito y Maven Wrapper, compilación de producción y pruebas.
GuiaListadoTest (4) y GuiaConsultaTest (4): 8 aprobadas,
0 fallos/errores/omisiones, Maven 37.247 s.
Cubren validación, inexistencia/página vacía, ausencia/duplicación de inicial y
consulta en bloque con orden estable; conservan consulta por ID/número.

Integración dirigida con SQL Server 2022 Testcontainers efímero:
bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt y listadoGuiasPorCliente.
El caso genera tres guías del administrador y las consulta como vendedor,
verifica orden por fecha y desempate ID, páginas 0/1/2, size por defecto,
400/401/404, cliente inactivo y compatibilidad de consultas individuales.
Comprueba importe de Ajuste y simula ausencia/duplicación en la base temporal.
El índice único se retira temporalmente solo en esa prueba y se restaura en finally;
no se modifica V3 ni una base persistente. No se repiten C8/F3.1 completos.

Evidencia: target/f32b/unit.log, integration.log e integration-reports.
Resultado final: 2 métodos aprobados, 0 fallos/errores/omisiones,
BUILD SUCCESS, Maven 3 min 37 s (JUnit clase 203.0 s).
Bootstrap: 5.675 s; listadoGuiasPorCliente: 50.985 s.
No se repitió ninguna ejecución por fallos.
La compilación de producción y pruebas se completó con Java 21.
Sin contenedores ni procesos Maven/Failsafe activos al finalizar.
No se encontraron HY008, QueryTimeoutException, Thread starvation ni
Failed to validate connection en el log de esta ejecución.
git diff --check correcto. V1/V2/V3, configuración y cobranzas sin diferencias.
Árbol: seis archivos modificados y tres nuevos; sin staging, commit ni push.

## Limitaciones

La paginación por offset es determinista para el mismo estado de datos; nuevas
altas concurrentes pueden desplazar elementos entre peticiones de páginas.
No se promete una instantánea compartida entre peticiones independientes.
Solo se revisa integridad de las guías de la página solicitada.
SaldoInicial es el inicial de F3.1, sin cálculos futuros de pagos/correcciones.
Sin precio promedio, reportes, nuevos saldos, tablas o migraciones.
