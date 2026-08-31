package backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.dto.product.CategoryCreateRequest;
import backend.dto.product.CategoryResponse;
import backend.exception.DuplicateException;
import backend.exception.GlobalExceptionHandler;
import backend.service.product.CategoryCommandService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

class AdminCategoryControllerTest {

    private CategoryCommandService categoryCommandService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        categoryCommandService = org.mockito.Mockito.mock(CategoryCommandService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminCategoryController(categoryCommandService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void createReturns201() throws Exception {
        when(categoryCommandService.createCategory(any(CategoryCreateRequest.class)))
                .thenReturn(new CategoryResponse(9L, "Outdoor"));

        mockMvc.perform(post("/api/admin/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Outdoor\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/categories/9"))
                .andExpect(jsonPath("$.id").value(9))
                .andExpect(jsonPath("$.name").value("Outdoor"));
    }

    @Test
    void blankNameReturns400() throws Exception {
        mockMvc.perform(post("/api/admin/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void duplicateNameReturns409() throws Exception {
        when(categoryCommandService.createCategory(any(CategoryCreateRequest.class)))
                .thenThrow(new DuplicateException("Category already exists"));

        mockMvc.perform(post("/api/admin/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Outdoor\"}"))
                .andExpect(status().isConflict());
    }
}
