package com.adoptr.adoptr.report.repository;

import java.time.LocalDateTime;

public record PendingReportSummary(Long publicationId, long pendingReports, LocalDateTime lastReportedAt) {
}
