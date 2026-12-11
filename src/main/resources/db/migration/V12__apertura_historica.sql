CREATE TABLE dbo.lote_apertura_historica (
 id int NOT NULL CONSTRAINT pk_lote_apertura_historica PRIMARY KEY,
 fecha_corte date NOT NULL,
 fuente nvarchar(255) NOT NULL,
 estado varchar(12) NOT NULL,
 CONSTRAINT ck_lote_apertura_unico CHECK (id=1),
 CONSTRAINT ck_lote_apertura_fuente CHECK (LEN(LTRIM(RTRIM(fuente)))>0),
 CONSTRAINT ck_lote_apertura_estado CHECK (estado IN ('EN_CARGA','CONCILIADO')),
 CONSTRAINT uq_lote_apertura_corte UNIQUE (id,fecha_corte)
);
ALTER TABLE dbo.venta ADD lote_apertura_id int NULL, fecha_corte date NULL,
 referencia_apertura nvarchar(150) NULL, importe_original_documentado decimal(19,2) NULL,
 pago_previo_documentado decimal(19,2) NULL;
GO
ALTER TABLE dbo.venta ADD CONSTRAINT fk_venta_lote_apertura FOREIGN KEY (lote_apertura_id,fecha_corte)
 REFERENCES dbo.lote_apertura_historica(id,fecha_corte);
ALTER TABLE dbo.venta DROP CONSTRAINT ck_venta_origen;
ALTER TABLE dbo.venta ADD CONSTRAINT ck_venta_origen CHECK (
 (origen='NUEVA' AND lote_apertura_id IS NULL AND fecha_corte IS NULL AND referencia_apertura IS NULL
  AND importe_original_documentado IS NULL AND pago_previo_documentado IS NULL)
 OR
 (origen='HISTORICA' AND lote_apertura_id IS NOT NULL AND fecha_corte IS NOT NULL AND fecha_entrega<fecha_corte
  AND referencia_apertura IS NOT NULL AND LEN(LTRIM(RTRIM(referencia_apertura)))>0
  AND (importe_original_documentado IS NULL OR importe_original_documentado>0)
  AND (pago_previo_documentado IS NULL OR pago_previo_documentado>=0))
);
CREATE UNIQUE INDEX uq_venta_fila_apertura ON dbo.venta(lote_apertura_id,referencia_apertura)
 WHERE lote_apertura_id IS NOT NULL;
ALTER TABLE dbo.ajuste DROP CONSTRAINT ck_ajuste_tipo;
ALTER TABLE dbo.ajuste ADD CONSTRAINT ck_ajuste_tipo CHECK (tipo IN
 ('INICIAL','APERTURA_HISTORICA','CORRECCION_CARGO','CORRECCION_ABONO','ANULACION'));
DROP INDEX uq_ajuste_inicial ON dbo.ajuste;
CREATE UNIQUE INDEX uq_ajuste_inicial ON dbo.ajuste(venta_id) WHERE tipo IN ('INICIAL','APERTURA_HISTORICA');
ALTER TABLE dbo.operacion DROP CONSTRAINT ck_operacion_tipo;
ALTER TABLE dbo.operacion ADD CONSTRAINT ck_operacion_tipo CHECK (tipo IN
 ('CREAR_CLIENTE','EDITAR_CLIENTE','ESTADO_CLIENTE','REGISTRAR_GUIA','REGISTRAR_APERTURA_HISTORICA',
  'CORREGIR_GUIA_BASICA','CORREGIR_IMPORTE_GUIA','REGISTRAR_COBRANZA','REVERTIR_PAGO','APLICAR_CREDITO','ANULAR_GUIA'));
