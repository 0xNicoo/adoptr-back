package com.adoptr.adoptr.auth.service;

import com.adoptr.adoptr.auth.error.AuthError;
import com.adoptr.adoptr.auth.service.validator.GoogleTokenValidator;
import com.adoptr.adoptr.auth.util.AuthUser;
import com.adoptr.adoptr.profile.model.PersonProfile;
import com.adoptr.adoptr.shared.exception.custom.UnauthorizedException;
import com.adoptr.adoptr.shared.security.JwtUtil;
import com.adoptr.adoptr.user.dto.request.UserDTOin;
import com.adoptr.adoptr.user.model.User;
import com.adoptr.adoptr.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    private static final String GOOGLE_URL = "https://lh3.googleusercontent.com/a/foto=s96-c";

    private final GoogleTokenValidator validator = mock(GoogleTokenValidator.class);
    private final JwtUtil jwtUtil = mock(JwtUtil.class);
    private final UserService userService = mock(UserService.class);
    private final AuthService service = new AuthService(validator, jwtUtil, userService);

    private final User user = new User();

    @BeforeEach
    void setUp() {
        user.setId(7L);
        when(validator.validate("token")).thenReturn(new AuthUser("sub-1", "a@b.com", "Ana", GOOGLE_URL));
        when(jwtUtil.generateToken(7L)).thenReturn("jwt");
    }

    @Test
    void unUsuarioNuevoSeCreaConSuFotoDeGoogle() {
        when(userService.findByProviderAndProviderUserId("google", "sub-1")).thenReturn(Optional.empty());
        when(userService.createUser(any())).thenReturn(user);

        var session = service.authenticateGoogle("token");
        assertThat(session.token()).isEqualTo("jwt");
        assertThat(session.hasProfile()).isFalse();

        ArgumentCaptor<UserDTOin> created = ArgumentCaptor.forClass(UserDTOin.class);
        verify(userService).createUser(created.capture());
        assertThat(created.getValue().getProvider()).isEqualTo("google");
        assertThat(created.getValue().getProviderUserId()).isEqualTo("sub-1");
        assertThat(created.getValue().getGooglePhotoUrl()).isEqualTo(GOOGLE_URL);
        verify(userService, never()).syncGooglePhotoUrl(any(), any());
    }

    @Test
    void unUsuarioExistenteActualizaSuFotoEInformaSiTienePerfil() {
        user.setProfile(new PersonProfile());
        when(userService.findByProviderAndProviderUserId("google", "sub-1")).thenReturn(Optional.of(user));
        when(userService.syncGooglePhotoUrl(user, GOOGLE_URL)).thenReturn(user);

        var session = service.authenticateGoogle("token");
        assertThat(session.token()).isEqualTo("jwt");
        assertThat(session.hasProfile()).isTrue();

        verify(userService).syncGooglePhotoUrl(user, GOOGLE_URL);
        verify(userService, never()).createUser(any());
    }

    @Test
    void siFallaLaValidacionNoConsultaUsuariosNiEmiteJwt() {
        when(validator.validate("invalido")).thenThrow(new UnauthorizedException(AuthError.GOOGLE_TOKEN_INVALID));

        assertThatThrownBy(() -> service.authenticateGoogle("invalido"))
                .isInstanceOf(UnauthorizedException.class);
        verifyNoInteractions(userService, jwtUtil);
    }
}
