package com.petcare.caretaker.repository;

import com.petcare.caretaker.entity.Caretaker;
import com.petcare.caretaker.entity.ServiceType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class CaretakerRepositoryTest {

    @Autowired
    private CaretakerRepository repository;

    @BeforeEach
    void seed() {
        repository.save(new Caretaker("A", ServiceType.DOG_WALKING, "Bangalore", BigDecimal.TEN, 1, 4.0, true, null));
        repository.save(new Caretaker("B", ServiceType.DOG_WALKING, "Pune", BigDecimal.TEN, 1, 4.9, true, null));
        repository.save(new Caretaker("C", ServiceType.GROOMING, "bangalore", BigDecimal.TEN, 1, 3.0, false, null));
    }

    @Test
    void findByAvailableTrue() {
        assertThat(repository.findByAvailableTrue()).hasSize(2);
    }

    @Test
    void searchByServiceTypeOrdersByRating() {
        assertThat(repository.search(ServiceType.DOG_WALKING, null, false))
                .extracting(Caretaker::getName).containsExactly("B", "A");
    }

    @Test
    void searchByCityIsCaseInsensitiveAndRespectsAvailability() {
        assertThat(repository.search(null, "BANGALORE", false)).hasSize(2);
        assertThat(repository.search(null, "BANGALORE", true)).extracting(Caretaker::getName).containsExactly("A");
    }
}
