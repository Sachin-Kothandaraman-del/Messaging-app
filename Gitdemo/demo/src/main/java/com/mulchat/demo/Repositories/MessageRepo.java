package com.mulchat.demo.Repositories;

import java.beans.JavaBean;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mulchat.demo.Entities.Message;
@JavaBean
public interface MessageRepo extends JpaRepository<Message, Long> {

    public List<Message> findAllByChatId(Long chatId);

    public List<Message> findAllByChat_Id(Long chatId);

    public List<Message> findAllByChatIdAndTimestampAfter(Long chatId, LocalDateTime afterTimestamp);

    @Query("SELECT m FROM Message m JOIN FETCH m.chat c JOIN FETCH m.sender WHERE m.chat.name = :chatName ORDER BY m.timestamp")
    List<Message> findByChatName(@Param("chatName") String chatName);

    @Query("SELECT m FROM Message m JOIN FETCH m.chat c JOIN FETCH m.sender WHERE m.chat.name = :chatName AND m.sender.isBot = true AND m.timestamp > :timestamp ORDER BY m.timestamp")
    List<Message> findByChatNameAndSenderIsBotTrueAndTimestampAfter(
        @Param("chatName") String chatName,
        @Param("timestamp") LocalDateTime timestamp
    );

}