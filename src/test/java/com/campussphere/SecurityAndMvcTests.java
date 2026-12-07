package com.campussphere;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityAndMvcTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void publicPagesLoadWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/")).andExpect(status().isOk());
        mockMvc.perform(get("/events")).andExpect(status().isOk());
        mockMvc.perform(get("/clubs")).andExpect(status().isOk());
        mockMvc.perform(get("/clubs/register")).andExpect(status().isOk());
        mockMvc.perform(get("/about")).andExpect(status().isOk());
        mockMvc.perform(get("/contact")).andExpect(status().isOk());
        mockMvc.perform(get("/auth/login")).andExpect(status().isOk());
        mockMvc.perform(get("/auth/register")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void unauthenticatedAccessToDashboardsRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/admin/dashboard")).andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/coordinator/dashboard")).andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/student/dashboard")).andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(roles = "STUDENT")
    void studentIsForbiddenFromAdminAndCoordinatorRoutes() throws Exception {
        mockMvc.perform(get("/admin/dashboard")).andExpect(status().isForbidden());
        mockMvc.perform(get("/coordinator/dashboard")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CLUB_COORDINATOR")
    void coordinatorIsForbiddenFromAdminAndStudentRoutes() throws Exception {
        mockMvc.perform(get("/admin/dashboard")).andExpect(status().isForbidden());
        mockMvc.perform(get("/student/dashboard")).andExpect(status().isForbidden());
    }

    @Test
    void superAdminBootstrappedLoginAdminPagesAndLogoutWork() throws Exception {
        var session = mockMvc.perform(formLogin("/auth/login")
                        .user("email", "superadmin@bcet-test.local")
                        .password("TestSuperAdmin#2026!"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/dashboard"))
                .andReturn().getRequest().getSession();

        assert session != null;
        var mockSession = (org.springframework.mock.web.MockHttpSession) session;

        mockMvc.perform(get("/admin/dashboard").session(mockSession)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/clubs").session(mockSession)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/onboarding").session(mockSession)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/students").session(mockSession)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/events").session(mockSession)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/registrations").session(mockSession)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/reports").session(mockSession)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/audit-logs").session(mockSession)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/settings").session(mockSession)).andExpect(status().isOk());

        mockMvc.perform(post("/auth/logout").session(mockSession).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/auth/login?logout=true"));
    }
}
