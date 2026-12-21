package com.adoptr.adoptr.report.controller;

import com.adoptr.adoptr.report.model.ReportReason;
import com.adoptr.adoptr.report.model.ReportTarget;
import com.adoptr.adoptr.report.repository.ReportReasonRepository;
import com.adoptr.adoptr.report.service.impl.ReportServiceImpl;
import com.adoptr.adoptr.shared.security.JwtAuthFilter;
import com.adoptr.adoptr.shared.security.JwtUtil;
import com.adoptr.adoptr.shared.security.SecurityConfig;
import com.adoptr.adoptr.shared.util.MembershipSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ReportController.class)
@Import({SecurityConfig.class, JwtAuthFilter.class, JwtUtil.class, MembershipSupport.class, ReportServiceImpl.class})
@TestPropertySource(properties = {
        "security.jwt.secret=test-secret-test-secret-test-secret-123456",
        "security.jwt.expiration=3600000"
})
class ReportControllerWebTest {

    private static final long USER_ID = 7L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private ReportReasonRepository reasonRepository;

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
}
