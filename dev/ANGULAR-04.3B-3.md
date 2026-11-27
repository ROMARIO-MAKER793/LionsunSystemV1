# Angular 04.3B-3 — Validación de guías con pagos aplicados

27/11/2026. Rama `feature/frontend-angular`, HEAD `7b3a90936005069d0eaac0c2131cfbcb2b188959`. Se preservan los cambios pendientes de B-1/B-2. El PO confirmó corrección y anulación sin pagos; su valoración visual queda registrada, con rediseño expresamente aplazado.

**Esta entrega prepara los casos y comprueba código, unitarias y HTTP simulado. No crea clientes, guías o cobranzas persistentes ni ejecuta las solicitudes manuales siguientes. La validación real con pagos sigue pendiente del PO.**

## Contratos y aplicación de un pago

| Operación | Contrato real |
|---|---|
| Crear cliente | POST `/api/clientes`, datos generales, 201, `{contrato:1,operacionId,cliente}` |
| Registrar guía | POST `/api/guias`, clienteId, numeroGuia textual de seis dígitos, fechaEntrega, cantidadDocenas entera positiva, importeTotal, observaciones; 201, `{version:1,operacionId,guia}` |
| Registrar cobranza aplicada | POST `/api/cobranzas`, clienteId, guiaId, monto, metodoPago, fechaPago, referencia/observaciones opcionales, modoDistribucion GUIA; 201 |
| Corregir importe | PATCH `/api/guias/{id}/importe`, version, motivo, nuevoImporte; 200, recibo v2 cuando hay antecedentes |
| Anular | POST `/api/admin/guias/{id}/anulacion`, version, motivo; 201, recibo propio v1 sin objeto guia |

Todos los comandos comerciales requieren sesión, CSRF e Idempotency-Key. El actor lo determina el servidor. No se envían aplicaciones arbitrarias para el modo GUIA: PagoServiceImpl crea Cobranza, Pago y AplicacionPago juntos. Cada aplicación identifica pago, guía, monto, operación, secuencia y fecha efectiva. Cuando el pago cabe en el saldo de la guía indicada, se aplica entero a esa guía; si lo excede, el backend puede redistribuir y generar crédito. Por eso esta preparación usa únicamente pagos 80/60 sobre guías nuevas de 100, sin excedentes.

El recibo de este pago simple es `ReciboCobranzaResponse`: **versionContrato:1**, operacionId, cobranzaId, pagoId, aplicacionId, codigoPago, monto, metodoPago, fechaPago, fechaAplicacion, importeAplicado y saldoPendiente. No confundir versionContrato con version del recibo de guía ni con su versión optimista.

ADMINISTRADOR ejecutará las dos operaciones finales. VENDEDOR no puede corregir el importe de una guía con ninguna aplicación histórica, incluso con neto cero; anulación es exclusiva de ADMINISTRADOR. LECTOR solo consulta. Crear una guía o aplicar un pago puede cambiar su versión: siempre leerla de nuevo, nunca escribir una versión supuesta.

## Casos independientes y valores esperados

Crear dos clientes nuevos, uno por caso, y una sola guía nueva en cada uno. Nombres y observaciones: `PRUEBA UX043B3-<marca-unica>-A` y `PRUEBA UX043B3-<marca-unica>-B`. Números físicos libres elegidos por el PO, no los de fixtures automáticos. No usar UX021-01, la guía S/ 1.50, la de B-1 ni las guías ya probadas en B-2.

| Dato | Caso A: reducir con aplicaciones | Caso B: anular con aplicaciones |
|---|---:|---:|
| Guía nueva | 100.00 | 100.00 |
| Pago original, aplicado inicialmente | 80.00 | 60.00 |
| Saldo antes de la operación final | 20.00 | 40.00 |
| Operación final | Corregir a 50.00 | Anular |
| Importe/obligación final | 50.00 | 0.00 |
| Aplicado neto final | 50.00 | 0.00 |
| Saldo final | 0.00 | 0.00 |
| Compensación de aplicación | 30.00 | 60.00 |
| Crédito liberado | 30.00 | 60.00 |
| Pago original conservado | 80.00, VIGENTE | 60.00, VIGENTE |
| Estado de guía | VIGENTE | ANULADA |

A emite CORRECCION_ABONO por **50**, con variación de obligación **−50**; libera **30** de aplicación. Son conceptos distintos. El recibo monetario v2 informa aplicadoAnterior 80, aplicadoFinal 50, saldoPendienteFinal 0 y creditoLiberado 30.

B emite ANULACION por **100**, con variación **−100**, y compensa **60**. El recibo propio v1 informa obligacionAnterior 100, importeAjuste 100, obligacionFinal 0, saldoFinal 0 y creditoLiberado 60. El ID/número de la guía permanecen y el número sigue reservado.

No hay otro ingreso: cada cliente conserva un pago original, una aplicación original y una compensación nueva. No se crea ReversionPago, no se cambia el monto/fecha del pago y no se consume crédito automáticamente. El crédito disponible total será 30/60 únicamente porque cada cliente empieza sin otras operaciones. La interfaz mantiene etiquetas separadas aunque ambos valores coincidan numéricamente.

## Preparación manual — no ejecutada por Codex

1. Confirmar backend configurado para `LionsunSystemV1_Dev` y servicios necesarios activos; localhost por sí solo no demuestra el destino JDBC. Conservar instancias saludables. No ejecutar migraciones, Docker, generadores o cargas para esta prueba.
2. Entrar como ADMINISTRADOR en Chrome. Crear los dos clientes ficticios exclusivos y sus guías de 100 desde Angular. Docenas 1; entrega de hoy o pasada en Lima; observación con la marca completa. Registrar ID de cliente, ID/número de guía para A y B. No reutilizar registros previos.
3. Revisar antes del pago, mediante GET: cliente activo/nombre correcto; guía VIGENTE de ese cliente, número/observación correctos, importe y saldo 100; crédito 0, cobranzas vacías y ninguna otra guía del cliente. Si algo difiere, detenerse sin corregir datos para forzar el resultado.
4. El registro de cada pago es una escritura real adicional. El PO debe revisar y ejecutar personalmente una solicitud de 80 para A y otra de 60 para B. No hay formulario de Cobranzas nuevo ni SQL directo.

### Preparar sesión y solicitudes en PowerShell

Desde la raíz, en una terminal privada del PO. El helper existente mantiene cookies, obtiene CSRF enmascarado y no utiliza Basic. Este bloque autentica y hace GET; **no registra pagos**. Las credenciales se reciben en diálogo local, nunca en el chat.

```powershell
. .\dev\sesion-api.ps1
$origenB3 = 'http://localhost:8484'
$sesionB3 = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$credencialB3 = Get-Credential -Message 'ADMINISTRADOR de desarrollo para UX043B3'
$csrfB3 = Iniciar-SesionApi $origenB3 $sesionB3 $credencialB3 30
$credencialB3 = $null
$sesionB3.Headers.Clear()
$actorB3 = Invoke-RestMethod "$origenB3/api/auth/me" -WebSession $sesionB3
if (!$actorB3.activo -or $actorB3.rol -ne 'ADMINISTRADOR') { throw 'Se requiere ADMINISTRADOR activo.' }

$marcaB3 = Read-Host 'Marca completa sin sufijo A/B: PRUEBA UX043B3-<marca-unica>'
if (!$marcaB3.StartsWith('PRUEBA UX043B3-')) { throw 'Marca de prueba inesperada.' }
$clienteAB3 = [int](Read-Host 'ID del cliente NUEVO A')
$guiaAB3 = [int](Read-Host 'ID de la guía NUEVA A')
$clienteBB3 = [int](Read-Host 'ID del cliente NUEVO B')
$guiaBB3 = [int](Read-Host 'ID de la guía NUEVA B')
if ($clienteAB3 -le 0 -or $clienteBB3 -le 0 -or $guiaAB3 -le 0 -or $guiaBB3 -le 0 -or
    $clienteAB3 -eq $clienteBB3 -or $guiaAB3 -eq $guiaBB3) { throw 'IDs inválidos o escenarios no independientes.' }
$fechaPagoB3 = Read-Host 'Fecha efectiva del pago en Lima, yyyy-MM-dd, no futura'
$fechaValidadaB3 = [datetime]::ParseExact($fechaPagoB3, 'yyyy-MM-dd', [Globalization.CultureInfo]::InvariantCulture)

foreach ($casoB3 in @(
    @{Letra='A'; Cliente=$clienteAB3; Guia=$guiaAB3},
    @{Letra='B'; Cliente=$clienteBB3; Guia=$guiaBB3}
)) {
    $cB3 = Invoke-RestMethod "$origenB3/api/clientes/$($casoB3.Cliente)" -WebSession $sesionB3
    $gB3 = Invoke-RestMethod "$origenB3/api/guias/$($casoB3.Guia)" -WebSession $sesionB3
    $gsB3 = Invoke-RestMethod "$origenB3/api/clientes/$($casoB3.Cliente)/guias?page=0&size=20" -WebSession $sesionB3
    $psB3 = Invoke-RestMethod "$origenB3/api/clientes/$($casoB3.Cliente)/cobranzas?page=0&size=20" -WebSession $sesionB3
    $crB3 = Invoke-RestMethod "$origenB3/api/clientes/$($casoB3.Cliente)/credito?page=0&size=20" -WebSession $sesionB3
    if (!$cB3.activo -or $cB3.nombre -cne "$marcaB3-$($casoB3.Letra)" -or
        $gB3.clienteId -ne $casoB3.Cliente -or $gB3.estado -ne 'VIGENTE' -or
        $gB3.importeVigente -ne 100 -or $gB3.saldoPendiente -ne 100 -or
        !$gB3.observaciones -or !$gB3.observaciones.Contains("$marcaB3-$($casoB3.Letra)") -or
        @($gsB3.content).Count -ne 1 -or $gsB3.hasNext -or $gsB3.content[0].id -ne $casoB3.Guia -or
        @($psB3.content).Count -ne 0 -or $psB3.hasNext -or $crB3.creditoDisponibleTotal -ne 0) {
        throw 'El escenario no corresponde a un cliente y guía nuevos exclusivos. No enviar pagos.'
    }
    Write-Host "Caso $($casoB3.Letra): cliente $($cB3.id), guía $($gB3.id), número $($gB3.numeroGuia), importe/saldo 100, crédito 0."
}

# Preparar UNA vez. Si ya hay un intento, no regenerar clave o cuerpo.
if ((Get-Variable intentoPagoAB3 -ErrorAction SilentlyContinue) -or
    (Get-Variable intentoPagoBB3 -ErrorAction SilentlyContinue)) { throw 'Ya hay intentos en memoria. Revisar antes de preparar otros.' }
$intentoPagoAB3 = [pscustomobject]@{
    Caso='A'; Clave=[guid]::NewGuid().ToString();
    Cuerpo=(@{ clienteId=$clienteAB3; guiaId=$guiaAB3; monto=[decimal]'80.00'; metodoPago='EFECTIVO';
        fechaPago=$fechaPagoB3; referencia="$marcaB3-A"; observaciones="$marcaB3-A"; modoDistribucion='GUIA' } | ConvertTo-Json -Compress)
}
$intentoPagoBB3 = [pscustomobject]@{
    Caso='B'; Clave=[guid]::NewGuid().ToString();
    Cuerpo=(@{ clienteId=$clienteBB3; guiaId=$guiaBB3; monto=[decimal]'60.00'; metodoPago='EFECTIVO';
        fechaPago=$fechaPagoB3; referencia="$marcaB3-B"; observaciones="$marcaB3-B"; modoDistribucion='GUIA' } | ConvertTo-Json -Compress)
}

function Enviar-PagoB3($Intento) {
    $proteccionB3 = $null; $cabecerasB3 = @{}
    try {
        $proteccionB3 = Obtener-CsrfSesion $origenB3 $sesionB3 30
        $cabecerasB3 = @{ 'X-Requested-With'='XMLHttpRequest'; 'X-XSRF-TOKEN'=$proteccionB3.token; 'Idempotency-Key'=$Intento.Clave }
        $httpB3 = Invoke-WebRequest "$origenB3/api/cobranzas" -Method Post -UseBasicParsing -WebSession $sesionB3 `
            -Headers $cabecerasB3 -ContentType 'application/json; charset=utf-8' `
            -Body ([Text.Encoding]::UTF8.GetBytes($Intento.Cuerpo)) -TimeoutSec 30 -MaximumRedirection 0
        if ([int]$httpB3.StatusCode -ne 201) { throw 'No se confirmó HTTP 201.' }
        $rB3 = $httpB3.Content | ConvertFrom-Json
        if ($rB3.versionContrato -ne 1 -or $rB3.pagoId -le 0 -or $rB3.aplicacionId -le 0) { throw 'Recibo no confirmado.' }
        [pscustomobject]@{ Caso=$Intento.Caso; Operacion=$rB3.operacionId; Cobranza=$rB3.cobranzaId; Pago=$rB3.pagoId;
            Aplicacion=$rB3.aplicacionId; Monto=$rB3.monto; Aplicado=$rB3.importeAplicado; Saldo=$rB3.saldoPendiente }
    } catch {
        Write-Warning 'Resultado no confirmado. No regenerar clave/cuerpo ni repetir automáticamente. Consultar los GET antes de decidir.'
    } finally {
        $sesionB3.Headers.Clear(); $cabecerasB3.Clear(); $proteccionB3=$null; $httpB3=$null
    }
}
```

El cuerpo efectivo es el DTO real, no contiene actor, vendedor, saldo, versión de guía ni aplicaciones manuales. La fecha del pago debe ser válida y no futura; la fecha efectiva de aplicación la fija el servidor al registrar. No modificar los cuerpos/claves una vez enviado el primer intento. No guardar credenciales, claves o cuerpos en ficheros.

### Escrituras que solo ejecuta el PO después de revisar y autorizar

Primero A, una sola vez:

```powershell
Enviar-PagoB3 $intentoPagoAB3
```

Confirmar HTTP 201/recibo simple: monto 80, aplicado 80, saldo 20 y un pago/una aplicación. Si no coincide o hay resultado incierto, detenerse. No preparar otra clave. Consultar cobranza/crédito/guía y, solo si el PO decide recuperar el mismo intento, repetir esta misma llamada conservando sus variables y actor. Un GET no demuestra por sí solo qué operación creó un pago ni descarta una solicitud todavía en proceso.

Después B, una sola vez:

```powershell
Enviar-PagoB3 $intentoPagoBB3
```

Confirmar monto 60, aplicado 60, saldo 40 y guardar sus IDs de cobranza/pago/aplicación. No son datos del caso A. No registrar más pagos ni aplicar crédito para esta validación.

Al terminar la preparación, cerrar esa sesión adicional:

```powershell
if (!(Cerrar-SesionApi $origenB3 $sesionB3 30)) { Write-Warning 'Cierre de sesión API no confirmado.' }
$csrfB3=$null; $credencialB3=$null
```

No cerrar esta terminal ante un envío incierto sin reconciliar: se perderían cuerpo/clave en memoria. El cierre de esta sesión API no cierra la sesión independiente de Chrome.

## Ejecución final desde Angular — PO

1. Caso A: abrir su guía por ID/número, actualizar el detalle y comprobar pago original 80 y aplicado neto 80. Entrar a Corregir importe; nuevo importe 50, motivo `PRUEBA UX043B3-<marca>-A corrección`, confirmar y Guardar una vez. Revisar PATCH 200, recibo **version 2** y la lectura posterior de guía/crédito/movimientos. No ejecutar la corrección desde un script además del formulario.
2. Caso B: abrir su guía independiente, comprobar pago original 60/aplicado neto 60. ADMINISTRADOR → Anular guía, motivo de B, leer y marcar confirmación. Revisar POST 201 y recibo propio v1; luego GET actual ANULADA, importe/saldo 0, mismo ID/número, pago VIGENTE y compensación 60. No crear otra guía con ese número para probar su reserva: se verifica la restricción en código y los ensayos existentes.
3. No probar a VENDEDOR mediante correcciones adicionales sobre estos casos ya cerrados. La prohibición por antecedentes y la anulación administrativa se comprueban en las pruebas automáticas y permanecen en backend. Para revisión visual basta verificar ausencia de Anular para vendedor/lector; una prueba de rechazo real adicional requiere decisión propia del PO.
4. Si aparece 409, conservar borrador y consultar estado actual antes de decidir. No atribuirlo automáticamente a versión. Ante desconexión/5xx, no cambiar clave/cuerpo ni forzar recarga; utilizar la recuperación explícita del formulario.

## GET de comprobación por caso

Usar los IDs reales anotados, con la sesión del PO y sin mostrar tokens/cookies. En Network de Chrome o con el cliente de sesión existente:

| GET | Qué contrastar |
|---|---|
| `/api/guias/{guiaId}` | ID/número, importe inicial 100, importe vigente 50/0, saldo 0, versión actual y estado VIGENTE/ANULADA |
| `/api/clientes/{clienteId}/estado-cuenta` | Deuda 0 y crédito 30/60, separados |
| `/api/clientes/{clienteId}/credito?page=0&size=20` | creditoDisponibleTotal 30/60; un pago fuente con original 80/60, aplicadoNeto 50/0, disponible 30/60 |
| `/api/cobranzas/{cobranzaId}` | Un pago original VIGENTE de 80/60, reversion null; una aplicación original 80/60, importeNeto 50/0; compensación 30/60 |
| `/api/clientes/{clienteId}/cobranzas?page=0&size=20` | La misma cobranza/pago, sin ingreso adicional |
| `/api/clientes/{clienteId}/credito/movimientos?page=0&size=20` | INGRESO_PAGO, APLICACION_PAGO y COMPENSACION_APLICACION originales; ninguna REVERSION_PAGO |
| `/api/admin/clientes/{clienteId}/movimientos-guias?guiaId={guiaId}&page=0&size=20` | INICIAL por 100 y CORRECCION_ABONO por 50 para A, o ANULACION por 100 para B; actor, motivo y fechas |

Los importes del historial de crédito son eventos originales, no deltas para sumarlos como ingresos/crédito. Tampoco sumar páginas parciales. El detalle Angular filtra aplicaciones dentro de páginas de cobranzas y los ajustes disponibles no son toda la auditoría antes/después. La API no ofrece un endpoint de auditoría completa por guía; no se certifica por esa vía una inspección íntegra de HistorialCambio.

## Verificación automática y alcance

Se añaden dos escenarios A/B al archivo existente `guia-operacion.spec.ts`, con respuestas HTTP completas de recibo, guía, crédito, pago/aplicación/compensación y ajustes. Se comprueba un solo pago visible, estado VIGENTE del pago, ausencia de reversión, netos 50/0, liberación 30/60, conservación de número, acciones de anulación ocultas y solo GET después del recibo. Los valores son fixtures declarados, sin cálculo financiero alternativo en Angular.

La suite existente cubre v1/v2, orden de compensaciones, crédito separado, permisos, CSRF, idempotencia, versiones, conflictos, doble envío, respuestas inciertas, cancelación y logout. Se inspeccionaron los componentes sin encontrar un defecto funcional demostrado en estos dos recorridos; no se cambian formularios, diseño o código productivo.

Unitarias Java existentes seleccionadas: PlanCompensacionGuiaTest, AnulacionGuiaTest, CorreccionImporteGuiaTest y SaldoCobranzaTest. Se revisaron además correccionConPagosCicloFinanciero, correccionConPagosRollback y anulacionCicloFuentesYReversion en LionsunSystemV1ApplicationIT. No se ejecutan esas integraciones: su infraestructura crea contenedores y aplica migraciones en SQL efímero, excluido expresamente por este encargo.

Comandos usados: build/test Angular; Chrome `--finanzas-guias`, `--detalle-guias`, `--correccion-guias`, `--registro-guias`; Maven Wrapper offline con Java 21 y selección exacta de las cuatro clases unitarias; git diff --check. No se llama la preparación manual anterior desde herramientas del agente.

Los resultados y tiempos finales se consignan al cierre de este documento. Las simulaciones no acreditan persistencia ni una prueba nueva del backend integrado con SQL.

## Qué falta para cerrar Angular 04.3B

El PO debe autorizar y ejecutar personalmente los dos pagos preparatorios y las dos operaciones finales sobre los nuevos escenarios; contrastar los GET y confirmar los resultados. Ya están confirmados por el PO B-1, corrección sin pagos y anulación sin pagos. No presentar A/B como validados realmente antes de esa confirmación.

No se inicia otro módulo ni el rediseño. Continúan como antecedentes separados la conciliación B–F, el incidente SQL 701/17803 y las limitaciones de lecturas extremas/auditoría documentadas en B-2. Commit/push siguen pendientes de autorización.

## Resultados finales de esta entrega

| Verificación ejecutada | Resultado |
|---|---|
| Angular producción | Aprobado, **33.717 s**, inicial 496.57 kB; sin errores ni advertencia de presupuesto |
| Suite Angular completa | **399/399 aprobadas**, 12 archivos, cero fallos/omisiones; Vitest **44.97 s**, compilación 27.016 s |
| Casos específicos A/B | Dos nuevos casos aprobados en HTTP simulado; suite financiera pasa de 76 a 78 pruebas |
| Java 21.0.8 / Maven Wrapper offline | **15/15 aprobadas**, cero fallos/errores/omisiones; Maven **41.527 s** |
| Java por clase | PlanCompensacionGuiaTest 4; AnulacionGuiaTest 6; CorreccionImporteGuiaTest 3; SaldoCobranzaTest 2 |
| Chrome Guías | `--finanzas-guias`, `--detalle-guias`, `--correccion-guias`, `--registro-guias`: aprobados, código 0; 1280/375/320 px |
| Sintaxis | Ambos módulos Chrome válidos; cuatro bloques PowerShell del procedimiento analizados sin ejecutarlos |
| git diff --check | Aprobado; solo avisos de normalización LF/CRLF de cambios acumulados |
| Integración SQL / ejecución manual real | Omitidas, por restricciones de Docker/migraciones y falta de autorización para escrituras persistentes |

Chrome reutiliza los casos financieros B-2 de su fixture existente, además de detalle/registro/corrección básica. Los importes exactos A=80→50 y B=60 aplicado se verifican en los dos nuevos casos TestBed/HTTP; no se presentan como registros reales ni como una nueva corrida integrada de SQL. Las cuatro clases Java usan mocks/cálculos puros; compilar fuentes IT y copiar recursos SQL a target no ejecutó esas integraciones ni Flyway. Los avisos existentes de javac/Mockito y carga dinámica de agente no causaron fallos; no se cambió configuración para ocultarlos.

No se demostró un defecto productivo en los recorridos revisados, por lo que **no se modificó código de aplicación ni diseño**. Archivos propios de esta continuación: ampliación de `frontend/src/app/guias/guia-operacion.spec.ts` y creación de este informe/procedimiento. Sin archivos trasladados/eliminados.

Git conserva `feature/frontend-angular` y HEAD `7b3a90936005069d0eaac0c2131cfbcb2b188959`, con trabajo B-1/B-2/B-3 pendiente (ocho archivos rastreados modificados y quince nuevos). Sin staging/commit/push. Angular existente en ::1:4200 conservado; no se iniciaron/detuvieron SQL, Docker, backend o frontend. No se ejecutaron POST/PATCH comerciales contra Dev: la próxima acción financiera corresponde exclusivamente al PO con el procedimiento anterior.
