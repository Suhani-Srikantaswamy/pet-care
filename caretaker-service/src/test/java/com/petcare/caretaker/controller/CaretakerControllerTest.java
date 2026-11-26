package com.petcare.caretaker.controller;

import com.petcare.caretaker.dto.AvailabilityResponse;
import com.petcare.caretaker.service.CaretakerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CaretakerController.class)
class CaretakerControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private CaretakerService service;

    private static final String BODY = """
            {"name":"Ravi","serviceType":"GROOMING","city":"Pune","pricePerHour":300}
            """;

    @Test
    void availabilityEndpointReturnsJson() throws Exception {
        when(service.checkAvailability(1L))
                .thenReturn(new AvailabilityResponse(1L, "Priya", "PET_SITTING", new BigDecimal("250"), true));

        mvc.perform(get("/caretakers/1/availability"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.pricePerHour").value(250));
    }

    @Test
    void ownerCannotCreateCaretaker() throws Exception {
        mvc.perform(post("/caretakers").header("X-User-Role", "OWNER")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanCreateCaretaker() throws Exception {
        mvc.perform(post("/caretakers").header("X-User-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated());
    }

    @Test
    void invalidServiceTypeFilterIsBadRequest() throws Exception {
        mvc.perform(get("/caretakers").param("serviceType", "SWIMMING"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyAdminCanEditCaretaker() throws Exception {
        mvc.perform(put("/caretakers/1").header("X-User-Role", "OWNER")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        mvc.perform(put("/caretakers/1").header("X-User-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk());
    }
}
