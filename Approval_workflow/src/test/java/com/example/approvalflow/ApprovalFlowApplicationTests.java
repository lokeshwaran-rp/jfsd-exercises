package com.example.approvalflow;

import com.example.approvalflow.config.SampleDataLoader;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ApprovalFlowApplicationTests {

    private static final String ADMIN_PRIYA_ID = "6744b0a1f1a2b3c4d5e6f001";
    private static final String REVIEWER_RAVI_ID = "6744b0a1f1a2b3c4d5e6f002";
    private static final String REVIEWER_MEENA_ID = "6744b0a1f1a2b3c4d5e6f003";
    private static final String USER_ASHA_ID = "6744b0a1f1a2b3c4d5e6f004";
    private static final String USER_INACTIVE_SURESH_ID = "6744b0a1f1a2b3c4d5e6f007";

    private static final String REQ_003_PENDING_ID = "6744c0a1f1a2b3c4d5e6f703";
    private static final String REQ_004_DRAFT_ID = "6744c0a1f1a2b3c4d5e6f704";
    private static final String REQ_005_ESCALATED_ID = "6744c0a1f1a2b3c4d5e6f705";
    private static final String REQ_007_DELETED_ID = "6744c0a1f1a2b3c4d5e6f707";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SampleDataLoader sampleDataLoader;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void resetSampleDatabase() throws Exception {
        sampleDataLoader.reloadSampleData();
    }

    @Test
    void usersEndpointsHidePasswordHashAndSupportActivation() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(7)))
                .andExpect(jsonPath("$.data[0].passwordHash").doesNotExist());

        mockMvc.perform(get("/api/users/" + USER_ASHA_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Asha Nair"))
                .andExpect(jsonPath("$.data.role").value("USER"))
                .andExpect(jsonPath("$.data.active").value(true));

        mockMvc.perform(patch("/api/users/" + USER_INACTIVE_SURESH_ID + "/active")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true));
    }

    @Test
    void sampleRequestsExcludeSoftDeletedAndQueryObjectIdRefs() throws Exception {
        mockMvc.perform(get("/api/requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(12)))
                .andExpect(jsonPath("$.data[*].requestNo", not(hasItem("REQ-2026-000007"))));

        mockMvc.perform(get("/api/requests/" + REQ_003_PENDING_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.requestNo").value("REQ-2026-000003"))
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        mockMvc.perform(get("/api/requests/" + REQ_007_DELETED_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(get("/api/requests/by-user/" + USER_ASHA_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(5)));
    }

    @Test
    void fullWorkflowCreateSubmitApproveCloseArchiveAndEditDraft() throws Exception {
        String createUserJson = """
                {
                  "name": "Neha Verma",
                  "email": "neha@approvalflow.test",
                  "password": "Password@123",
                  "role": "USER"
                }
                """;
        MvcResult userResult = mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createUserJson))
                .andExpect(status().isCreated())
                .andReturn();
        String newUserId = readDataField(userResult, "id");

        String createReqJson = """
                {
                  "title": "New monitor for design team",
                  "description": "A 27-inch monitor for the design workstation.",
                  "category": "IT",
                  "priority": "MEDIUM",
                  "createdByUserId": "%s"
                }
                """.formatted(newUserId);

        MvcResult createResult = mockMvc.perform(post("/api/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createReqJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.requestNo", startsWith("REQ-")))
                .andExpect(jsonPath("$.data.history", hasSize(1)))
                .andReturn();
        String requestId = readDataField(createResult, "id");

        String updateReqJson = """
                {
                  "title": "27-inch 4K monitor for design team",
                  "description": "Updated specification for color-accurate 4K panel.",
                  "category": "IT",
                  "priority": "HIGH",
                  "actorUserId": "%s"
                }
                """.formatted(newUserId);
        mockMvc.perform(put("/api/requests/" + requestId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateReqJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.priority").value("HIGH"))
                .andExpect(jsonPath("$.data.version").value(1));

        mockMvc.perform(post("/api/requests/" + requestId + "/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"submittedByUserId\":\"" + newUserId + "\",\"reviewerUserId\":\"" + REVIEWER_RAVI_ID + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.assignedReviewer.name").value("Ravi Kumar"))
                .andExpect(jsonPath("$.data.sla.breached").value(false));

        mockMvc.perform(post("/api/requests/" + requestId + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewerUserId\":\"" + REVIEWER_RAVI_ID + "\",\"reason\":\"Approved for design work\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.decision.outcome").value("APPROVED"));

        mockMvc.perform(post("/api/requests/" + requestId + "/close")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actorUserId\":\"" + ADMIN_PRIYA_ID + "\",\"remarks\":\"Closed by admin\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        mockMvc.perform(post("/api/requests/" + requestId + "/archive")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actorUserId\":\"" + ADMIN_PRIYA_ID + "\",\"remarks\":\"Archived after closure\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.archived").value(true));
    }

    @Test
    void escalateAndAdminDecisionPlusSoftDeleteWorkCorrectly() throws Exception {
        // Admin approves already escalated REQ-2026-000005
        mockMvc.perform(post("/api/requests/" + REQ_005_ESCALATED_ID + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewerUserId\":\"" + REVIEWER_MEENA_ID + "\",\"reason\":\"Trying as reviewer\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/requests/" + REQ_005_ESCALATED_ID + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewerUserId\":\"" + ADMIN_PRIYA_ID + "\",\"reason\":\"Critical DB fix approved\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        // Soft delete draft REQ-2026-000004
        mockMvc.perform(delete("/api/requests/" + REQ_004_DRAFT_ID)
                        .param("actorUserId", USER_ASHA_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deleted").value(true));

        mockMvc.perform(get("/api/requests/" + REQ_004_DRAFT_ID))
                .andExpect(status().isNotFound());
    }

    @Test
    void negativeCasesReturnExpectedHttpStatuses() throws Exception {
        // Unknown creator -> 404
        mockMvc.perform(post("/api/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Valid title",
                                  "description": "Valid description",
                                  "category": "IT",
                                  "priority": "LOW",
                                  "createdByUserId": "6744b0a1f1a2b3c4d5e6f999"
                                }
                                """))
                .andExpect(status().isNotFound());

        // Inactive creator -> 400
        mockMvc.perform(post("/api/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Valid title",
                                  "description": "Valid description",
                                  "category": "IT",
                                  "priority": "LOW",
                                  "createdByUserId": "%s"
                                }
                                """.formatted(USER_INACTIVE_SURESH_ID)))
                .andExpect(status().isBadRequest());

        // Blank title -> 400 with fieldErrors
        mockMvc.perform(post("/api/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "",
                                  "description": "Valid description",
                                  "category": "IT",
                                  "priority": "LOW",
                                  "createdByUserId": "%s"
                                }
                                """.formatted(USER_ASHA_ID)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").exists());

        // Non-reviewer attempting approval -> 403
        mockMvc.perform(post("/api/requests/" + REQ_003_PENDING_ID + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewerUserId\":\"" + USER_ASHA_ID + "\",\"reason\":\"Self approve\"}"))
                .andExpect(status().isForbidden());

        // Approving a DRAFT request -> 409
        mockMvc.perform(post("/api/requests/" + REQ_004_DRAFT_ID + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewerUserId\":\"" + REVIEWER_RAVI_ID + "\",\"reason\":\"Too early\"}"))
                .andExpect(status().isConflict());

        // Reject without reason -> 400
        mockMvc.perform(post("/api/requests/" + REQ_003_PENDING_ID + "/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewerUserId\":\"" + REVIEWER_RAVI_ID + "\",\"reason\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    private String readDataField(MvcResult result, String field) throws Exception {
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path(field).asText();
    }
}
