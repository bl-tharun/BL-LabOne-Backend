package com.bridgelabz.labone.exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.core.TypeInformation;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void notFoundIs404Problem() throws Exception {
        mvc.perform(get("/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Task 42 not found"));
    }

    @Test
    void conflictIs409() throws Exception {
        mvc.perform(get("/conflict")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Day already submitted"));
    }

    @Test
    void businessRuleIs422() throws Exception {
        mvc.perform(get("/rule")).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Assignee is ranked at or above you"));
    }

    @Test
    void staleVersionIs409() throws Exception {
        mvc.perform(get("/stale")).andExpect(status().isConflict());
    }

    @Test
    void dataIntegrityIs409WithoutDbDetails() throws Exception {
        mvc.perform(get("/integrity")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("The change conflicts with existing data"));
    }

    @Test
    void validationIs400WithFieldErrors() throws Exception {
        mvc.perform(post("/validate").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors[0].field").value("title"));
    }

    @Test
    void unknownSortFieldIs400() throws Exception {
        mvc.perform(get("/bad-sort")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Cannot sort by 'nope'"));
    }

    @Test
    void unexpectedIs500WithoutLeakingMessage() throws Exception {
        mvc.perform(get("/boom")).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("Something went wrong"));
    }

    record TaskRequest(@NotBlank String title) {
    }

    @RestController
    static class ThrowingController {

        @GetMapping("/not-found")
        void notFound() {
            throw new ResourceNotFoundException("Task", 42);
        }

        @GetMapping("/conflict")
        void conflict() {
            throw new ConflictException("Day already submitted");
        }

        @GetMapping("/rule")
        void rule() {
            throw new BusinessRuleException("Assignee is ranked at or above you");
        }

        @GetMapping("/stale")
        void stale() {
            throw new ObjectOptimisticLockingFailureException(Object.class, 1);
        }

        @GetMapping("/integrity")
        void integrity() {
            throw new DataIntegrityViolationException("Duplicate entry 'a@b.com' for key 'email'");
        }

        @PostMapping("/validate")
        void validate(@Valid @RequestBody TaskRequest request) {
        }

        @GetMapping("/bad-sort")
        void badSort() {
            throw new PropertyReferenceException("nope", TypeInformation.of(TaskRequest.class), List.of());
        }

        @GetMapping("/boom")
        void boom() {
            throw new IllegalStateException("secret internal detail");
        }
    }
}
