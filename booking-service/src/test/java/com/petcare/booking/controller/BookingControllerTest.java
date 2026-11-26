package com.petcare.booking.controller;

import com.petcare.booking.dto.BookingResponse;
import com.petcare.booking.service.BookingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BookingController.class)
class BookingControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private BookingService service;

    private String body(String start) {
        return "{\"petId\":1,\"caretakerId\":1,\"startTime\":\"" + start + "\",\"hours\":2}";
    }

    private BookingResponse response(String status) {
        LocalDateTime start = LocalDateTime.now().plusDays(1);
        return new BookingResponse(1L, 5L, 1L, "Bruno", 1L, null, null, start, start.plusHours(2), 2, null,
                status, null, null, null, LocalDateTime.now(), null);
    }

    @Test
    void confirmedBookingReturns201() throws Exception {
        when(service.create(eq(5L), any())).thenReturn(response("CONFIRMED"));
        mvc.perform(post("/bookings").header("X-User-Id", "5").contentType(MediaType.APPLICATION_JSON)
                        .content(body(LocalDateTime.now().plusDays(1).withNano(0).toString())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void pendingBookingReturns202Accepted() throws Exception {
        when(service.create(eq(5L), any())).thenReturn(response("PENDING_VERIFICATION"));
        mvc.perform(post("/bookings").header("X-User-Id", "5").contentType(MediaType.APPLICATION_JSON)
                        .content(body(LocalDateTime.now().plusDays(1).withNano(0).toString())))
                .andExpect(status().isAccepted());
    }

    @Test
    void reviewWithRatingOutOfRangeIsRejected() throws Exception {
        mvc.perform(post("/bookings/1/review").header("X-User-Id", "5").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":6}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void pastStartTimeIsRejected() throws Exception {
        mvc.perform(post("/bookings").header("X-User-Id", "5").contentType(MediaType.APPLICATION_JSON)
                        .content(body("2020-01-01T10:00:00")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminSeesAllBookings() throws Exception {
        when(service.allBookings()).thenReturn(List.of(response("CONFIRMED"), response("COMPLETED")));
        mvc.perform(get("/bookings/admin").header("X-User-Id", "1").header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void ownerCannotUseAdminEndpoints() throws Exception {
        mvc.perform(get("/bookings/admin").header("X-User-Id", "5").header("X-User-Role", "OWNER"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/bookings/admin/1/cancel").header("X-User-Id", "5").header("X-User-Role", "OWNER"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }
}
