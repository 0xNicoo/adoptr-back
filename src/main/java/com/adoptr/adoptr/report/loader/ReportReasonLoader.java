package com.adoptr.adoptr.report.loader;

import com.adoptr.adoptr.report.model.ReportReason;
import com.adoptr.adoptr.report.repository.ReportReasonRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Slf4j
@Component
public class ReportReasonLoader implements ApplicationRunner {

    static final String RESOURCE = "data/report/reasons.json";

    private final ReportReasonRepository repository;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public ReportReasonLoader(ReportReasonRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        load();
    }

    int load() {
        List<ReportReasonSnapshot> snapshots = readSnapshots();
        Set<String> existing = repository.findAllCodes();
        List<ReportReason> missing = new ArrayList<>();
        for (int i = 0; i < snapshots.size(); i++) {
            ReportReasonSnapshot snapshot = snapshots.get(i);
            if (existing.contains(snapshot.code())) {
                continue;
            }
            ReportReason reason = new ReportReason();
            reason.setCode(snapshot.code());
            reason.setTarget(snapshot.target());
            reason.setLabel(snapshot.label());
            reason.setDescription(snapshot.description());
            reason.setSortOrder(i);
            missing.add(reason);
        }
        repository.saveAll(missing);
        if (!missing.isEmpty()) {
            log.info("Motivos de reporte agregados: {}", missing.size());
        }
        return missing.size();
    }

    List<ReportReasonSnapshot> readSnapshots() {
        try (InputStream input = new ClassPathResource(RESOURCE).getInputStream()) {
            return jsonMapper.readValue(input, new TypeReference<>() {
            });
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer " + RESOURCE, e);
        }
    }
}
