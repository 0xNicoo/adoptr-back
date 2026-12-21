package com.adoptr.adoptr.moderation.controller;

import com.adoptr.adoptr.moderation.service.ModeratorAccess;
import com.adoptr.adoptr.moderation.service.impl.ModerationServiceImpl;
import com.adoptr.adoptr.shared.security.JwtAuthFilter;
import com.adoptr.adoptr.shared.security.JwtUtil;
import com.adoptr.adoptr.shared.security.SecurityConfig;
import com.adoptr.adoptr.shared.util.MembershipSupport;
import com.adoptr.adoptr.user.model.User;
import com.adoptr.adoptr.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AdminController.class)
@Import({SecurityConfig.class, JwtAuthFilter.class, JwtUtil.class, MembershipSupport.class, ModeratorAccess.class,
        ModerationServiceImpl.class})
@TestPropertySource(properties = {
        "security.jwt.secret=test-secret-test-secret-test-secret-123456",
        "security.jwt.expiration=3600000",
        "app.moderation.moderator-emails=mod@adoptr.test"
})
class AdminControllerWebTest {

    private static final long MODERATOR_ID = 9L;
    private static final long USER_ID = 8L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        when(userRepository.findById(MODERATOR_ID)).thenReturn(Optional.of(user(MODERATOR_ID, "Mod", "mod@adoptr.test")));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user(USER_ID, "Ana", "ana@adoptr.test")));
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
}
