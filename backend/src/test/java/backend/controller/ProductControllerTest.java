package backend.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.dto.product.ProductDetailResponse;
import backend.dto.product.ProductSuggestionsResponse;
import backend.dto.product.ProductSummaryResponse;
import backend.exception.GlobalExceptionHandler;
import backend.exception.ResourceNotFoundException;
import backend.service.product.FeaturedProductService;
import backend.service.product.ProductQueryService;
import backend.service.product.ProductSuggestionService;
import backend.service.product.RelatedProductService;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ProductControllerTest {

    private static final BigInteger PRODUCT_ID = BigInteger.valueOf(42);

    private ProductQueryService productQueryService;
    private FeaturedProductService featuredProductService;
    private RelatedProductService relatedProductService;
    private ProductSuggestionService productSuggestionService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        productQueryService = Mockito.mock(ProductQueryService.class);
        featuredProductService = Mockito.mock(FeaturedProductService.class);
        relatedProductService = Mockito.mock(RelatedProductService.class);
        productSuggestionService = Mockito.mock(ProductSuggestionService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new ProductController(
                                productQueryService,
                                featuredProductService,
                                relatedProductService,
                                productSuggestionService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void featuredReturnsSummaries() throws Exception {
        when(featuredProductService.listFeatured()).thenReturn(List.of(sampleSummary(1L)));

        mockMvc.perform(get("/api/products/featured"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].descriptionExcerpt").value("Warm wax"))
                .andExpect(jsonPath("$[0].imageUrl").value("https://cdn.example/candles/ball.jpg"))
                .andExpect(jsonPath("$[0].imageVariants.full").value("https://cdn.example/candles/ball.jpg"))
                .andExpect(jsonPath("$[0].imageVariants.thumb").value("https://cdn.example/candles/ball-thumb.jpg"))
                .andExpect(jsonPath("$[0].imageVariants.card").value("https://cdn.example/candles/ball-card.jpg"));

        verify(featuredProductService).listFeatured();
    }

    @Test
    void productDetailKeepsImageUrlAndExposesVariants() throws Exception {
        when(productQueryService.getProduct(PRODUCT_ID)).thenReturn(sampleDetail());

        mockMvc.perform(get("/api/products/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageUrl").value("https://cdn.example/candles/ball.jpg"))
                .andExpect(jsonPath("$.imageVariants.full").value("https://cdn.example/candles/ball.jpg"))
                .andExpect(jsonPath("$.imageVariants.thumb").value("https://cdn.example/candles/ball-thumb.jpg"))
                .andExpect(jsonPath("$.imageVariants.card").value("https://cdn.example/candles/ball-card.jpg"));

        verify(productQueryService).getProduct(PRODUCT_ID);
    }

    @Test
    void relatedReturnsSummariesForKnownProduct() throws Exception {
        when(relatedProductService.listRelated(PRODUCT_ID)).thenReturn(List.of(sampleSummary(9L)));

        mockMvc.perform(get("/api/products/42/related"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(9));

        verify(relatedProductService).listRelated(PRODUCT_ID);
    }

    @Test
    void suggestionsAreRoutedBeforeProductId() throws Exception {
        when(productSuggestionService.suggest("wax"))
                .thenReturn(new ProductSuggestionsResponse(List.of(), List.of()));

        mockMvc.perform(get("/api/products/suggestions").param("q", "wax"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.products").isArray())
                .andExpect(jsonPath("$.categories").isArray());

        verify(productSuggestionService).suggest("wax");
    }

    @Test
    void relatedUnknownProductIsNotFound() throws Exception {
        when(relatedProductService.listRelated(PRODUCT_ID))
                .thenThrow(new ResourceNotFoundException("Product not found"));

        mockMvc.perform(get("/api/products/42/related"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Product not found"));
    }

    private static ProductSummaryResponse sampleSummary(long id) {
        return new ProductSummaryResponse(
                BigInteger.valueOf(id),
                "Candle",
                BigDecimal.TEN,
                "Profumo",
                1L,
                "Candles",
                new BigDecimal("4.5"),
                3,
                "https://cdn.example/candles/ball.jpg",
                true,
                "Warm wax",
                variantMap());
    }

    private static ProductDetailResponse sampleDetail() {
        return new ProductDetailResponse(
                PRODUCT_ID,
                "Candle",
                "Warm wax",
                BigDecimal.TEN,
                4L,
                "Profumo",
                1L,
                "Candles",
                new BigDecimal("4.5"),
                3,
                null,
                "https://cdn.example/candles/ball.jpg",
                variantMap());
    }

    private static Map<String, String> variantMap() {
        return Map.of(
                "full", "https://cdn.example/candles/ball.jpg",
                "thumb", "https://cdn.example/candles/ball-thumb.jpg",
                "card", "https://cdn.example/candles/ball-card.jpg");
    }
}
