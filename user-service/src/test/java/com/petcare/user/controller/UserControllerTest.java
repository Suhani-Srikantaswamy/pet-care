package com.petcare.user.controller;

import com.petcare.user.dto.UserSummary;
import com.petcare.user.service.AdminService;
import com.petcare.user.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
class UserControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private AuthService authService;
    @MockBean
    private AdminService adminService;

    @Test
    void adminCanListAllUsersWithPetCounts() throws Exception {
        when(adminService.allUsers()).thenReturn(List.of(
                new UserSummary(2L, "Asha", "asha@x.com", null, "OWNER", 3, LocalDateTime.now())));

        mvc.perform(get("/users").header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Asha"))
                .andExpect(jsonPath("$[0].petCount").value(3));
    }

    @Test
    void ownerCannotListUsers() throws Exception {
        mvc.perform(get("/users").header("X-User-Role", "OWNER")).andExpect(status().isForbidden());
        verifyNoInteractions(adminService);
    }
}
