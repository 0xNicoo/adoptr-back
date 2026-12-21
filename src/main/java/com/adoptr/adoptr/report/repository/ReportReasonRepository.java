package com.adoptr.adoptr.report.repository;

import com.adoptr.adoptr.report.model.ReportReason;
import com.adoptr.adoptr.report.model.ReportTarget;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface ReportReasonRepository extends JpaRepository<ReportReason, Long> {

    Optional<ReportReason> findByCodeAndTarget(String code, ReportTarget target);

    List<ReportReason> findByTargetOrderBySortOrderAsc(ReportTarget target);

    @Query("select r.code from ReportReason r")
    Set<String> findAllCodes();
}
