package backend.controller;

import backend.dto.delivery.DeliveryOptionCreateRequest;
import backend.dto.delivery.DeliveryOptionPatchRequest;
import backend.dto.delivery.DeliveryOptionResponse;
import backend.service.delivery.DeliveryOptionService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/**
 * ADMIN-only shipping method management. Deactivate rather than hard-delete.
 */
@RestController
@RequestMapping("/api/admin/delivery-options")
@PreAuthorize("hasAuthority('ADMIN')")
public class AdminDeliveryOptionController {

    private final DeliveryOptionService deliveryOptionService;

    public AdminDeliveryOptionController(DeliveryOptionService deliveryOptionService) {
        this.deliveryOptionService = deliveryOptionService;
    }

    @GetMapping
    public ResponseEntity<List<DeliveryOptionResponse>> list() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(deliveryOptionService.listAll());
    }

    @PostMapping
    public ResponseEntity<DeliveryOptionResponse> create(@Valid @RequestBody DeliveryOptionCreateRequest request) {
        DeliveryOptionResponse created = deliveryOptionService.create(request);
        return ResponseEntity.created(URI.create("/api/admin/delivery-options/" + created.id()))
                .cacheControl(CacheControl.noStore())
                .body(created);
    }

    @PatchMapping("/{id}")
    public ResponseEntity<DeliveryOptionResponse> patch(
            @PathVariable Long id,
            @Valid @RequestBody DeliveryOptionPatchRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(deliveryOptionService.patch(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<DeliveryOptionResponse> deactivate(@PathVariable Long id) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(deliveryOptionService.deactivate(id));
    }
}
