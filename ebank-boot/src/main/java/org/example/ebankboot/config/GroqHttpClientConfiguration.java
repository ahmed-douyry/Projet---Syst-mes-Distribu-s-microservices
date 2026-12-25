package org.example.ebankboot.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.RequestBody;
import okhttp3.Response;
import okio.Buffer;
import org.springframework.ai.openai.http.okhttp.OpenAiHttpClientBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import java.time.Duration;

import java.io.IOException;

@Configuration
public class GroqHttpClientConfiguration {

    private static final String GROQ_HOST = "api.groq.com";
    private static final String CHAT_COMPLETIONS_PATH = "/openai/v1/chat/completions";

    @Bean
    OpenAiHttpClientBuilderCustomizer groqRequestCompatibilityCustomizer(ObjectMapper objectMapper, @Value("${ebank.groq.timeout:PT60S}") Duration timeout) {
        return builder -> builder.timeout(timeout).interceptor(groqRequestInterceptor(objectMapper));
    }

    Interceptor groqRequestInterceptor(ObjectMapper objectMapper) {
        return chain -> {
            var request = chain.request();
            if (!isGroqChatRequest(request.url().host(), request.url().encodedPath())) {
                return chain.proceed(request);
            }

            RequestBody originalBody = request.body();
            if (originalBody == null || originalBody.contentType() == null
                    || !isJson(originalBody.contentType())) {
                return chain.proceed(request);
            }

            Buffer buffer = new Buffer();
            originalBody.writeTo(buffer);
            ObjectNode payload = objectMapper.readTree(buffer.readByteArray()).deepCopy();
            payload.put("include_reasoning", false);
            JsonNode messages = payload.get("messages");
            if (messages != null && messages.isArray()) {
                messages.forEach(message -> {
                    if (message instanceof ObjectNode objectMessage) {
                        objectMessage.remove("reasoning_content");
                    }
                });
            }

            byte[] sanitizedBody = objectMapper.writeValueAsBytes(payload);
            MediaType mediaType = originalBody.contentType();
            RequestBody replacement = RequestBody.create(sanitizedBody, mediaType);
            return chain.proceed(request.newBuilder().method(request.method(), replacement).build());
        };
    }

    private boolean isGroqChatRequest(String host, String path) {
        return GROQ_HOST.equalsIgnoreCase(host) && CHAT_COMPLETIONS_PATH.equals(path);
    }

    private boolean isJson(MediaType mediaType) {
        return "application".equalsIgnoreCase(mediaType.type())
                && ("json".equalsIgnoreCase(mediaType.subtype())
                || mediaType.subtype().endsWith("+json"));
    }
}
