package com.adoptr.adoptr.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GoogleLoginRequest(
        @NotBlank(message = "es obligatorio")
        @Size(max = 8192, message = "no puede superar los 8192 caracteres")
        String idToken) {
}
