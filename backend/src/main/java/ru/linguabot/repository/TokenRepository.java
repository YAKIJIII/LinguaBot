package ru.linguabot.repository;

import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class TokenRepository {
    private final JdbcTemplate db;
    public TokenRepository(JdbcTemplate db) { this.db = db; }

    public void save(String hash, long userId, long ttlSeconds) {
        db.update("INSERT INTO access_tokens(token_hash,user_id,expires_at) VALUES (?,?,now()+ (? * interval '1 second'))",
            hash, userId, ttlSeconds);
    }
    public void revoke(String hash) { db.update("DELETE FROM access_tokens WHERE token_hash=?", hash); }
    public Optional<Long> findActiveUser(String hash) {
        return db.query("SELECT user_id FROM access_tokens WHERE token_hash=? AND expires_at>now()",
            (rs, row) -> rs.getLong("user_id"), hash).stream().findFirst();
    }
}
