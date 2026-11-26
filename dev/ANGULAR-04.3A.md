# Angular 04.3A — Registro de nuevas guías

Rama `feature/frontend-angular`. Se conservan los cambios anteriores de Clientes y Guías. Sin cambios Java, SQL, Flyway, autenticación, reglas financieras ni datos UX021-01. Sin commit ni push. Las escrituras del ensayo Chrome son simuladas en memoria; no se envían al backend.

## Contratos reales inspeccionados

- `POST /api/guias`, HTTP **201**, cabecera obligatoria `Idempotency-Key`.
- Cuerpo `RegistrarGuiaRequest`: `clienteId`, `numeroGuia`, `fechaEntrega`, **`cantidadDocenas`**, `importeTotal`, `observaciones` opcionales. El formulario omite `vendedorId`: el servidor asigna al usuario autenticado como responsable. VENDEDOR no puede enviar ese campo; ADMINISTRADOR puede hacerlo en el contrato, pero este incremento no incorpora un selector adicional.
- Respuesta `ReciboGuiaResponse`: `{version: 1, operacionId, guia}`. El identificador de `guia` abre `/app/guias/:id`. No confundir `version` del recibo con el versionado de la guía.
- Roles de creación: ADMINISTRADOR y VENDEDOR. LECTOR permanece en consulta. El backend sigue autorizando cada operación.
- `GET /api/clientes?nombre=...&page=n&size=20` busca clientes reales. No tiene total de elementos: se usa el contrato existente de páginas de hasta 20 elementos.
- `GET /api/guias?numero=NNNNNN` comprueba el número físico sin escribir ni adoptar registros. `GET /api/guias/{id}` carga el detalle existente.
- `GET /api/auth/csrf` proporciona el token JSON enmascarado. El interceptor obtiene uno vigente antes de cada intento explícito, conserva las cookies mediante el interceptor de sesión y no repite automáticamente el POST.

Validaciones: cliente seleccionado y activo; número textual de exactamente seis dígitos; fecha efectiva válida no futura según America/Lima; docenas enteras entre 1 y 2147483647; importe positivo con hasta 17 dígitos enteros y dos decimales; observaciones de hasta 1000 caracteres. El servidor comprueba existencia, estado y unicidad. Un 409 puede significar número ocupado, cliente inactivo o conflicto de idempotencia: no se presenta siempre como duplicado.

El importe se conserva como texto decimal y se serializa como literal JSON numérico exacto, sin pasar por Number ni efectuar cálculos financieros. Las consultas de detalle preexistentes deserializan importes JSON como números JavaScript; su presentación de cantidades extremas fuera de la precisión exacta de Number sigue siendo una limitación de lectura, no corregida mediante redondeos o un nuevo límite de negocio.

## Flujo y recuperación de resultado incierto

Nueva guía aparece en Guías para los roles autorizados. El formulario busca y selecciona un cliente; texto libre no sustituye su ID. No genera números, docenas ni movimientos financieros automáticamente.

Al guardar se inmovilizan cuerpo y clave UUID en memoria. Se bloquea el doble envío y se exige HTTP 201 con recibo compatible antes de confirmar y navegar. Al regresar a Guías queda aplicada la búsqueda del número creado. Inicio y las fichas consultan datos actuales al navegar; no se añaden consultas administrativas de fondo ni invalidaciones de pagos ajenos a la creación.

Ante timeout, desconexión, 5xx o recibo inesperado:

1. No se muestra éxito ni se reenvía automáticamente.
2. Se conserva el intento original y se ofrece **Consultar número sin reenviar**.
3. Encontrar una guía no demuestra qué operación la creó: no se adopta ni se redirige automáticamente. Un 404 tampoco descarta una petición todavía en proceso.
4. **Reintentar el mismo envío** requiere intervención explícita y conserva cuerpo y clave. El contrato real de idempotencia identifica actor, tipo de operación y clave; un replay del mismo cuerpo recupera el recibo, sin crear otra guía. Cambiar el cuerpo con la misma clave provoca conflicto.
5. Un conflicto 409 permite preparar otro intento solo tras confirmación expresa. Los errores corregibles 400/404 conservan los campos para revisión. Un 403 no dispara reintentos automáticos; si el contrato informa `CSRF_INVALIDO`, el reintento explícito obtiene un token nuevo.

Mientras se envía, se impide salir mediante la navegación Angular. Con borrador o resultado incierto se advierte antes de salir o recargar. **La clave no persiste al forzar una recarga, cerrar la pestaña o cerrar sesión**: reconciliar primero mediante GET; no recrear a ciegas el registro con otra clave. Logout cancela consultas y elimina selección, borrador y resultados. No se usa localStorage/sessionStorage para los datos.

## Archivos de este incremento

- Nuevos: `frontend/src/app/guias/guia-registro.ts`, `.html`, `.css`, `.spec.ts`; `registro-guia.model.ts`; `guias-csrf.interceptor.ts`; `frontend/src/app/shared/csrf-escritura.ts`; este informe.
- Extendidos: `guias.service.ts`, `guias.ts`, `guias.html`, `guias.css`, `guia-detalle.ts`, `guia-detalle.html`, `app.routes.ts`, `app.config.ts`, `layout/layout.ts` y `dev/clientes-chrome.tests.mjs`.
- `clientes/clientes-csrf.interceptor.ts` delega en la misma utilidad CSRF, conservando sus rutas y comportamiento.
- No se eliminan ni trasladan archivos.

## Recuperación de la prueba interrumpida

La reproducción del código 1 se detuvo en la búsqueda del cliente, antes del POST. El formulario escuchaba `ngSubmit` sin una directiva de formulario que lo emitiera. Se corrigió únicamente su enlace a `submit`, evitando la navegación nativa. Una prueba adicional envía el evento DOM y comprueba GET, resultados y ausencia de escrituras.

Tras esa corrección, Chrome superó el timeout y replay, y detectó una expectativa incorrecta del test: recuperar filtros en memoria después de recargar toda la aplicación. Se comprueba ahora el regreso con filtros durante navegación Angular y, por separado, la recarga del detalle sin repetir el POST.

## Verificación reproducible

Desde `frontend`:

```powershell
npm.cmd run build
npm.cmd test
```

Desde la raíz, con el Angular existente disponible en localhost:4200:

```powershell
node dev/clientes-chrome.tests.mjs --registro-guias
git diff --check
```

La suite anterior tenía 259 pruebas, incluidas 49 de registro. La regresión del evento DOM añade una prueba: el total esperado es 260. El ensayo Chrome intercepta todas las rutas `/api/`, crea un único registro en memoria, pierde su respuesta y exige dos intentos con clave/cuerpo idénticos y una sola creación simulada. Comprueba HTTP 201, navegación al detalle, ceros iniciales, consulta previa/posterior, recarga sin POST, VENDEDOR sin reportes administrativos, ausencia de almacenamiento y anchos 1280/375/320 px. Esta simulación no acredita por sí sola una escritura real ni prueba internamente Spring Security.

Resultado final de esta continuación, 26/11/2026:

- Compilación de producción aprobada, sin errores TypeScript: 39.418 s, bundle inicial 468.64 kB.
- Suite completa: **260/260 aprobadas**, 10 archivos, cero fallos y cero omitidas. Duración Vitest 59.91 s, además de 51.743 s de compilación de las pruebas. Incluye 50 casos de registro y los 210 anteriores.
- Chrome `--registro-guias`: código 0, resultado OK, duración del comando 6.82 s; un registro simulado y dos POST con la misma clave/cuerpo, para 1280/375/320 px.
- `git diff --check`: aprobado; solo avisos de normalización LF/CRLF. Backend, recursos Java y archivos de autenticación sin diferencias. `.local` y `frontend/dist` siguen ignorados.
- Servicios saludables existentes conservados; no se iniciaron instancias duplicadas ni se reiniciaron Angular, Spring Boot o SQL Server.

## Validación real: solo por el Product Owner

1. Iniciar sesión como ADMINISTRADOR o VENDEDOR en `http://localhost:4200`. Abrir Guías → Nueva guía.
2. Seleccionar un cliente ficticio activo de pruebas ajeno a UX021-01. No crear ni alterar clientes de ese lote para este ensayo.
3. Elegir manualmente un número de seis dígitos distinto de 970001–970008. Pulsar **Consultar número sin reenviar** y revisar GET en Network. Un 404 es una comprobación previa, no una reserva del número; el backend sigue controlando la unicidad.
4. Indicar fecha de entrega actual o pasada en Lima, docenas 1, importe pequeño `1.50` y observación identificable `PRUEBA UX043A <fecha-hora>`. El Product Owner es quien pulsa Guardar.
5. En Network verificar GET CSRF y POST `/api/guias` con HTTP 201 y recibo versión 1, sin copiar ni compartir tokens o cookies. El botón debe bloquearse mientras se procesa.
6. En el detalle comprobar ID real, número conservando ceros, cliente, fecha, importe y saldo S/ 1.50. Recargar y comprobar persistencia mediante GET; buscar nuevamente el número. La restricción única del backend impide una segunda guía con ese mismo número.
7. Si la respuesta resulta incierta, permanecer en el formulario, consultar el número y revisar datos antes de decidir un reintento explícito del mismo envío. No forzar errores con escrituras repetidas contra la base persistente.

No se ha ejecutado esta escritura real automáticamente. No se registran pagos, créditos, anulaciones ni correcciones. Quedan fuera de 04.3A y sujetos a autorización de su incremento; no se inicia 04.3B.
