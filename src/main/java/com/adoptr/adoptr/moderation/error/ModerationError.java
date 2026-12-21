package com.adoptr.adoptr.moderation.error;

import com.adoptr.adoptr.shared.exception.error.ErrorCode;

public enum ModerationError implements ErrorCode {
    NOT_ACTIVE("MODERATION_NOT_ACTIVE", "MODERATION", "La publicación ya fue dada de baja"),
    ADOPTED_NOT_REMOVABLE("MODERATION_ADOPTED_NOT_REMOVABLE", "MODERATION", "Una publicación adoptada no se puede eliminar"),
    NOT_REMOVED("MODERATION_NOT_REMOVED", "MODERATION", "La publicación no fue eliminada por moderación");

    private final String code;
    private final String model;
    private final String message;

    ModerationError(String code, String model, String message) {
        this.code = code;
        this.model = model;
        this.message = message;
    }

    @Override
    public String getMessage() {
        return message;
    }

    @Override
    public String getCode() {
        return code;
    }

    @Override
    public String getModel() {
        return model;
    }
}
