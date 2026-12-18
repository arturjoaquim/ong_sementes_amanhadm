package br.ong.sementesamanha.erp.shared.exceptions;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.lang.reflect.Method;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new DummyController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldReturn400WithFieldErrorsForValidationFailure() throws Exception {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "payload");
        bindingResult.addError(new FieldError("payload", "name", "Nome é obrigatório."));
        Method method = DummyController.class.getDeclaredMethod("illegalArg");
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(new MethodParameter(method, -1), bindingResult);

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/students");
        var response = handler.handleValidation(ex, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(400, response.getBody().status());
        assertEquals("Dados inválidos. Verifique os campos informados.", response.getBody().message());
        assertEquals("Nome é obrigatório.", response.getBody().fieldErrors().get("name"));
    }

    @Test
    void shouldReturn400ForIllegalArgument() throws Exception {
        mockMvc.perform(get("/test/illegal-arg"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Parâmetro inválido."));
    }

    @Test
    void shouldReturn403ForAccessDenied() throws Exception {
        mockMvc.perform(get("/test/forbidden"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("Acesso negado a este recurso."));
    }

    @Test
    void shouldReturn404ForResourceNotFound() throws Exception {
        mockMvc.perform(get("/test/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Estudante não encontrado com o id: 99"));
    }

    @Test
    void shouldReturn409ForConflictAndDataIntegrityViolation() throws Exception {
        mockMvc.perform(get("/test/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Login já está em uso."));

        mockMvc.perform(get("/test/integrity"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(containsString("Conflito de dados")));
    }

    @Test
    void shouldReturn422ForBusinessException() throws Exception {
        mockMvc.perform(get("/test/business"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.message").value("O estudante deve possuir pelo menos um responsável legal."));
    }

    @Test
    void shouldReturnStatusAndMessageForResponseStatusException() throws Exception {
        mockMvc.perform(get("/test/response-status"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Extensão inválida."));
    }

    @Test
    void shouldReturn500WithGenericSafeMessageWithoutLeakingInternalDetails() throws Exception {
        mockMvc.perform(get("/test/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("Ocorreu um erro interno inesperado. Tente novamente mais tarde."))
                .andExpect(jsonPath("$.message").value(not(containsString("SELECT * FROM"))));
    }

    @RestController
    static class DummyController {
        @GetMapping("/test/illegal-arg")
        void illegalArg() {
            throw new IllegalArgumentException("Parâmetro inválido.");
        }

        @GetMapping("/test/forbidden")
        void forbidden() {
            throw new AccessDeniedException("Acesso negado a este recurso.");
        }

        @GetMapping("/test/not-found")
        void notFound() {
            throw new ResourceNotFoundException("Estudante não encontrado com o id: 99");
        }

        @GetMapping("/test/conflict")
        void conflict() {
            throw new ConflictException("Login já está em uso.");
        }

        @GetMapping("/test/integrity")
        void integrity() {
            throw new DataIntegrityViolationException("duplicate key value violates unique constraint");
        }

        @GetMapping("/test/business")
        void business() {
            throw new BusinessException("O estudante deve possuir pelo menos um responsável legal.");
        }

        @GetMapping("/test/response-status")
        void responseStatus() {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Extensão inválida.");
        }

        @GetMapping("/test/unexpected")
        void unexpected() {
            throw new RuntimeException("NullPointerException at SQL: SELECT * FROM segredo");
        }
    }
}
