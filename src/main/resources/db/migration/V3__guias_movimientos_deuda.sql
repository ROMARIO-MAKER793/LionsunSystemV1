CREATE TABLE dbo.venta (
 id int IDENTITY NOT NULL CONSTRAINT pk_venta PRIMARY KEY,
 numero_guia varchar(6) COLLATE Latin1_General_100_BIN2 NOT NULL CONSTRAINT uq_venta_numero UNIQUE,
 cliente_id int NOT NULL CONSTRAINT fk_venta_cliente REFERENCES dbo.cliente(id),
 vendedor_id int NULL CONSTRAINT fk_venta_vendedor REFERENCES dbo.usuario(id),
 fecha_entrega date NOT NULL,
 cantidad_docenas int NULL,
 observaciones nvarchar(1000) NULL,
 origen varchar(12) NOT NULL,
 operacion_alta_id int NOT NULL CONSTRAINT fk_venta_operacion REFERENCES dbo.operacion(id),
 version bigint NOT NULL,
 CONSTRAINT ck_venta_numero CHECK (DATALENGTH(numero_guia)=6 AND numero_guia NOT LIKE '%[^0-9]%' COLLATE Latin1_General_100_BIN2),
 CONSTRAINT ck_venta_origen CHECK (origen='NUEVA'),
 CONSTRAINT ck_venta_docenas CHECK ((cantidad_docenas IS NULL OR cantidad_docenas>0) AND (origen<>'NUEVA' OR cantidad_docenas IS NOT NULL)),
 CONSTRAINT ck_venta_vendedor CHECK (origen<>'NUEVA' OR vendedor_id IS NOT NULL),
 CONSTRAINT ck_venta_version CHECK (version>=0)
);
CREATE INDEX ix_venta_cliente_entrega ON dbo.venta(cliente_id,fecha_entrega,id);
CREATE INDEX ix_venta_vendedor_entrega ON dbo.venta(vendedor_id,fecha_entrega,id);
CREATE TABLE dbo.ajuste (
 id int IDENTITY NOT NULL CONSTRAINT pk_ajuste PRIMARY KEY,
 venta_id int NOT NULL CONSTRAINT fk_ajuste_venta REFERENCES dbo.venta(id),
 cliente_id int NOT NULL CONSTRAINT fk_ajuste_cliente REFERENCES dbo.cliente(id),
 operacion_id int NOT NULL CONSTRAINT fk_ajuste_operacion REFERENCES dbo.operacion(id),
 tipo varchar(30) NOT NULL,
 monto decimal(19,2) NOT NULL,
 fecha_efectiva date NOT NULL,
 secuencia int NOT NULL,
 CONSTRAINT ck_ajuste_tipo CHECK (tipo='INICIAL'),
 CONSTRAINT ck_ajuste_monto CHECK (monto>0),
 CONSTRAINT ck_ajuste_secuencia CHECK (secuencia>0),
 CONSTRAINT uq_ajuste_operacion UNIQUE(operacion_id,secuencia)
);
CREATE UNIQUE INDEX uq_ajuste_inicial ON dbo.ajuste(venta_id) WHERE tipo='INICIAL';
CREATE INDEX ix_ajuste_cliente_fecha ON dbo.ajuste(cliente_id,fecha_efectiva,id);
ALTER TABLE dbo.historial_cambio ADD venta_id int NULL CONSTRAINT fk_historial_venta REFERENCES dbo.venta(id);
GO
ALTER TABLE dbo.historial_cambio DROP CONSTRAINT ck_historial_objetivo;
ALTER TABLE dbo.historial_cambio ADD CONSTRAINT ck_historial_objetivo CHECK (
 (CASE WHEN usuario_id IS NULL THEN 0 ELSE 1 END
 + CASE WHEN cliente_id IS NULL THEN 0 ELSE 1 END
 + CASE WHEN venta_id IS NULL THEN 0 ELSE 1 END)=1);
CREATE INDEX ix_historial_venta ON dbo.historial_cambio(venta_id,id);
ALTER TABLE dbo.operacion DROP CONSTRAINT ck_operacion_tipo;
ALTER TABLE dbo.operacion ADD CONSTRAINT ck_operacion_tipo CHECK (tipo IN ('CREAR_CLIENTE','EDITAR_CLIENTE','ESTADO_CLIENTE','REGISTRAR_GUIA'));
ALTER TABLE dbo.operacion DROP CONSTRAINT ck_operacion_motivo;
ALTER TABLE dbo.operacion ADD CONSTRAINT ck_operacion_motivo CHECK (
 tipo IN ('CREAR_CLIENTE','REGISTRAR_GUIA') OR (motivo IS NOT NULL AND LEN(LTRIM(RTRIM(motivo)))>0));
