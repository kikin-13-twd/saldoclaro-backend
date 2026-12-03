package com.saldoclaro.controller;

import com.saldoclaro.dto.AuthDtos.*;
import com.saldoclaro.security.AuthUser;
import com.saldoclaro.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/auth/register")
    public MessageResponse register(@Valid @RequestBody RegisterRequest req) {
        return auth.register(req);
    }

    @PostMapping("/auth/verify-otp")
    public AuthResponse verifyOtp(@Valid @RequestBody VerifyOtpRequest req) {
        return auth.verifyOtp(req);
    }

    @PostMapping("/auth/resend-otp")
    public MessageResponse resendOtp(@Valid @RequestBody ResendOtpRequest req) {
        return auth.resendOtp(req);
    }

    @PostMapping("/auth/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        return auth.login(req);
    }

    @PostMapping("/auth/change-pin")
    public MessageResponse changePin(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody ChangePinRequest req) {
        return auth.changePin(me, req);
    }

    @GetMapping("/me")
    public ProfileResponse me(@AuthenticationPrincipal AuthUser me) {
        return auth.me(me);
    }
}
