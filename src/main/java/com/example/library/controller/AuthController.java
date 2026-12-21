package com.example.library.controller;

import com.example.library.dto.RegisterRequest;
import com.example.library.entity.AppUser;
import com.example.library.exception.ConflictException;
import com.example.library.repository.AppUserRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final AppUserRepository users;
    private final PasswordEncoder encoder;

    public AuthController(AppUserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @Operation(summary = "Register a new user")
    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> register(@Valid @RequestBody RegisterRequest request) {
        if (users.existsByUsername(request.username())) {
            throw new ConflictException("Username is already taken");
        }
        users.save(new AppUser(request.username(), encoder.encode(request.password())));
        return Map.of("username", request.username());
    }

    @Operation(summary = "Current user", security = @SecurityRequirement(name = "basicAuth"))
    @GetMapping("/profile")
    public Map<String, String> profile(Principal principal) {
        return Map.of("username", principal.getName());
    }
}
