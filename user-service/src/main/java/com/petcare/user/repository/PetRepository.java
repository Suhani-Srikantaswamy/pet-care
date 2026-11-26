package com.petcare.user.repository;

import com.petcare.user.entity.Pet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PetRepository extends JpaRepository<Pet, Long> {
    List<Pet> findByOwnerId(Long ownerId);
    Optional<Pet> findByIdAndOwnerId(Long id, Long ownerId);
    List<Pet> findBySpeciesIgnoreCase(String species);
    long countByOwnerId(Long ownerId);
}
