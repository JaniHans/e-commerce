package backend.dto.product;

public record ProductImageResponse(
        Long id,
        String imageUrl,
        String altText,
        Integer widthPx,
        Integer heightPx,
        boolean primary,
        int sortOrder
) {
}
