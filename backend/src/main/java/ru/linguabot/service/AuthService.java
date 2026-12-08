package ru.linguabot.service;

import java.nio.charset.StandardCharsets;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import ru.linguabot.dto.AuthDto;
import ru.linguabot.error.ApiException;
import ru.linguabot.repository.TokenRepository;
import ru.linguabot.repository.UserRepository;

@Service
public class AuthService {
    private static final long TTL = 86400;
    private final UserRepository users;
    private final TokenRepository tokens;
    private final PasswordEncoder encoder;
    private final String dummyHash;

    public AuthService(UserRepository users, TokenRepository tokens, PasswordEncoder encoder) {
        this.users = users; this.tokens = tokens; this.encoder = encoder;
        this.dummyHash = encoder.encode(TokenCodec.generate());
    }
    public AuthDto.Registered register(AuthDto.Credentials request) {
        checkPasswordBytes(request.password());
        try {
            return new AuthDto.Registered(users.create(request.login(), encoder.encode(request.password())));
        } catch (DuplicateKeyException e) { throw ApiException.conflict("Логин уже занят."); }
    }
    public AuthDto.Token login(AuthDto.Credentials request) {
        checkPasswordBytes(request.password());
        var user = users.findByLogin(request.login());
        boolean matches = encoder.matches(request.password(), user.map(u -> u.passwordHash()).orElse(dummyHash));
        if (user.isEmpty() || !matches) throw ApiException.unauthorized();
        String token = TokenCodec.generate();
        tokens.save(TokenCodec.hash(token), user.get().id(), TTL);
        return new AuthDto.Token(token, "Bearer", TTL);
    }
    public void logout(String authorization) {
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7))
            throw ApiException.unauthorized();
        String token = authorization.substring(7);
        if (!TokenCodec.validFormat(token)) throw ApiException.unauthorized();
        tokens.revoke(TokenCodec.hash(token));
    }
    static void checkPasswordBytes(String password) {
        if (password == null || password.getBytes(StandardCharsets.UTF_8).length > 72)
            throw ApiException.invalid("Пароль должен занимать не более 72 байт UTF-8.");
    }
}
