package com.petcare.user.dto;

import com.petcare.user.entity.Pet;

public record PetResponse(Long id, Long ownerId, String name, String species, String breed,
                          Integer age, String specialNeeds) {
    public static PetResponse from(Pet p) {
        return new PetResponse(p.getId(), p.getOwnerId(), p.getName(), p.getSpecies(), p.getBreed(),
                p.getAge(), p.getSpecialNeeds());
    }
}
