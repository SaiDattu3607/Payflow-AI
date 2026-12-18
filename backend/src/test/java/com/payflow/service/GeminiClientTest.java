package com.payflow.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.payflow.exception.AiServiceException;
import org.junit.jupiter.api.Test;
import org.hamcrest.Matchers;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

class GeminiClientTest {

    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1";
    private static final String INTERACTIONS_URL = BASE_URL + "/interactions";

    @Test
    void postsStatelessInteractionAndExtractsModelOutput() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiClient client = client(builder.build(), "test-key");
        server.expect(requestTo(INTERACTIONS_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-key"))
                .andExpect(content().json("""
                        {
                          "model": "gemini-4-hydrogen",
                          "store": false
                        }
                        """, false))
                .andExpect(content().string(Matchers.containsString("You are PayFlow AI")))
                .andRespond(withSuccess("""
                        {
                          "status": "completed",
                          "steps": [
                            {
                              "type": "model_output",
                              "content": [
                                { "type": "text", "text": "Your spending is steady." }
                              ]
                            }
                          ]
                        }
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.generate("{\"question\":\"Summarize my spending.\"}"))
                .isEqualTo("Your spending is steady.");
        server.verify();
    }

    @Test
    void reportsMissingApiKeyWithoutMakingARequest() {
        GeminiClient client = client(RestClient.builder().baseUrl(BASE_URL).build(), " ");

        assertThatThrownBy(() -> client.generate("{}"))
                .isInstanceOf(AiServiceException.class)
                .satisfies(exception -> {
                    AiServiceException aiException = (AiServiceException) exception;
                    assertThat(aiException.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                    assertThat(aiException.getCode()).isEqualTo("AI_NOT_CONFIGURED");
                });
    }

    @Test
    void mapsProviderRateLimitsToAnExplicitSafeError() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiClient client = client(builder.build(), "test-key");
        server.expect(requestTo(INTERACTIONS_URL))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> client.generate("{}"))
                .isInstanceOf(AiServiceException.class)
                .satisfies(exception -> {
                    AiServiceException aiException = (AiServiceException) exception;
                    assertThat(aiException.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    assertThat(aiException.getCode()).isEqualTo("AI_RATE_LIMITED");
                });
        server.verify();
    }

    @Test
    void mapsConnectionTimeoutsToAnUnavailableError() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiClient client = client(builder.build(), "test-key");
        server.expect(requestTo(INTERACTIONS_URL))
                .andRespond(request -> {
                    throw new ResourceAccessException("simulated timeout");
                });

        assertThatThrownBy(() -> client.generate("{}"))
                .isInstanceOf(AiServiceException.class)
                .satisfies(exception -> {
                    AiServiceException aiException = (AiServiceException) exception;
                    assertThat(aiException.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                    assertThat(aiException.getCode()).isEqualTo("AI_UNAVAILABLE");
                });
    }

    @Test
    void rejectsCompletedInteractionsWithoutText() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiClient client = client(builder.build(), "test-key");
        server.expect(requestTo(INTERACTIONS_URL))
                .andRespond(withSuccess("""
                        { "status": "completed", "steps": [] }
                        """, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.generate("{}"))
                .isInstanceOf(AiServiceException.class)
                .satisfies(exception -> {
                    AiServiceException aiException = (AiServiceException) exception;
                    assertThat(aiException.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY);
                    assertThat(aiException.getCode()).isEqualTo("AI_INVALID_RESPONSE");
                });
        server.verify();
    }

    private GeminiClient client(RestClient restClient, String apiKey) {
        return new GeminiClient(restClient, apiKey, "gemini-4-hydrogen");
    }
}
