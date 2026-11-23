# Rol LECTOR y Flyway V11

Base: auditoria-lionsun, 4e650e66e333d93f4f92890fce203a86e30b9764, árbol limpio.
Estado: IMPLEMENTADO Y VERIFICADO mediante las selecciones dirigidas documentadas.
Sin commit ni push. No se inicia Angular.

## Persistencia

V11__habilitar_rol_lector.sql reemplaza exclusivamente ck_usuario_rol de
dbo.usuario, permitiendo VENDEDOR, ADMINISTRADOR y LECTOR. WITH CHECK valida
las filas existentes; no hay DML, tablas o columnas nuevas. V1–V10 intactas.
Flyway administra la transacción DDL; no hay COMMIT ni ejecución no transaccional
propia del script. No se modifica bootstrap.

## Matriz de permisos

| Capacidad | VENDEDOR | ADMINISTRADOR | LECTOR |
|---|---|---|---|
| Identidad y CSRF propios | Sí | Sí | Sí |
| Clientes, guías, deuda, cuenta, cobranzas, crédito | Sí | Sí | Sí, solo GET |
| Reportes F6-A/B/C/D/E | No | Sí | Sí, solo GET |
| Crear/editar clientes, guías, cobrar/aplicar crédito | Permisos anteriores | Permisos anteriores | No |
| Estado de cliente, anulación, reversión | No | Sí | No |
| Consultar/crear usuarios y crear lectores | No | Sí | No |

Los permisos financieros y de corrección anteriores conservan sus restricciones.
En ClienteServiceImpl y GuiaServiceImpl solo se amplían métodos de consulta;
la autorización de clase continúa protegiendo escrituras. En los servicios
exclusivamente de lectura y reportes se amplía únicamente @PreAuthorize.
Las fórmulas, repositorios y DTOs financieros no cambian.

GET autorizados explícitamente al LECTOR:

- /api/auth/me y /api/auth/csrf (autenticados).
- /api/clientes y /api/clientes/{id}; /api/clientes/deudores.
- /api/guias (búsqueda por numero) y /api/guias/{id}.
- /api/clientes/{id}/guias y /estado-cuenta.
- /api/clientes/{id}/cobranzas; /api/cobranzas/{id}.
- /api/clientes/{id}/credito y /credito/movimientos.
- /api/admin/reportes/resumen.
- /api/admin/reportes/ventas y /ventas/agrupaciones.
- /api/admin/reportes/cobranzas y /cobranzas/agrupaciones.
- /api/admin/reportes/deudores y /deudores/{id}/guias.
- /api/admin/clientes/{id}/movimientos-guias.

No hay permiso global /api/admin/** para LECTOR. POST, PUT, PATCH y DELETE
de negocio quedan denegados. Gestión de usuarios queda exclusivamente administrativa.
Se conservan Basic, usuarios activos, BCrypt12, CSRF y denyAll. Bootstrap sigue
siendo local no web; no se incorpora una ruta para invocarlo.

## Alta administrativa

POST /api/admin/usuarios/lectores, exclusivamente ADMINISTRADOR, HTTP201.
Requiere Basic y CSRF. Request: nombre, username, password. Reutiliza
CrearVendedorRequest y su protección de validación/toString, con validación de
contraseña actual (mínimo12 caracteres, máximo72 bytes UTF-8), normalización de
username, unicidad y BCrypt. La respuesta UsuarioResponse no incluye secretos.
El rol se fija a LECTOR; no existe parámetro de rol. Propiedades desconocidas
como rol se rechazan según configuración vigente. Username duplicado:409;
datos inválidos:400; sin permiso:403; usuario inactivo:401.
POST /api/admin/usuarios conserva su alta de VENDEDOR. No se crea API para
administradores, edición de usuarios, recuperación o cambio de contraseñas.
El alta de cuentas conserva la semántica anterior sin Idempotency-Key.

## Pruebas

Unitarias: AltaLectorTest (3), IdentidadContratoTest (2) y
ResolverValidacionVendedorTest (6): 11 aprobadas, 0 fallos/errores/omisiones;
BUILD SUCCESS, Maven 1 min 09 s. Evidencia target/lector-unitarias.log y reportes
Surefire. Java21 explícito y Maven Wrapper offline. Integración RolLectorIT
inicial: 5 métodos ejecutados, 4 aprobados y 1 error, sin fallos de assertions
ni omisiones; Maven 3 min 31 s, clase 175.3 s. El error está en la consulta de
metadatos de migracionConservaRolesYRechazaOtros: SQLServer402/S0001,
"The data types bit and bit are incompatible in the add operator" al sumar
is_disabled+is_not_trusted. Se corrige únicamente la consulta de prueba usando
CASE con comparación booleana, sin cambiar V11 ni producción. No se elimina
la assertion de CHECK habilitado y confiable.
Evidencia inicial preservada en target/lector-integracion.log,
target/lector-integracion-inicial.xml y .txt.

Verificación posterior exclusivamente de migracionConservaRolesYRechazaOtros:
1 aprobada, 0 fallos/errores/omisiones; BUILD SUCCESS, Maven 1 min 57 s,
clase 80.27 s. Evidencia target/lector-migracion-verificada.log y XML/TXT
Failsafe del método individual. No se repitieron las otras cuatro integraciones
ni unitarias; no hubo reintento ciego. El único cambio tras el error fue la
consulta de metadatos del test, sin cambiar producción ni migración.

Resultado global: 11 unitarias y 5 integraciones distintas aprobadas; sin
verificaciones esenciales pendientes. No se afirma una nueva ejecución conjunta
de los cinco métodos tras la corrección. Las cuatro integraciones iniciales
aprobadas son altaSeguraYPermisosPrevios, todasLasEscriturasYAdministracionDenegadas,
consultasCompletasSinEscrituras y serviciosNoPermitenEscrituraAlLector.
La comparación de once tablas antes/después de los GET y de las escrituras
rechazadas aprobó. La nueva migración se ejecutó solo en bases efímeras.

Comandos con Java21 y Maven Wrapper offline:

- test -Dtest=AltaLectorTest,IdentidadContratoTest,ResolverValidacionVendedorTest
- -Pintegration test-compile failsafe:integration-test failsafe:verify -Dit.test=RolLectorIT
- -Pintegration test-compile failsafe:integration-test failsafe:verify
  -Dit.test=RolLectorIT#migracionConservaRolesYRechazaOtros

Integración dedicada con SQL Server
efímero: migrar hasta V10, insertar administrador/vendedor, verificar rechazo
previo de LECTOR, iniciar aplicación y aplicar V11. Verificar los tres roles y
rechazo SQL de otro valor, consultas GET con datos, prohibiciones con CSRF válido,
servicios invocados directamente como LECTOR, alta/BCrypt/duplicado/intento de
escalada, inactivo y comparación exacta de once tablas antes/después de GET.
No se repiten suites financieras C1–C5/F6.
Se actualiza solo la expectativa de versión final de esquema del smoke test
histórico, de V10 a V11; no se ejecuta su suite. La migración se comprueba en
la integración dedicada de este incremento.

## Archivos del incremento

Nuevos: este informe, src/main/resources/db/migration/V11__habilitar_rol_lector.sql,
src/test/java/com/lionsun/unit/AltaLectorTest.java y
src/test/java/com/lionsun/integration/RolLectorIT.java.

Modificados (17):

- identidad: RolUsuario, UsuarioController, UsuarioService y UsuarioServiceImpl.
- configuracion: ConfiguracionSeguridad.
- clientes/service/impl: ClienteServiceImpl, DeudoresConsultaServiceImpl y
  EstadoCuentaServiceImpl (solo anotaciones de consulta).
- guias/service/impl: GuiaServiceImpl (solo anotaciones de consulta).
- cobranzas/service/impl: CobranzaConsultaServiceImpl y CreditoConsultaServiceImpl
  (solo autorización de lectura).
- operaciones/service/impl: ResumenAdministrativoServiceImpl, ReporteVentasServiceImpl,
  ReporteCobranzasServiceImpl, ReporteDeudoresServiceImpl y
  MovimientosGuiasClienteServiceImpl (solo autorización de lectura).
- test/integration: LionsunSystemV1ApplicationIT (solo expectativa de versión V11).

Sin cambios de dependencias, bootstrap, V1–V10, repositorios ni DTOs financieros.
Sin traslados, eliminaciones, staging, commit o push.
Diff revisado: fórmulas y cuerpos de las consultas financieras intactos; solo
autorización ampliada donde corresponde. git diff --check correcto. Base Git
conservada; 17 archivos modificados y 4 nuevos. Avisos LF/CRLF sin errores.

## Límites operativos

LECTOR puede ver los datos comerciales/financieros autorizados de todos los
clientes; no hay filtrado por dueño ni ocultación adicional de datos comerciales.
V11 debe aplicarse antes de provisionar lectores. No se aplica a bases reales
en esta intervención. Las credenciales son individuales; sin nueva gestión
de contraseñas. Nombres actuales y consistencia de cada consulta conservan
sus contratos previos. Persisten JDBC/HY008 histórico, latencias, arranque lento,
aviso Hikari sin causa demostrada, benchmark pendiente y concurrencia limitada.
