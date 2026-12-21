package com.adoptr.adoptr.moderation.service;

import com.adoptr.adoptr.adoption.model.AdoptionPublication;
import com.adoptr.adoptr.adoption.model.AdoptionStatus;
import com.adoptr.adoptr.adoption.model.PetSex;
import com.adoptr.adoptr.adoption.model.Species;
import com.adoptr.adoptr.adoption.repository.AdoptionPublicationRepository;
import com.adoptr.adoptr.adoption.service.impl.AdoptionSummaries;
import com.adoptr.adoptr.moderation.dto.response.ReportedPublicationDTO;
import com.adoptr.adoptr.moderation.model.PublicationModerationState;
import com.adoptr.adoptr.moderation.model.ReportedFilter;
import com.adoptr.adoptr.moderation.service.impl.ModerationServiceImpl;
import com.adoptr.adoptr.publication.model.PublicationType;
import com.adoptr.adoptr.report.repository.PendingReportSummary;
import com.adoptr.adoptr.report.repository.ReportRepository;
import com.adoptr.adoptr.shared.config.ClockConfig;
import com.adoptr.adoptr.shared.dto.PageDTO;
import com.adoptr.adoptr.shared.exception.custom.ForbiddenException;
import com.adoptr.adoptr.shared.exception.error.CommonError;
import com.adoptr.adoptr.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ModerationServiceImplTest {

    private static final long MODERATOR_ID = 9L;
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-07T15:00:00Z"), ClockConfig.ZONE);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 7, 12, 0);
    private static final LocalDateTime T0 = LocalDateTime.of(2026, 10, 1, 9, 30);

    private ModeratorAccess moderatorAccess;
    private ReportRepository reportRepository;
    private AdoptionPublicationRepository adoptionRepository;
    private AdoptionSummaries summaries;
    private ModerationService service;

    private User moderator;

    @BeforeEach
    void setUp() {
        moderatorAccess = mock(ModeratorAccess.class);
        reportRepository = mock(ReportRepository.class);
        adoptionRepository = mock(AdoptionPublicationRepository.class);
        summaries = mock(AdoptionSummaries.class);
        service = new ModerationServiceImpl(moderatorAccess, reportRepository, adoptionRepository, summaries, CLOCK);

        moderator = new User();
        moderator.setId(MODERATOR_ID);
        moderator.setName("Mod");
        when(moderatorAccess.requireModerator()).thenReturn(moderator);
        when(summaries.coverUrls(anyList())).thenReturn(Map.of());
    }

    private static AdoptionPublication publication(long id, String petName) {
        User author = new User();
        author.setId(8L);
        AdoptionPublication p = new AdoptionPublication();
        p.setId(id);
        p.setType(PublicationType.ADOPTION);
        p.setAuthor(author);
        p.setDescription("Muy cariñosa.");
        p.setCreatedAt(T0);
        p.setUpdatedAt(T0);
        p.setPetName(petName);
        p.setSpecies(Species.DOG);
        p.setSex(PetSex.FEMALE);
        p.setEstimatedBirthDate(LocalDate.of(2024, 3, 1));
        p.setStatus(AdoptionStatus.AVAILABLE);
        return p;
    }

    @Test
    void pendientesConEstadoYTarjeta() {
        AdoptionPublication luna = publication(1L, "Luna");
        AdoptionPublication toby = publication(2L, "Toby");
        toby.setDeletedAt(NOW);
        Pageable pageable = PageRequest.of(0, 20);
        when(reportRepository.findPendingSummaries(any())).thenReturn(new PageImpl<>(List.of(
                new PendingReportSummary(2L, 3, T0.plusDays(2)),
                new PendingReportSummary(1L, 1, T0.plusDays(1))), pageable, 2));
        when(adoptionRepository.findAllById(any())).thenReturn(List.of(luna, toby));
        when(summaries.coverUrls(anyList())).thenReturn(Map.of(1L, "https://cdn/luna.jpg"));

        PageDTO<ReportedPublicationDTO> page = service.reportedPublications(ReportedFilter.PENDING, 0, 20);

        assertThat(page.items()).extracting(item -> item.publication().getId()).containsExactly(2L, 1L);
        assertThat(page.items()).extracting(ReportedPublicationDTO::state)
                .containsExactly(PublicationModerationState.DELETED_BY_OWNER, PublicationModerationState.ACTIVE);
        assertThat(page.items()).extracting(ReportedPublicationDTO::pendingReports).containsExactly(3L, 1L);
        assertThat(page.items().get(0).lastReportedAt()).isEqualTo(T0.plusDays(2));
        assertThat(page.items().get(1).publication().getCoverPhotoUrl()).isEqualTo("https://cdn/luna.jpg");
        assertThat(page.totalItems()).isEqualTo(2);
    }

    @Test
    void eliminadasPorModeracion() {
        AdoptionPublication luna = publication(1L, "Luna");
        luna.setDeletedAt(NOW);
        luna.setModerationRemovedAt(NOW);
        Pageable pageable = PageRequest.of(0, 20);
        when(adoptionRepository.findByModerationRemovedAtIsNotNull(any()))
                .thenReturn(new PageImpl<>(List.of(luna), pageable, 1));
        when(reportRepository.countPendingByPublicationIds(any())).thenReturn(List.of());

        PageDTO<ReportedPublicationDTO> page = service.reportedPublications(ReportedFilter.REMOVED, 0, 20);

        assertThat(page.items()).hasSize(1);
        ReportedPublicationDTO item = page.items().getFirst();
        assertThat(item.state()).isEqualTo(PublicationModerationState.REMOVED_BY_MODERATION);
        assertThat(item.pendingReports()).isZero();
        assertThat(item.lastReportedAt()).isNull();
    }

    @Test
    void listadoExigeModerador() {
        when(moderatorAccess.requireModerator()).thenThrow(new ForbiddenException(CommonError.ACCESS_DENIED));

        assertThatThrownBy(() -> service.reportedPublications(ReportedFilter.PENDING, 0, 20))
                .isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(reportRepository, adoptionRepository);
    }
}
