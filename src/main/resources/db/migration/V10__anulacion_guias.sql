ALTER TABLE dbo.venta ADD operacion_anulacion_id int NULL
 CONSTRAINT fk_venta_anulacion REFERENCES dbo.operacion(id);
ALTER TABLE dbo.operacion DROP CONSTRAINT ck_operacion_tipo;
ALTER TABLE dbo.operacion ADD CONSTRAINT ck_operacion_tipo CHECK(tipo IN
 ('CREAR_CLIENTE','EDITAR_CLIENTE','ESTADO_CLIENTE','REGISTRAR_GUIA','CORREGIR_GUIA_BASICA','CORREGIR_IMPORTE_GUIA','REGISTRAR_COBRANZA','REVERTIR_PAGO','APLICAR_CREDITO','ANULAR_GUIA'));
ALTER TABLE dbo.ajuste DROP CONSTRAINT ck_ajuste_tipo;
ALTER TABLE dbo.ajuste ADD CONSTRAINT ck_ajuste_tipo CHECK(tipo IN
 ('INICIAL','CORRECCION_CARGO','CORRECCION_ABONO','ANULACION'));
CREATE UNIQUE INDEX uq_ajuste_anulacion ON dbo.ajuste(venta_id) WHERE tipo='ANULACION';
-- ck_operacion_motivo ya exige motivo para ANULAR_GUIA.
