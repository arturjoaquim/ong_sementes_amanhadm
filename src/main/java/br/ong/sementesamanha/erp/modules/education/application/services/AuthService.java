package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.shared.exceptions.ResourceNotFoundException;

import br.ong.sementesamanha.erp.modules.education.application.dtos.auth.LoginDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.UserDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Employee;
import br.ong.sementesamanha.erp.modules.education.domain.entities.User;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.UserMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.EmployeeRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final SecurityContextRepository securityContextRepository;
    private final UserMapper userMapper;
    private final LoginAttemptService loginAttemptService;

    public AuthService(AuthenticationManager authenticationManager, 
                       UserRepository userRepository,
                       EmployeeRepository employeeRepository,
                       SecurityContextRepository securityContextRepository,
                       UserMapper userMapper,
                       LoginAttemptService loginAttemptService) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.employeeRepository = employeeRepository;
        this.securityContextRepository = securityContextRepository;
        this.userMapper = userMapper;
        this.loginAttemptService = loginAttemptService;
    }

    public UserDTO login(LoginDTO dto, HttpServletRequest request, HttpServletResponse response) {
        String clientIp = extractClientIp(request);
        String login = dto != null ? dto.login() : null;
        loginAttemptService.checkAllowed(login, clientIp);

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(login, dto != null ? dto.password() : null)
            );
        } catch (AuthenticationException ex) {
            loginAttemptService.recordFailure(login, clientIp);
            throw ex;
        }

        loginAttemptService.recordSuccess(login, clientIp);

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        
        securityContextRepository.saveContext(context, request, response);

        User loggedUser = userRepository.findByLogin(login)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado após autenticação."));
        return toUserDtoWithEmployee(loggedUser);
    }

    private static String extractClientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    public UserDTO getCurrentUser(String login) {
        User loggedUser = userRepository.findByLogin(login)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado: " + login));
        return toUserDtoWithEmployee(loggedUser);
    }

    private UserDTO toUserDtoWithEmployee(User user) {
        Employee linkedEmployee = employeeRepository.findBySystemUserId(user.getId()).orElse(null);
        return userMapper.toDTO(user, linkedEmployee);
    }
}
