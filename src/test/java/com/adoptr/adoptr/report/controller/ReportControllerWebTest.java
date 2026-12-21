package com.adoptr.adoptr.report.controller;

import com.adoptr.adoptr.adoption.model.AdoptionPublication;
import com.adoptr.adoptr.adoption.model.AdoptionStatus;
import com.adoptr.adoptr.adoption.repository.AdoptionPublicationRepository;
import com.adoptr.adoptr.report.model.ReportReason;
import com.adoptr.adoptr.report.model.ReportTarget;
import com.adoptr.adoptr.report.repository.ReportReasonRepository;
import com.adoptr.adoptr.report.repository.ReportRepository;
import com.adoptr.adoptr.report.service.impl.ReportServiceImpl;
import com.adoptr.adoptr.shared.config.ClockConfig;
import com.adoptr.adoptr.shared.security.JwtAuthFilter;
import com.adoptr.adoptr.shared.security.JwtUtil;
import com.adoptr.adoptr.shared.security.SecurityConfig;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ReportController.class)
@Import({SecurityConfig.class, JwtAuthFilter.class, JwtUtil.class, MembershipSupport.class, ReportServiceImpl.class,
        ReportControllerWebTest.FixedClock.class})
@TestPropertySource(properties = {
        "security.jwt.secret=test-secret-test-secret-test-secret-123456",
        "security.jwt.expiration=3600000"
})
class ReportControllerWebTest {

    private static final long USER_ID = 7L;
    private static final long AUTHOR_ID = 8L;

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
    private ReportReasonRepository reasonRepository;

    @MockitoBean
    private ReportRepository reportRepository;

    @MockitoBean
    private AdoptionPublicationRepository adoptionRepository;

    @MockitoBean
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        ReportReason misleading = new ReportReason();
        misleading.setId(1L);
        misleading.setCode("MISLEADING");
        misleading.setTarget(ReportTarget.PUBLICATION);
        misleading.setLabel("Contenido engañoso o falso");
        misleading.setDescription("La publicación contiene información errónea o deliberadamente falsa.");
        misleading.setSortOrder(0);
        when(reasonRepository.findByTargetOrderBySortOrderAsc(ReportTarget.PUBLICATION)).thenReturn(List.of(misleading));
        when(reasonRepository.findByCodeAndTarget("FRAUD", ReportTarget.PUBLICATION)).thenReturn(Optional.of(misleading));
        AdoptionPublication luna = new AdoptionPublication();
        luna.setId(1L);
        luna.setAuthor(user(AUTHOR_ID));
        luna.setStatus(AdoptionStatus.AVAILABLE);
        when(adoptionRepository.findByIdAndDeletedAtIsNull(1L)).thenReturn(Optional.of(luna));
        when(userRepository.getReferenceById(USER_ID)).thenReturn(user(USER_ID));
    }

    private static User user(long id) {
        User user = new User();
        user.setId(id);
        return user;
    }

    private ResultActions report(long userId, String body) throws Exception {
        return mockMvc.perform(post("/reports").header("Authorization", bearer(userId))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String bearer(long userId) {
        return "Bearer " + jwtUtil.generateToken(userId);
    }

    @Test
    void motivosConSesion() throws Exception {
        mockMvc.perform(get("/reports/reasons").header("Authorization", bearer(USER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("MISLEADING"))
                .andExpect(jsonPath("$[0].label").value("Contenido engañoso o falso"))
                .andExpect(jsonPath("$[0].description").exists())
                .andExpect(jsonPath("$[0].id").doesNotExist());
    }

    @Test
    void motivosSinSesionDa401() throws Exception {
        mockMvc.perform(get("/reports/reasons"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void reportarDa204() throws Exception {
        report(USER_ID, "{\"publicationId\": 1, \"reasonCode\": \"FRAUD\"}")
                .andExpect(status().isNoContent());
    }

    @Test
    void comentarioDe501CaracteresDa400() throws Exception {
        String comment = "a".repeat(501);
        report(USER_ID, "{\"publicationId\": 1, \"reasonCode\": \"FRAUD\", \"comment\": \"" + comment + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void sinPublicationIdDa400() throws Exception {
        report(USER_ID, "{\"reasonCode\": \"FRAUD\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void sinReasonCodeDa400() throws Exception {
        report(USER_ID, "{\"publicationId\": 1}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void reportarSinSesionDa401() throws Exception {
        mockMvc.perform(post("/reports").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"publicationId\": 1, \"reasonCode\": \"FRAUD\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void reportarPropiaDa403() throws Exception {
        report(AUTHOR_ID, "{\"publicationId\": 1, \"reasonCode\": \"FRAUD\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("REPORT_OWN_PUBLICATION"));
    }
}
