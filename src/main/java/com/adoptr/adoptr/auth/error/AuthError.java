package com.adoptr.adoptr.auth.error;

import com.adoptr.adoptr.shared.exception.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AuthError implements ErrorCode {
    GOOGLE_TOKEN_INVALID("AUTH_GOOGLE_TOKEN_INVALID", "No pudimos verificar tu inicio de sesión con Google"),
    GOOGLE_UNAVAILABLE("AUTH_GOOGLE_UNAVAILABLE", "Google no está disponible en este momento. Probá de nuevo");

    private final String code;
    private final String message;

    @Override
    public String getModel() {
        return "AUTH";
    }
}
