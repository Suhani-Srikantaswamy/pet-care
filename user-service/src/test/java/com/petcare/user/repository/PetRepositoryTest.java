package com.petcare.user.repository;

import com.petcare.user.entity.Pet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class PetRepositoryTest {

    @Autowired
    private PetRepository petRepository;

    @Test
    void findByOwnerIdReturnsOnlyThatOwnersPets() {
        petRepository.save(new Pet(1L, "Bruno", "Dog", "Labrador", 3, null));
        petRepository.save(new Pet(1L, "Kitty", "Cat", "Persian", 2, null));
        petRepository.save(new Pet(2L, "Rocky", "Dog", "Beagle", 5, null));

        assertThat(petRepository.findByOwnerId(1L)).extracting(Pet::getName)
                .containsExactlyInAnyOrder("Bruno", "Kitty");
    }

    @Test
    void findByIdAndOwnerIdPreventsAccessToOtherOwnersPet() {
        Pet rocky = petRepository.save(new Pet(2L, "Rocky", "Dog", "Beagle", 5, null));

        assertThat(petRepository.findByIdAndOwnerId(rocky.getId(), 2L)).isPresent();
        assertThat(petRepository.findByIdAndOwnerId(rocky.getId(), 1L)).isEmpty();
    }

    @Test
    void findBySpeciesIsCaseInsensitive() {
        petRepository.save(new Pet(1L, "Bruno", "Dog", null, 3, null));
        assertThat(petRepository.findBySpeciesIgnoreCase("dog")).hasSize(1);
    }

    @Test
    void countByOwnerIdCountsOnlyThatOwnersPets() {
        petRepository.save(new Pet(7L, "Bruno", "Dog", null, 3, null));
        petRepository.save(new Pet(7L, "Kitty", "Cat", null, 2, null));
        petRepository.save(new Pet(8L, "Rocky", "Dog", null, 5, null));

        assertThat(petRepository.countByOwnerId(7L)).isEqualTo(2);
        assertThat(petRepository.countByOwnerId(9L)).isZero();
    }
}
