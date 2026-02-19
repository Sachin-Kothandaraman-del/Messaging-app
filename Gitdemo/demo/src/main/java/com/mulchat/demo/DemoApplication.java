package com.mulchat.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.event.EventListener;
import org.springframework.transaction.annotation.Transactional;

import com.mulchat.demo.Entities.Users;
import com.mulchat.demo.Services.UserService;

@SpringBootApplication
@EnableCaching
public class DemoApplication {

	private static final Logger logger = LoggerFactory.getLogger(DemoApplication.class);

	@Autowired
	private UserService userService;

	public static void main(String[] args) {
		SpringApplication.run(DemoApplication.class, args);
	}

	@EventListener(ApplicationReadyEvent.class)
	public void initializeBotUsers() {
		try {
			logger.info("Initializing chat_bot user...");
			// Create a single bot for all personalities if it doesn't exist
			Users existingBot = userService.findByUsername("chat_bot");
			if (existingBot == null) {
				Users chatBot = new Users();
				chatBot.setUsername("chat_bot");
				chatBot.setPassword("chatbot123");
				chatBot.setEmail("bot@chat.com");
				chatBot.setPhonenumberStr("1234567890");
				chatBot.setIsBot(true);
				// Set a default personality
				chatBot.setPersonality("neutral");

				try {
					userService.createUser(chatBot);
					logger.info("Successfully created chat_bot user");
				} catch (IllegalArgumentException e) {
					// User might already exist (race condition or constraint violation)
					if (e.getMessage().contains("already exists")) {
						logger.debug("chat_bot already exists: {}", e.getMessage());
					} else {
						logger.warn("Failed to create chat_bot: {}", e.getMessage());
					}
				} catch (Exception e) {
					logger.error("Failed to create chat_bot user: {}", e.getMessage(), e);
				}
			} else {
				logger.info("chat_bot user already exists with ID: {}", existingBot.getId());
			}
		} catch (Exception e) {
			logger.error("Error during bot initialization: {}", e.getMessage(), e);
			// Don't fail application startup if bot creation fails
		}
	}
	// static {
    //     javax.net.ssl.HttpsURLConnection.setDefaultHostnameVerifier(
    //         new javax.net.ssl.HostnameVerifier() {
    //             public boolean verify(String hostname, javax.net.ssl.SSLSession sslSession) {
    //                 return true;
    //             }
    //         });
    // }

}
