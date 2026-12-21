package com.adoptr.adoptr.moderation.service;

import com.adoptr.adoptr.shared.exception.custom.ForbiddenException;
import com.adoptr.adoptr.shared.util.MembershipSupport;
import com.adoptr.adoptr.user.model.User;
import com.adoptr.adoptr.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ModeratorAccessTest {

    private static final long USER_ID = 7L;

    private MembershipSupport membershipSupport;
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        membershipSupport = mock(MembershipSupport.class);
        userRepository = mock(UserRepository.class);
        when(membershipSupport.getUserId()).thenReturn(USER_ID);
    }

    private ModeratorAccess access(String emails) {
        return new ModeratorAccess(emails, membershipSupport, userRepository);
    }

    private void currentUserEmail(String email) {
        User user = new User();
        user.setId(USER_ID);
        user.setEmail(email);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
    }

    @Test
    void reconoceEmailsSinImportarMayusculasNiEspacios() {
        ModeratorAccess access = access(" Mod@Adoptr.test , ,otra@x.com");

        assertThat(access.isModerator("mod@adoptr.test")).isTrue();
        assertThat(access.isModerator("MOD@ADOPTR.TEST")).isTrue();
        assertThat(access.isModerator("otra@x.com")).isTrue();
        assertThat(access.isModerator("")).isFalse();
        assertThat(access.isModerator(null)).isFalse();
    }

    @Test
    void listaVaciaNoTieneModeradores() {
        assertThat(access("").isModerator("mod@adoptr.test")).isFalse();
    }

    @Test
    void requireModeratorDevuelveElUsuario() {
        currentUserEmail("mod@adoptr.test");

        User moderator = access("mod@adoptr.test").requireModerator();

        assertThat(moderator.getId()).isEqualTo(USER_ID);
    }

    @Test
    void requireModeratorRechazaAQuienNoEsta() {
        currentUserEmail("user@adoptr.test");

        assertThatThrownBy(() -> access("mod@adoptr.test").requireModerator())
                .isInstanceOf(ForbiddenException.class)
                .hasFieldOrPropertyWithValue("code", "ACCESS_DENIED");
    }
}
