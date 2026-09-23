package com.incidentresolution;
import com.incidentresolution.knowledge.controller.KnowledgeController;
import com.incidentresolution.common.config.SecurityConfig;
import com.incidentresolution.common.error.GlobalExceptionHandler;
import com.incidentresolution.knowledge.service.*;
import com.incidentresolution.ai.service.RagService;
import com.incidentresolution.ai.provider.*;
import com.incidentresolution.common.security.ActorResolver;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import java.util.UUID;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
@WebMvcTest(KnowledgeController.class) @Import({SecurityConfig.class,GlobalExceptionHandler.class})
class AiWebTest {
    @Autowired MockMvc mvc;
    @MockBean KnowledgeService knowledge;@MockBean RagService rag;@MockBean AiDocumentService documents;@MockBean ActorResolver actors;@MockBean AIProvider ai;
    @Test @WithMockUser(roles="SRE") void sreCannotApproveRunbooks() throws Exception {mvc.perform(post("/api/v1/runbooks/"+UUID.randomUUID()+"/approve").with(csrf())).andExpect(status().isForbidden());verifyNoInteractions(documents);}
    @Test @WithMockUser(roles="VIEWER") void viewerCannotGenerateDocuments() throws Exception {mvc.perform(post("/api/v1/incidents/"+UUID.randomUUID()+"/postmortem").with(csrf())).andExpect(status().isForbidden());verifyNoInteractions(documents);}
    @Test @WithMockUser(roles="SRE") void aiOutageReturnsServiceUnavailable() throws Exception {when(documents.generate(any(),eq("POSTMORTEM"),any())).thenThrow(new AiUnavailableException("AI_UNAVAILABLE"));mvc.perform(post("/api/v1/incidents/"+UUID.randomUUID()+"/postmortem").with(csrf())).andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.detail").value("AI_UNAVAILABLE"));}
}
