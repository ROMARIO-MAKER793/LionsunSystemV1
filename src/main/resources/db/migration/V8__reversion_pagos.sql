CREATE TABLE dbo.reversion_pago (
 id int IDENTITY NOT NULL CONSTRAINT pk_reversion_pago PRIMARY KEY,
 pago_id int NOT NULL CONSTRAINT fk_reversion_pago REFERENCES dbo.pago(id) CONSTRAINT uq_reversion_pago UNIQUE,
 operacion_id int NOT NULL CONSTRAINT fk_reversion_operacion REFERENCES dbo.operacion(id) CONSTRAINT uq_reversion_operacion UNIQUE,
 fecha_efectiva date NOT NULL
);
CREATE TABLE dbo.compensacion_aplicacion (
 id int IDENTITY NOT NULL CONSTRAINT pk_compensacion_aplicacion PRIMARY KEY,
 aplicacion_id int NOT NULL CONSTRAINT fk_compensacion_aplicacion REFERENCES dbo.aplicacion_pago(id),
 operacion_id int NOT NULL CONSTRAINT fk_compensacion_operacion REFERENCES dbo.operacion(id),
 monto decimal(19,2) NOT NULL CONSTRAINT ck_compensacion_monto CHECK(monto>0),
 fecha_efectiva date NOT NULL,
 CONSTRAINT uq_compensacion_operacion_aplicacion UNIQUE(operacion_id,aplicacion_id)
);
CREATE INDEX ix_compensacion_aplicacion ON dbo.compensacion_aplicacion(aplicacion_id,id);
ALTER TABLE dbo.operacion DROP CONSTRAINT ck_operacion_tipo;
ALTER TABLE dbo.operacion ADD CONSTRAINT ck_operacion_tipo CHECK(tipo IN
 ('CREAR_CLIENTE','EDITAR_CLIENTE','ESTADO_CLIENTE','REGISTRAR_GUIA','CORREGIR_GUIA_BASICA','CORREGIR_IMPORTE_GUIA','REGISTRAR_COBRANZA','REVERTIR_PAGO'));
