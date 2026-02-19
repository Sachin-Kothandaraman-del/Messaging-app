package com.mulchat.demo.Services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.RestClientException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.Map;

@Service
public class ToxicityService {
    private static final Logger logger = LoggerFactory.getLogger(ToxicityService.class);
    
    @Value("${app.toxicity.api.url:http://localhost:5001}")
    private String toxicityApiUrl;
    
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    
    public ToxicityService(RestTemplate restTemplate) {
        if (restTemplate == null) {
            logger.error("RestTemplate is null in ToxicityService constructor!");
            throw new IllegalArgumentException("RestTemplate cannot be null");
        }
        this.restTemplate = restTemplate;
        this.objectMapper = new ObjectMapper();
        logger.info("ToxicityService initialized with API URL: {}", toxicityApiUrl);
    }
    
    /**
     * Check if a message is toxic
     * @param messageText The message text to check
     * @return ToxicityCheckResult containing whether the message is toxic and details
     * @throws RuntimeException if the toxicity check fails
     */
    public ToxicityCheckResult checkToxicity(String messageText) {
        if (messageText == null || messageText.trim().isEmpty()) {
            // Empty messages are not toxic
            return new ToxicityCheckResult(false, 0.0, null);
        }
        
        try {
            logger.info("Checking toxicity for message: {}", messageText);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            Map<String, String> requestBody = new HashMap<>();
            requestBody.put("text", messageText);
            
            HttpEntity<Map<String, String>> request = new HttpEntity<>(requestBody, headers);
            String url = toxicityApiUrl + "/predict";
            
            logger.info("Sending toxicity check request to: {}", url);
            logger.info("Request body: {}", requestBody);
            
            ResponseEntity<String> response = restTemplate.postForEntity(url, request, String.class);
            
            logger.info("Toxicity API response status: {}", response.getStatusCode());
            logger.info("Toxicity API response body: {}", response.getBody());
            
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                JsonNode root = objectMapper.readTree(response.getBody());
                
                if (root.has("error")) {
                    logger.error("Toxicity API returned error: {}", root.get("error"));
                    // If API returns an error, allow the message (fail open)
                    return new ToxicityCheckResult(false, 0.0, null);
                }
                
                boolean isToxic = false;
                double probability = 0.0;
                String explanation = null;
                
                if (root.has("label")) {
                    String label = root.get("label").asText();
                    isToxic = "Toxic comment detected!".equals(label);
                }
                
                if (root.has("probability")) {
                    try {
                        probability = Double.parseDouble(root.get("probability").asText());
                    } catch (NumberFormatException e) {
                        logger.warn("Could not parse probability: {}", root.get("probability"));
                    }
                }
                
                if (root.has("explanation") && isToxic) {
                    explanation = root.get("explanation").toString();
                }
                
                logger.info("Toxicity check result - Toxic: {}, Probability: {}", isToxic, probability);
                
                return new ToxicityCheckResult(isToxic, probability, explanation);
            } else {
                logger.warn("Toxicity API returned non-2xx status: {}", response.getStatusCode());
                // Fail open - allow message if API is unavailable
                return new ToxicityCheckResult(false, 0.0, null);
            }
        } catch (RestClientException e) {
            logger.error("Toxicity API is not available: {}. Allowing message.", e.getMessage(), e);
            // Fail open - allow message if API is unavailable
            return new ToxicityCheckResult(false, 0.0, null);
        } catch (Exception e) {
            logger.error("Error checking toxicity: {}", e.getMessage(), e);
            logger.error("Exception type: {}", e.getClass().getName());
            logger.error("Exception stack trace:", e);
            // Fail open - allow message if there's an error
            return new ToxicityCheckResult(false, 0.0, null);
        }
    }
    
    /**
     * Result of a toxicity check
     */
    public static class ToxicityCheckResult {
        private final boolean isToxic;
        private final double probability;
        private final String explanation;
        
        public ToxicityCheckResult(boolean isToxic, double probability, String explanation) {
            this.isToxic = isToxic;
            this.probability = probability;
            this.explanation = explanation;
        }
        
        public boolean isToxic() {
            return isToxic;
        }
        
        public double getProbability() {
            return probability;
        }
        
        public String getExplanation() {
            return explanation;
        }
    }
}
