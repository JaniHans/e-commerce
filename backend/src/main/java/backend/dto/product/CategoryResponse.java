package backend.dto.product;

public record CategoryResponse(
        long id,
        String name,
        Long parentId
) {
}
