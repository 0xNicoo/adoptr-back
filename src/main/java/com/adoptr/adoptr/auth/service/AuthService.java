package com.adoptr.adoptr.auth.service;

import com.adoptr.adoptr.auth.dto.response.AuthDTO;
import com.adoptr.adoptr.auth.service.validator.GoogleTokenValidator;
import com.adoptr.adoptr.auth.util.AuthUser;
import com.adoptr.adoptr.shared.security.JwtUtil;
import com.adoptr.adoptr.user.dto.request.UserDTOin;
import com.adoptr.adoptr.user.model.User;
import com.adoptr.adoptr.user.service.UserService;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private static final String GOOGLE_PROVIDER = "google";

    private final GoogleTokenValidator googleTokenValidator;
    private final JwtUtil jwtUtil;
    private final UserService userService;

    public AuthService(GoogleTokenValidator googleTokenValidator, JwtUtil jwtUtil, UserService userService) {
        this.googleTokenValidator = googleTokenValidator;
        this.jwtUtil = jwtUtil;
        this.userService = userService;
    }

    public AuthDTO authenticateGoogle(String idToken) {
        AuthUser identity = googleTokenValidator.validate(idToken);
        User user = userService.findByProviderAndProviderUserId(GOOGLE_PROVIDER, identity.providerUserId())
                .map(existing -> userService.syncGooglePhotoUrl(existing, identity.avatar()))
                .orElseGet(() -> userService.createUser(new UserDTOin(GOOGLE_PROVIDER, identity.providerUserId(),
                        identity.email(), identity.name(), identity.avatar())));
        return new AuthDTO(jwtUtil.generateToken(user.getId()), user.getProfile() != null);
    }

}
