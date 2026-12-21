package com.adoptr.adoptr.report.loader;

import com.adoptr.adoptr.report.model.ReportReason;
import com.adoptr.adoptr.report.model.ReportTarget;
import com.adoptr.adoptr.report.repository.ReportReasonRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ReportReasonLoaderTest {

    @Autowired
    private ReportReasonRepository repository;

    private ReportReasonLoader loader;

    @BeforeEach
    void setUp() {
        repository.deleteAllInBatch();
        loader = new ReportReasonLoader(repository);
    }

    private static ReportReason reason(String code, String label, int sortOrder) {
        ReportReason reason = new ReportReason();
        reason.setCode(code);
        reason.setTarget(ReportTarget.PUBLICATION);
        reason.setLabel(label);
        reason.setDescription("Descripción");
        reason.setSortOrder(sortOrder);
        return reason;
    }

    @Test
    void cargaLosSeisMotivosEnOrden() {
        assertThat(loader.load()).isEqualTo(6);

        assertThat(repository.findByTargetOrderBySortOrderAsc(ReportTarget.PUBLICATION))
                .extracting(ReportReason::getCode)
                .containsExactly("MISLEADING", "NOT_AVAILABLE", "SPAM", "INAPPROPRIATE", "FRAUD", "ANIMAL_ABUSE");
    }

    @Test
    void soloAgregaLosQueFaltan() {
        repository.saveAndFlush(reason("FRAUD", "Otro texto", 4));

        assertThat(loader.load()).isEqualTo(5);

        assertThat(repository.findByCodeAndTarget("FRAUD", ReportTarget.PUBLICATION))
                .get()
                .extracting(ReportReason::getLabel)
                .isEqualTo("Otro texto");
    }

    @Test
    void codigoRepetidoFalla() {
        repository.saveAndFlush(reason("SPAM", "Spam", 0));

        assertThatThrownBy(() -> repository.saveAndFlush(reason("SPAM", "Spam otra vez", 1)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
