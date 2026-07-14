package com.example.conservazione.controller;

import com.example.conservazione.repository.ConservationRequestRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end REST tests exercising the full stack (security, controllers, service, JPA on H2).
 * Authentication uses a real JWT obtained from the login endpoint.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ConservationRequestIntegrationTest {

    private static final String BASE = "/api/v1/conservation-requests";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ConservationRequestRepository repository;

    private String bearer;

    @BeforeEach
    void setUp() throws Exception {
        repository.deleteAll();
        bearer = "Bearer " + login("admin", "admin123");
    }

    private String login(String user, String pass) throws Exception {
        String body = """
                {"username":"%s","password":"%s"}""".formatted(user, pass);
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }

    private String createPayload(String producerId, String externalId) {
        return """
                {
                  "externalId": "%s",
                  "producerId": "%s",
                  "documentType": "INVOICE",
                  "documents": [
                    {
                      "fileName": "fattura.pdf",
                      "mimeType": "application/pdf",
                      "fileSize": 2048,
                      "hash": "9f86d081884c7d659a2feaa0c55ad015",
                      "documentDate": "2024-01-15"
                    }
                  ]
                }""".formatted(externalId, producerId);
    }

    private long createRequest(String producerId, String externalId) throws Exception {
        MvcResult result = mockMvc.perform(post(BASE)
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload(producerId, externalId)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    @DisplayName("POST create returns 201 with Location and RECEIVED status")
    void createReturns201() throws Exception {
        mockMvc.perform(post(BASE)
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload("PROD-A", "REQ-A")))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.status").value("RECEIVED"))
                .andExpect(jsonPath("$.documents", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$.statusHistory", org.hamcrest.Matchers.hasSize(1)));
    }

    @Test
    @DisplayName("Requests without a token are rejected with 401")
    void unauthenticatedIsRejected() throws Exception {
        mockMvc.perform(get(BASE))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST create with an empty document list returns 400 with field details")
    void createValidationError() throws Exception {
        String invalid = """
                {"externalId":"","producerId":"P","documentType":"INVOICE","documents":[]}""";
        mockMvc.perform(post(BASE)
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details", org.hamcrest.Matchers.not(org.hamcrest.Matchers.empty())));
    }

    @Test
    @DisplayName("POST create with a future document date returns 400")
    void createFutureDateRejected() throws Exception {
        String invalid = """
                {"externalId":"R","producerId":"P","documentType":"INVOICE","documents":[
                  {"fileName":"f.pdf","mimeType":"application/pdf","fileSize":10,"hash":"h","documentDate":"2999-01-01"}]}""";
        mockMvc.perform(post(BASE)
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalid))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Duplicate (producerId, externalId) returns 409")
    void duplicateReturns409() throws Exception {
        createRequest("PROD-DUP", "REQ-DUP");
        mockMvc.perform(post(BASE)
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload("PROD-DUP", "REQ-DUP")))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("GET detail of a missing request returns 404")
    void getMissingReturns404() throws Exception {
        mockMvc.perform(get(BASE + "/999999").header("Authorization", bearer))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Full lifecycle: create -> validate -> complete")
    void fullLifecycle() throws Exception {
        long id = createRequest("PROD-LC", "REQ-LC");

        mockMvc.perform(post(BASE + "/" + id + "/validate").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALIDATED"));

        mockMvc.perform(post(BASE + "/" + id + "/complete").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.statusHistory", org.hamcrest.Matchers.hasSize(3)));
    }

    @Test
    @DisplayName("Completing a request that was never validated returns 409")
    void completeBeforeValidateReturns409() throws Exception {
        long id = createRequest("PROD-INV", "REQ-INV");
        mockMvc.perform(post(BASE + "/" + id + "/complete").header("Authorization", bearer))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("GET list filters by producerId and status with pagination metadata")
    void listWithFilters() throws Exception {
        createRequest("PROD-X", "R1");
        createRequest("PROD-X", "R2");
        createRequest("PROD-Y", "R3");

        mockMvc.perform(get(BASE)
                        .header("Authorization", bearer)
                        .param("producerId", "PROD-X")
                        .param("status", "RECEIVED")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content", org.hamcrest.Matchers.hasSize(2)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.first").value(true));
    }

    @Test
    @DisplayName("Login with wrong credentials returns 401")
    void loginWrongCredentials() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"admin","password":"wrong"}"""))
                .andExpect(status().isUnauthorized());
    }
}
