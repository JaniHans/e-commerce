package backend.service.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.dto.delivery.DeliveryOptionCreateRequest;
import backend.dto.delivery.DeliveryOptionPatchRequest;
import backend.entity.DeliveryOption;
import backend.exception.DuplicateException;
import backend.exception.ResourceNotFoundException;
import backend.repository.DeliveryOptionRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminDeliveryOptionServiceTest {

    @Mock
    private DeliveryOptionRepository deliveryOptionRepository;

    private DeliveryOptionService service;

    @BeforeEach
    void setUp() {
        service = new DeliveryOptionService(deliveryOptionRepository);
    }

    @Test
    void createPersistsANewActiveOption() {
        when(deliveryOptionRepository.existsByCodeIgnoreCase("overnight")).thenReturn(false);
        when(deliveryOptionRepository.save(any(DeliveryOption.class))).thenAnswer(invocation -> {
            DeliveryOption saved = invocation.getArgument(0);
            saved.setId(3L);
            return saved;
        });

        var response = service.create(new DeliveryOptionCreateRequest(
                "overnight", "Overnight", new BigDecimal("19.90"), 1, 1));

        assertThat(response.code()).isEqualTo("overnight");
        assertThat(response.active()).isTrue();
        ArgumentCaptor<DeliveryOption> captor = ArgumentCaptor.forClass(DeliveryOption.class);
        verify(deliveryOptionRepository).save(captor.capture());
        assertThat(captor.getValue().getAmount()).isEqualByComparingTo("19.90");
    }

    @Test
    void duplicateCodeIsRejected() {
        when(deliveryOptionRepository.existsByCodeIgnoreCase("standard")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new DeliveryOptionCreateRequest(
                "standard", "Standard", new BigDecimal("4.90"), 3, 5)))
                .isInstanceOf(DuplicateException.class);
    }

    @Test
    void patchUpdatesLabelAndAmount() {
        DeliveryOption option = seeded("express", true);
        when(deliveryOptionRepository.findById(2L)).thenReturn(Optional.of(option));
        when(deliveryOptionRepository.save(option)).thenReturn(option);

        var response = service.patch(2L, new DeliveryOptionPatchRequest(
                "Express+", new BigDecimal("12.90"), null, null, null));

        assertThat(response.label()).isEqualTo("Express+");
        assertThat(response.amount()).isEqualByComparingTo("12.90");
        assertThat(response.active()).isTrue();
    }

    @Test
    void deactivateKeepsTheRowResolvableByCode() {
        DeliveryOption option = seeded("standard", true);
        when(deliveryOptionRepository.findById(1L)).thenReturn(Optional.of(option));
        when(deliveryOptionRepository.save(option)).thenReturn(option);
        when(deliveryOptionRepository.findByCodeIgnoreCase("standard")).thenReturn(Optional.of(option));

        var deactivated = service.deactivate(1L);
        assertThat(deactivated.active()).isFalse();

        var historical = service.resolveIncludingInactive("standard");
        assertThat(historical.code()).isEqualTo("standard");
        assertThat(historical.active()).isFalse();
    }

    @Test
    void amountForActiveRejectsDeactivatedCodes() {
        when(deliveryOptionRepository.findByCodeIgnoreCaseAndActiveTrue("standard"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.amountForActive("standard"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unknown shipping method");
    }

    @Test
    void missingIdIsNotFound() {
        when(deliveryOptionRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deactivate(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void listActiveShippingMethodsKeepsCheckoutShape() {
        when(deliveryOptionRepository.findByActiveTrueOrderByAmountAsc()).thenReturn(List.of(
                seeded("standard", true), seeded("express", true)));

        var methods = service.listActiveShippingMethods();

        assertThat(methods).extracting(backend.dto.checkout.ShippingMethodResponse::code)
                .containsExactly("standard", "express");
        assertThat(methods).extracting(backend.dto.checkout.ShippingMethodResponse::amount)
                .containsExactly(new BigDecimal("4.90"), new BigDecimal("9.90"));
    }

    private static DeliveryOption seeded(String code, boolean active) {
        DeliveryOption option = new DeliveryOption();
        option.setId("standard".equals(code) ? 1L : 2L);
        option.setCode(code);
        option.setLabel("standard".equals(code) ? "Standard" : "Express");
        option.setAmount("standard".equals(code) ? new BigDecimal("4.90") : new BigDecimal("9.90"));
        option.setEstimatedDaysMin("standard".equals(code) ? 3 : 1);
        option.setEstimatedDaysMax("standard".equals(code) ? 5 : 2);
        option.setActive(active);
        option.setCreatedAt(Instant.parse("2026-08-01T10:00:00Z"));
        option.setUpdatedAt(Instant.parse("2026-08-01T10:00:00Z"));
        return option;
    }
}
