package com.petcare.user.service;

import com.petcare.user.dto.PetRequest;
import com.petcare.user.dto.PetResponse;
import com.petcare.user.entity.Pet;
import com.petcare.user.exception.ApiException;
import com.petcare.user.repository.PetRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PetService {

    private final PetRepository petRepository;

    public PetService(PetRepository petRepository) {
        this.petRepository = petRepository;
    }

    public PetResponse addPet(Long ownerId, PetRequest req) {
        Pet pet = new Pet(ownerId, req.name(), req.species(), req.breed(), req.age(), req.specialNeeds());
        return PetResponse.from(petRepository.save(pet));
    }

    public List<PetResponse> myPets(Long ownerId) {
        return petRepository.findByOwnerId(ownerId).stream().map(PetResponse::from).toList();
    }

    public PetResponse getPet(Long ownerId, Long petId) {
        return petRepository.findByIdAndOwnerId(petId, ownerId)
                .map(PetResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Pet not found: " + petId));
    }

    public PetResponse updatePet(Long ownerId, Long petId, PetRequest req) {
        Pet pet = petRepository.findByIdAndOwnerId(petId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Pet not found: " + petId));
        pet.setName(req.name());
        pet.setSpecies(req.species());
        pet.setBreed(req.breed());
        pet.setAge(req.age());
        pet.setSpecialNeeds(req.specialNeeds());
        return PetResponse.from(petRepository.save(pet));
    }

    public void deletePet(Long ownerId, Long petId) {
        Pet pet = petRepository.findByIdAndOwnerId(petId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Pet not found: " + petId));
        petRepository.delete(pet);
    }
}
