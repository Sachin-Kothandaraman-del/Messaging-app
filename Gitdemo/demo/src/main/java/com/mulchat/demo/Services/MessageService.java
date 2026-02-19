package com.mulchat.demo.Services;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mulchat.demo.Entities.Chat;
import com.mulchat.demo.Entities.Message;
import com.mulchat.demo.Entities.Users;
import com.mulchat.demo.Repositories.ChatRepo;
import com.mulchat.demo.Repositories.MessageRepo;
import com.mulchat.demo.Repositories.UserRepo;

@Service
public class MessageService {

    private static final Logger logger = LoggerFactory.getLogger(MessageService.class);

    @Autowired
    private MessageRepo messageRepository;

    @Autowired
    private UserRepo userRepository;

    @Autowired
    private ChatRepo chatRepository;

    @Autowired
    private GroqService groqService;

    @Autowired
    private EncryptionService encryptionService;

    @Autowired
    private UserService userService;

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @Transactional
    public Message sendMessage(Message message) {
        logger.info("Starting sendMessage process for message: {}", message.getMessageText());

        // Validate message content - allow messages with media even if text is empty
        if ((message.getMessageText() == null || message.getMessageText().trim().isEmpty()) 
            && (message.getMediaUrl() == null || message.getMediaUrl().trim().isEmpty())) {
            logger.warn("Skipping empty message from user");
            return null;
        }

        try {
            // Ensure chat and sender are set
            if (message.getChat() == null || message.getSender() == null) {
                logger.error("Message missing chat or sender information");
                throw new RuntimeException("Message must have both chat and sender");
            }

            logger.info("Fetching chat with ID: {}", message.getChat().getId());
            // Fetch chat with members to ensure they're loaded
            Chat chat = chatRepository.findByIdWithMembers(message.getChat().getId());
            if (chat == null) {
                // Fallback to regular findById if the query method doesn't work
                chat = chatRepository.findById(message.getChat().getId())
                        .orElseThrow(() -> new RuntimeException("Chat not found"));
            }

            logger.info("Fetching sender with ID: {}", message.getSender().getId());
            Users sender = userRepository.findById(message.getSender().getId())
                    .orElseThrow(() -> new RuntimeException("User not found"));

            if (message.getTimestamp() == null) {
                message.setTimestamp(LocalDateTime.now());
            }

            message.setChat(chat);
            message.setSender(sender);

            // Store original message text for bot processing
            String originalMessageText = message.getMessageText();
            
            // Toxicity check is now handled on the frontend before sending to backend
            
            // Encrypt message text if present (media URLs are not encrypted)
            if (message.getMessageText() != null && !message.getMessageText().trim().isEmpty()) {
                try {
                    String encryptedText = encryptionService.encryptMessage(message.getMessageText(), chat.getId());
                    message.setMessageText(encryptedText);
                } catch (Exception e) {
                    logger.warn("Encryption failed, saving message as plain text: {}", e.getMessage());
                }
            }

            // Save the user's message first
            logger.info("Saving user message to database");
            Message savedMessage = messageRepository.save(message);
            logger.info("Successfully saved message with ID: {}", savedMessage.getId());

            // Only generate bot response if the message is meant for the bot
            if (!sender.getIsBot()) {
                try {
                    logger.info("Checking for bot response to message. Original text: {}", originalMessageText);
                    logger.info("Chat name: {}, Chat ID: {}", savedMessage.getChat().getName(), savedMessage.getChat().getId());
                    
                    // Get all bots in the chat - refresh chat to ensure members are loaded
                    Chat refreshedChat = chatRepository.findByIdWithMembers(savedMessage.getChat().getId());
                    if (refreshedChat == null) {
                        refreshedChat = savedMessage.getChat();
                    }
                    List<Users> chatMembers = refreshedChat.getMembers();
                    logger.info("Chat has {} members", chatMembers.size());
                    chatMembers.forEach(member -> logger.debug("Chat member: {} (isBot: {})", member.getUsername(), member.getIsBot()));
                    
                    List<Users> botsInChat = chatMembers.stream()
                        .filter(Users::getIsBot)
                        .toList();
                    
                    logger.info("Found {} bots in the chat members", botsInChat.size());
                    botsInChat.forEach(bot -> logger.info("Bot found: {} (personality: {})", bot.getUsername(), bot.getPersonality()));
                    
                    // If no bots in chat members, check if chat_bot exists globally and add it
                    Users botToRespond = null;
                    if (botsInChat.isEmpty()) {
                        logger.debug("No bots in chat members, checking for global chat_bot");
                        Users globalChatBot = userService.findByUsername("chat_bot");
                        if (globalChatBot != null && globalChatBot.getIsBot()) {
                            logger.info("Found global chat_bot, using it for response");
                            botToRespond = globalChatBot;
                            // Add chat_bot to chat members for future messages
                            try {
                                if (!chatMembers.contains(globalChatBot)) {
                                    chatMembers.add(globalChatBot);
                                    refreshedChat.setMembers(chatMembers);
                                    chatRepository.save(refreshedChat);
                                    logger.info("Added chat_bot to chat members");
                                } else {
                                    logger.debug("chat_bot already in chat members");
                                }
                            } catch (Exception e) {
                                logger.warn("Failed to add chat_bot to chat members: {}", e.getMessage(), e);
                            }
                        }
                    } else {
                        // Prioritize chat_bot if available, otherwise use the first bot
                        botToRespond = botsInChat.stream()
                            .filter(bot -> "chat_bot".equals(bot.getUsername()))
                            .findFirst()
                            .orElse(botsInChat.isEmpty() ? null : botsInChat.get(0));
                        logger.info("Using bot from chat members: {}", botToRespond != null ? botToRespond.getUsername() : "none");
                    }
                    
                    if (botToRespond != null) {
                        logger.info("Generating response from bot: {} with personality: {}", 
                            botToRespond.getUsername(), botToRespond.getPersonality());
                        
                        // Use original (unencrypted) message text for bot processing
                        if (originalMessageText == null || originalMessageText.trim().isEmpty()) {
                            logger.warn("Original message text is empty, cannot generate bot response");
                        } else {
                            logger.info("Calling GroqService.generateBotResponse with chat: {}, bot: {}, message: {}", 
                                refreshedChat.getName(), botToRespond.getUsername(), originalMessageText);
                            String response = groqService.generateBotResponse(
                                refreshedChat, 
                                botToRespond,
                                originalMessageText
                            );
                            logger.info("GroqService returned response: {}", response != null ? response.substring(0, Math.min(100, response.length())) : "null");

                            if (response != null && !response.trim().isEmpty()) {
                                logger.info("Bot response generated successfully: {}", response);

                                // Encrypt bot response before saving
                                String encryptedBotResponse = response.trim();
                                try {
                                    encryptedBotResponse = encryptionService.encryptMessage(response.trim(), refreshedChat.getId());
                                } catch (Exception e) {
                                    logger.warn("Failed to encrypt bot response: {}", e.getMessage());
                                }

                                Message botResponse = new Message();
                                botResponse.setSender(botToRespond);
                                botResponse.setMessageText(encryptedBotResponse);
                                botResponse.setTimestamp(LocalDateTime.now());
                                botResponse.setChat(refreshedChat);

                                logger.info("Saving bot response to database");
                                Message savedBotResponse = messageRepository.save(botResponse);
                                logger.info("Successfully saved bot response with ID: {}", savedBotResponse.getId());
                                
                                // Broadcast bot response via WebSocket immediately
                                try {
                                    // Decrypt before broadcasting
                                    String decryptedBotText = savedBotResponse.getMessageText();
                                    try {
                                        decryptedBotText = encryptionService.decryptMessage(
                                            savedBotResponse.getMessageText(), 
                                            refreshedChat.getId()
                                        );
                                    } catch (Exception e) {
                                        logger.warn("Failed to decrypt bot response for broadcast: {}", e.getMessage());
                                    }
                                    
                                    Message decryptedBotResponse = new Message();
                                    decryptedBotResponse.setId(savedBotResponse.getId());
                                    decryptedBotResponse.setMessageText(decryptedBotText);
                                    decryptedBotResponse.setSender(savedBotResponse.getSender());
                                    decryptedBotResponse.setChat(savedBotResponse.getChat());
                                    decryptedBotResponse.setTimestamp(savedBotResponse.getTimestamp());
                                    decryptedBotResponse.setMediaUrl(savedBotResponse.getMediaUrl());
                                    decryptedBotResponse.setMediaType(savedBotResponse.getMediaType());
                                    
                                    String chatTopic = "/topic/chat/" + refreshedChat.getName();
                                    logger.info("Broadcasting bot response to topic: {}", chatTopic);
                                    messagingTemplate.convertAndSend(chatTopic, decryptedBotResponse);
                                    logger.info("Successfully broadcast bot response to {}", chatTopic);
                                } catch (Exception e) {
                                    logger.error("Error broadcasting bot response: {}", e.getMessage(), e);
                                }
                                
                                // Return user's message so it gets broadcast first
                                return savedMessage;
                            } else {
                                logger.warn("Groq API returned empty response for bot: {}", botToRespond.getUsername());
                            }
                        }
                    } else {
                        logger.debug("No bots found in this chat and chat_bot not available globally");
                    }
                } catch (Exception e) {
                    logger.error("Error generating bot response: {}", e.getMessage(), e);
                    throw new RuntimeException("Error generating bot response: " + e.getMessage());
                }
            } else {
                logger.debug("Message is from a bot, skipping bot response generation");
            }

            return savedMessage;
        } catch (Exception e) {
            logger.error("Error in sendMessage: {}", e.getMessage(), e);
            throw new RuntimeException("Error processing message: " + e.getMessage());
        }
    }

    public List<Message> getAllMessages(Long chatId) {
        List<Message> messages = messageRepository.findAllByChatId(chatId);
        return decryptMessages(messages, chatId);
    }

    public List<Message> getBotResponses(Long chatId, LocalDateTime timestamp) {
        List<Message> messages = messageRepository.findAllByChatIdAndTimestampAfter(chatId, timestamp);
        return decryptMessages(messages, chatId);
    }

    public List<Message> getAllMessagesByChatName(String chatName) {
        List<Message> messages = messageRepository.findByChatName(chatName);
        // Get chat ID from first message if available
        if (!messages.isEmpty() && messages.get(0).getChat() != null) {
            Long chatId = messages.get(0).getChat().getId();
            return decryptMessages(messages, chatId);
        }
        return messages;
    }

    public List<Message> getBotResponsesByChatName(String chatName, LocalDateTime afterTimestamp) {
        List<Message> messages = messageRepository.findByChatNameAndSenderIsBotTrueAndTimestampAfter(chatName, afterTimestamp);
        if (!messages.isEmpty() && messages.get(0).getChat() != null) {
            Long chatId = messages.get(0).getChat().getId();
            return decryptMessages(messages, chatId);
        }
        return messages;
    }
    
    private List<Message> decryptMessages(List<Message> messages, Long chatId) {
        return messages.stream().map(msg -> {
            if (msg.getMessageText() != null && !msg.getMessageText().trim().isEmpty()) {
                try {
                    String decrypted = encryptionService.decryptMessage(msg.getMessageText(), chatId);
                    msg.setMessageText(decrypted);
                } catch (Exception e) {
                    logger.warn("Failed to decrypt message {}: {}", msg.getId(), e.getMessage());
                    // Keep encrypted text if decryption fails
                }
            }
            return msg;
        }).toList();
    }

    public Optional<Message> findById(Long messageId) {
        try {
            logger.debug("Finding message by ID: {}", messageId);
            return messageRepository.findById(messageId);
        } catch (Exception e) {
            logger.error("Error finding message with ID {}: {}", messageId, e.getMessage());
            throw new RuntimeException("Error finding message: " + e.getMessage());
        }
    }

    @Transactional
    public void deleteMessage(Long messageId) {
        try {
            logger.debug("Deleting message with ID: {}", messageId);
            Optional<Message> messageOpt = messageRepository.findById(messageId);
            if (messageOpt.isPresent()) {
                Message message = messageOpt.get();
                messageRepository.delete(message);
                logger.info("Successfully deleted message with ID: {}", messageId);
            } else {
                logger.warn("Message with ID {} not found for deletion", messageId);
                throw new RuntimeException("Message not found");
            }
        } catch (Exception e) {
            logger.error("Error deleting message with ID {}: {}", messageId, e.getMessage());
            throw new RuntimeException("Error deleting message: " + e.getMessage());
        }
    }

    @Transactional
    public Message updateMessage(Message message) {
        try {
            logger.debug("Updating message with ID: {}", message.getId());
            
            // Verify the message exists
            Optional<Message> existingMessageOpt = messageRepository.findById(message.getId());
            if (!existingMessageOpt.isPresent()) {
                logger.warn("Message with ID {} not found for update", message.getId());
                throw new RuntimeException("Message not found");
            }
            
            Message existingMessage = existingMessageOpt.get();
            
            // Update only the message text
            existingMessage.setMessageText(message.getMessageText());
            
            // Save the updated message
            Message updatedMessage = messageRepository.save(existingMessage);
            logger.info("Successfully updated message with ID: {}", message.getId());
            
            return updatedMessage;
        } catch (Exception e) {
            logger.error("Error updating message with ID {}: {}", message.getId(), e.getMessage());
            throw new RuntimeException("Error updating message: " + e.getMessage());
        }
    }
}
