package ru.linguabot.repository;

import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.linguabot.entity.User;

@Repository
public class UserRepository {
    private final JdbcTemplate db;
    public UserRepository(JdbcTemplate db) { this.db = db; }

    public long create(String login, String passwordHash) {
        return db.queryForObject("INSERT INTO users(login,password_hash) VALUES (?,?) RETURNING id",
            Long.class, login, passwordHash);
    }
    public Optional<User> findByLogin(String login) {
        return db.query("SELECT id,login,password_hash FROM users WHERE login=?",
            (rs, row) -> new User(rs.getLong("id"), rs.getString("login"), rs.getString("password_hash")), login)
            .stream().findFirst();
    }
}
