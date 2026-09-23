package com.incidentresolution;

import com.incidentresolution.alert.controller.AlertController;
import com.incidentresolution.incident.controller.IncidentController;
import com.incidentresolution.approval.controller.ApprovalController;
import com.incidentresolution.audit.controller.AuditController;
import com.incidentresolution.common.config.SecurityConfig;
import com.incidentresolution.common.error.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {AlertController.class, IncidentController.class,
    ApprovalController.class, AuditController.class, FoundationWebTest.ErrorProbe.class})
@Import({SecurityConfig.class, GlobalExceptionHandler.class, FoundationWebTest.ErrorProbe.class})
class FoundationWebTest {
    @Autowired MockMvc mvc;
    @org.springframework.boot.test.mock.mockito.MockBean com.incidentresolution.alert.service.AlertService alerts;
    @org.springframework.boot.test.mock.mockito.MockBean com.incidentresolution.incident.service.IncidentService incidents;
    @org.springframework.boot.test.mock.mockito.MockBean com.incidentresolution.approval.service.ApprovalService approvals;
    @org.springframework.boot.test.mock.mockito.MockBean com.incidentresolution.audit.service.AuditService audit;
    @org.springframework.boot.test.mock.mockito.MockBean com.incidentresolution.common.security.ActorResolver actors;

    @Test void anonymousApiRequiresAuthentication() throws Exception {
        mvc.perform(get("/api/v1/alerts")).andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test @WithMockUser(roles = "ADMIN")
    void incidentListUsesDtoService() throws Exception {
        org.mockito.Mockito.when(incidents.list(org.mockito.ArgumentMatchers.any())).thenReturn(org.springframework.data.domain.Page.empty());
        mvc.perform(get("/api/v1/incidents")).andExpect(status().isOk()).andExpect(jsonPath("$.content").isArray());
    }

    @Test @WithMockUser(roles = "ADMIN")
    void alertInputIsValidatedBeforeCallingService() throws Exception {
        mvc.perform(post("/api/v1/alerts").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest());
        org.mockito.Mockito.verifyNoInteractions(alerts);
    }

    @Test @WithMockUser(roles = "VIEWER")
    void viewerCannotIngestAlerts() throws Exception {
        mvc.perform(post("/api/v1/alerts").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isForbidden());
    }

    @Test @WithMockUser(roles = "VIEWER")
    void approvalsRequireAnAuthorizedRole() throws Exception {
        mvc.perform(get("/api/v1/approvals")).andExpect(status().isForbidden());
    }

    @Test @WithMockUser(roles = "VIEWER")
    void nullExceptionMessageIsSanitized() throws Exception {
        mvc.perform(get("/test/error")).andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.detail").value("An unexpected error occurred"));
    }

    @Test @WithMockUser(roles = "VIEWER")
    void invalidInputRemainsBadRequest() throws Exception {
        mvc.perform(post("/test/input").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"\"}"))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/test/input").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{"))
            .andExpect(status().isBadRequest());
    }

    @Test @WithMockUser(roles = "VIEWER")
    void writesRequireCsrfProtection() throws Exception {
        mvc.perform(post("/test/input").contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"test\"}")).andExpect(status().isForbidden());
    }

    @RestController
    static class ErrorProbe {
        @GetMapping("/test/error") void error() { throw new RuntimeException(); }
        @PostMapping("/test/input") void input(@Valid @RequestBody Input input) {}
    }
    record Input(@NotBlank String name) {}
}
