package com.incidentresolution.remediationexecution.control;
import com.incidentresolution.common.config.SecurityConfig;
import com.incidentresolution.common.error.GlobalExceptionHandler;
import com.incidentresolution.common.security.ActorResolver;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@WebMvcTest(RemediationControlController.class) @Import({SecurityConfig.class,GlobalExceptionHandler.class})
class RemediationControlWebTest {
 @Autowired MockMvc mvc;@MockBean ControlledRemediationService service;@MockBean ActorResolver actors;
 @Test @WithMockUser(roles="SRE") void onlyAdministratorCanChangeKillSwitch()throws Exception{mvc.perform(post("/api/v1/remediation-control/emergency-stop").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"stopped\":false}")).andExpect(status().isForbidden());verifyNoInteractions(service);}
 @Test @WithMockUser(roles="ADMIN") void missingValueCannotArmExecution()throws Exception{mvc.perform(post("/api/v1/remediation-control/emergency-stop").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest());verifyNoInteractions(service);}
 @Test @WithMockUser(roles="ADMIN") void csrfRequiredForKillSwitch()throws Exception{mvc.perform(post("/api/v1/remediation-control/emergency-stop").contentType(MediaType.APPLICATION_JSON).content("{\"stopped\":false}")).andExpect(status().isForbidden());verifyNoInteractions(service);}
 @Test @WithMockUser(roles="VIEWER") void approvalReviewRequiresApprover()throws Exception{mvc.perform(get("/api/v1/approvals/00000000-0000-0000-0000-000000000001/execution-review")).andExpect(status().isForbidden());}

 @Test @WithMockUser(roles="APPROVER") void dispatchRequiresAdministrator()throws Exception{mvc.perform(post("/api/v1/controlled-executions/00000000-0000-0000-0000-000000000001/dispatch").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}" )).andExpect(status().isForbidden());verifyNoInteractions(service);}
 @Test @WithMockUser(roles="ADMIN") void dispatchRequiresCsrf()throws Exception{mvc.perform(post("/api/v1/controlled-executions/00000000-0000-0000-0000-000000000001/dispatch").contentType(MediaType.APPLICATION_JSON).content("{}" )).andExpect(status().isForbidden());verifyNoInteractions(service);}
}
