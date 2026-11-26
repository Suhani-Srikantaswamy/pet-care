package com.petcare.user.controller;

import com.petcare.user.dto.PetRequest;
import com.petcare.user.dto.PetResponse;
import com.petcare.user.service.PetService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/pets")
public class PetController {

    private final PetService petService;

    public PetController(PetService petService) {
        this.petService = petService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PetResponse add(@RequestHeader("X-User-Id") Long ownerId, @Valid @RequestBody PetRequest request) {
        return petService.addPet(ownerId, request);
    }

    @GetMapping
    public List<PetResponse> mine(@RequestHeader("X-User-Id") Long ownerId) {
        return petService.myPets(ownerId);
    }

    @GetMapping("/{id}")
    public PetResponse get(@RequestHeader("X-User-Id") Long ownerId, @PathVariable Long id) {
        return petService.getPet(ownerId, id);
    }

    @PutMapping("/{id}")
    public PetResponse update(@RequestHeader("X-User-Id") Long ownerId, @PathVariable Long id,
                              @Valid @RequestBody PetRequest request) {
        return petService.updatePet(ownerId, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@RequestHeader("X-User-Id") Long ownerId, @PathVariable Long id) {
        petService.deletePet(ownerId, id);
    }
}
