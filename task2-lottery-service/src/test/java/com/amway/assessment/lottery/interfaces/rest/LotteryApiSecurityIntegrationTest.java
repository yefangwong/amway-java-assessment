package com.amway.assessment.lottery.interfaces.rest;

import com.amway.assessment.lottery.infrastructure.persistence.entity.LotteryActivityEntity;
import com.amway.assessment.lottery.infrastructure.persistence.entity.PrizeEntity;
import com.amway.assessment.lottery.infrastructure.persistence.repository.LotteryActivityRepository;
import com.amway.assessment.lottery.infrastructure.persistence.repository.PrizeRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class LotteryApiSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private LotteryActivityRepository activityRepository;

    @Autowired
    private PrizeRepository prizeRepository;

    private String loginAndGetToken(String username, String password) throws Exception {
        String body = String.format("{\"username\":\"%s\",\"password\":\"%s\"}", username, password);
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken", not(emptyString())))
                .andReturn();
        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }

    @Test
    @DisplayName("Enforces 401 on missing/invalid JWT and 403 when USER accesses ADMIN endpoint")
    void shouldEnforceAuthenticationAndRoleBasedAccessControl() throws Exception {
        // Missing token -> 401
        mockMvc.perform(get("/api/v1/activities"))
                .andExpect(status().isUnauthorized());

        // Non-Bearer Authorization header -> 401
        mockMvc.perform(get("/api/v1/activities")
                        .header("Authorization", "Basic dXNlcjE6dXNlcjEyMw=="))
                .andExpect(status().isUnauthorized());

        // Invalid / tampered Bearer JWT -> 401
        mockMvc.perform(get("/api/v1/activities")
                        .header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized());

        // Bad credentials (wrong password) -> 401
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"user1\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());

        // Bad credentials (non-existent user) -> 401
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ghost_user\",\"password\":\"anypass\"}"))
                .andExpect(status().isUnauthorized());

        // USER calling ADMIN endpoint -> 403
        String userToken = loginAndGetToken("user1", "user123");
        mockMvc.perform(put("/api/v1/admin/activities/1/prizes")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prizes\":[{\"name\":\"A\",\"stock\":1,\"probabilityBps\":100}]}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("End-to-end flow: ADMIN creates/updates prizes, USER views detail, draws, queries my-records, and CORS works")
    void shouldSupportFullAdminAndUserEndToEndFlow() throws Exception {
        String adminToken = loginAndGetToken("admin", "admin123");
        String userToken = loginAndGetToken("user1", "user123");

        // CORS preflight allowed for configured SPA origin
        mockMvc.perform(options("/api/v1/activities")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));

        Instant start = Instant.now().minus(1, ChronoUnit.HOURS);
        Instant end = Instant.now().plus(24, ChronoUnit.HOURS);

        // ADMIN creates activity (201 Created)
        String createBody = String.format("""
                {
                  "name": "API E2E Wheel",
                  "maxDrawsPerUser": 3,
                  "startTime": "%s",
                  "endTime": "%s",
                  "prizes": [
                    {"name": "Gold", "stock": 5, "probabilityBps": 2000},
                    {"name": "Silver", "stock": 10, "probabilityBps": 3000}
                  ]
                }
                """, start, end);

        MvcResult createRes = mockMvc.perform(post("/api/v1/admin/activities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.noPrizeProbabilityBps", is(5000)))
                .andReturn();
        long activityId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // ADMIN rejects invalid probability > 100% (400)
        mockMvc.perform(put("/api/v1/admin/activities/" + activityId + "/prizes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prizes\":[{\"name\":\"A\",\"stock\":1,\"probabilityBps\":6000},{\"name\":\"B\",\"stock\":1,\"probabilityBps\":5000}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode", is("INVALID_CONFIG")));

        // ADMIN dynamically updates prizes (200)
        mockMvc.perform(put("/api/v1/admin/activities/" + activityId + "/prizes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prizes\":[{\"name\":\"Grand\",\"stock\":2,\"probabilityBps\":4000}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noPrizeProbabilityBps", is(6000)));

        // USER views list and single detail
        mockMvc.perform(get("/api/v1/activities")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", not(empty())));

        mockMvc.perform(get("/api/v1/activities/" + activityId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remainingDraws", is(3)))
                .andExpect(jsonPath("$.noPrizeProbabilityBps", is(6000)));

        // Validation error on drawCount=0 -> 400
        mockMvc.perform(post("/api/v1/activities/" + activityId + "/draw")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"drawCount\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.drawCount", notNullValue()));

        // USER executes 2-draw with Idempotency-Key
        mockMvc.perform(post("/api/v1/activities/" + activityId + "/draw")
                        .header("Authorization", "Bearer " + userToken)
                        .header("Idempotency-Key", "e2e-key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"drawCount\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results", hasSize(2)))
                .andExpect(jsonPath("$.remainingDraws", is(1)));

        // Exceeding remaining quota (requesting 2 when 1 left) -> 409 Conflict
        mockMvc.perform(post("/api/v1/activities/" + activityId + "/draw")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"drawCount\":2}"))
                .andExpect(status().isConflict());

        // USER queries own records (2 records)
        mockMvc.perform(get("/api/v1/activities/" + activityId + "/my-records")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(2)));

        // Non-existent activity -> 404
        mockMvc.perform(get("/api/v1/activities/999999")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Rejects invalid activity schedules, non-existent targets, and inactive/out-of-window draws")
    void shouldRejectInvalidAdminConfigAndUnavailableActivityDraws() throws Exception {
        String adminToken = loginAndGetToken("admin", "admin123");
        String userToken = loginAndGetToken("user1", "user123");

        Instant now = Instant.now();

        // ADMIN creating activity with endTime <= startTime -> 400 INVALID_CONFIG
        String invalidWindowBody = String.format("""
                {
                  "name": "Invalid Window Wheel",
                  "maxDrawsPerUser": 2,
                  "startTime": "%s",
                  "endTime": "%s",
                  "prizes": [
                    {"name": "Gold", "stock": 5, "probabilityBps": 2000}
                  ]
                }
                """, now.plus(2, ChronoUnit.HOURS), now.plus(1, ChronoUnit.HOURS));

        mockMvc.perform(post("/api/v1/admin/activities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidWindowBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode", is("INVALID_CONFIG")));

        // ADMIN updating prizes for non-existent activity -> 404
        mockMvc.perform(put("/api/v1/admin/activities/999999/prizes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prizes\":[{\"name\":\"A\",\"stock\":1,\"probabilityBps\":1000}]}"))
                .andExpect(status().isNotFound());

        // USER listing activities with explicit status filter -> 200
        mockMvc.perform(get("/api/v1/activities")
                        .param("status", "active")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", not(empty())));

        // USER querying my-records for non-existent activity -> 404
        mockMvc.perform(get("/api/v1/activities/999999/my-records")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isNotFound());

        // USER drawing from non-existent activity -> 404
        mockMvc.perform(post("/api/v1/activities/999999/draw")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"drawCount\":1}"))
                .andExpect(status().isNotFound());

        // Inactive activity -> 409 Conflict (ActivityNotAvailableException)
        LotteryActivityEntity inactive = activityRepository.save(new LotteryActivityEntity(
                "Inactive Wheel", "INACTIVE", 3,
                now.minus(1, ChronoUnit.HOURS), now.plus(1, ChronoUnit.HOURS)));
        mockMvc.perform(post("/api/v1/activities/" + inactive.getId() + "/draw")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"drawCount\":1}"))
                .andExpect(status().isConflict());

        // Not-yet-started activity -> 409 Conflict
        LotteryActivityEntity future = activityRepository.save(new LotteryActivityEntity(
                "Future Wheel", LotteryActivityEntity.STATUS_ACTIVE, 3,
                now.plus(1, ChronoUnit.HOURS), now.plus(2, ChronoUnit.HOURS)));
        mockMvc.perform(post("/api/v1/activities/" + future.getId() + "/draw")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"drawCount\":1}"))
                .andExpect(status().isConflict());

        // Expired activity -> 409 Conflict
        LotteryActivityEntity expired = activityRepository.save(new LotteryActivityEntity(
                "Expired Wheel", LotteryActivityEntity.STATUS_ACTIVE, 3,
                now.minus(2, ChronoUnit.HOURS), now.minus(1, ChronoUnit.HOURS)));
        mockMvc.perform(post("/api/v1/activities/" + expired.getId() + "/draw")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"drawCount\":1}"))
                .andExpect(status().isConflict());

        // Blank and >128-char Idempotency-Key normalization
        LotteryActivityEntity active = activityRepository.save(new LotteryActivityEntity(
                "Idempotency Edge Wheel", LotteryActivityEntity.STATUS_ACTIVE, 3,
                now.minus(1, ChronoUnit.HOURS), now.plus(1, ChronoUnit.HOURS)));
        prizeRepository.save(new PrizeEntity(active.getId(), "Voucher", 5, 5, 5000));

        // Blank key treated as no key (deducts 1)
        mockMvc.perform(post("/api/v1/activities/" + active.getId() + "/draw")
                        .header("Authorization", "Bearer " + userToken)
                        .header("Idempotency-Key", "   ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"drawCount\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remainingDraws", is(2)))
                .andExpect(jsonPath("$.idempotentReplay", is(false)));

        // >128-char key truncated and replayed idempotently
        String longKey = "k".repeat(150);
        mockMvc.perform(post("/api/v1/activities/" + active.getId() + "/draw")
                        .header("Authorization", "Bearer " + userToken)
                        .header("Idempotency-Key", longKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"drawCount\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remainingDraws", is(1)))
                .andExpect(jsonPath("$.idempotentReplay", is(false)));

        mockMvc.perform(post("/api/v1/activities/" + active.getId() + "/draw")
                        .header("Authorization", "Bearer " + userToken)
                        .header("Idempotency-Key", longKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"drawCount\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remainingDraws", is(1)))
                .andExpect(jsonPath("$.idempotentReplay", is(true)));
    }
}

