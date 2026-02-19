package com.mulchat.demo.Controllers;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpStatus;

import com.mulchat.demo.Entities.Chat;
import com.mulchat.demo.Entities.Message;
import com.mulchat.demo.Entities.Users;
import com.mulchat.demo.Services.ChatService;
import com.mulchat.demo.Services.MessageService;
import com.mulchat.demo.Services.UserService;
import com.mulchat.demo.Services.EncryptionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestController
@RequestMapping("/messages")
public class MessageController {

    private static final Logger logger = LoggerFactory.getLogger(MessageController.class);

    @Autowired
    private MessageService messageService;

    @Autowired
    private UserService userService;

    @Autowired
    private ChatService chatService;

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @Autowired
    private EncryptionService encryptionService;
    
    private Message decryptMessageForClient(Message message) {
        try {
            if (message.getMessageText() != null && !message.getMessageText().trim().isEmpty()) {
                if (message.getChat() != null) {
                    String decrypted = encryptionService.decryptMessage(
                        message.getMessageText(), 
                        message.getChat().getId()
                    );
                    message.setMessageText(decrypted);
                }
            }
        } catch (Exception e) {
            logger.warn("Failed to decrypt message for client: {}", e.getMessage());
            // Return message as-is if decryption fails
        }
        return message;
    }

    @PostMapping("/sendMessage")
    public ResponseEntity<?> sendMessage(@RequestBody Message message) {
        try {
            // Get the sender by username
            Users sender = userService.findByUsername(message.getSender().getUsername());
            if (sender == null) {
                return ResponseEntity.badRequest().body("Sender not found");
            }
            message.setSender(sender);

            // Get the chat
            Chat chat = chatService.getChatById(message.getChat().getId())
                .orElse(null);
            if (chat == null) {
                return ResponseEntity.badRequest().body("Chat not found");
            }
            message.setChat(chat);

            // Save and return the message
            Message savedMessage = messageService.sendMessage(message);
            // Decrypt before returning to client
            Message decryptedMessage = decryptMessageForClient(savedMessage);
            return ResponseEntity.ok(decryptedMessage);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Error sending message: " + e.getMessage());
        }
    }

    @GetMapping("/chat/{chatName}")
    public ResponseEntity<?> getAllMessages(@PathVariable String chatName) {
        try {
            logger.debug("Fetching messages for chat: {}", chatName);
            List<Message> messages = messageService.getAllMessagesByChatName(chatName);
            
            // Return an empty array instead of 204 No Content
            // This is more consistent with frontend expectations
            return ResponseEntity.ok(messages);
        } catch (Exception e) {
            logger.error("Error getting messages for chat {}: {}", chatName, e.getMessage());
            return ResponseEntity.badRequest().body("Error getting messages: " + e.getMessage());
        }
    }

    @GetMapping("/botResponses")
    public ResponseEntity<?> getBotResponses(
            @RequestParam String chatName,
            @RequestParam String afterTimestamp) {
        try {
            LocalDateTime timestamp = LocalDateTime.parse(afterTimestamp);
            List<Message> responses = messageService.getBotResponsesByChatName(chatName, timestamp);
            return ResponseEntity.ok(responses);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Error getting bot responses: " + e.getMessage());
        }
    }

    @MessageMapping("/chat.sendMessage")
    public void handleWebSocketMessage(Message message) {
        logger.info("Received WebSocket message: {}", message);
        try {
            // Ensure chat and sender are properly set
            logger.info("Fetching chat with ID: {}", message.getChat().getId());
            Chat chat = chatService.getChatById(message.getChat().getId())
                .orElseThrow(() -> new RuntimeException("Chat not found"));
            
            logger.info("Fetching sender with ID: {}", message.getSender().getId());
            Users sender = userService.findById(message.getSender().getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

            message.setChat(chat);
            message.setSender(sender);
            
            if (message.getTimestamp() == null) {
                message.setTimestamp(LocalDateTime.now());
            }

            logger.info("Processing message through MessageService");
            Message savedMessage = messageService.sendMessage(message);
            
            if (savedMessage != null) {
                logger.info("Message saved successfully, broadcasting to topic: /topic/chat/{}", savedMessage.getChat().getName());
                
                // Decrypt message before sending to frontend
                Message decryptedMessage = decryptMessageForClient(savedMessage);
                
                // Send to the correct topic using chat name for consistency
                messagingTemplate.convertAndSend(
                    "/topic/chat/" + savedMessage.getChat().getName(), 
                    decryptedMessage
                );
                // Note: Bot response is broadcast directly from MessageService if generated
            } else {
                logger.warn("MessageService returned null for message: {}", message);
                messagingTemplate.convertAndSend(
                    "/topic/errors", 
                    "Message could not be processed"
                );
            }
        } catch (Exception e) {
            logger.error("Error handling WebSocket message: {}", e.getMessage(), e);
            messagingTemplate.convertAndSend(
                "/topic/errors", 
                "Error processing message: " + e.getMessage()
            );
            // Don't re-throw to prevent WebSocket disconnection
        }
    }

    @DeleteMapping("/{messageId}")
    public ResponseEntity<?> deleteMessage(@PathVariable Long messageId, @RequestHeader("Authorization") String authHeader) {
        try {
            logger.info("Received delete request for message ID: {} from user: {}", messageId, authHeader);
            
            // Extract username from Bearer token
            String username = authHeader.replace("Bearer ", "");
            Users user = userService.findByUsername(username);
            
            if (user == null) {
                logger.warn("User not found for username: {}", username);
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
            }
            
            Message message = messageService.findById(messageId)
                .orElseThrow(() -> new RuntimeException("Message not found"));
            
            // Check if user has permission to delete the message
            if (!message.getSender().getUsername().equals(username)) {
                logger.warn("User {} attempted to delete message {} owned by {}", 
                    username, messageId, message.getSender().getUsername());
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body("You can only delete your own messages");
            }
            
            messageService.deleteMessage(messageId);
            
            // Notify clients about the deletion
            messagingTemplate.convertAndSend(
                "/topic/chat/" + message.getChat().getName(),
                Map.of(
                    "type", "DELETE",
                    "messageId", messageId
                )
            );
            
            logger.info("Successfully deleted message ID: {}", messageId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            logger.error("Error deleting message: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body("Error deleting message: " + e.getMessage());
        }
    }

    @PutMapping("/{messageId}")
    public ResponseEntity<?> updateMessage(
        @PathVariable Long messageId, 
        @RequestBody Message updatedMessage,
        @RequestHeader("Authorization") String authHeader
    ) {
        try {
            logger.info("Received update request for message ID: {} from user: {}", messageId, authHeader);
            
            // Extract username from Bearer token
            String username = authHeader.replace("Bearer ", "");
            Users user = userService.findByUsername(username);
            
            if (user == null) {
                logger.warn("User not found for username: {}", username);
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
            }
            
            Message existingMessage = messageService.findById(messageId)
                .orElseThrow(() -> new RuntimeException("Message not found"));
            
            // Check if user has permission to update the message
            if (!existingMessage.getSender().getUsername().equals(username)) {
                logger.warn("User {} attempted to update message {} owned by {}", 
                    username, messageId, existingMessage.getSender().getUsername());
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body("You can only update your own messages");
            }
            
            // Only update the message text
            existingMessage.setMessageText(updatedMessage.getMessageText());
            Message updated = messageService.updateMessage(existingMessage);
            
            // Decrypt and notify clients about the update
            Message decryptedUpdate = decryptMessageForClient(updated);
            messagingTemplate.convertAndSend(
                "/topic/chat/" + updated.getChat().getName(),
                decryptedUpdate
            );
            
            logger.info("Successfully updated message ID: {}", messageId);
            return ResponseEntity.ok(updated);
        } catch (Exception e) {
            logger.error("Error updating message: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body("Error updating message: " + e.getMessage());
        }
    }
}

