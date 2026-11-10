CREATE TABLE dbo.usuario (
    id INT IDENTITY(1,1) NOT NULL CONSTRAINT pk_usuario PRIMARY KEY,
    nombre NVARCHAR(100) NOT NULL,
    username NVARCHAR(50) COLLATE Latin1_General_100_CI_AS NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    rol VARCHAR(20) NOT NULL,
    activo BIT NOT NULL CONSTRAINT df_usuario_activo DEFAULT 1,
    version BIGINT NOT NULL CONSTRAINT df_usuario_version DEFAULT 0,
    creado_en DATETIME2(6) NOT NULL,
    actualizado_en DATETIME2(6) NULL,
    CONSTRAINT uq_usuario_username UNIQUE (username),
    CONSTRAINT ck_usuario_rol CHECK (rol IN ('VENDEDOR', 'ADMINISTRADOR')),
    CONSTRAINT ck_usuario_version CHECK (version >= 0),
    CONSTRAINT ck_usuario_nombre CHECK (LEN(LTRIM(RTRIM(nombre))) > 0),
    CONSTRAINT ck_usuario_username CHECK (LEN(username) BETWEEN 3 AND 50
        AND username COLLATE Latin1_General_100_BIN2 NOT LIKE '%[^a-z0-9._-]%')
);
