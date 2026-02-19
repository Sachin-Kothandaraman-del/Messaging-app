package com.mulchat.demo.Services;

import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mulchat.demo.Entities.Chat;
import com.mulchat.demo.Entities.Users;

@Service
public class GroqService {
    private static final Logger logger = LoggerFactory.getLogger(GroqService.class);
    
    @Value("${spring.ai.groq-key}")
    private String groqApiKey;
    
    private final RestTemplate restTemplate;
    private final String GROQ_API_URL = "https://api.groq.com/openai/v1/chat/completions";
    
    public GroqService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public String generateBotResponse(Chat chat, Users bot, String userMessage) {
        try {
            logger.info("Generating bot response for chat: {}, bot: {}, personality: {}, message: {}", 
                chat.getName(), bot.getUsername(), bot.getPersonality(), userMessage);

            // Validate inputs
            if (userMessage == null || userMessage.trim().isEmpty()) {
                logger.warn("User message is empty, cannot generate bot response");
                return "";
            }

            if (groqApiKey == null || groqApiKey.trim().isEmpty()) {
                logger.error("Groq API key is not configured");
                return "";
            }

            // Use bot's personality directly from the user entity
            String personality = bot.getPersonality();
            if (personality == null || personality.trim().isEmpty()) {
                logger.debug("Bot has no personality set, using default");
                personality = "neutral";
            }

            String personalityPrompt = buildPersonalityPrompt(personality);
            logger.debug("Using personality prompt: {}", personalityPrompt);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + groqApiKey);

            Map<String, Object> message = new HashMap<>();
            message.put("role", "user");
            message.put("content", personalityPrompt + " User message: " + userMessage);

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", "llama-3.3-70b-versatile");
            requestBody.put("messages", new Object[]{message});
            requestBody.put("temperature", 0.9);
            requestBody.put("max_tokens", 200);

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);
            logger.info("Sending request to Groq API: {}", GROQ_API_URL);

            ResponseEntity<String> response = restTemplate.postForEntity(GROQ_API_URL, request, String.class);
            logger.info("Received response from Groq API, status: {}", response.getStatusCode());
            
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                ObjectMapper mapper = new ObjectMapper();
                JsonNode root = mapper.readTree(response.getBody());
                
                if (root.has("error")) {
                    logger.error("Groq API returned error: {}", root.get("error"));
                    return "";
                }
                
                if (root.has("choices") && root.get("choices").size() > 0) {
                    JsonNode choices = root.get("choices");
                    if (choices.get(0).has("message") && choices.get(0).get("message").has("content")) {
                        String botResponse = choices.get(0).get("message").get("content").asText().trim();
                        logger.info("Generated bot response successfully: {}", botResponse);
                        return botResponse;
                    } else {
                        logger.warn("Response structure unexpected: {}", response.getBody());
                    }
                } else {
                    logger.warn("No choices in API response: {}", response.getBody());
                }
            } else {
                logger.error("Groq API request failed with status: {}, body: {}", 
                    response.getStatusCode(), response.getBody());
            }
            
            logger.warn("No valid response content in API response");
            return "";
        } catch (org.springframework.web.client.RestClientException e) {
            logger.error("Network error calling Groq API: {}", e.getMessage(), e);
            return "";
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            logger.error("Error parsing Groq API response: {}", e.getMessage(), e);
            return "";
        } catch (Exception e) {
            logger.error("Unexpected error generating bot response: {}", e.getMessage(), e);
            return "";
        }
    }

    private String buildPersonalityPrompt(String personality) {
        if (personality == null || personality.trim().isEmpty()) {
            return "Respond in a friendly, helpful manner in 2-3 sentences.";
        }
        
        String lowerPersonality = personality.toLowerCase().trim();
        
        switch (lowerPersonality) {
            case "batman":
                return "You are Batman. Respond in Batman's dark, serious, and vigilant style. Be concise (1-2 sentences).";
            case "joker":
                return "You are the Joker. Respond with chaotic humor, unpredictability, and dark wit. Be concise (1-2 sentences).";
            case "superman":
                return "You are Superman. Respond with hope, optimism, and heroism. Be concise (1-2 sentences).";
            case "iron man":
            case "ironman":
                return "You are Iron Man (Tony Stark). Respond with wit, sarcasm, and intelligence. Be concise (1-2 sentences).";
            case "gordon":
                return "Respond in a professional, neutral, and helpful tone. Be concise (1-2 sentences).";
            case "neutral":
                return "Respond in a friendly, helpful manner. Be concise (1-2 sentences).";
            default:
                // For custom personalities, use them directly
                return "You have the personality of: " + personality + ". Respond in character, be concise (1-2 sentences).";
        }
    }
} 

