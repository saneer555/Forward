package com.forwardos.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;

@Service
public class OpenAiClient {

    private static final Logger log = LoggerFactory.getLogger(OpenAiClient.class);
    private static final String OPENAI_API_URL = "https://api.openai.com/v1/chat/completions";

    private final String apiKey;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public OpenAiClient(
            @Value("${OPENAI_API_KEY:}") String apiKey,
            ObjectMapper objectMapper) {
        this.apiKey = apiKey;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(30))
                .build();
    }

    public boolean isConfigured() {
        return !apiKey.isBlank();
    }

    /**
     * Call GPT-4o Vision with an image (base64-encoded) and return raw extracted text.
     */
    public String extractTextFromImage(byte[] imageBytes, String mimeType) throws Exception {
        String base64Image = Base64.getEncoder().encodeToString(imageBytes);

        Map<String, Object> imageUrlContent = Map.of(
                "type", "image_url",
                "image_url", Map.of(
                        "url", "data:" + mimeType + ";base64," + base64Image,
                        "detail", "high"
                )
        );
        Map<String, Object> textContent = Map.of(
                "type", "text",
                "text", "Extract all text from this freight document image. Return the complete raw text exactly as it appears, preserving all fields, values, and layout structure. Do not summarize or interpret."
        );

        Map<String, Object> requestBody = Map.of(
                "model", "gpt-4o",
                "messages", List.of(Map.of(
                        "role", "user",
                        "content", List.of(textContent, imageUrlContent)
                )),
                "max_tokens", 4096
        );

        return callApi(requestBody);
    }

    /**
     * Call GPT-4o mini for structured freight field extraction.
     * Returns the raw JSON string from the model.
     */
    public String extractFreightFields(String rawText, String model) throws Exception {
        String prompt = """
                You are a freight document data extraction specialist. Extract the following fields from the provided freight document text and return ONLY a valid JSON object with these exact keys:
                
                {
                  "shipper": "company name and address",
                  "consignee": "company name and address",
                  "notify_party": "company name or null",
                  "vessel": "vessel name or null",
                  "voyage": "voyage number or null",
                  "port_of_loading": "city, country",
                  "port_of_discharge": "city, country",
                  "bill_of_lading_no": "B/L number or null",
                  "container_no": "container number or null",
                  "description": "cargo description",
                  "gross_weight_kg": numeric value or null,
                  "measurement_cbm": numeric value or null,
                  "hs_code": "HS code or null",
                  "invoice_no": "invoice number or null",
                  "invoice_date": "YYYY-MM-DD or null",
                  "total_value": numeric value or null,
                  "currency": "3-letter currency code or null"
                }
                
                Rules:
                - Return ONLY the JSON object, no explanations
                - Use null for fields not found in the document
                - Do not invent or guess values
                
                Document text:
                """ + rawText;

        Map<String, Object> requestBody = Map.of(
                "model", model,
                "messages", List.of(
                        Map.of("role", "system", "content", "You extract structured data from freight documents and return only valid JSON."),
                        Map.of("role", "user", "content", prompt)
                ),
                "temperature", 0.0,
                "max_tokens", 2048,
                "response_format", Map.of("type", "json_object")
        );

        return callApi(requestBody);
    }

    private String callApi(Map<String, Object> requestBody) throws Exception {
        String body = objectMapper.writeValueAsString(requestBody);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(OPENAI_API_URL))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .timeout(Duration.ofSeconds(120))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() == 429) {
            throw new RateLimitException("OpenAI rate limit: " + response.body());
        }
        if (response.statusCode() != 200) {
            throw new RuntimeException("OpenAI API error " + response.statusCode() + ": " + response.body());
        }

        JsonNode json = objectMapper.readTree(response.body());
        return json.path("choices").get(0).path("message").path("content").asText();
    }

    public static class RateLimitException extends RuntimeException {
        public RateLimitException(String message) { super(message); }
    }
}
