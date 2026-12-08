package ru.linguabot.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.linguabot.dto.AuthDto;
import ru.linguabot.service.AuthService;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService auth;
    public AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED)
    public AuthDto.Registered register(@Valid @RequestBody AuthDto.Credentials request) {
        return auth.register(request);
    }
    @PostMapping("/logout") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestHeader("Authorization") String authorization) { auth.logout(authorization); }
    @PostMapping("/login")
    public ResponseEntity<AuthDto.Token> login(@Valid @RequestBody AuthDto.Credentials request) {
        return ResponseEntity.ok().header("Cache-Control", "no-store").body(auth.login(request));
    }
}
