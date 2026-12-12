-- ============================================================================
-- V3: Criação de usuários de menor privilégio (DML para Spring Boot e Read-Only)
-- ============================================================================
-- O usuário master (ong_admin) permanece exclusivo do Flyway (DDL + DML).
-- As senhas são injetadas em runtime via placeholders do Flyway (AWS Secrets Manager).

DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_catalog.pg_roles WHERE rolname = 'ong_app') THEN
        EXECUTE format('CREATE ROLE ong_app WITH LOGIN PASSWORD %L', '${app_user_password}');
    ELSE
        EXECUTE format('ALTER ROLE ong_app WITH LOGIN PASSWORD %L', '${app_user_password}');
    END IF;

    IF NOT EXISTS (SELECT FROM pg_catalog.pg_roles WHERE rolname = 'ong_readonly') THEN
        EXECUTE format('CREATE ROLE ong_readonly WITH LOGIN PASSWORD %L', '${readonly_user_password}');
    ELSE
        EXECUTE format('ALTER ROLE ong_readonly WITH LOGIN PASSWORD %L', '${readonly_user_password}');
    END IF;
END
$$;

-- Permissões de uso nos schemas da aplicação
GRANT USAGE ON SCHEMA public, sistema, lookup, pessoas, rh, social, academico TO ong_app;
GRANT USAGE ON SCHEMA public, sistema, lookup, pessoas, rh, social, academico TO ong_readonly;

-- ============================================================================
-- 1. Usuário da aplicação Spring Boot (ong_app): apenas DML
-- ============================================================================
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public, sistema, lookup, pessoas, rh, social, academico TO ong_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public, sistema, lookup, pessoas, rh, social, academico TO ong_app;

-- Garante que tabelas e sequences futuras criadas pelo Flyway também concedam DML a ong_app
ALTER DEFAULT PRIVILEGES IN SCHEMA public, sistema, lookup, pessoas, rh, social, academico
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO ong_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA public, sistema, lookup, pessoas, rh, social, academico
    GRANT USAGE, SELECT ON SEQUENCES TO ong_app;

-- ============================================================================
-- 2. Usuário de análise/debug (ong_readonly): apenas SELECT
-- ============================================================================
GRANT SELECT ON ALL TABLES IN SCHEMA public, sistema, lookup, pessoas, rh, social, academico TO ong_readonly;

-- Garante que tabelas futuras criadas pelo Flyway também concedam SELECT a ong_readonly
ALTER DEFAULT PRIVILEGES IN SCHEMA public, sistema, lookup, pessoas, rh, social, academico
    GRANT SELECT ON TABLES TO ong_readonly;
