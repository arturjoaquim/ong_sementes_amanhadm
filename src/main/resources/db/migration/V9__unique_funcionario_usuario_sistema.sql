-- Migration V9: Garante vínculo 1-1 entre funcionário e usuário do sistema

CREATE UNIQUE INDEX IF NOT EXISTS uk_funcionarios_usuario_sistema_id
    ON educacao.funcionarios (usuario_sistema_id)
    WHERE usuario_sistema_id IS NOT NULL;
