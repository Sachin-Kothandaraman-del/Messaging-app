package com.mulchat.demo.Controllers;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import com.mulchat.demo.Entities.Users;
import com.mulchat.demo.Services.UserService;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/users")
public class UserController {
    private static final Logger logger = LoggerFactory.getLogger(UserController.class);
    
    @Autowired
    private UserService userService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @GetMapping
    public ResponseEntity<List<Users>> getAllUsers() {
        try {
            List<Users> users = userService.getAllUsers();
            return ResponseEntity.ok(users);
        } catch (Exception e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @GetMapping("/bots")
    public ResponseEntity<?> getBotUsers() {
        try {
            List<Users> bots = userService.findByIsBot(true);
            return ResponseEntity.ok(bots);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Error fetching bots: " + e.getMessage());
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Users loginRequest) {
        try {
            logger.info("Login attempt for username: {}", loginRequest.getUsername());
            
            if (loginRequest.getUsername() == null || loginRequest.getUsername().trim().isEmpty()) {
                logger.warn("Login failed: Username is empty");
                return ResponseEntity.badRequest().body("Username is required");
            }
            if (loginRequest.getPassword() == null || loginRequest.getPassword().trim().isEmpty()) {
                logger.warn("Login failed: Password is empty");
                return ResponseEntity.badRequest().body("Password is required");
            }

            Users user = userService.findByUsernameAndPassword(
                loginRequest.getUsername().trim(), 
                loginRequest.getPassword().trim()
            );
            
            if (user != null) {
                logger.info("Login successful for user: {}", user.getUsername());
                // Don't send password back to client
                user.setPassword(null);
                return ResponseEntity.ok(user);
            }
            logger.warn("Login failed: Invalid credentials for username: {}", loginRequest.getUsername());
            return ResponseEntity.badRequest().body("Invalid username or password");
        } catch (Exception e) {
            logger.error("Login error for username {}: {}", loginRequest.getUsername(), e.getMessage(), e);
            return ResponseEntity.badRequest().body("Login failed: " + e.getMessage());
        }
    }

    @PostMapping
    public ResponseEntity<?> saveUser(@Valid @RequestBody Users user, BindingResult bindingResult) {
        try {
            logger.info("Received signup request for username: {}", user.getUsername());
            logger.debug("Request data validation status - hasErrors: {}", bindingResult.hasErrors());
            
            // Check for validation errors
            if (bindingResult.hasErrors()) {
                String errorMessage = bindingResult.getAllErrors().get(0).getDefaultMessage();
                logger.warn("Validation error during signup: {}", errorMessage);
                return ResponseEntity.badRequest().body(errorMessage);
            }

            // Log validation checks
            logger.debug("Validating user data:");
            logger.debug("Username present: {}", user.getUsername() != null && !user.getUsername().trim().isEmpty());
            logger.debug("Password present: {}", user.getPassword() != null && !user.getPassword().trim().isEmpty());
            logger.debug("Email present: {}", user.getEmail() != null && !user.getEmail().trim().isEmpty());

            // Check if username already exists
            if (userService.findByUsername(user.getUsername()) != null) {
                logger.warn("Username already exists: {}", user.getUsername());
                return ResponseEntity.badRequest().body("Username already exists");
            }

            // Handle phone number conversion
            if (user.getPhonenumber() == null && user.getPhonenumberStr() != null) {
                String cleanedNumber = user.getPhonenumberStr().replaceAll("[^0-9]", "");
                if (cleanedNumber.isEmpty()) {
                    logger.warn("Invalid phone number format provided");
                    return ResponseEntity.badRequest().body("Invalid phone number format - must contain numbers");
                }
                try {
                    user.setPhonenumber(Long.parseLong(cleanedNumber));
                } catch (NumberFormatException e) {
                    logger.warn("Phone number conversion failed: {}", e.getMessage());
                    return ResponseEntity.badRequest().body("Phone number is too long or invalid");
                }
            }

            // Set default values
            if (user.getIsBot() == null) {
                user.setIsBot(false);
            }
            if (user.getPersonality() == null) {
                user.setPersonality("");
            }

            Users savedUser = userService.createUser(user);
            logger.info("Successfully created user with username: {}", savedUser.getUsername());
            return ResponseEntity.ok(savedUser);
        } catch (Exception e) {
            logger.error("Error creating user: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body("Error creating user: " + e.getMessage());
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getUserById(@PathVariable Long id) {
        try {
            Optional<Users> user = userService.getUserById(id);
            return user.map(ResponseEntity::ok)
                    .orElse(ResponseEntity.notFound().build());
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Error fetching user: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteUser(@PathVariable Long id) {
        try {
            userService.deleteUser(id);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Error deleting user: " + e.getMessage());
        }
    }

    @GetMapping("/check-session")
    public ResponseEntity<?> checkSession(@RequestParam String username) {
        try {
            logger.debug("Checking session for username: {}", username);
            Users user = userService.findByUsername(username);
            if (user != null) {
                user.setPassword(null); // Don't send password back
                logger.debug("Session valid for user: {}", username);
                return ResponseEntity.ok(user);
            }
            logger.debug("No valid session found for username: {}", username);
            return ResponseEntity.status(401).body("No valid session found");
        } catch (Exception e) {
            logger.error("Error checking session: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body("Error checking session");
        }
    }

    @PutMapping("/update")
    public ResponseEntity<?> updateUser(@RequestBody Users updatedUser) {
        try {
            // Get current user from request body username (since we're not using Spring Security auth)
            String username = updatedUser.getUsername();
            if (username == null || username.trim().isEmpty()) {
                return ResponseEntity.badRequest().body("Username is required");
            }
            
            Users currentUser = userService.findByUsername(username);
            
            if (currentUser == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("User not found");
            }
            
            // Update allowed fields
            if (updatedUser.getEmail() != null && !updatedUser.getEmail().trim().isEmpty()) {
                currentUser.setEmail(updatedUser.getEmail());
            }
            if (updatedUser.getPassword() != null && !updatedUser.getPassword().trim().isEmpty()) {
                currentUser.setPassword(passwordEncoder.encode(updatedUser.getPassword()));
            }
            if (updatedUser.getPersonality() != null) {
                currentUser.setPersonality(updatedUser.getPersonality());
            }
            if (updatedUser.getPhonenumber() != null) {
                currentUser.setPhonenumber(updatedUser.getPhonenumber());
            }
            
            Users updated = userService.updateUser(currentUser);
            updated.setPassword(null); // Don't send password back
            return ResponseEntity.ok(updated);
        } catch (Exception e) {
            logger.error("Error updating user: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body("Error updating user: " + e.getMessage());
        }
    }
    
    @PutMapping("/update-personality")
    public ResponseEntity<?> updatePersonality(@RequestBody Map<String, String> request) {
        try {
            String username = request.get("username");
            String personality = request.get("personality");
            
            if (username == null || username.trim().isEmpty()) {
                return ResponseEntity.badRequest().body("Username is required");
            }
            
            Users user = userService.findByUsername(username);
            if (user == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("User not found");
            }
            
            if (personality != null) {
                user.setPersonality(personality);
            }
            
            Users updated = userService.updateUser(user);
            updated.setPassword(null);
            return ResponseEntity.ok(updated);
        } catch (Exception e) {
            logger.error("Error updating personality: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body("Error updating personality: " + e.getMessage());
        }
    }

    @DeleteMapping("/delete")
    public ResponseEntity<?> deleteAccount() {
        try {
            String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();
            Users currentUser = userService.findByUsername(currentUsername);
            
            if (currentUser == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("User not found");
            }
            
            userService.deleteUser(currentUser.getId());
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Error deleting account: " + e.getMessage());
        }
    }
}