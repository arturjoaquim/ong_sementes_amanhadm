-- ============================================================================
-- V10: Adiciona coluna de e-mail em sistema.usuarios para envio de nova senha
-- ============================================================================

ALTER TABLE sistema.usuarios
    ADD COLUMN IF NOT EXISTS email VARCHAR(150);
