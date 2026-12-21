package com.adoptr.adoptr.report.repository;

import com.adoptr.adoptr.report.model.Report;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportRepository extends JpaRepository<Report, Long> {

    boolean existsByReporterIdAndPublicationId(Long reporterId, Long publicationId);
}
