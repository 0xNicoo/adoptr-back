package com.adoptr.adoptr.moderation.service;

import com.adoptr.adoptr.adoption.model.AdoptionPublication;
import com.adoptr.adoptr.adoption.model.AdoptionStatus;
import com.adoptr.adoptr.adoption.model.PetSex;
import com.adoptr.adoptr.adoption.model.Species;
import com.adoptr.adoptr.adoption.repository.AdoptionPublicationRepository;
import com.adoptr.adoptr.adoption.service.impl.AdoptionSummaries;
import com.adoptr.adoptr.moderation.dto.request.RemovalDTOin;
import com.adoptr.adoptr.moderation.dto.response.ModeratedPublicationDTO;
import com.adoptr.adoptr.moderation.dto.response.ReportedPublicationDTO;
import com.adoptr.adoptr.moderation.model.ModerationAction;
import com.adoptr.adoptr.moderation.model.ModerationActionType;
import com.adoptr.adoptr.moderation.model.PublicationModerationState;
import com.adoptr.adoptr.moderation.model.ReportedFilter;
import com.adoptr.adoptr.moderation.repository.ModerationActionRepository;
import com.adoptr.adoptr.moderation.service.impl.ModerationServiceImpl;
import com.adoptr.adoptr.profile.model.PersonProfile;
import com.adoptr.adoptr.profile.repository.ProfilePhotoRepository;
import com.adoptr.adoptr.profile.repository.ProfileRepository;
import com.adoptr.adoptr.publication.model.PublicationPhoto;
import com.adoptr.adoptr.publication.model.PublicationType;
import com.adoptr.adoptr.publication.repository.PublicationPhotoRepository;
import com.adoptr.adoptr.report.model.Report;
import com.adoptr.adoptr.report.model.ReportReason;
import com.adoptr.adoptr.report.model.ReportStatus;
import com.adoptr.adoptr.report.repository.PendingReportSummary;
import com.adoptr.adoptr.report.repository.ReportRepository;
import com.adoptr.adoptr.shared.config.ClockConfig;
import com.adoptr.adoptr.shared.dto.PageDTO;
import com.adoptr.adoptr.shared.exception.custom.ConflictException;
import com.adoptr.adoptr.shared.exception.custom.ForbiddenException;
import com.adoptr.adoptr.shared.exception.custom.NotFoundException;
import com.adoptr.adoptr.shared.exception.error.CommonError;
import com.adoptr.adoptr.shared.storage.ImageStorage;
import com.adoptr.adoptr.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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
    private PublicationPhotoRepository photoRepository;
    private ProfileRepository profileRepository;
    private ProfilePhotoRepository profilePhotoRepository;
    private ImageStorage imageStorage;
    private ModerationActionRepository actionRepository;
    private ModerationService service;

    private User moderator;

    @BeforeEach
    void setUp() {
        moderatorAccess = mock(ModeratorAccess.class);
        reportRepository = mock(ReportRepository.class);
        adoptionRepository = mock(AdoptionPublicationRepository.class);
        summaries = mock(AdoptionSummaries.class);
        photoRepository = mock(PublicationPhotoRepository.class);
        profileRepository = mock(ProfileRepository.class);
        profilePhotoRepository = mock(ProfilePhotoRepository.class);
        imageStorage = mock(ImageStorage.class);
        actionRepository = mock(ModerationActionRepository.class);
        service = new ModerationServiceImpl(moderatorAccess, reportRepository, adoptionRepository, summaries,
                photoRepository, profileRepository, profilePhotoRepository, imageStorage, actionRepository, CLOCK);

        moderator = new User();
        moderator.setId(MODERATOR_ID);
        moderator.setName("Mod");
        when(moderatorAccess.requireModerator()).thenReturn(moderator);
        when(summaries.coverUrls(anyList())).thenReturn(Map.of());
        when(imageStorage.publicUrl(any())).thenAnswer(invocation -> "https://cdn/" + invocation.getArgument(0));
        when(profileRepository.findByUserId(any())).thenReturn(Optional.empty());
        when(profilePhotoRepository.findByProfileId(any())).thenReturn(Optional.empty());
        when(photoRepository.findByPublicationIdOrderBySortOrderAsc(any())).thenReturn(List.of());
    }

    private static Report report(long id, String reasonCode, LocalDateTime createdAt) {
        ReportReason reason = new ReportReason();
        reason.setCode(reasonCode);
        reason.setLabel("Etiqueta " + reasonCode);
        Report report = new Report();
        report.setId(id);
        report.setReason(reason);
        report.setStatus(ReportStatus.PENDING);
        report.setComment("comentario " + id);
        report.setCreatedAt(createdAt);
        return report;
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

    @Test
    void detalleConReportesSinQuienReporta() {
        AdoptionPublication luna = publication(1L, "Luna");
        PublicationPhoto photo = new PublicationPhoto();
        photo.setS3Key("adoptions/1/a.jpg");
        PersonProfile profile = new PersonProfile();
        profile.setId(30L);
        profile.setFirstName("Ana");
        profile.setLastName("Pérez");
        when(adoptionRepository.findById(1L)).thenReturn(Optional.of(luna));
        when(photoRepository.findByPublicationIdOrderBySortOrderAsc(1L)).thenReturn(List.of(photo));
        when(profileRepository.findByUserId(8L)).thenReturn(Optional.of(profile));
        when(reportRepository.findByPublicationIdOrderByCreatedAtDesc(1L))
                .thenReturn(List.of(report(12L, "FRAUD", T0.plusDays(2)), report(11L, "SPAM", T0.plusDays(1))));

        ModeratedPublicationDTO detail = service.publication(1L);

        assertThat(detail.publication().getId()).isEqualTo(1L);
        assertThat(detail.description()).isEqualTo("Muy cariñosa.");
        assertThat(detail.photoUrls()).containsExactly("https://cdn/adoptions/1/a.jpg");
        assertThat(detail.owner().displayName()).isEqualTo("Ana Pérez");
        assertThat(detail.state()).isEqualTo(PublicationModerationState.ACTIVE);
        assertThat(detail.removal()).isNull();
        assertThat(detail.reports()).extracting(r -> r.id()).containsExactly(12L, 11L);
        assertThat(detail.reports().getFirst().reasonCode()).isEqualTo("FRAUD");
        assertThat(detail.reports().getFirst().reasonLabel()).isEqualTo("Etiqueta FRAUD");
        assertThat(detail.reports().getFirst().comment()).isEqualTo("comentario 12");
    }

    @Test
    void detalleDeUnaDadaDeBajaPorElDueno() {
        AdoptionPublication luna = publication(1L, "Luna");
        luna.setDeletedAt(NOW);
        when(adoptionRepository.findById(1L)).thenReturn(Optional.of(luna));

        ModeratedPublicationDTO detail = service.publication(1L);

        assertThat(detail.state()).isEqualTo(PublicationModerationState.DELETED_BY_OWNER);
        assertThat(detail.removal()).isNull();
    }

    @Test
    void detalleDeUnaEliminadaPorModeracion() {
        AdoptionPublication luna = publication(1L, "Luna");
        luna.setDeletedAt(NOW);
        luna.setModerationRemovedAt(NOW);
        ModerationAction action = new ModerationAction();
        action.setType(ModerationActionType.REMOVED);
        action.setModerator(moderator);
        action.setReason("Estafa");
        action.setCreatedAt(NOW);
        when(adoptionRepository.findById(1L)).thenReturn(Optional.of(luna));
        when(actionRepository.findFirstByPublicationIdOrderByCreatedAtDescIdDesc(1L)).thenReturn(Optional.of(action));

        ModeratedPublicationDTO detail = service.publication(1L);

        assertThat(detail.state()).isEqualTo(PublicationModerationState.REMOVED_BY_MODERATION);
        assertThat(detail.removal().removedAt()).isEqualTo(NOW);
        assertThat(detail.removal().moderatorName()).isEqualTo("Mod");
        assertThat(detail.removal().reason()).isEqualTo("Estafa");
    }

    @Test
    void detalleDeUnaPublicacionInexistente() {
        when(adoptionRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.publication(1L))
                .isInstanceOf(NotFoundException.class)
                .hasFieldOrPropertyWithValue("code", "PUBLICATION_NOT_FOUND");
    }

    @Test
    void detalleExigeModerador() {
        when(moderatorAccess.requireModerator()).thenThrow(new ForbiddenException(CommonError.ACCESS_DENIED));

        assertThatThrownBy(() -> service.publication(1L)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(adoptionRepository, reportRepository);
    }

    private static RemovalDTOin removal(String reason) {
        RemovalDTOin request = new RemovalDTOin();
        request.setReason(reason);
        return request;
    }

    private ModerationAction savedAction() {
        ArgumentCaptor<ModerationAction> captor = ArgumentCaptor.forClass(ModerationAction.class);
        verify(actionRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void eliminarMarcaBajaYResuelveReportes() {
        AdoptionPublication luna = publication(1L, "Luna");
        when(adoptionRepository.findById(1L)).thenReturn(Optional.of(luna));

        service.remove(1L, removal("  Estafa  "));

        assertThat(luna.getDeletedAt()).isEqualTo(NOW);
        assertThat(luna.getModerationRemovedAt()).isEqualTo(NOW);
        assertThat(luna.getUpdatedAt()).isEqualTo(T0);
        verify(reportRepository).resolvePending(1L, moderator, NOW);
        ModerationAction action = savedAction();
        assertThat(action.getType()).isEqualTo(ModerationActionType.REMOVED);
        assertThat(action.getReason()).isEqualTo("Estafa");
        assertThat(action.getCreatedAt()).isEqualTo(NOW);
        assertThat(action.getModerator()).isSameAs(moderator);
        assertThat(action.getPublication()).isSameAs(luna);
    }

    @Test
    void eliminarAdoptada() {
        AdoptionPublication luna = publication(1L, "Luna");
        luna.setStatus(AdoptionStatus.ADOPTED);
        when(adoptionRepository.findById(1L)).thenReturn(Optional.of(luna));

        assertThatThrownBy(() -> service.remove(1L, removal("Estafa")))
                .isInstanceOf(ConflictException.class)
                .hasFieldOrPropertyWithValue("code", "MODERATION_ADOPTED_NOT_REMOVABLE");
        assertThat(luna.getDeletedAt()).isNull();
        verify(reportRepository, never()).resolvePending(any(), any(), any());
    }

    @Test
    void eliminarDadaDeBajaPorElDueno() {
        AdoptionPublication luna = publication(1L, "Luna");
        luna.setDeletedAt(T0);
        when(adoptionRepository.findById(1L)).thenReturn(Optional.of(luna));

        assertThatThrownBy(() -> service.remove(1L, removal("Estafa")))
                .isInstanceOf(ConflictException.class)
                .hasFieldOrPropertyWithValue("code", "MODERATION_NOT_ACTIVE");
        assertThat(luna.getModerationRemovedAt()).isNull();
    }

    @Test
    void eliminarYaEliminada() {
        AdoptionPublication luna = publication(1L, "Luna");
        luna.setDeletedAt(T0);
        luna.setModerationRemovedAt(T0);
        when(adoptionRepository.findById(1L)).thenReturn(Optional.of(luna));

        assertThatThrownBy(() -> service.remove(1L, removal("Estafa")))
                .isInstanceOf(ConflictException.class)
                .hasFieldOrPropertyWithValue("code", "MODERATION_NOT_ACTIVE");
    }

    @Test
    void eliminarInexistente() {
        when(adoptionRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.remove(1L, removal("Estafa")))
                .isInstanceOf(NotFoundException.class)
                .hasFieldOrPropertyWithValue("code", "PUBLICATION_NOT_FOUND");
    }

    @Test
    void restaurarLimpiaLasMarcas() {
        AdoptionPublication luna = publication(1L, "Luna");
        luna.setDeletedAt(T0);
        luna.setModerationRemovedAt(T0);
        when(adoptionRepository.findById(1L)).thenReturn(Optional.of(luna));

        service.restore(1L);

        assertThat(luna.getDeletedAt()).isNull();
        assertThat(luna.getModerationRemovedAt()).isNull();
        assertThat(luna.getUpdatedAt()).isEqualTo(T0);
        ModerationAction action = savedAction();
        assertThat(action.getType()).isEqualTo(ModerationActionType.RESTORED);
        assertThat(action.getReason()).isNull();
        assertThat(action.getCreatedAt()).isEqualTo(NOW);
        verify(reportRepository, never()).resolvePending(any(), any(), any());
    }

    @Test
    void restaurarBajaDelDueno() {
        AdoptionPublication luna = publication(1L, "Luna");
        luna.setDeletedAt(T0);
        when(adoptionRepository.findById(1L)).thenReturn(Optional.of(luna));

        assertThatThrownBy(() -> service.restore(1L))
                .isInstanceOf(ConflictException.class)
                .hasFieldOrPropertyWithValue("code", "MODERATION_NOT_REMOVED");
        assertThat(luna.getDeletedAt()).isEqualTo(T0);
        verify(actionRepository, never()).save(any());
    }

    @Test
    void restaurarActiva() {
        when(adoptionRepository.findById(1L)).thenReturn(Optional.of(publication(1L, "Luna")));

        assertThatThrownBy(() -> service.restore(1L))
                .isInstanceOf(ConflictException.class)
                .hasFieldOrPropertyWithValue("code", "MODERATION_NOT_REMOVED");
    }

    @Test
    void eliminarYRestaurarExigenModerador() {
        when(moderatorAccess.requireModerator()).thenThrow(new ForbiddenException(CommonError.ACCESS_DENIED));

        assertThatThrownBy(() -> service.remove(1L, removal("Estafa"))).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.restore(1L)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(adoptionRepository, reportRepository, actionRepository);
    }

    private Report pendingReport(AdoptionPublication publication) {
        Report report = report(5L, "FRAUD", T0);
        report.setPublication(publication);
        when(reportRepository.findById(5L)).thenReturn(Optional.of(report));
        return report;
    }

    @Test
    void descartarCierraElReporte() {
        Report report = pendingReport(publication(1L, "Luna"));

        service.dismissReport(5L);

        assertThat(report.getStatus()).isEqualTo(ReportStatus.DISMISSED);
        assertThat(report.getClosedAt()).isEqualTo(NOW);
        assertThat(report.getClosedBy()).isSameAs(moderator);
    }

    @Test
    void descartarEnUnaDadaDeBajaPorElDueno() {
        AdoptionPublication luna = publication(1L, "Luna");
        luna.setDeletedAt(T0);
        Report report = pendingReport(luna);

        service.dismissReport(5L);

        assertThat(report.getStatus()).isEqualTo(ReportStatus.DISMISSED);
    }

    @Test
    void descartarEnUnaAdoptada() {
        AdoptionPublication luna = publication(1L, "Luna");
        luna.setStatus(AdoptionStatus.ADOPTED);
        Report report = pendingReport(luna);

        service.dismissReport(5L);

        assertThat(report.getStatus()).isEqualTo(ReportStatus.DISMISSED);
    }

    @Test
    void descartarCerrado() {
        Report report = pendingReport(publication(1L, "Luna"));
        report.setStatus(ReportStatus.RESOLVED);

        assertThatThrownBy(() -> service.dismissReport(5L))
                .isInstanceOf(ConflictException.class)
                .hasFieldOrPropertyWithValue("code", "REPORT_NOT_PENDING");
        assertThat(report.getClosedBy()).isNull();
    }

    @Test
    void descartarInexistente() {
        when(reportRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.dismissReport(5L))
                .isInstanceOf(NotFoundException.class)
                .hasFieldOrPropertyWithValue("code", "REPORT_NOT_FOUND");
    }

    @Test
    void descartarExigeModerador() {
        when(moderatorAccess.requireModerator()).thenThrow(new ForbiddenException(CommonError.ACCESS_DENIED));

        assertThatThrownBy(() -> service.dismissReport(5L)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(reportRepository);
    }
}
