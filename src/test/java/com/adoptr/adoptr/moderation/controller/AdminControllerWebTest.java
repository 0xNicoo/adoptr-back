package com.adoptr.adoptr.moderation.controller;

import com.adoptr.adoptr.adoption.model.AdoptionPublication;
import com.adoptr.adoptr.adoption.model.AdoptionStatus;
import com.adoptr.adoptr.adoption.model.PetSex;
import com.adoptr.adoptr.adoption.model.Species;
import com.adoptr.adoptr.adoption.repository.AdoptionPublicationRepository;
import com.adoptr.adoptr.adoption.service.impl.AdoptionSummaries;
import com.adoptr.adoptr.moderation.repository.ModerationActionRepository;
import com.adoptr.adoptr.moderation.service.ModeratorAccess;
import com.adoptr.adoptr.profile.repository.ProfilePhotoRepository;
import com.adoptr.adoptr.profile.repository.ProfileRepository;
import com.adoptr.adoptr.moderation.service.impl.ModerationServiceImpl;
import com.adoptr.adoptr.publication.model.PublicationType;
import com.adoptr.adoptr.publication.repository.PublicationPhotoRepository;
import com.adoptr.adoptr.report.model.Report;
import com.adoptr.adoptr.report.model.ReportReason;
import com.adoptr.adoptr.report.model.ReportStatus;
import com.adoptr.adoptr.report.repository.PendingReportSummary;
import com.adoptr.adoptr.report.repository.ReportRepository;
import com.adoptr.adoptr.shared.config.ClockConfig;
import com.adoptr.adoptr.shared.security.JwtAuthFilter;
import com.adoptr.adoptr.shared.security.JwtUtil;
import com.adoptr.adoptr.shared.security.SecurityConfig;
import com.adoptr.adoptr.shared.storage.ImageStorage;
import com.adoptr.adoptr.shared.util.MembershipSupport;
import com.adoptr.adoptr.user.model.User;
import com.adoptr.adoptr.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AdminController.class)
@Import({SecurityConfig.class, JwtAuthFilter.class, JwtUtil.class, MembershipSupport.class, ModeratorAccess.class,
        ModerationServiceImpl.class, AdoptionSummaries.class, AdminControllerWebTest.FixedClock.class})
@TestPropertySource(properties = {
        "security.jwt.secret=test-secret-test-secret-test-secret-123456",
        "security.jwt.expiration=3600000",
        "app.moderation.moderator-emails=mod@adoptr.test"
})
class AdminControllerWebTest {

    private static final long MODERATOR_ID = 9L;
    private static final long USER_ID = 8L;
    private static final LocalDateTime T0 = LocalDateTime.of(2026, 10, 1, 9, 30);

    @TestConfiguration
    static class FixedClock {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-11-07T15:00:00Z"), ClockConfig.ZONE);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private ReportRepository reportRepository;

    @MockitoBean
    private AdoptionPublicationRepository adoptionRepository;

    @MockitoBean
    private PublicationPhotoRepository photoRepository;

    @MockitoBean
    private ImageStorage imageStorage;

    @MockitoBean
    private ProfileRepository profileRepository;

    @MockitoBean
    private ProfilePhotoRepository profilePhotoRepository;

    @MockitoBean
    private ModerationActionRepository actionRepository;

    private AdoptionPublication luna;

    @BeforeEach
    void setUp() {
        when(userRepository.findById(MODERATOR_ID)).thenReturn(Optional.of(user(MODERATOR_ID, "Mod", "mod@adoptr.test")));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user(USER_ID, "Ana", "ana@adoptr.test")));
        luna = new AdoptionPublication();
        luna.setId(1L);
        luna.setType(PublicationType.ADOPTION);
        luna.setAuthor(user(7L, "Autora", "autora@adoptr.test"));
        luna.setDescription("Muy cariñosa.");
        luna.setCreatedAt(T0);
        luna.setUpdatedAt(T0);
        luna.setPetName("Luna");
        luna.setSpecies(Species.DOG);
        luna.setSex(PetSex.FEMALE);
        luna.setEstimatedBirthDate(LocalDate.of(2024, 3, 1));
        luna.setStatus(AdoptionStatus.AVAILABLE);
        when(imageStorage.publicUrl(any())).thenAnswer(invocation -> "https://cdn/" + invocation.getArgument(0));
    }

    private static User user(long id, String name, String email) {
        User user = new User();
        user.setId(id);
        user.setName(name);
        user.setEmail(email);
        return user;
    }

    private String bearer(long userId) {
        return "Bearer " + jwtUtil.generateToken(userId);
    }

    @Test
    void meDevuelveAlModerador() throws Exception {
        mockMvc.perform(get("/admin/me").header("Authorization", bearer(MODERATOR_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(MODERATOR_ID))
                .andExpect(jsonPath("$.name").value("Mod"))
                .andExpect(jsonPath("$.email").value("mod@adoptr.test"));
    }

    @Test
    void meRechazaAQuienNoEsModerador() throws Exception {
        mockMvc.perform(get("/admin/me").header("Authorization", bearer(USER_ID)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void meSinTokenDa401() throws Exception {
        mockMvc.perform(get("/admin/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void listadoPendientesPorDefecto() throws Exception {
        when(reportRepository.findPendingSummaries(any())).thenReturn(new PageImpl<>(
                List.of(new PendingReportSummary(1L, 2, T0)), PageRequest.of(0, 20), 1));
        when(adoptionRepository.findAllById(any())).thenReturn(List.of(luna));

        mockMvc.perform(get("/admin/reported-publications").header("Authorization", bearer(MODERATOR_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].publication.id").value(1))
                .andExpect(jsonPath("$.items[0].publication.petName").value("Luna"))
                .andExpect(jsonPath("$.items[0].state").value("ACTIVE"))
                .andExpect(jsonPath("$.items[0].pendingReports").value(2))
                .andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void filtroInvalidoDa400() throws Exception {
        mockMvc.perform(get("/admin/reported-publications?filter=OTRO").header("Authorization", bearer(MODERATOR_ID)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void listadoRechazaANoModerador() throws Exception {
        mockMvc.perform(get("/admin/reported-publications").header("Authorization", bearer(USER_ID)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void detalleDelModerador() throws Exception {
        ReportReason fraud = new ReportReason();
        fraud.setCode("FRAUD");
        fraud.setLabel("Fraude");
        Report report = new Report();
        report.setId(5L);
        report.setReason(fraud);
        report.setReporter(user(USER_ID, "Ana", "ana@adoptr.test"));
        report.setStatus(ReportStatus.PENDING);
        report.setCreatedAt(T0);
        when(adoptionRepository.findById(1L)).thenReturn(Optional.of(luna));
        when(reportRepository.findByPublicationIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(report));

        mockMvc.perform(get("/admin/publications/1").header("Authorization", bearer(MODERATOR_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publication.id").value(1))
                .andExpect(jsonPath("$.state").value("ACTIVE"))
                .andExpect(jsonPath("$.reports[0].id").value(5))
                .andExpect(jsonPath("$.reports[0].reasonCode").value("FRAUD"))
                .andExpect(jsonPath("$.reports[0].reporter").doesNotExist())
                .andExpect(jsonPath("$.reports[0].reporterId").doesNotExist());
    }

    @Test
    void detalleRechazaANoModerador() throws Exception {
        mockMvc.perform(get("/admin/publications/1").header("Authorization", bearer(USER_ID)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void eliminarDa204() throws Exception {
        when(adoptionRepository.findById(1L)).thenReturn(Optional.of(luna));

        mockMvc.perform(post("/admin/publications/1/removal").header("Authorization", bearer(MODERATOR_ID))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\": \"Estafa\"}"))
                .andExpect(status().isNoContent());
    }

    @Test
    void eliminarSinMotivoDa400() throws Exception {
        mockMvc.perform(post("/admin/publications/1/removal").header("Authorization", bearer(MODERATOR_ID))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\": \"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void motivoDe501Da400() throws Exception {
        mockMvc.perform(post("/admin/publications/1/removal").header("Authorization", bearer(MODERATOR_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\": \"" + "a".repeat(501) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void restaurarDa204() throws Exception {
        luna.setDeletedAt(T0);
        luna.setModerationRemovedAt(T0);
        when(adoptionRepository.findById(1L)).thenReturn(Optional.of(luna));

        mockMvc.perform(delete("/admin/publications/1/removal").header("Authorization", bearer(MODERATOR_ID)))
                .andExpect(status().isNoContent());
    }

    @Test
    void eliminarRechazaANoModerador() throws Exception {
        mockMvc.perform(post("/admin/publications/1/removal").header("Authorization", bearer(USER_ID))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\": \"Estafa\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void descartarDa204() throws Exception {
        Report report = new Report();
        report.setId(5L);
        report.setStatus(ReportStatus.PENDING);
        when(reportRepository.findById(5L)).thenReturn(Optional.of(report));

        mockMvc.perform(post("/admin/reports/5/dismissal").header("Authorization", bearer(MODERATOR_ID)))
                .andExpect(status().isNoContent());
    }

    @Test
    void descartarRechazaANoModerador() throws Exception {
        mockMvc.perform(post("/admin/reports/5/dismissal").header("Authorization", bearer(USER_ID)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }
}
