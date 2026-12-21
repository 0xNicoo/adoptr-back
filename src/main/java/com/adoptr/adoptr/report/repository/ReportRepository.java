package com.adoptr.adoptr.report.repository;

import com.adoptr.adoptr.report.model.Report;
import com.adoptr.adoptr.user.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface ReportRepository extends JpaRepository<Report, Long> {

    boolean existsByReporterIdAndPublicationId(Long reporterId, Long publicationId);

    @EntityGraph(attributePaths = "reason")
    List<Report> findByPublicationIdOrderByCreatedAtDesc(Long publicationId);

    @Query(value = """
            select new com.adoptr.adoptr.report.repository.PendingReportSummary(r.publication.id, count(r), max(r.createdAt))
            from Report r
            where r.status = com.adoptr.adoptr.report.model.ReportStatus.PENDING
            group by r.publication.id
            order by count(r) desc, max(r.createdAt) desc, r.publication.id desc
            """,
            countQuery = """
            select count(distinct r.publication.id) from Report r
            where r.status = com.adoptr.adoptr.report.model.ReportStatus.PENDING
            """)
    Page<PendingReportSummary> findPendingSummaries(Pageable pageable);

    @Query("""
            select new com.adoptr.adoptr.report.repository.PendingReportSummary(r.publication.id, count(r), max(r.createdAt))
            from Report r
            where r.status = com.adoptr.adoptr.report.model.ReportStatus.PENDING
              and r.publication.id in :publicationIds
            group by r.publication.id
            """)
    List<PendingReportSummary> countPendingByPublicationIds(@Param("publicationIds") Collection<Long> publicationIds);

    @Modifying
    @Query("""
            update Report r
            set r.status = com.adoptr.adoptr.report.model.ReportStatus.RESOLVED,
                r.closedAt = :closedAt,
                r.closedBy = :moderator
            where r.publication.id = :publicationId
              and r.status = com.adoptr.adoptr.report.model.ReportStatus.PENDING
            """)
    int resolvePending(@Param("publicationId") Long publicationId, @Param("moderator") User moderator,
                       @Param("closedAt") LocalDateTime closedAt);
}
