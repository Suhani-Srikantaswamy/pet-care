package com.petcare.user.controller;

import com.petcare.user.dto.PetResponse;
import com.petcare.user.service.PetService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PetController.class)
class PetControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private PetService petService;

    @Test
    void listPetsUsesGatewayIdentityHeader() throws Exception {
        when(petService.myPets(5L)).thenReturn(List.of(new PetResponse(1L, 5L, "Bruno", "Dog", "Lab", 3, null)));

        mvc.perform(get("/pets").header("X-User-Id", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Bruno"));
    }

    @Test
    void requestWithoutIdentityHeaderIsRejected() throws Exception {
        mvc.perform(get("/pets")).andExpect(status().isUnauthorized());
    }

    @Test
    void invalidPetIsRejectedWithBadRequest() throws Exception {
        mvc.perform(post("/pets").header("X-User-Id", "5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"species\":\"Dog\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createPetReturns201() throws Exception {
        when(petService.addPet(eq(5L), any())).thenReturn(new PetResponse(9L, 5L, "Bruno", "Dog", null, 3, null));

        mvc.perform(post("/pets").header("X-User-Id", "5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Bruno\",\"species\":\"Dog\",\"age\":3}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(9));
    }
}
