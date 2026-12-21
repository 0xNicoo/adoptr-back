package com.adoptr.adoptr.moderation.service.impl;

import com.adoptr.adoptr.adoption.dto.response.AdoptionSummaryDTO;
import com.adoptr.adoptr.adoption.dto.response.OwnerDTO;
import com.adoptr.adoptr.adoption.mapper.AdoptionMapper;
import com.adoptr.adoptr.adoption.model.AdoptionPublication;
import com.adoptr.adoptr.adoption.model.AdoptionStatus;
import com.adoptr.adoptr.adoption.repository.AdoptionPublicationRepository;
import com.adoptr.adoptr.adoption.service.impl.AdoptionSummaries;
import com.adoptr.adoptr.moderation.dto.request.RemovalDTOin;
import com.adoptr.adoptr.moderation.dto.response.ModeratedPublicationDTO;
import com.adoptr.adoptr.moderation.dto.response.ModeratedReportDTO;
import com.adoptr.adoptr.moderation.dto.response.ModeratorDTO;
import com.adoptr.adoptr.moderation.dto.response.RemovalDTO;
import com.adoptr.adoptr.moderation.dto.response.ReportedPublicationDTO;
import com.adoptr.adoptr.moderation.error.ModerationError;
import com.adoptr.adoptr.moderation.model.ModerationAction;
import com.adoptr.adoptr.moderation.model.ModerationActionType;
import com.adoptr.adoptr.moderation.model.PublicationModerationState;
import com.adoptr.adoptr.moderation.model.ReportedFilter;
import com.adoptr.adoptr.moderation.repository.ModerationActionRepository;
import com.adoptr.adoptr.moderation.service.ModerationService;
import com.adoptr.adoptr.moderation.service.ModeratorAccess;
import com.adoptr.adoptr.profile.repository.ProfilePhotoRepository;
import com.adoptr.adoptr.profile.repository.ProfileRepository;
import com.adoptr.adoptr.publication.error.PublicationError;
import com.adoptr.adoptr.publication.repository.PublicationPhotoRepository;
import com.adoptr.adoptr.report.error.ReportError;
import com.adoptr.adoptr.report.model.Report;
import com.adoptr.adoptr.report.model.ReportStatus;
import com.adoptr.adoptr.report.repository.PendingReportSummary;
import com.adoptr.adoptr.report.repository.ReportRepository;
import com.adoptr.adoptr.shared.dto.PageDTO;
import com.adoptr.adoptr.shared.exception.custom.ConflictException;
import com.adoptr.adoptr.shared.exception.custom.NotFoundException;
import com.adoptr.adoptr.shared.storage.ImageStorage;
import com.adoptr.adoptr.shared.util.Paging;
import com.adoptr.adoptr.user.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ModerationServiceImpl implements ModerationService {

    private final ModeratorAccess moderatorAccess;
    private final ReportRepository reportRepository;
    private final AdoptionPublicationRepository adoptionRepository;
    private final AdoptionSummaries summaries;
    private final PublicationPhotoRepository photoRepository;
    private final ProfileRepository profileRepository;
    private final ProfilePhotoRepository profilePhotoRepository;
    private final ImageStorage imageStorage;
    private final ModerationActionRepository actionRepository;
    private final Clock clock;

    public ModerationServiceImpl(ModeratorAccess moderatorAccess,
                                 ReportRepository reportRepository,
                                 AdoptionPublicationRepository adoptionRepository,
                                 AdoptionSummaries summaries,
                                 PublicationPhotoRepository photoRepository,
                                 ProfileRepository profileRepository,
                                 ProfilePhotoRepository profilePhotoRepository,
                                 ImageStorage imageStorage,
                                 ModerationActionRepository actionRepository,
                                 Clock clock) {
        this.moderatorAccess = moderatorAccess;
        this.reportRepository = reportRepository;
        this.adoptionRepository = adoptionRepository;
        this.summaries = summaries;
        this.photoRepository = photoRepository;
        this.profileRepository = profileRepository;
        this.profilePhotoRepository = profilePhotoRepository;
        this.imageStorage = imageStorage;
        this.actionRepository = actionRepository;
        this.clock = clock;
    }

    @Override
    public ModeratorDTO me() {
        User moderator = moderatorAccess.requireModerator();
        return new ModeratorDTO(moderator.getId(), moderator.getName(), moderator.getEmail());
    }

    @Override
    @Transactional(readOnly = true)
    public PageDTO<ReportedPublicationDTO> reportedPublications(ReportedFilter filter, int page, int pageSize) {
        moderatorAccess.requireModerator();
        return filter == ReportedFilter.REMOVED ? removed(page, pageSize) : pending(page, pageSize);
    }

    @Override
    @Transactional(readOnly = true)
    public ModeratedPublicationDTO publication(Long publicationId) {
        moderatorAccess.requireModerator();
        AdoptionPublication publication = findPublication(publicationId);
        List<String> photoUrls = photoRepository.findByPublicationIdOrderBySortOrderAsc(publicationId).stream()
                .map(photo -> imageStorage.publicUrl(photo.getS3Key()))
                .toList();
        AdoptionSummaryDTO card = AdoptionMapper.toSummary(publication, YearMonth.now(clock));
        card.setCoverPhotoUrl(photoUrls.isEmpty() ? null : photoUrls.getFirst());
        PublicationModerationState state = PublicationModerationState.of(publication);
        List<ModeratedReportDTO> reports = reportRepository.findByPublicationIdOrderByCreatedAtDesc(publicationId)
                .stream()
                .map(ModerationServiceImpl::toReport)
                .toList();
        return new ModeratedPublicationDTO(card, publication.getDescription(), photoUrls, owner(publication), state,
                state == PublicationModerationState.REMOVED_BY_MODERATION ? removal(publicationId) : null, reports);
    }

    @Override
    @Transactional
    public void remove(Long publicationId, RemovalDTOin request) {
        User moderator = moderatorAccess.requireModerator();
        AdoptionPublication publication = findPublication(publicationId);
        if (publication.getModerationRemovedAt() != null || publication.getDeletedAt() != null) {
            throw new ConflictException(ModerationError.NOT_ACTIVE);
        }
        if (publication.getStatus() == AdoptionStatus.ADOPTED) {
            throw new ConflictException(ModerationError.ADOPTED_NOT_REMOVABLE);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        publication.setDeletedAt(now);
        publication.setModerationRemovedAt(now);
        adoptionRepository.save(publication);
        reportRepository.resolvePending(publicationId, moderator, now);
        saveAction(publication, moderator, ModerationActionType.REMOVED, request.getReason().trim(), now);
    }

    @Override
    @Transactional
    public void restore(Long publicationId) {
        User moderator = moderatorAccess.requireModerator();
        AdoptionPublication publication = findPublication(publicationId);
        if (publication.getModerationRemovedAt() == null) {
            throw new ConflictException(ModerationError.NOT_REMOVED);
        }
        publication.setDeletedAt(null);
        publication.setModerationRemovedAt(null);
        adoptionRepository.save(publication);
        saveAction(publication, moderator, ModerationActionType.RESTORED, null, LocalDateTime.now(clock));
    }

    @Override
    @Transactional
    public void dismissReport(Long reportId) {
        User moderator = moderatorAccess.requireModerator();
        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new NotFoundException(ReportError.NOT_FOUND));
        if (report.getStatus() != ReportStatus.PENDING) {
            throw new ConflictException(ReportError.NOT_PENDING);
        }
        report.setStatus(ReportStatus.DISMISSED);
        report.setClosedAt(LocalDateTime.now(clock));
        report.setClosedBy(moderator);
        reportRepository.save(report);
    }

    private AdoptionPublication findPublication(Long publicationId) {
        return adoptionRepository.findById(publicationId)
                .orElseThrow(() -> new NotFoundException(PublicationError.NOT_FOUND));
    }

    private void saveAction(AdoptionPublication publication, User moderator, ModerationActionType type, String reason,
                            LocalDateTime createdAt) {
        ModerationAction action = new ModerationAction();
        action.setPublication(publication);
        action.setModerator(moderator);
        action.setType(type);
        action.setReason(reason);
        action.setCreatedAt(createdAt);
        actionRepository.save(action);
    }

    private OwnerDTO owner(AdoptionPublication publication) {
        return profileRepository.findByUserId(publication.getAuthor().getId())
                .map(profile -> AdoptionMapper.toOwner(profile, profilePhotoRepository.findByProfileId(profile.getId())
                        .map(photo -> imageStorage.publicUrl(photo.getS3Key()))
                        .orElse(null)))
                .orElse(null);
    }

    private RemovalDTO removal(Long publicationId) {
        return actionRepository.findFirstByPublicationIdOrderByCreatedAtDescIdDesc(publicationId)
                .map(action -> new RemovalDTO(action.getCreatedAt(), action.getModerator().getName(), action.getReason()))
                .orElse(null);
    }

    private static ModeratedReportDTO toReport(Report report) {
        return new ModeratedReportDTO(report.getId(), report.getReason().getCode(), report.getReason().getLabel(),
                report.getComment(), report.getStatus(), report.getCreatedAt(), report.getClosedAt());
    }

    private PageDTO<ReportedPublicationDTO> pending(int page, int pageSize) {
        Page<PendingReportSummary> summaryPage = reportRepository.findPendingSummaries(
                Paging.pageable(page, pageSize, Sort.unsorted()));
        List<Long> ids = summaryPage.getContent().stream().map(PendingReportSummary::publicationId).toList();
        Map<Long, AdoptionPublication> publications = adoptionRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(AdoptionPublication::getId, Function.identity()));
        Map<Long, String> covers = summaries.coverUrls(List.copyOf(publications.values()));
        YearMonth current = YearMonth.now(clock);
        return PageDTO.from(summaryPage, summary -> toItem(publications.get(summary.publicationId()), summary,
                covers, current));
    }

    private PageDTO<ReportedPublicationDTO> removed(int page, int pageSize) {
        Page<AdoptionPublication> publicationPage = adoptionRepository.findByModerationRemovedAtIsNotNull(
                Paging.pageable(page, pageSize, Sort.by(Sort.Order.desc("moderationRemovedAt"), Sort.Order.desc("id"))));
        List<AdoptionPublication> publications = publicationPage.getContent();
        Map<Long, PendingReportSummary> pending = publications.isEmpty() ? Map.of()
                : reportRepository.countPendingByPublicationIds(
                        publications.stream().map(AdoptionPublication::getId).toList()).stream()
                .collect(Collectors.toMap(PendingReportSummary::publicationId, Function.identity()));
        Map<Long, String> covers = summaries.coverUrls(publications);
        YearMonth current = YearMonth.now(clock);
        return PageDTO.from(publicationPage, publication -> toItem(publication, pending.get(publication.getId()),
                covers, current));
    }

    private static ReportedPublicationDTO toItem(AdoptionPublication publication, PendingReportSummary summary,
                                                 Map<Long, String> covers, YearMonth current) {
        AdoptionSummaryDTO card = AdoptionMapper.toSummary(publication, current);
        card.setCoverPhotoUrl(covers.get(publication.getId()));
        return new ReportedPublicationDTO(card, PublicationModerationState.of(publication),
                summary == null ? 0 : summary.pendingReports(),
                summary == null ? null : summary.lastReportedAt());
    }
}
