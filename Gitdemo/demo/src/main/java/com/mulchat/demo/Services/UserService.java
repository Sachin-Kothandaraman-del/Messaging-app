package com.mulchat.demo.Services;

import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mulchat.demo.Entities.Users;
import com.mulchat.demo.Repositories.UserRepo;

@Service
@Transactional
public class UserService {
    private static final Logger logger = LoggerFactory.getLogger(UserService.class);

    @Autowired
    private UserRepo userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Cacheable("users")
    @Transactional(readOnly = true)
    public List<Users> getAllUsers() {
        return userRepository.findAll();
    }

    @Cacheable(value = "users", key = "#id")
    @Transactional(readOnly = true)
    public Optional<Users> getUserById(Long id) {
        return userRepository.findById(id);
    }

    @Cacheable(value = "users", key = "#id")
    @Transactional(readOnly = true)
    public Optional<Users> findById(Long id) {
        return userRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public Users findByUsernameAndPassword(String username, String password) {
        try {
            Users user = findByUsername(username);
            if (user == null) {
                logger.debug("User not found with username: {}", username);
                return null;
            }

            if (passwordEncoder.matches(password, user.getPassword())) {
                logger.debug("Password matched for user: {}", username);
                return user;
            } else {
                logger.debug("Password did not match for user: {}", username);
                return null;
            }
        } catch (Exception e) {
            logger.error("Error during password verification: {}", e.getMessage(), e);
            return null;
        }
    }

    @Cacheable(value = "users", key = "#username")
    @Transactional(readOnly = true)
    public Users findByUsername(String username) {
        try {
            Users user = userRepository.findByUsername(username);
            if (user == null) {
                logger.debug("No user found with username: {}", username);
            }
            return user;
        } catch (Exception e) {
            logger.error("Error finding user by username: {}", e.getMessage(), e);
            return null;
        }
    }

    @Transactional(readOnly = true)
    public List<Users> findByIsBot(Boolean isBot) {
        return userRepository.findByIsBot(isBot);
    }

    @CacheEvict(value = "users", allEntries = true)
    @Transactional
    public Users createUser(Users user) {
        try {
            // Validate user data
            if (user.getUsername() == null || user.getUsername().trim().isEmpty()) {
                throw new IllegalArgumentException("Username is required");
            }
            if (user.getPassword() == null || user.getPassword().trim().isEmpty()) {
                throw new IllegalArgumentException("Password is required");
            }

            // Handle phone number conversion from phonenumberStr to phonenumber
            if (user.getPhonenumber() == null && user.getPhonenumberStr() != null && !user.getPhonenumberStr().trim().isEmpty()) {
                try {
                    String cleanedNumber = user.getPhonenumberStr().replaceAll("[^0-9]", "");
                    if (!cleanedNumber.isEmpty()) {
                        user.setPhonenumber(Long.parseLong(cleanedNumber));
                    }
                } catch (NumberFormatException e) {
                    logger.warn("Phone number conversion failed for user {}: {}", user.getUsername(), e.getMessage());
                    // Set to null if conversion fails
                    user.setPhonenumber(null);
                }
            }

            // Set default values
            if (user.getIsBot() == null) {
                user.setIsBot(false);
            }
            if (user.getPersonality() == null) {
                user.setPersonality("");
            }

            // Check if username already exists (optional check - database constraint will catch it anyway)
            try {
                if (findByUsername(user.getUsername()) != null) {
                    throw new IllegalArgumentException("Username already exists");
                }
            } catch (Exception e) {
                // If check fails, proceed - database constraint will handle it
                logger.debug("Could not check username existence, proceeding with save: {}", e.getMessage());
            }

            // Encode password
            String encodedPassword = passwordEncoder.encode(user.getPassword().trim());
            user.setPassword(encodedPassword);

            logger.debug("Creating new user with username: {}", user.getUsername());
            return userRepository.save(user);
        } catch (DataIntegrityViolationException e) {
            logger.error("Database constraint violation creating user: {}", e.getMessage(), e);
            // Extract meaningful error message
            String errorMessage = "User creation failed";
            String message = e.getMessage();
            if (message != null) {
                String lowerMessage = message.toLowerCase();
                if (lowerMessage.contains("username") || lowerMessage.contains("ukr43af9ap4edm43mmtq01oddj6")) {
                    errorMessage = "Username already exists";
                } else if (lowerMessage.contains("email") || lowerMessage.contains("uk6dotkott2kjsp8vw4d0m25fb7")) {
                    errorMessage = "Email already exists";
                } else if (lowerMessage.contains("phonenumber") || lowerMessage.contains("uk70jmct5ej765l57mlcrdhxn1c")) {
                    errorMessage = "Phone number already exists";
                }
            }
            throw new IllegalArgumentException(errorMessage, e);
        } catch (IllegalArgumentException e) {
            // Re-throw validation errors as-is
            throw e;
        } catch (Exception e) {
            logger.error("Error creating user: {}", e.getMessage(), e);
            throw new RuntimeException("Error creating user: " + e.getMessage(), e);
        }
    }

    @CacheEvict(value = "users", allEntries = true)
    @Transactional
    public void deleteUser(Long id) {
        userRepository.deleteById(id);
    }

    public Users updateUser(Users user) {
        return userRepository.save(user);
    }
}