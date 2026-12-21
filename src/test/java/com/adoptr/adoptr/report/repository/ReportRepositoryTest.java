package com.adoptr.adoptr.report.repository;

import com.adoptr.adoptr.adoption.model.AdoptionPublication;
import com.adoptr.adoptr.adoption.model.AdoptionStatus;
import com.adoptr.adoptr.adoption.model.PetSex;
import com.adoptr.adoptr.adoption.model.PetSize;
import com.adoptr.adoptr.adoption.model.Species;
import com.adoptr.adoptr.adoption.repository.AdoptionPublicationRepository;
import com.adoptr.adoptr.location.model.Locality;
import com.adoptr.adoptr.location.model.Province;
import com.adoptr.adoptr.location.repository.LocalityRepository;
import com.adoptr.adoptr.location.repository.ProvinceRepository;
import com.adoptr.adoptr.publication.model.PublicationType;
import com.adoptr.adoptr.report.model.Report;
import com.adoptr.adoptr.report.model.ReportReason;
import com.adoptr.adoptr.report.model.ReportStatus;
import com.adoptr.adoptr.report.model.ReportTarget;
import com.adoptr.adoptr.user.model.User;
import com.adoptr.adoptr.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ReportRepositoryTest {

    private static final LocalDateTime T0 = LocalDateTime.of(2026, 11, 7, 12, 0);

    @Autowired
    private ReportRepository repository;

    @Autowired
    private ReportReasonRepository reasonRepository;

    @Autowired
    private AdoptionPublicationRepository adoptionRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProvinceRepository provinceRepository;

    @Autowired
    private LocalityRepository localityRepository;

    @Autowired
    private EntityManager entityManager;

    private Locality locality;
    private User owner;
    private User reporter;
    private User other;
    private ReportReason reason;

    @BeforeEach
    void setUp() {
        Province province = new Province();
        province.setId(993L);
        province.setName("Provincia de reportes");
        provinceRepository.save(province);
        locality = new Locality();
        locality.setId(993_000_001L);
        locality.setName("Localidad de reportes");
        locality.setDisplayName("Localidad de reportes");
        locality.setSearchName("localidad de reportes");
        locality.setProvince(province);
        localityRepository.save(locality);
        owner = user("owner");
        reporter = user("reporter");
        other = user("other");
        reason = new ReportReason();
        reason.setCode("REPORT_REPOSITORY_TEST");
        reason.setTarget(ReportTarget.PUBLICATION);
        reason.setLabel("Motivo de prueba");
        reason.setDescription("Descripción de prueba");
        reason.setSortOrder(99);
        reasonRepository.save(reason);
    }

    private User user(String externalId) {
        User user = new User();
        user.setProvider("google");
        user.setProviderUserId("report-test-" + externalId);
        user.setEmail(externalId + "@example.com");
        user.setName(externalId);
        return userRepository.save(user);
    }

    private AdoptionPublication publication(String petName) {
        AdoptionPublication p = new AdoptionPublication();
        p.setType(PublicationType.ADOPTION);
        p.setAuthor(owner);
        p.setLocality(locality);
        p.setDescription("Muy cariñosa.");
        p.setCreatedAt(T0);
        p.setUpdatedAt(T0);
        p.setPetName(petName);
        p.setSpecies(Species.DOG);
        p.setSex(PetSex.FEMALE);
        p.setSize(PetSize.MEDIUM);
        p.setEstimatedBirthDate(LocalDate.of(2024, 3, 1));
        p.setVaccinated(true);
        p.setDewormed(true);
        p.setNeutered(false);
        p.setStatus(AdoptionStatus.AVAILABLE);
        return adoptionRepository.save(p);
    }

    private Report report(User reporter, AdoptionPublication publication) {
        return report(reporter, publication, ReportStatus.PENDING, T0);
    }

    private Report report(User reporter, AdoptionPublication publication, ReportStatus status, LocalDateTime createdAt) {
        Report report = new Report();
        report.setPublication(publication);
        report.setReporter(reporter);
        report.setReason(reason);
        report.setStatus(status);
        report.setCreatedAt(createdAt);
        return report;
    }

    private List<PendingReportSummary> pendingOf(Set<Long> publicationIds) {
        return repository.findPendingSummaries(PageRequest.of(0, 50)).getContent().stream()
                .filter(summary -> publicationIds.contains(summary.publicationId()))
                .toList();
    }

    @Test
    void noPermiteDosReportesDeLaMismaPersona() {
        AdoptionPublication luna = publication("Luna");
        repository.saveAndFlush(report(reporter, luna));

        assertThatThrownBy(() -> repository.saveAndFlush(report(reporter, luna)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void existeSoloParaQuienReporto() {
        AdoptionPublication luna = publication("Luna");
        repository.saveAndFlush(report(reporter, luna));

        assertThat(repository.existsByReporterIdAndPublicationId(reporter.getId(), luna.getId())).isTrue();
        assertThat(repository.existsByReporterIdAndPublicationId(other.getId(), luna.getId())).isFalse();
    }

    @Test
    void resumenDePendientesOrdenadoPorCantidad() {
        AdoptionPublication a = publication("A");
        AdoptionPublication b = publication("B");
        repository.save(report(reporter, a, ReportStatus.PENDING, T0));
        repository.save(report(reporter, b, ReportStatus.PENDING, T0.plusHours(1)));
        repository.save(report(other, b, ReportStatus.PENDING, T0.plusHours(3)));
        repository.save(report(owner, b, ReportStatus.DISMISSED, T0.plusHours(5)));
        repository.flush();

        List<PendingReportSummary> summaries = pendingOf(Set.of(a.getId(), b.getId()));

        assertThat(summaries).extracting(PendingReportSummary::publicationId).containsExactly(b.getId(), a.getId());
        assertThat(summaries).extracting(PendingReportSummary::pendingReports).containsExactly(2L, 1L);
        assertThat(summaries.getFirst().lastReportedAt()).isEqualTo(T0.plusHours(3));
    }

    @Test
    void publicacionSinPendientesNoAparece() {
        AdoptionPublication c = publication("C");
        repository.saveAndFlush(report(reporter, c, ReportStatus.RESOLVED, T0));

        assertThat(pendingOf(Set.of(c.getId()))).isEmpty();
    }

    @Test
    void incluyeLasDadasDeBajaPorElDueno() {
        AdoptionPublication a = publication("A");
        a.setDeletedAt(T0.plusDays(1));
        adoptionRepository.save(a);
        repository.saveAndFlush(report(reporter, a));

        assertThat(pendingOf(Set.of(a.getId()))).hasSize(1);
    }

    @Test
    void cuentaPendientesDeLasPublicacionesPedidas() {
        AdoptionPublication a = publication("A");
        AdoptionPublication b = publication("B");
        repository.save(report(reporter, a));
        repository.save(report(other, a));
        repository.save(report(reporter, b, ReportStatus.RESOLVED, T0));
        repository.flush();

        assertThat(repository.countPendingByPublicationIds(List.of(a.getId(), b.getId())))
                .extracting(PendingReportSummary::publicationId, PendingReportSummary::pendingReports)
                .containsExactly(tuple(a.getId(), 2L));
    }

    @Test
    void resolvePendingSoloTocaLosPendientesDeEsaPublicacion() {
        AdoptionPublication a = publication("A");
        AdoptionPublication b = publication("B");
        Report pendingA = repository.save(report(reporter, a));
        Report dismissedA = repository.save(report(other, a, ReportStatus.DISMISSED, T0));
        Report pendingB = repository.save(report(reporter, b));
        repository.flush();
        LocalDateTime closedAt = T0.plusDays(1);

        int resolved = repository.resolvePending(a.getId(), owner, closedAt);
        entityManager.clear();

        assertThat(resolved).isEqualTo(1);
        Report reloadedA = repository.findById(pendingA.getId()).orElseThrow();
        assertThat(reloadedA.getStatus()).isEqualTo(ReportStatus.RESOLVED);
        assertThat(reloadedA.getClosedAt()).isEqualTo(closedAt);
        assertThat(reloadedA.getClosedBy().getId()).isEqualTo(owner.getId());
        assertThat(repository.findById(dismissedA.getId()).orElseThrow().getStatus()).isEqualTo(ReportStatus.DISMISSED);
        assertThat(repository.findById(pendingB.getId()).orElseThrow().getStatus()).isEqualTo(ReportStatus.PENDING);
    }
}
