# Historial de cobranzas — incremento de consulta

## Alcance y contratos

Base: rama `auditoria-lionsun`, HEAD `1852a8182e639863a91c60ab2ab7cf3b11351c22`.
Se añaden únicamente consultas. POST /api/cobranzas, sus modalidades DIRECTO,
FIFO y MANUAL, huellas, recibos y escrituras financieras permanecen intactos.

- `GET /api/clientes/{clienteId}/cobranzas?page=0&size=20`
  devuelve `content`, `page`, `size`, `hasNext`. Admite page >= 0 y size 1..100;
  valores predeterminados 0 y 20. Orden: Operacion.registradoEn DESC, cobranzaId DESC.
  Cliente existente sin cobranzas: 200 con content vacío. Cliente inexistente: 404.
  Paginación inválida: 400. Se admiten clientes inactivos.
- `GET /api/cobranzas/{cobranzaId}` devuelve una cobranza completa; inexistente: 404.
  Una cardinalidad de pagos distinta de uno, o un pago sin aplicaciones, produce
  un error 500 genérico; no se escoge silenciosamente un pago.

Ejemplo ilustrativo de detalle; los mismos objetos forman el content del listado:

```json
{
  "cobranzaId": 12,
  "cliente": { "id": 3, "nombre": "Cliente ejemplo" },
  "responsable": { "id": 2, "nombre": "Vendedor ejemplo" },
  "operacionId": 40,
  "registradoEn": "2026-11-14T17:00:00Z",
  "pago": {
    "pagoId": 12,
    "codigoPago": "PAGO-EJEMPLO",
    "monto": 500.00,
    "metodoPago": "TRANSFERENCIA_BCP",
    "fechaPago": "2026-11-14",
    "aplicaciones": [
      {
        "aplicacionId": 15,
        "guiaId": 101,
        "numeroGuia": "00101",
        "importeAplicado": 300.00,
        "fechaAplicacion": "2026-11-14",
        "operacionId": 40
      },
      {
        "aplicacionId": 16,
        "guiaId": 103,
        "numeroGuia": "00103",
        "importeAplicado": 200.00,
        "fechaAplicacion": "2026-11-14",
        "operacionId": 40
      }
    ]
  }
}
```

Ejemplo de página vacía: `{"content":[],"page":0,"size":20,"hasNext":false}`.
Los identificadores, códigos, montos y fechas proceden de los registros originales.
El código de pago del ejemplo es ilustrativo; la consulta devuelve el código real.
registradoEn procede de Operacion como Instant UTC; fechaPago y fechaAplicacion
son LocalDate efectivos originales. No se añade saldo actual ni se reconstruyen
recibos idempotentes. Los nombres del cliente y responsable son los actuales del
maestro: esta API no ofrece un snapshot histórico de esos nombres.

## Consultas y consistencia

CobranzaConsultaService y su implementación readOnly recuperan proyecciones
escalares; los controladores nunca exponen entidades JPA.

1. Adquirir la puerta compartida del cliente con el repository existente.
2. Paginar las cabeceras mediante Slice, sin COUNT; la fila adicional solo decide
   hasNext. No se pagina un fetch join de colecciones.
3. Recuperar pagos en lote para los IDs de las cabeceras de la página.
4. Recuperar aplicaciones en lote para esos pagos, ordenadas por pago, secuencia e ID.
5. Agrupar por identificadores y construir un único objeto de pago por cobranza.

Una página no vacía ejecuta cuatro consultas de negocio, incluida la puerta; el
detalle ejecuta cinco porque descubre antes el cliente mediante consulta escalar.
Una página vacía no ejecuta las dos consultas de hijos. No se multiplican los
montos por joins ni se cargan asociaciones perezosas para construir la respuesta.

En detalle la consulta escalar inicial no solicita locks retenidos. Después se
adquiere la puerta S del cliente y se recupera la cabecera, verificando de nuevo
su cliente antes de ensamblar los hijos. Pagos siguen adquiriendo puerta X del
cliente antes de las guías. La puerta compartida dura toda la transacción de
consulta; una escritura de cobranza debe esperar, o la lectura debe esperar a
su confirmación/rollback. No se introduce un orden inverso ni se cambia el
aislamiento global. Los locks se liberan al finalizar la transacción.

Basic, usuarios activos, roles VENDEDOR/ADMINISTRADOR y CSRF permanecen vigentes.
Ambos roles tienen lectura global. GET no necesita token CSRF. El servicio también
comprueba los roles. DTOs no incluyen credenciales, hashes, huellas o recibos.
No hay migraciones, índices, entidades nuevas ni cambios a V1–V7.

## Verificación

Ejecutado con Java 21 explícito y Maven Wrapper offline. No se ejecutó la suite
histórica completa ni se accedió a bases persistentes. Un único SQL Server de
Testcontainers para esta ejecución; base aleatoria efímera, Flyway V1–V7 y
validación JPA satisfactorios.

| Ejecución | Resultado | Duración |
| --- | --- | --- |
| `-Dtest=HistorialCobranzaTest test` | 3 unitarias aprobadas; 0 fallos/errores/omitidas | 57.872 s total; 5.552 s pruebas |
| `-Pintegration -Dtest=HistorialCobranzaTest -Dit.test=LionsunSystemV1ApplicationIT#bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt+historialCobranzasContratoYLotes+historialEsperaPagoSinLeerParciales verify` | Las mismas 3 unitarias aprobadas; 3 métodos de integración aprobados, incluido bootstrap; 0 fallos/errores/omitidas | 4 min 12 s total; 199.4 s clase de integración |

Integraciones ejecutadas, según el XML de Failsafe:

- bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt: 6.078 s.
- historialCobranzasContratoYLotes: 38.935 s.
- historialEsperaPagoSinLeerParciales: 14.216 s.

Cobertura unitaria: paginación inválida sin acceso a datos, cliente/cobranza
inexistentes, página vacía sin consultas de hijos, cero o varios pagos por
cabecera producen 500 sin escoger uno.

Cobertura HTTP/SQL: vacío y 404, parámetros inválidos, orden por instante técnico
y desempate por ID, navegación y hasNext, Directo/FIFO/MANUAL, cliente inactivo,
ambos roles y rechazo de credenciales ausentes o de usuario inactivo. Comprueba
responsable, operaciones, fecha efectiva e instante UTC, nombres actuales,
aplicaciones únicas y completas, suma de aplicaciones igual al único importe
del pago, y ausencia de campos sensibles y saldo actual. El recibo_json de las
tres operaciones permanece idéntico al POST original después de consultar.

Medición sobre el servicio, excluyendo autenticación HTTP: cuatro consultas
Hibernate tanto para size=1 como para size=3; cinco para detalle. Así se comprueba
que el número de consultas no crece por cobranza/aplicación ni aparece un COUNT.

Concurrencia determinista mediante puertas y observación de esperas SQL: para
ambos endpoints se mantiene un escritor con puerta X y un cambio no confirmado
en pago; el GET espera y, tras rollback, devuelve exactamente los datos previamente
confirmados. En sentido inverso se retiene la puerta S de una lectura y se lanza
un POST real: permanece esperando mientras el historial ve solo el pago confirmado;
al terminar la lectura, el POST confirma y la siguiente consulta ve ambos pagos.
No se usan únicamente dos hilos lanzados a la vez ni esperas fijas como prueba
del bloqueo.

Evidencias locales ignoradas por Git: target/hist-unit.log,
target/hist-integration.log y reportes Surefire/Failsafe. Se observaron advertencias
de prelogin durante el arranque previo a que Testcontainers declarara listo SQL
Server; la ejecución posterior aprobó. No se registraron en esta ejecución errores
de timeout/deadlock ni avisos Hikari de starvation o validación de conexión.
Esto no determina la causa de los incidentes anteriores. No se ajustaron timeouts,
aislamiento ni assertions históricas. `git diff --check` satisfactorio.

## Archivos y límites

Nuevos: cuatro DTO de consulta, CobranzaConsultaService y su implementación,
HistorialCobranzaTest y este informe. Modificados: CobranzaController, los tres
repositories de cobranza/pago/aplicación, importación de componentes de la aplicación,
regla GET de seguridad y LionsunSystemV1ApplicationIT. Sin traslados ni eliminaciones.

La paginación no mantiene un snapshot entre distintas peticiones; nuevos ingresos
pueden desplazar las páginas siguientes. Cada respuesta se construye completa bajo
la puerta compartida. El tamaño limita las cabeceras, no trunca aplicaciones.
No se certifica rendimiento para cuentas o pagos con cantidades grandes de aplicaciones.

Siguen abiertas las observaciones anteriores de contención por cliente, timeouts y
avisos Hikari: este incremento no demuestra su causa ni las declara resueltas.
La lectura retiene la puerta del cliente durante la carga completa y puede retrasar
un cobro del mismo cliente. No se cambian timeouts ni se añaden índices sin evidencia.
Fuera de alcance: reversiones, créditos, reportes, totales consolidados y frontend.
Sin commit ni push; los cambios quedan para revisión.
