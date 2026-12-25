package org.example.ebankboot.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.Dns;
import okhttp3.OkHttpClient;
import okhttp3.Callback;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class GroqHttpClientConfigurationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final GroqHttpClientConfiguration configuration = new GroqHttpClientConfiguration();
    private MockWebServer server;
    private OkHttpClient client;

    @BeforeEach
    void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
        client = new OkHttpClient.Builder()
                .dns(host -> "api.groq.com".equals(host)
                        ? List.of(InetAddress.getLoopbackAddress())
                        : Dns.SYSTEM.lookup(host))
                .addInterceptor(configuration.groqRequestInterceptor(objectMapper))
                .build();
    }

    @AfterEach
    void tearDown() throws Exception {
        client.dispatcher().executorService().shutdownNow();
        server.shutdown();
    }

    @Test
    void removesReasoningAndPreservesMcpToolMessagesOnSecondSynchronousRequest() throws Exception {
        server.enqueue(new MockResponse().setBody("{}"));
        server.enqueue(new MockResponse().setBody("{}"));

        executeChatRequest("{\"messages\":[{\"role\":\"user\",\"content\":\"Donne-moi la liste des clients\"}]}");
        executeChatRequest("{\"messages\":[{\"role\":\"user\",\"content\":\"Donne-moi la liste des clients\"},{\"role\":\"assistant\",\"reasoning_content\":\"private reasoning\",\"tool_calls\":[{\"id\":\"call-1\",\"type\":\"function\",\"function\":{\"name\":\"customerList\",\"arguments\":\"{}\"}}]},{\"role\":\"tool\",\"tool_call_id\":\"call-1\",\"name\":\"customerList\",\"content\":\"[]\"}],\"tools\":[{\"type\":\"function\",\"function\":{\"name\":\"customerList\"}}]}");

        JsonNode secondRequest = objectMapper.readTree(server.takeRequest().getBody().readUtf8());
        secondRequest = objectMapper.readTree(server.takeRequest().getBody().readUtf8());
        assertThat(secondRequest.path("include_reasoning").isBoolean()).isTrue();
        assertThat(secondRequest.path("include_reasoning").booleanValue()).isFalse();
        JsonNode assistantMessage = secondRequest.path("messages").get(1);
        assertThat(assistantMessage.has("reasoning_content")).isFalse();
        assertThat(assistantMessage.path("tool_calls").get(0).path("id").asText()).isEqualTo("call-1");
        JsonNode toolMessage = secondRequest.path("messages").get(2);
        assertThat(toolMessage.path("tool_call_id").asText()).isEqualTo("call-1");
        assertThat(toolMessage.path("content").asText()).isEqualTo("[]");
        assertThat(secondRequest.path("tools").get(0).path("function").path("name").asText())
                .isEqualTo("customerList");
    }

    @Test
    void appliesGroqCompatibilityOptionsToStreamingRequest() throws Exception {
        server.enqueue(new MockResponse()
                .addHeader("Content-Type", "text/event-stream")
                .setBody("data: {\"choices\":[]}\n\n"));

        Request request = requestFor("{\"stream\":true,\"messages\":[{\"role\":\"assistant\",\"reasoning_content\":\"hidden\",\"tool_calls\":[{\"id\":\"call-2\"}]}]}");
        try (var response = client.newCall(request).execute()) {
            assertThat(response.isSuccessful()).isTrue();
        }

        JsonNode payload = objectMapper.readTree(server.takeRequest().getBody().readUtf8());
        assertThat(payload.path("stream").asBoolean()).isTrue();
        assertThat(payload.path("include_reasoning").isBoolean()).isTrue();
        assertThat(payload.path("include_reasoning").asBoolean()).isFalse();
        assertThat(payload.path("messages").get(0).has("reasoning_content")).isFalse();
        assertThat(payload.path("messages").get(0).path("tool_calls").get(0).path("id").asText())
                .isEqualTo("call-2");
    }

    @Test
    void sanitizesAsynchronousRequestsUsingTheSameInterceptor() throws Exception {
        server.enqueue(new MockResponse().setBody("{}"));
        CountDownLatch completed = new CountDownLatch(1);
        AtomicReference<Boolean> successful = new AtomicReference<>(false);
        client.newCall(requestFor("{\"messages\":[{\"role\":\"assistant\",\"reasoning_content\":\"hidden\"}]}"))
                .enqueue(new Callback() {
                    @Override
                    public void onFailure(okhttp3.Call call, java.io.IOException exception) {
                        completed.countDown();
                    }

                    @Override
                    public void onResponse(okhttp3.Call call, okhttp3.Response response) {
                        successful.set(response.isSuccessful());
                        response.close();
                        completed.countDown();
                    }
                });
        assertThat(completed.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(successful.get()).isTrue();

        JsonNode payload = objectMapper.readTree(server.takeRequest().getBody().readUtf8());
        assertThat(payload.path("include_reasoning").asBoolean()).isFalse();
        assertThat(payload.path("messages").get(0).has("reasoning_content")).isFalse();
    }

    private void executeChatRequest(String payload) throws Exception {
        try (var response = client.newCall(requestFor(payload)).execute()) {
            assertThat(response.isSuccessful()).isTrue();
        }
    }

    private Request requestFor(String payload) {
        RequestBody body = RequestBody.create(payload,
                okhttp3.MediaType.get("application/json; charset=utf-8"));
        return new Request.Builder()
                .url(server.url("/openai/v1/chat/completions").newBuilder()
                        .host("api.groq.com")
                        .build())
                .post(body)
                .build();
    }
}
