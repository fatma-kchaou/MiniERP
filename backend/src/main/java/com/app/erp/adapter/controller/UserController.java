package com.app.erp.adapter.controller;

import com.app.erp.adapter.repository.UserRepository;
import com.app.erp.domain.Role;
import com.app.erp.domain.User;
import com.app.erp.infrastructure.storage.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class UserController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final FileStorageService fileStorageService;

    @GetMapping
    public ResponseEntity<List<User>> getAllUsers() {
        return ResponseEntity.ok(userRepository.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<User> getUserById(@PathVariable Long id) {
        return userRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<User> createUser(@RequestBody UserRequest request) {
        User user = new User();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(Role.valueOf(request.getRole().toUpperCase()));
        return ResponseEntity.ok(userRepository.save(user));
    }

    @PutMapping("/{id}")
    public ResponseEntity<User> updateUser(@PathVariable Long id, @RequestBody UserRequest request) {
        return userRepository.findById(id)
                .map(user -> {
                    user.setUsername(request.getUsername());
                    if (request.getPassword() != null && !request.getPassword().isEmpty()) {
                        user.setPassword(passwordEncoder.encode(request.getPassword()));
                    }
                    user.setRole(Role.valueOf(request.getRole().toUpperCase()));
                    return ResponseEntity.ok(userRepository.save(user));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/photo")
    public ResponseEntity<Map<String, String>> uploadUserPhoto(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file) {
        
        return userRepository.findById(id)
                .map(user -> {
                    // Delete old photo if exists
                    if (user.getPhotoUrl() != null) {
                        fileStorageService.deleteFile(user.getPhotoUrl());
                    }
                    
                    // Store new photo
                    String filename = fileStorageService.storeFile(file, "user");
                    user.setPhotoUrl(filename);
                    userRepository.save(user);
                    
                    Map<String, String> response = new HashMap<>();
                    response.put("filename", filename);
                    response.put("url", "/api/files/" + filename);
                    
                    return ResponseEntity.ok(response);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN') or hasRole('ADMIN')")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
        System.out.println("DELETE request received for user ID: " + id);
        if (userRepository.existsById(id)) {
            User user = userRepository.findById(id).get();
            // Delete user photo if exists
            if (user.getPhotoUrl() != null) {
                fileStorageService.deleteFile(user.getPhotoUrl());
            }
            userRepository.deleteById(id);
            System.out.println("User deleted successfully");
            return ResponseEntity.noContent().build();
        }
        System.out.println("User not found");
        return ResponseEntity.notFound().build();
    }

    // Inner class for request body
    @lombok.Data
    public static class UserRequest {

        private String username;
        private String password;
        private String role;
    }
}
