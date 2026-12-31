package com.krit.urlshortener;

import com.krit.urlshortener.analytics.ClickFlushJob;
import com.krit.urlshortener.auth.ApiKeyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// The whole path of a request: interceptor, controller, service, MySQL and Redis
@IntegrationTest
class ApiIntegrationTest {

    private static final String LONG_URL = "https://example.com/page?a=1";

    @Autowired MockMvc mvc;
    @Autowired ApiKeyService apiKeyService;
    @Autowired ClickFlushJob flushJob;

    private String apiKey;

    @BeforeEach
    void newKeyWithAFullBucket() {
        apiKey = apiKeyService.create("api-test").apiKey();
    }

    @Test
    void createsAKeyOverHttp() throws Exception {
        mvc.perform(post("/api/keys").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"me\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.apiKey", startsWith("usk_")))
                .andExpect(header().exists("X-RateLimit-Remaining"));
    }

    @Test
    void generatedCodeRedirectsAndIsCounted() throws Exception {
        String body = create("{\"longUrl\":\"" + LONG_URL + "\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code", matchesPattern("[0-9a-zA-Z]{7}")))
                .andReturn().getResponse().getContentAsString();
        String code = body.replaceAll(".*\"code\":\"([^\"]+)\".*", "$1");

        mvc.perform(get("/" + code).header("Referer", "https://news.example.org/a"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", LONG_URL))
                .andExpect(header().string("Cache-Control", "no-store"));
        mvc.perform(head("/" + code)).andExpect(status().isFound());       // not a click
        flushJob.flush();

        mvc.perform(get("/api/urls/" + code + "/stats").header("X-API-Key", apiKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalClicks").value(1))
                .andExpect(jsonPath("$.topReferrers[0].referrer").value("news.example.org"));
    }

    @Test
    void missingOrUnknownKeyIs401() throws Exception {
        mvc.perform(post("/api/urls").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"longUrl\":\"" + LONG_URL + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "ApiKey"));
        mvc.perform(delete("/api/urls/any").header("X-API-Key", "usk_" + "x".repeat(43)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void onlyTheOwnerCanDisableALink() throws Exception {
        create(alias("api-owner")).andExpect(status().isCreated());
        String strangersKey = apiKeyService.create("stranger").apiKey();

        mvc.perform(delete("/api/urls/api-owner").header("X-API-Key", strangersKey))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api-owner")).andExpect(status().isFound());      // still works

        mvc.perform(delete("/api/urls/api-owner").header("X-API-Key", apiKey))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api-owner")).andExpect(status().isGone());
    }

    @Test
    void aliasRulesOverHttp() throws Exception {
        create(alias("api-Case")).andExpect(status().isCreated());
        create(alias("api-Case")).andExpect(status().isConflict());
        create(alias("api-CASE")).andExpect(status().isCreated());         // codes are case-sensitive
        create(alias("actuator")).andExpect(status().isBadRequest());
        create("{\"longUrl\":\"javascript:alert(1)\"}").andExpect(status().isBadRequest());
        create("{\"longUrl\":\"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.longUrl").value("longUrl is required"));
    }

    @Test
    void tooManyRequestsGet429WithRetryAfter() throws Exception {
        // Burst of 20, then 5 per second: a fast loop must empty the bucket
        ResultActions last = null;
        for (int i = 0; i < 200; i++) {
            last = mvc.perform(get("/api/urls/nope/stats").header("X-API-Key", apiKey));
            if (last.andReturn().getResponse().getStatus() == 429) {
                break;
            }
        }
        last.andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "1"))
                .andExpect(header().string("X-RateLimit-Remaining", "0"));
    }

    private ResultActions create(String json) throws Exception {
        return mvc.perform(post("/api/urls").header("X-API-Key", apiKey)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String alias(String alias) {
        return "{\"longUrl\":\"" + LONG_URL + "\",\"alias\":\"" + alias + "\"}";
    }
}
