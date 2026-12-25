package com.example.library.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "{validation.user.username.required}")
        @Size(min = 3, max = 50, message = "{validation.user.username.size}")
        String username,

        @NotBlank(message = "{validation.user.password.required}")
        @Size(min = 8, max = 64, message = "{validation.user.password.size}")
        String password) {

    /** The generated toString() of a record would print the password, and could end up in a log file. */
    @Override
    public String toString() {
        return "RegisterRequest[username=" + username + ", password=***]";
    }
}
