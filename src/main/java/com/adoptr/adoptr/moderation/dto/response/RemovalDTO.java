package com.adoptr.adoptr.moderation.dto.response;

import java.time.LocalDateTime;

public record RemovalDTO(LocalDateTime removedAt, String moderatorName, String reason) {
}
