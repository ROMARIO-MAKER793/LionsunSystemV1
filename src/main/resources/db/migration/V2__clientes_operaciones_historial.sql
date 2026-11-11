CREATE TABLE dbo.cliente (
    id int IDENTITY NOT NULL CONSTRAINT pk_cliente PRIMARY KEY,
    nombre nvarchar(100) NOT NULL,
    documento nvarchar(20) NULL,
    telefono nvarchar(20) NULL,
    direccion nvarchar(150) NULL,
    activo bit NOT NULL,
    version bigint NOT NULL,
    creado_en datetime2(6) NOT NULL,
    actualizado_en datetime2(6) NULL,
    CONSTRAINT ck_cliente_nombre CHECK (LEN(LTRIM(RTRIM(nombre))) > 0),
    CONSTRAINT ck_cliente_version CHECK (version >= 0)
);
CREATE INDEX ix_cliente_nombre ON dbo.cliente(nombre);
CREATE INDEX ix_cliente_documento ON dbo.cliente(documento);

CREATE TABLE dbo.operacion (
    id int IDENTITY NOT NULL CONSTRAINT pk_operacion PRIMARY KEY,
    actor_id int NOT NULL CONSTRAINT fk_operacion_actor REFERENCES dbo.usuario(id),
    tipo varchar(40) COLLATE Latin1_General_100_BIN2 NOT NULL,
    clave_idempotencia varchar(100) COLLATE Latin1_General_100_BIN2 NOT NULL,
    huella_comando binary(32) NOT NULL,
    motivo nvarchar(1000) NULL,
    registrado_en datetime2(6) NOT NULL,
    recibo_json nvarchar(max) NOT NULL,
    CONSTRAINT uq_operacion_clave UNIQUE (actor_id, tipo, clave_idempotencia),
    CONSTRAINT ck_operacion_tipo CHECK (tipo IN ('CREAR_CLIENTE', 'EDITAR_CLIENTE', 'ESTADO_CLIENTE')),
    CONSTRAINT ck_operacion_clave CHECK (
        DATALENGTH(clave_idempotencia) BETWEEN 1 AND 100
        AND DATALENGTH(clave_idempotencia) = LEN(clave_idempotencia)
        AND clave_idempotencia NOT LIKE '%[^!-~]%' COLLATE Latin1_General_100_BIN2
    ),
    CONSTRAINT ck_operacion_motivo CHECK (
        tipo = 'CREAR_CLIENTE' OR (motivo IS NOT NULL AND LEN(LTRIM(RTRIM(motivo))) > 0)
    ),
    CONSTRAINT ck_operacion_recibo CHECK (ISJSON(recibo_json) = 1)
);
CREATE INDEX ix_operacion_registro ON dbo.operacion(registrado_en, id);

CREATE TABLE dbo.historial_cambio (
    id int IDENTITY NOT NULL CONSTRAINT pk_historial_cambio PRIMARY KEY,
    operacion_id int NOT NULL CONSTRAINT fk_historial_operacion REFERENCES dbo.operacion(id),
    usuario_id int NULL CONSTRAINT fk_historial_usuario REFERENCES dbo.usuario(id),
    cliente_id int NULL CONSTRAINT fk_historial_cliente REFERENCES dbo.cliente(id),
    antes_json nvarchar(max) NULL,
    despues_json nvarchar(max) NULL,
    CONSTRAINT ck_historial_objetivo CHECK (
        (CASE WHEN usuario_id IS NULL THEN 0 ELSE 1 END
        + CASE WHEN cliente_id IS NULL THEN 0 ELSE 1 END) = 1
    ),
    CONSTRAINT ck_historial_contenido CHECK (antes_json IS NOT NULL OR despues_json IS NOT NULL),
    CONSTRAINT ck_historial_antes CHECK (antes_json IS NULL OR ISJSON(antes_json) = 1),
    CONSTRAINT ck_historial_despues CHECK (despues_json IS NULL OR ISJSON(despues_json) = 1)
);
CREATE INDEX ix_historial_operacion ON dbo.historial_cambio(operacion_id);
CREATE INDEX ix_historial_cliente ON dbo.historial_cambio(cliente_id, id);
CREATE INDEX ix_historial_usuario ON dbo.historial_cambio(usuario_id, id);