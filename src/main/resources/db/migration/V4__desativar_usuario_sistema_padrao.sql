-- Desativa o usuario padrao hardcoded da V2 preservando integridade referencial (criado_por_id = 1)
UPDATE sistema.usuarios
SET login = 'SYSTEM',
    senha_hash = '!DISABLED!',
    ativo = FALSE
WHERE id = 1 AND login = 'USER_ADMIN';
