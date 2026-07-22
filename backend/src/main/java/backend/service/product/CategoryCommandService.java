package backend.service.product;

import backend.dto.product.CategoryCreateRequest;
import backend.dto.product.CategoryResponse;
import backend.entity.Category;
import backend.exception.DuplicateException;
import backend.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class CategoryCommandService {

    private final CategoryRepository categoryRepository;

    public CategoryCommandService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Transactional
    public CategoryResponse createCategory(CategoryCreateRequest request) {
        if (categoryRepository.existsByName(request.name())) {
            throw new DuplicateException("Category already exists");
        }
        Category category = new Category();
        category.setName(request.name());
        category.setCreatedAt(Instant.now());
        Category saved = categoryRepository.save(category);
        return new CategoryResponse(saved.getId(), saved.getName());
    }
}
