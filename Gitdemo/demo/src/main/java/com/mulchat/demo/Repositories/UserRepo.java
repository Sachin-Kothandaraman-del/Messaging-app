package com.mulchat.demo.Repositories;

import java.beans.JavaBean;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.mulchat.demo.Entities.Users;
@JavaBean
@Repository
public interface UserRepo extends JpaRepository<Users, Long> {
    Users findByUsername(String username);
    List<Users> findByIsBot(Boolean isBot);
}
