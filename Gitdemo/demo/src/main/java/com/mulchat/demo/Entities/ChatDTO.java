package com.mulchat.demo.Entities;

import java.util.List;
import java.util.ArrayList;
import java.util.stream.Collectors;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Comparator;

public class ChatDTO {
    private Long id;
    private String name;
    private Boolean isGroup;
    private List<UserDTO> members;
    private LocalDateTime lastMessageTime;
    private String displayName;

    public ChatDTO() {
        this.members = new ArrayList<>();
    }

    public ChatDTO(Chat chat, String currentUsername) {
        this.id = chat.getId();
        this.isGroup = chat.getIsGroup();
        this.members = chat.getMembers().stream()
            .map(user -> new UserDTO(user))
            .collect(Collectors.toList());
        
        // For direct chats, set the display name as the other user's name
        if (!chat.getIsGroup()) {
            Optional<Users> otherUser = chat.getMembers().stream()
                .filter(user -> !user.getUsername().equals(currentUsername))
                .findFirst();
            this.displayName = otherUser.map(Users::getUsername).orElse(chat.getName());
            this.name = chat.getName(); // Keep original name for reference
        } else {
            this.displayName = chat.getName();
            this.name = chat.getName();
        }
        
        // Safely handle messages that might not be loaded
        List<Message> messages = chat.getMessages();
        if (messages != null && !messages.isEmpty()) {
            Optional<Message> lastMessage = messages.stream()
                .max(Comparator.comparing(Message::getTimestamp));
            this.lastMessageTime = lastMessage.map(Message::getTimestamp).orElse(null);
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public Boolean getIsGroup() {
        return isGroup;
    }

    public void setIsGroup(Boolean isGroup) {
        this.isGroup = isGroup;
    }

    public List<UserDTO> getMembers() {
        return members;
    }

    public void setMembers(List<UserDTO> members) {
        this.members = members;
    }

    public LocalDateTime getLastMessageTime() {
        return lastMessageTime;
    }

    public void setLastMessageTime(LocalDateTime lastMessageTime) {
        this.lastMessageTime = lastMessageTime;
    }
} 