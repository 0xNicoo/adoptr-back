package com.adoptr.adoptr.moderation.dto.response;

import com.adoptr.adoptr.report.model.ReportStatus;

import java.time.LocalDateTime;

public record ModeratedReportDTO(Long id,
                                 String reasonCode,
                                 String reasonLabel,
                                 String comment,
                                 ReportStatus status,
                                 LocalDateTime createdAt,
                                 LocalDateTime closedAt) {
}
