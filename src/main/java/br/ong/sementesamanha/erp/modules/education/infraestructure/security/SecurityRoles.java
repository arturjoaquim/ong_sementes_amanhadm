package br.ong.sementesamanha.erp.modules.education.infraestructure.security;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Constantes das roles de menor privilegio e utilitarios para leitura das
 * permissoes do usuario autenticado no SecurityContext.
 */
public final class SecurityRoles {

    public static final String ADMIN = "ADMIN";

    public static final String VISUALIZAR_DASHBOARD = "VISUALIZAR_DASHBOARD";

    public static final String VISUALIZAR_ALUNOS = "VISUALIZAR_ALUNOS";
    public static final String VISUALIZAR_DADOS_PESSOAIS_ALUNOS = "VISUALIZAR_DADOS_PESSOAIS_ALUNOS";
    public static final String VISUALIZAR_DADOS_SENSIVEIS_ALUNOS = "VISUALIZAR_DADOS_SENSIVEIS_ALUNOS";
    public static final String VISUALIZAR_DADOS_FINANCEIROS_ALUNOS = "VISUALIZAR_DADOS_FINANCEIROS_ALUNOS";
    public static final String CRIAR_ALUNOS = "CRIAR_ALUNOS";
    public static final String EDITAR_ALUNOS = "EDITAR_ALUNOS";
    public static final String INATIVAR_ALUNOS = "INATIVAR_ALUNOS";
    public static final String GERENCIAR_SAUDE_ALUNOS = "GERENCIAR_SAUDE_ALUNOS";
    public static final String GERENCIAR_RESPONSAVEIS = "GERENCIAR_RESPONSAVEIS";

    public static final String VISUALIZAR_OFICINAS = "VISUALIZAR_OFICINAS";
    public static final String GERENCIAR_OFICINAS = "GERENCIAR_OFICINAS";
    public static final String INATIVAR_OFICINAS = "INATIVAR_OFICINAS";
    public static final String MATRICULAR_OFICINAS = "MATRICULAR_OFICINAS";
    public static final String CRIAR_E_EDITAR_SESSOES_PROPRIAS = "CRIAR_E_EDITAR_SESSOES_PROPRIAS";
    public static final String INATIVAR_SESSOES = "INATIVAR_SESSOES";
    public static final String REGISTRAR_PRESENCAS = "REGISTRAR_PRESENCAS";
    public static final String REGISTRAR_PRESENCAS_SESSOES_PROPRIAS = "REGISTRAR_PRESENCAS_SESSOES_PROPRIAS";

    public static final String VISUALIZAR_FUNCIONARIOS = "VISUALIZAR_FUNCIONARIOS";
    public static final String GERENCIAR_FUNCIONARIOS = "GERENCIAR_FUNCIONARIOS";

    public static final String VISUALIZAR_USUARIOS = "VISUALIZAR_USUARIOS";
    public static final String GERENCIAR_USUARIOS = "GERENCIAR_USUARIOS";

    public static final String VISUALIZAR_RELATORIOS = "VISUALIZAR_RELATORIOS";
    public static final String GERENCIAR_MODELOS_RELATORIOS = "GERENCIAR_MODELOS_RELATORIOS";

    private SecurityRoles() {}

    public static Authentication getAuthenticatedUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return authentication;
    }

    public static boolean hasAnyRole(String... roles) {
        Authentication authentication = getAuthenticatedUser();
        if (authentication == null) {
            return false;
        }
        Set<String> authorities = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
        return Arrays.stream(roles)
                .anyMatch(role -> authorities.contains("ROLE_" + role));
    }

    public static Long getCurrentUserId() {
        Authentication authentication = getAuthenticatedUser();
        if (authentication == null) {
            return null;
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof UserDetailsImpl userDetails) {
            return userDetails.getId();
        }
        return null;
    }
}
