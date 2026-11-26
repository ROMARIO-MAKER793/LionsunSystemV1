# Funciones puras y ejecutor con transporte inyectado para validacion sin red/base.
function Nueva-PlanInicio([string]$Lote, [datetime]$FechaBase, [int]$NumeroInicial) {
    if ($Lote -notmatch '^UX021-[A-Z0-9-]{1,20}$' -or $NumeroInicial -lt 100000 -or $NumeroInicial -gt 999992) { throw 'Lote o numeracion invalidos.' }
    $fecha = $FechaBase.ToString('yyyy-MM-dd')
    $escenarios = @(
        @{ codigo='A'; nombre='Deuda sin pagos'; guias=@(@{dias=0; monto=100}); pagos=@(); deuda=100; credito=0 },
        @{ codigo='B'; nombre='Pago parcial'; guias=@(@{dias=10; monto=200}); pagos=@(@{monto=80; metodo='EFECTIVO'}); deuda=120; credito=0 },
        @{ codigo='C'; nombre='Guia saldada'; guias=@(@{dias=35; monto=150}); pagos=@(@{monto=150; metodo='YAPE'}); deuda=0; credito=0 },
        @{ codigo='D'; nombre='Dos metodos'; guias=@(@{dias=65; monto=300}); pagos=@(@{monto=100; metodo='EFECTIVO'},@{monto=200; metodo='YAPE'}); deuda=0; credito=0 },
        @{ codigo='E'; nombre='Credito sobrante'; guias=@(@{dias=95; monto=120}); pagos=@(@{monto=170; metodo='TRANSFERENCIA_BCP'}); deuda=0; credito=50 },
        @{ codigo='F'; nombre='Distintas antiguedades'; guias=@(@{dias=20; monto=40},@{dias=45; monto=60},@{dias=110; monto=80}); pagos=@(); deuda=180; credito=0 }
    )
    $operaciones = @(); $numero = $NumeroInicial
    foreach ($e in $escenarios) {
        $cliente = $e.codigo + '-cliente'
        $operaciones += [ordered]@{ id=$cliente; metodo='POST'; ruta='/api/clientes'; cuerpo=[ordered]@{nombre="PRUEBA $Lote $($e.codigo) - $($e.nombre)"} }
        $indice = 0
        foreach ($g in $e.guias) {
            $operaciones += [ordered]@{id="$($e.codigo)-guia-$indice"; metodo='POST'; ruta='/api/guias'; cuerpo=[ordered]@{
                clienteId="@$cliente"; numeroGuia=$numero.ToString('D6'); fechaEntrega=$FechaBase.AddDays(-$g.dias).ToString('yyyy-MM-dd'); cantidadDocenas=1; importeTotal=[decimal]$g.monto; observaciones="PRUEBA $Lote"
            }}
            $indice++; $numero++
        }
        $indice = 0
        foreach ($p in $e.pagos) {
            $operaciones += [ordered]@{id="$($e.codigo)-pago-$indice"; metodo='POST'; ruta='/api/cobranzas'; cuerpo=[ordered]@{
                clienteId="@$cliente"; monto=[decimal]$p.monto; metodoPago=$p.metodo; fechaPago=$fecha; modoDistribucion='FIFO'; referencia="$Lote-$($e.codigo)-$indice"; observaciones="PRUEBA $Lote"
            }}
            $indice++
        }
    }
    return [ordered]@{ version=1; base='LionsunSystemV1_Dev'; lote=$Lote; fechaBase=$fecha; numeroInicial=$NumeroInicial; operaciones=$operaciones }
}
function Validar-PlanInicio($Plan) {
    if ($Plan.version -ne 1 -or $Plan.base -cne 'LionsunSystemV1_Dev') { throw 'Plan/base no admitidos.' }
    $fecha = [datetime]::ParseExact($Plan.fechaBase,'yyyy-MM-dd',[Globalization.CultureInfo]::InvariantCulture)
    $esperado = Nueva-PlanInicio $Plan.lote $fecha $Plan.numeroInicial
    # Canoniza tipos Hashtable/PSCustomObject por JSON. Se exige el plan aprobado completo.
    if (($Plan | ConvertTo-Json -Depth 20 -Compress) -cne ($esperado | ConvertTo-Json -Depth 20 -Compress)) { throw 'El plan no coincide con los escenarios aprobados.' }
}
function Resolver-CuerpoInicio($Operacion, $Recibos) {
    $cuerpo = [ordered]@{}
    foreach ($prop in $Operacion.cuerpo.psobject.Properties) {
        $valor = $prop.Value
        if ($valor -is [string] -and $valor.StartsWith('@')) {
            $recibo = $Recibos[$valor.Substring(1)]
            if (!$recibo -or !$recibo.cliente.id) { throw 'Falta recibo de cliente previo.' }
            $valor = [int]$recibo.cliente.id
        }
        $cuerpo[$prop.Name] = $valor
    }
    return ($cuerpo | ConvertTo-Json -Depth 10 -Compress)
}
function Invocar-PlanInicio($Plan, $Estado, [scriptblock]$Enviar, [scriptblock]$Guardar) {
    Validar-PlanInicio $Plan
    $recibos = @{}
    foreach ($op in $Plan.operaciones) {
        $clave = "$($Plan.lote):$($op.id)"
        $json = Resolver-CuerpoInicio $op $recibos
        if ($Estado.pendientes.Contains($op.id)) {
            if ($Estado.pendientes[$op.id] -cne $json) { throw 'El cuerpo difiere del diario. Se cancela.' }
        } else {
            # Guardar ANTES de enviar: si se pierde la respuesta, repetir misma clave/cuerpo.
            $Estado.pendientes[$op.id] = $json
            & $Guardar $Estado
        }
        $recibo = & $Enviar $op.metodo $op.ruta $json $clave
        if (!$recibo.operacionId -or ($op.ruta -eq '/api/clientes' -and !$recibo.cliente.id) -or
            ($op.ruta -eq '/api/guias' -and !$recibo.guia.id) -or ($op.ruta -eq '/api/cobranzas' -and !$recibo.pagoId)) { throw 'Recibo inesperado; detener y revisar.' }
        $recibos[$op.id] = $recibo
        $Estado.recibos[$op.id] = $recibo
        & $Guardar $Estado
    }
    return $recibos
}
