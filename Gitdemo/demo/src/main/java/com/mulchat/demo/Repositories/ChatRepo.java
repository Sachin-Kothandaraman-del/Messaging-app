package com.mulchat.demo.Repositories;

import java.beans.JavaBean;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mulchat.demo.Entities.Chat;

@JavaBean
public interface ChatRepo extends JpaRepository<Chat, Long> {
    @Query("SELECT DISTINCT c FROM Chat c " +
           "LEFT JOIN FETCH c.members m " +
           "WHERE EXISTS (SELECT 1 FROM c.members m2 WHERE m2.id = :userId) " +
           "ORDER BY c.isGroup ASC") // Show direct chats first
    List<Chat> findChatsByUserIdWithMembers(@Param("userId") Long userId);

    @Query("SELECT DISTINCT c FROM Chat c " +
           "LEFT JOIN FETCH c.members m " +
           "WHERE c.id = :chatId")
    Chat findByIdWithMembers(@Param("chatId") Long chatId);

    @Query("SELECT DISTINCT c FROM Chat c " +
           "LEFT JOIN FETCH c.members m " +
           "WHERE c.isGroup = false " +
           "AND SIZE(c.members) = 2 " +
           "AND EXISTS (SELECT 1 FROM c.members m1 WHERE m1.id = :user1Id) " +
           "AND EXISTS (SELECT 1 FROM c.members m2 WHERE m2.id = :user2Id)")
    List<Chat> findDirectChatBetweenUsers(@Param("user1Id") Long user1Id, @Param("user2Id") Long user2Id);
}