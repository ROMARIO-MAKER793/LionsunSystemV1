CREATE TABLE dbo.aplicacion_pago (
 id int IDENTITY NOT NULL CONSTRAINT pk_aplicacion PRIMARY KEY,
 pago_id int NOT NULL CONSTRAINT fk_aplicacion_pago REFERENCES dbo.pago(id),
 venta_id int NOT NULL CONSTRAINT fk_aplicacion_venta REFERENCES dbo.venta(id),
 operacion_id int NOT NULL CONSTRAINT fk_aplicacion_operacion REFERENCES dbo.operacion(id),
 secuencia int NOT NULL CONSTRAINT ck_aplicacion_secuencia CHECK(secuencia>0),
 monto_aplicado decimal(19,2) NOT NULL CONSTRAINT ck_aplicacion_monto CHECK(monto_aplicado>0),
 fecha_aplicacion date NOT NULL,
 CONSTRAINT uq_aplicacion_operacion UNIQUE(operacion_id,secuencia)
);
CREATE INDEX ix_aplicacion_venta ON dbo.aplicacion_pago(venta_id,id);
CREATE INDEX ix_aplicacion_pago ON dbo.aplicacion_pago(pago_id,id);