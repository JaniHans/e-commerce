package backend.service.product;

import backend.dto.product.CategoryCreateRequest;
import backend.dto.product.CategoryPatchRequest;
import backend.dto.product.CategoryResponse;
import backend.entity.Category;
import backend.exception.CategoryInUseException;
import backend.exception.DuplicateException;
import backend.exception.ResourceNotFoundException;
import backend.repository.CategoryRepository;
import backend.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class CategoryCommandService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public CategoryCommandService(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    @Transactional
    public CategoryResponse createCategory(CategoryCreateRequest request) {
        String name = request.name().trim();
        if (categoryRepository.existsByNameAndDeletedAtIsNull(name)) {
            throw new DuplicateException("Category already exists");
        }
        Category category = new Category();
        category.setName(name);
        category.setCreatedAt(Instant.now());
        Category saved = categoryRepository.save(category);
        return toResponse(saved);
    }

    @Transactional
    public CategoryResponse patchCategory(long categoryId, CategoryPatchRequest request) {
        Category category = findActive(categoryId);
        if (request.name() != null) {
            String name = request.name().trim();
            if (name.isEmpty()) {
                throw new IllegalArgumentException("Category name must not be blank");
            }
            if (categoryRepository.existsByNameAndDeletedAtIsNull(name) && !name.equals(category.getName())) {
                throw new DuplicateException("Category already exists");
            }
            category.setName(name);
        }
        return toResponse(categoryRepository.save(category));
    }

    @Transactional
    public void deleteCategory(long categoryId) {
        Category category = findActive(categoryId);
        if (productRepository.countByCategory_IdAndDeletedAtIsNull(category.getId()) > 0) {
            throw new CategoryInUseException();
        }
        category.setDeletedAt(Instant.now());
        categoryRepository.save(category);
    }

    private Category findActive(long categoryId) {
        return categoryRepository.findByIdAndDeletedAtIsNull(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
    }

    private static CategoryResponse toResponse(Category category) {
        return new CategoryResponse(category.getId(), category.getName());
    }
}
