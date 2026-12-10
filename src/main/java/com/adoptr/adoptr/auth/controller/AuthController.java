package com.adoptr.adoptr.auth.controller;

import com.adoptr.adoptr.auth.dto.request.GoogleLoginRequest;
import com.adoptr.adoptr.auth.dto.response.AuthDTO;
import com.adoptr.adoptr.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/google")
    public ResponseEntity<AuthDTO> loginWithGoogle(@Valid @RequestBody GoogleLoginRequest request) {
        AuthDTO session = authService.authenticateGoogle(request.idToken());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(session);
    }
}
