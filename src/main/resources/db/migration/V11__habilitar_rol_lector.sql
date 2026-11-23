ALTER TABLE dbo.usuario DROP CONSTRAINT ck_usuario_rol;
ALTER TABLE dbo.usuario WITH CHECK ADD CONSTRAINT ck_usuario_rol
    CHECK (rol IN ('VENDEDOR', 'ADMINISTRADOR', 'LECTOR'));
