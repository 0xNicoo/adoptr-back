package com.adoptr.adoptr.report.service;

import com.adoptr.adoptr.adoption.model.AdoptionPublication;
import com.adoptr.adoptr.adoption.model.AdoptionStatus;
import com.adoptr.adoptr.adoption.repository.AdoptionPublicationRepository;
import com.adoptr.adoptr.report.dto.request.ReportDTOin;
import com.adoptr.adoptr.report.model.Report;
import com.adoptr.adoptr.report.model.ReportReason;
import com.adoptr.adoptr.report.model.ReportStatus;
import com.adoptr.adoptr.report.model.ReportTarget;
import com.adoptr.adoptr.report.repository.ReportReasonRepository;
import com.adoptr.adoptr.report.repository.ReportRepository;
import com.adoptr.adoptr.report.service.impl.ReportServiceImpl;
import com.adoptr.adoptr.shared.config.ClockConfig;
import com.adoptr.adoptr.shared.exception.custom.BadRequestException;
import com.adoptr.adoptr.shared.exception.custom.ConflictException;
import com.adoptr.adoptr.shared.exception.custom.ForbiddenException;
import com.adoptr.adoptr.shared.exception.custom.NotFoundException;
import com.adoptr.adoptr.shared.exception.custom.UnauthorizedException;
import com.adoptr.adoptr.shared.exception.error.CommonError;
import com.adoptr.adoptr.shared.util.MembershipSupport;
import com.adoptr.adoptr.user.model.User;
import com.adoptr.adoptr.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReportServiceImplTest {

    private static final long USER_ID = 7L;
    private static final long AUTHOR_ID = 8L;
    private static final long PUBLICATION_ID = 1L;
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-07T15:00:00Z"), ClockConfig.ZONE);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 7, 12, 0);

    private MembershipSupport membershipSupport;
    private ReportRepository reportRepository;
    private ReportReasonRepository reasonRepository;
    private AdoptionPublicationRepository adoptionRepository;
    private ReportService service;

    private User reporter;
    private ReportReason fraud;
    private AdoptionPublication publication;

    @BeforeEach
    void setUp() {
        membershipSupport = mock(MembershipSupport.class);
        reportRepository = mock(ReportRepository.class);
        reasonRepository = mock(ReportReasonRepository.class);
        adoptionRepository = mock(AdoptionPublicationRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        service = new ReportServiceImpl(reasonRepository, reportRepository, adoptionRepository, userRepository,
                membershipSupport, CLOCK);

        reporter = user(USER_ID);
        fraud = new ReportReason();
        fraud.setCode("FRAUD");
        fraud.setTarget(ReportTarget.PUBLICATION);
        publication = new AdoptionPublication();
        publication.setId(PUBLICATION_ID);
        publication.setAuthor(user(AUTHOR_ID));
        publication.setStatus(AdoptionStatus.AVAILABLE);

        when(membershipSupport.getUserId()).thenReturn(USER_ID);
        when(userRepository.getReferenceById(USER_ID)).thenReturn(reporter);
        when(adoptionRepository.findByIdAndDeletedAtIsNull(PUBLICATION_ID)).thenReturn(Optional.of(publication));
        when(reasonRepository.findByCodeAndTarget("FRAUD", ReportTarget.PUBLICATION)).thenReturn(Optional.of(fraud));
    }

    private static User user(long id) {
        User user = new User();
        user.setId(id);
        return user;
    }

    private static ReportDTOin request(String reasonCode, String comment) {
        ReportDTOin request = new ReportDTOin();
        request.setPublicationId(PUBLICATION_ID);
        request.setReasonCode(reasonCode);
        request.setComment(comment);
        return request;
    }

    private Report saved() {
        ArgumentCaptor<Report> captor = ArgumentCaptor.forClass(Report.class);
        verify(reportRepository).saveAndFlush(captor.capture());
        return captor.getValue();
    }

    @Test
    void guardaElReportePendiente() {
        service.report(request("FRAUD", "  la vi en otro lado  "));

        Report report = saved();
        assertThat(report.getPublication()).isSameAs(publication);
        assertThat(report.getReporter()).isSameAs(reporter);
        assertThat(report.getReason()).isSameAs(fraud);
        assertThat(report.getStatus()).isEqualTo(ReportStatus.PENDING);
        assertThat(report.getCreatedAt()).isEqualTo(NOW);
        assertThat(report.getComment()).isEqualTo("la vi en otro lado");
        assertThat(report.getClosedAt()).isNull();
        assertThat(report.getClosedBy()).isNull();
    }

    @Test
    void comentarioEnBlancoSeGuardaNulo() {
        service.report(request("FRAUD", "   "));

        assertThat(saved().getComment()).isNull();
    }

    @Test
    void publicacionInexistenteODadaDeBaja() {
        when(adoptionRepository.findByIdAndDeletedAtIsNull(PUBLICATION_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.report(request("FRAUD", null)))
                .isInstanceOf(NotFoundException.class)
                .hasFieldOrPropertyWithValue("code", "PUBLICATION_NOT_FOUND");
    }

    @Test
    void publicacionPropia() {
        publication.setAuthor(user(USER_ID));

        assertThatThrownBy(() -> service.report(request("FRAUD", null)))
                .isInstanceOf(ForbiddenException.class)
                .hasFieldOrPropertyWithValue("code", "REPORT_OWN_PUBLICATION");
    }

    @Test
    void publicacionAdoptada() {
        publication.setStatus(AdoptionStatus.ADOPTED);

        assertThatThrownBy(() -> service.report(request("FRAUD", null)))
                .isInstanceOf(ConflictException.class)
                .hasFieldOrPropertyWithValue("code", "REPORT_NOT_REPORTABLE");
    }

    @Test
    void motivoInexistente() {
        assertThatThrownBy(() -> service.report(request("OTRO", null)))
                .isInstanceOf(BadRequestException.class)
                .hasFieldOrPropertyWithValue("code", "REPORT_REASON_NOT_FOUND");
    }

    @Test
    void yaReportada() {
        when(reportRepository.existsByReporterIdAndPublicationId(USER_ID, PUBLICATION_ID)).thenReturn(true);

        assertThatThrownBy(() -> service.report(request("FRAUD", null)))
                .isInstanceOf(ConflictException.class)
                .hasFieldOrPropertyWithValue("code", "REPORT_ALREADY_EXISTS");
        verify(reportRepository, never()).saveAndFlush(any());
    }

    @Test
    void reporteSimultaneo() {
        when(reportRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicado"));

        assertThatThrownBy(() -> service.report(request("FRAUD", null)))
                .isInstanceOf(ConflictException.class)
                .hasFieldOrPropertyWithValue("code", "REPORT_ALREADY_EXISTS");
    }

    @Test
    void sinSesion() {
        when(membershipSupport.getUserId()).thenThrow(new UnauthorizedException(CommonError.UNAUTHENTICATED));

        assertThatThrownBy(() -> service.report(request("FRAUD", null))).isInstanceOf(UnauthorizedException.class);
    }
}
