package com.mulchat.demo.Controllers;

import java.beans.JavaBean;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mulchat.demo.Entities.Chat;
import com.mulchat.demo.Entities.ChatDTO;
import com.mulchat.demo.Entities.Users;
import com.mulchat.demo.Services.ChatService;
import com.mulchat.demo.Services.UserService;

@RestController
@RequestMapping("/chats")
@JavaBean
public class ChatController {
    private static final Logger logger = LoggerFactory.getLogger(ChatController.class);

    @Autowired
    private ChatService chatService;
    
    @Autowired
    private UserService userService;

    @GetMapping("/user/{username}")
    public ResponseEntity<?> getChatsByUsername(@PathVariable String username) {
        try {
            logger.debug("Fetching chats for username: {}", username);
            
            Users user = userService.findByUsername(username);
            if (user == null) {
                logger.debug("User not found with username: {} - returning empty list", username);
                // Return empty list instead of error to prevent frontend issues
                return ResponseEntity.ok(List.of());
            }
            
            logger.debug("Found user with ID: {}", user.getId());
            List<Chat> chats = chatService.getChatsByUserId(user.getId());
            logger.debug("Retrieved {} chats for user {}", chats.size(), username);
            
            // Convert to DTOs with current username
            List<ChatDTO> chatDTOs = chats.stream()
                .map(chat -> new ChatDTO(chat, username))
                .collect(Collectors.toList());
            
            return ResponseEntity.ok(chatDTOs);
        } catch (Exception e) {
            logger.error("Error fetching chats for username {}: {}", username, e.getMessage(), e);
            return ResponseEntity.badRequest().body("Error fetching chats: " + e.getMessage());
        }
    }

    @PostMapping("/createChatWithMembers")
    public ResponseEntity<?> createChatWithMembers(@RequestBody Chat chatRequest) {
        try {
            logger.info("Creating new chat with name: {}, isGroup: {}", 
                chatRequest.getName(), chatRequest.getIsGroup());
            
            String chatName = chatRequest.getName();
            Boolean isGroup = chatRequest.getIsGroup();
            
            // Convert list of usernames to list of Users
            List<String> usernames = chatRequest.getMembers().stream()
                                        .map(Users::getUsername)
                                        .collect(Collectors.toList());
            
            logger.info("Chat members usernames: {}", usernames);
            
            // Get Users from usernames
            List<Users> users = usernames.stream()
                                .map(username -> {
                                    Users user = userService.findByUsername(username);
                                    if (user == null) {
                                        logger.warn("User not found: {}", username);
                                    }
                                    return user;
                                })
                                .collect(Collectors.toList());
            
            if (users.contains(null)) {
                List<String> notFoundUsers = usernames.stream()
                    .filter(username -> userService.findByUsername(username) == null)
                    .collect(Collectors.toList());
                logger.warn("One or more users not found from usernames: {}", notFoundUsers);
                return ResponseEntity.badRequest()
                    .body("One or more usernames not found: " + String.join(", ", notFoundUsers));
            }

            // Get user IDs
            List<Long> userIds = users.stream()
                                    .map(Users::getId)
                                    .collect(Collectors.toList());
            
            // For direct chats, ensure consistent chat naming
            if (!isGroup && userIds.size() == 2) {
                // Sort usernames to ensure consistent chat names
                List<String> sortedUsernames = usernames.stream()
                    .sorted()
                    .collect(Collectors.toList());
                chatName = String.join("-", sortedUsernames);
                logger.info("Direct chat name set to: {}", chatName);
            }
            
            logger.info("Creating chat with user IDs: {}", userIds);
            Chat createdChat = chatService.createChatWithMembers(chatName, isGroup, userIds);
            logger.info("Successfully created chat with ID: {}", createdChat.getId());
            
            // Convert to DTO with the first member's username (creator)
            ChatDTO chatDTO = new ChatDTO(createdChat, usernames.get(0));
            
            return ResponseEntity.ok(chatDTO);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            logger.error("Data integrity violation creating chat: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body("Error creating chat: Chat might already exist or constraint violation");
        } catch (org.hibernate.exception.ConstraintViolationException e) {
            logger.error("Constraint violation creating chat: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body("Error creating chat: Constraint violation");
        } catch (org.springframework.transaction.TransactionException e) {
            logger.error("Transaction error creating chat: {}", e.getMessage(), e);
            return ResponseEntity.status(500).body("Error creating chat: Transaction failed. Please try again.");
        } catch (Exception e) {
            logger.error("Error creating chat: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body("Error creating chat: " + e.getMessage());
        }
    }

    @PostMapping
    public ResponseEntity<?> createChat(@RequestBody Chat chat) {
        try {
            logger.info("Creating new chat: {}", chat.getName());
            Chat createdChat = chatService.createChat(chat);
            logger.info("Successfully created chat with ID: {}", createdChat.getId());
            return ResponseEntity.ok(createdChat);
        } catch (Exception e) {
            logger.error("Error creating chat: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body("Error creating chat: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteChat(@PathVariable Long id) {
        try {
            logger.info("Deleting chat with ID: {}", id);
            chatService.deleteChat(id);
            logger.info("Successfully deleted chat with ID: {}", id);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            logger.error("Error deleting chat with ID {}: {}", id, e.getMessage(), e);
            return ResponseEntity.badRequest().body("Error deleting chat: " + e.getMessage());
        }
    }
}
