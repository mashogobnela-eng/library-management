package com.example.library.controller;

import com.example.library.dto.RegisterRequest;
import com.example.library.entity.AppUser;
import com.example.library.exception.ConflictException;
import com.example.library.logging.LogSafe;
import com.example.library.repository.AppUserRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class AuthController {
    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final MessageSource messageSource;

    public AuthController(AppUserRepository users, PasswordEncoder encoder, MessageSource messageSource) {
        this.users = users;
        this.encoder = encoder;
        this.messageSource = messageSource;
    }

    @Operation(summary = "Register a new user")
    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> register(@Valid @RequestBody RegisterRequest request, Locale locale) {
        if (users.existsByUsername(request.username())) {
            throw new ConflictException("error.user.username.exists");
        }
        users.save(new AppUser(request.username(), encoder.encode(request.password())));
        log.info("User registered: user={}", LogSafe.clean(request.username()));
        return Map.of("username", request.username(),
                "message", messageSource.getMessage("success.user.registered", null, locale));
    }

    @Operation(summary = "Current user", security = @SecurityRequirement(name = "basicAuth"))
    @GetMapping("/profile")
    public Map<String, String> profile(Principal principal) {
        return Map.of("username", principal.getName());
    }
}
