CREATE TABLE dbo.cobranza (
 id int IDENTITY NOT NULL CONSTRAINT pk_cobranza PRIMARY KEY,
 cliente_id int NOT NULL CONSTRAINT fk_cobranza_cliente REFERENCES dbo.cliente(id),
 vendedor_id int NOT NULL CONSTRAINT fk_cobranza_vendedor REFERENCES dbo.usuario(id),
 operacion_id int NOT NULL CONSTRAINT fk_cobranza_operacion REFERENCES dbo.operacion(id),
 observaciones nvarchar(1000) NULL,
 CONSTRAINT uq_cobranza_operacion UNIQUE(operacion_id)
);
CREATE INDEX ix_cobranza_cliente ON dbo.cobranza(cliente_id,id);
CREATE TABLE dbo.pago (
 id int IDENTITY NOT NULL CONSTRAINT pk_pago PRIMARY KEY,
 cobranza_id int NOT NULL CONSTRAINT fk_pago_cobranza REFERENCES dbo.cobranza(id),
 posicion int NOT NULL CONSTRAINT ck_pago_posicion CHECK(posicion>0),
 codigo_unico varchar(100) COLLATE Latin1_General_100_BIN2 NOT NULL CONSTRAINT uq_pago_codigo UNIQUE,
 monto decimal(19,2) NOT NULL CONSTRAINT ck_pago_monto CHECK(monto>0),
 metodo varchar(24) NOT NULL CONSTRAINT ck_pago_metodo CHECK(metodo IN ('EFECTIVO','YAPE','PLIN','TRANSFERENCIA_BCP')),
 fecha_pago date NOT NULL,
 referencia_externa nvarchar(100) NULL,
 CONSTRAINT uq_pago_posicion UNIQUE(cobranza_id,posicion),
 CONSTRAINT ck_pago_codigo CHECK(LEN(LTRIM(RTRIM(codigo_unico)))>0)
);
ALTER TABLE dbo.operacion DROP CONSTRAINT ck_operacion_tipo;
ALTER TABLE dbo.operacion ADD CONSTRAINT ck_operacion_tipo CHECK(tipo IN
 ('CREAR_CLIENTE','EDITAR_CLIENTE','ESTADO_CLIENTE','REGISTRAR_GUIA','CORREGIR_GUIA_BASICA','CORREGIR_IMPORTE_GUIA','REGISTRAR_COBRANZA'));
ALTER TABLE dbo.operacion DROP CONSTRAINT ck_operacion_motivo;
ALTER TABLE dbo.operacion ADD CONSTRAINT ck_operacion_motivo CHECK(
 tipo IN ('CREAR_CLIENTE','REGISTRAR_GUIA','REGISTRAR_COBRANZA') OR (motivo IS NOT NULL AND LEN(LTRIM(RTRIM(motivo)))>0));
ALTER TABLE dbo.historial_cambio ADD pago_id int NULL CONSTRAINT fk_historial_pago REFERENCES dbo.pago(id);
GO
ALTER TABLE dbo.historial_cambio DROP CONSTRAINT ck_historial_objetivo;
ALTER TABLE dbo.historial_cambio ADD CONSTRAINT ck_historial_objetivo CHECK(
 (CASE WHEN usuario_id IS NULL THEN 0 ELSE 1 END + CASE WHEN cliente_id IS NULL THEN 0 ELSE 1 END
 + CASE WHEN venta_id IS NULL THEN 0 ELSE 1 END + CASE WHEN pago_id IS NULL THEN 0 ELSE 1 END)=1);
CREATE INDEX ix_historial_pago ON dbo.historial_cambio(pago_id,id);