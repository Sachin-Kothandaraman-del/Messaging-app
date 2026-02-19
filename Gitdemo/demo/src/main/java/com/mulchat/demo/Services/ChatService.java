package com.mulchat.demo.Services;

import java.util.List;
import java.util.ArrayList;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mulchat.demo.Entities.Chat;
import com.mulchat.demo.Entities.Users;
import com.mulchat.demo.Repositories.ChatRepo;
import com.mulchat.demo.Repositories.UserRepo;

@Service
@Transactional
public class ChatService {
    private static final Logger logger = LoggerFactory.getLogger(ChatService.class);

    @Autowired
    private ChatRepo chatRepository;

    @Autowired
    private UserRepo userRepository;

    @Transactional(readOnly = true)
    public List<Chat> getAllChats() {
        try {
            List<Chat> chats = chatRepository.findAll();
            logger.debug("Retrieved {} chats", chats.size());
            return chats;
        } catch (Exception e) {
            logger.error("Error retrieving all chats: {}", e.getMessage(), e);
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public Optional<Chat> getChatById(Long id) {
        try {
            Optional<Chat> chat = chatRepository.findById(id);
            logger.debug("Retrieved chat by ID {}: {}", id, chat.isPresent());
            return chat;
        } catch (Exception e) {
            logger.error("Error retrieving chat by ID {}: {}", id, e.getMessage(), e);
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public List<Chat> getChatsByUserId(Long userId) {
        try {
            List<Chat> chats = chatRepository.findChatsByUserIdWithMembers(userId);
            logger.debug("Retrieved {} chats for user ID {}", chats.size(), userId);
            return chats;
        } catch (Exception e) {
            logger.error("Error retrieving chats for user ID {}: {}", userId, e.getMessage(), e);
            throw e;
        }
    }

    @Transactional
    public Chat createChat(Chat chat) {
        try {
            logger.debug("Creating new chat: {}", chat.getName());
            Chat savedChat = chatRepository.save(chat);
            logger.debug("Created chat with ID: {}", savedChat.getId());
            return savedChat;
        } catch (Exception e) {
            logger.error("Error creating chat: {}", e.getMessage(), e);
            throw e;
        }
    }

    @Transactional
    public void deleteChat(Long id) {
        try {
            logger.debug("Deleting chat with ID: {}", id);
            chatRepository.deleteById(id);
            logger.debug("Successfully deleted chat with ID: {}", id);
        } catch (Exception e) {
            logger.error("Error deleting chat with ID {}: {}", id, e.getMessage(), e);
            throw e;
        }
    }

    @Transactional
    public Chat createChatWithMembers(String chatName, Boolean isGroup, List<Long> userIds) {
        logger.debug("Creating chat '{}' with {} members", chatName, userIds.size());
        
        // For direct chats, check if a chat already exists between these users
        if (!isGroup && userIds.size() == 2) {
            // Use the new query to find existing direct chat
            List<Chat> existingChats = chatRepository.findDirectChatBetweenUsers(userIds.get(0), userIds.get(1));
            if (!existingChats.isEmpty()) {
                Chat existingChat = existingChats.get(0);
                logger.debug("Found existing direct chat between users: {}", existingChat.getId());
                return existingChat;
            }
        }
        
        // Fetch users first to ensure they're managed entities
        List<Users> users = userRepository.findAllById(userIds);
        if (users.size() != userIds.size()) {
            logger.error("Not all users found. Expected: {}, Found: {}", userIds.size(), users.size());
            throw new RuntimeException("One or more users not found");
        }
        
        // Create new chat
        Chat chat = new Chat();
        chat.setName(chatName);
        chat.setIsGroup(isGroup != null ? isGroup : false);
        
        // Set members - use a new ArrayList to avoid any collection issues
        // Don't update the bidirectional relationship here - let Hibernate handle it
        List<Users> chatMembers = new ArrayList<>(users);
        chat.setMembers(chatMembers);
        
        // Save the chat - Hibernate will handle the join table relationship
        // Let Spring handle the transaction commit naturally
        Chat savedChat = chatRepository.save(chat);
        logger.debug("Saved chat with ID: {}", savedChat.getId());
        
        logger.debug("Created new {} chat with ID: {} and {} members", 
            isGroup ? "group" : "direct", savedChat.getId(), 
            savedChat.getMembers() != null ? savedChat.getMembers().size() : 0);
        
        return savedChat;
    }
}
