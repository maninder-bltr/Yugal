package com.yugalAI.yugal.controller;

import com.yugalAI.yugal.dto.UserRegistrationDto;
import com.yugalAI.yugal.entity.User;
import com.yugalAI.yugal.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/users")
public class UserController {

    private final UserService userService;
    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public ResponseEntity<UUID> registerUser(@RequestBody UserRegistrationDto dto) {
        UUID userId = userService.registerUser(dto);
        return new ResponseEntity<>(userId, HttpStatus.CREATED);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> updateProfile(@PathVariable UUID id, @RequestBody UserRegistrationDto dto) {
        userService.updateUser(id, dto);
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @GetMapping("/{id}")
    public ResponseEntity<User> getUserProfile(@PathVariable UUID id) {
        User user = userService.getUserById(id);
        return new ResponseEntity<>(user, HttpStatus.OK);
    }
}
