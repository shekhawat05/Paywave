package com.paywave.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(min = 3, max = 50)
        @Pattern(regexp = "^[a-zA-Z0-9._]+$", message = "only letters, digits, dot and underscore")
        String username,

        @NotBlank @Email
        String email,

        @NotBlank @Size(min = 8, max = 64, message = "must be 8 to 64 characters")
        String password,

        @NotBlank @Size(max = 100)
        String fullName) {
}
