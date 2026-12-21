package com.adoptr.adoptr.report.service.impl;

import com.adoptr.adoptr.adoption.model.AdoptionPublication;
import com.adoptr.adoptr.adoption.model.AdoptionStatus;
import com.adoptr.adoptr.adoption.repository.AdoptionPublicationRepository;
import com.adoptr.adoptr.publication.error.PublicationError;
import com.adoptr.adoptr.report.dto.request.ReportDTOin;
import com.adoptr.adoptr.report.dto.response.ReportReasonDTO;
import com.adoptr.adoptr.report.error.ReportError;
import com.adoptr.adoptr.report.model.Report;
import com.adoptr.adoptr.report.model.ReportReason;
import com.adoptr.adoptr.report.model.ReportStatus;
import com.adoptr.adoptr.report.model.ReportTarget;
import com.adoptr.adoptr.report.repository.ReportReasonRepository;
import com.adoptr.adoptr.report.repository.ReportRepository;
import com.adoptr.adoptr.report.service.ReportService;
import com.adoptr.adoptr.shared.exception.custom.BadRequestException;
import com.adoptr.adoptr.shared.exception.custom.ConflictException;
import com.adoptr.adoptr.shared.exception.custom.ForbiddenException;
import com.adoptr.adoptr.shared.exception.custom.NotFoundException;
import com.adoptr.adoptr.shared.util.MembershipSupport;
import com.adoptr.adoptr.user.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ReportServiceImpl implements ReportService {

    private final ReportReasonRepository reasonRepository;
    private final ReportRepository reportRepository;
    private final AdoptionPublicationRepository adoptionRepository;
    private final UserRepository userRepository;
    private final MembershipSupport membershipSupport;
    private final Clock clock;

    public ReportServiceImpl(ReportReasonRepository reasonRepository,
                             ReportRepository reportRepository,
                             AdoptionPublicationRepository adoptionRepository,
                             UserRepository userRepository,
                             MembershipSupport membershipSupport,
                             Clock clock) {
        this.reasonRepository = reasonRepository;
        this.reportRepository = reportRepository;
        this.adoptionRepository = adoptionRepository;
        this.userRepository = userRepository;
        this.membershipSupport = membershipSupport;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReportReasonDTO> reasons() {
        return reasonRepository.findByTargetOrderBySortOrderAsc(ReportTarget.PUBLICATION).stream()
                .map(reason -> new ReportReasonDTO(reason.getCode(), reason.getLabel(), reason.getDescription()))
                .toList();
    }

    @Override
    public void report(ReportDTOin request) {
        Long userId = membershipSupport.getUserId();
        AdoptionPublication publication = adoptionRepository.findByIdAndDeletedAtIsNull(request.getPublicationId())
                .orElseThrow(() -> new NotFoundException(PublicationError.NOT_FOUND));
        if (userId.equals(publication.getAuthor().getId())) {
            throw new ForbiddenException(ReportError.OWN_PUBLICATION);
        }
        if (publication.getStatus() != AdoptionStatus.AVAILABLE) {
            throw new ConflictException(ReportError.NOT_REPORTABLE);
        }
        ReportReason reason = reasonRepository.findByCodeAndTarget(request.getReasonCode(), ReportTarget.PUBLICATION)
                .orElseThrow(() -> new BadRequestException(ReportError.REASON_NOT_FOUND));
        if (reportRepository.existsByReporterIdAndPublicationId(userId, publication.getId())) {
            throw new ConflictException(ReportError.ALREADY_EXISTS);
        }
        Report report = new Report();
        report.setPublication(publication);
        report.setReporter(userRepository.getReferenceById(userId));
        report.setReason(reason);
        report.setComment(normalizeComment(request.getComment()));
        report.setStatus(ReportStatus.PENDING);
        report.setCreatedAt(LocalDateTime.now(clock));
        try {
            reportRepository.saveAndFlush(report);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException(ReportError.ALREADY_EXISTS);
        }
    }

    private static String normalizeComment(String comment) {
        if (comment == null || comment.isBlank()) {
            return null;
        }
        return comment.trim();
    }
}
