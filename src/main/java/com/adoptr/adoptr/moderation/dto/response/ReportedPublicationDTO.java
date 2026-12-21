package com.adoptr.adoptr.moderation.dto.response;

import com.adoptr.adoptr.adoption.dto.response.AdoptionSummaryDTO;
import com.adoptr.adoptr.moderation.model.PublicationModerationState;

import java.time.LocalDateTime;

public record ReportedPublicationDTO(AdoptionSummaryDTO publication,
                                     PublicationModerationState state,
                                     long pendingReports,
                                     LocalDateTime lastReportedAt) {
}
