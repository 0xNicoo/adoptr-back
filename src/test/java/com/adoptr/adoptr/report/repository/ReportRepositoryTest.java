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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
        Report report = new Report();
        report.setPublication(publication);
        report.setReporter(reporter);
        report.setReason(reason);
        report.setStatus(ReportStatus.PENDING);
        report.setCreatedAt(T0);
        return report;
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
}
