package backend.service.delivery;

import backend.dto.checkout.ShippingMethodResponse;
import backend.dto.delivery.DeliveryOptionCreateRequest;
import backend.dto.delivery.DeliveryOptionPatchRequest;
import backend.dto.delivery.DeliveryOptionResponse;
import backend.entity.DeliveryOption;
import backend.exception.DuplicateException;
import backend.exception.ResourceNotFoundException;
import backend.repository.DeliveryOptionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Admin CRUD for shipping methods and the checkout read of active rows.
 * <p>
 * Deactivate rather than delete so historical orders can still resolve a code.
 * </p>
 */
@Service
public class DeliveryOptionService {

    private final DeliveryOptionRepository deliveryOptionRepository;

    public DeliveryOptionService(DeliveryOptionRepository deliveryOptionRepository) {
        this.deliveryOptionRepository = deliveryOptionRepository;
    }

    @Transactional(readOnly = true)
    public List<DeliveryOptionResponse> listAll() {
        return deliveryOptionRepository.findAllByOrderByAmountAsc().stream()
                .map(DeliveryOptionService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ShippingMethodResponse> listActiveShippingMethods() {
        return deliveryOptionRepository.findByActiveTrueOrderByAmountAsc().stream()
                .map(option -> new ShippingMethodResponse(option.getCode(), option.getLabel(), option.getAmount()))
                .toList();
    }

    /**
     * Resolves a shipping method for a new checkout. Inactive codes are rejected.
     *
     * @param shippingMethod code from the checkout form
     * @return configured amount
     */
    @Transactional(readOnly = true)
    public BigDecimal amountForActive(String shippingMethod) {
        if (shippingMethod == null || shippingMethod.isBlank()) {
            throw new IllegalArgumentException("Unknown shipping method");
        }
        return deliveryOptionRepository.findByCodeIgnoreCaseAndActiveTrue(shippingMethod.trim())
                .map(DeliveryOption::getAmount)
                .orElseThrow(() -> new IllegalArgumentException("Unknown shipping method"));
    }

    /**
     * Resolves a stored shipping code without throwing, including deactivated rows.
     *
     * @param code shipping method stored on an order
     * @return the row when present
     */
    @Transactional(readOnly = true)
    public Optional<DeliveryOptionResponse> findIncludingInactive(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        return deliveryOptionRepository.findByCodeIgnoreCase(code.trim())
                .map(DeliveryOptionService::toResponse);
    }

    /**
     * Resolves any stored code, including deactivated rows, so historical orders stay readable.
     *
     * @param code shipping method stored on an order
     * @return the row
     */
    @Transactional(readOnly = true)
    public DeliveryOptionResponse resolveIncludingInactive(String code) {
        return findIncludingInactive(code)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery option not found"));
    }

    @Transactional
    public DeliveryOptionResponse create(DeliveryOptionCreateRequest request) {
        String code = normalizeCode(request.code());
        if (deliveryOptionRepository.existsByCodeIgnoreCase(code)) {
            throw new DuplicateException("Delivery option already exists");
        }
        requireValidDayRange(request.estimatedDaysMin(), request.estimatedDaysMax());
        Instant now = Instant.now();
        DeliveryOption option = new DeliveryOption();
        option.setCode(code);
        option.setLabel(request.label().trim());
        option.setAmount(request.amount());
        option.setEstimatedDaysMin(request.estimatedDaysMin());
        option.setEstimatedDaysMax(request.estimatedDaysMax());
        option.setActive(true);
        option.setCreatedAt(now);
        option.setUpdatedAt(now);
        return toResponse(deliveryOptionRepository.save(option));
    }

    @Transactional
    public DeliveryOptionResponse patch(Long id, DeliveryOptionPatchRequest request) {
        DeliveryOption option = deliveryOptionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery option not found"));
        if (request.label() != null) {
            option.setLabel(request.label().trim());
        }
        if (request.amount() != null) {
            option.setAmount(request.amount());
        }
        Integer min = request.estimatedDaysMin() != null ? request.estimatedDaysMin() : option.getEstimatedDaysMin();
        Integer max = request.estimatedDaysMax() != null ? request.estimatedDaysMax() : option.getEstimatedDaysMax();
        requireValidDayRange(min, max);
        option.setEstimatedDaysMin(min);
        option.setEstimatedDaysMax(max);
        if (request.active() != null) {
            option.setActive(request.active());
        }
        option.setUpdatedAt(Instant.now());
        return toResponse(deliveryOptionRepository.save(option));
    }

    @Transactional
    public DeliveryOptionResponse deactivate(Long id) {
        DeliveryOption option = deliveryOptionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery option not found"));
        option.setActive(false);
        option.setUpdatedAt(Instant.now());
        return toResponse(deliveryOptionRepository.save(option));
    }

    private static void requireValidDayRange(int min, int max) {
        if (max < min) {
            throw new IllegalArgumentException("estimatedDaysMax must be greater than or equal to estimatedDaysMin");
        }
    }

    private static String normalizeCode(String code) {
        return code.trim().toLowerCase(Locale.ROOT);
    }

    private static DeliveryOptionResponse toResponse(DeliveryOption option) {
        return new DeliveryOptionResponse(
                option.getId(),
                option.getCode(),
                option.getLabel(),
                option.getAmount(),
                option.getEstimatedDaysMin(),
                option.getEstimatedDaysMax(),
                option.isActive(),
                option.getCreatedAt(),
                option.getUpdatedAt());
    }
}
