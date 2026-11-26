package com.petcare.caretaker.service;

import com.petcare.caretaker.dto.AvailabilityResponse;
import com.petcare.caretaker.dto.CaretakerRequest;
import com.petcare.caretaker.dto.CaretakerResponse;
import com.petcare.caretaker.entity.Caretaker;
import com.petcare.caretaker.entity.ServiceType;
import com.petcare.caretaker.exception.ApiException;
import com.petcare.caretaker.repository.CaretakerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CaretakerServiceTest {

    @Mock
    private CaretakerRepository repository;

    @InjectMocks
    private CaretakerService service;

    private Caretaker priya() {
        Caretaker c = new Caretaker("Priya", ServiceType.PET_SITTING, "Bangalore",
                new BigDecimal("250.00"), 5, 4.8, true, null);
        c.setId(1L);
        return c;
    }

    @Test
    void checkAvailabilityReturnsPriceAndStatus() {
        when(repository.findById(1L)).thenReturn(Optional.of(priya()));

        AvailabilityResponse res = service.checkAvailability(1L);

        assertThat(res.available()).isTrue();
        assertThat(res.pricePerHour()).isEqualByComparingTo("250");
        assertThat(res.serviceType()).isEqualTo("PET_SITTING");
    }

    @Test
    void checkAvailabilityOfUnknownCaretakerThrowsNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.checkAvailability(99L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("99");
    }

    @Test
    void setAvailabilityUpdatesFlag() {
        when(repository.findById(1L)).thenReturn(Optional.of(priya()));
        when(repository.save(any(Caretaker.class))).thenAnswer(inv -> inv.getArgument(0));

        CaretakerResponse res = service.setAvailability(1L, false);

        assertThat(res.available()).isFalse();
    }

    @Test
    void applyReviewRecalculatesRunningAverage() {
        Caretaker c = priya();            // rating 4.8
        c.setReviewCount(4);              // 4.8 * 4 = 19.2
        when(repository.findById(1L)).thenReturn(Optional.of(c));
        when(repository.save(any(Caretaker.class))).thenAnswer(inv -> inv.getArgument(0));

        CaretakerResponse res = service.applyReview(1L, 3); // (19.2 + 3) / 5 = 4.44 -> 4.4

        assertThat(res.rating()).isEqualTo(4.4);
        assertThat(res.reviewCount()).isEqualTo(5);
    }

    @Test
    void firstReviewSetsRating() {
        Caretaker c = priya();
        c.setReviewCount(0);
        when(repository.findById(1L)).thenReturn(Optional.of(c));
        when(repository.save(any(Caretaker.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.applyReview(1L, 5).rating()).isEqualTo(5.0);
    }

    @Test
    void createDefaultsRatingToZero() {
        when(repository.save(any(Caretaker.class))).thenAnswer(inv -> inv.getArgument(0));

        CaretakerResponse res = service.create(new CaretakerRequest("Ravi", ServiceType.GROOMING, "Pune",
                new BigDecimal("300"), 2, null, null));

        assertThat(res.rating()).isZero();
        assertThat(res.available()).isTrue();
    }

    @Test
    void updateChangesProfileButKeepsEarnedRating() {
        Caretaker c = priya();
        c.setReviewCount(20);
        when(repository.findById(1L)).thenReturn(Optional.of(c));
        when(repository.save(any(Caretaker.class))).thenAnswer(inv -> inv.getArgument(0));

        // even if a rating is sent, only real reviews may change it
        CaretakerResponse res = service.update(1L, new CaretakerRequest("Priya S.", ServiceType.BOARDING, "Mysore",
                new BigDecimal("320"), 6, 1.0, "Now offering boarding"));

        assertThat(res.name()).isEqualTo("Priya S.");
        assertThat(res.serviceType()).isEqualTo("BOARDING");
        assertThat(res.pricePerHour()).isEqualByComparingTo("320");
        assertThat(res.rating()).isEqualTo(4.8);
        assertThat(res.reviewCount()).isEqualTo(20);
    }
}
