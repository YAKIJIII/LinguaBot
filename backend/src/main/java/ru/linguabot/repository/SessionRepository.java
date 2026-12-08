package ru.linguabot.repository;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import ru.linguabot.entity.DialogueSession;

@Repository
public class SessionRepository {
    private final JdbcTemplate db;
    private static final RowMapper<DialogueSession> MAPPER = (rs, row) -> {
        OffsetDateTime end = rs.getObject("ended_at", OffsetDateTime.class);
        return new DialogueSession(rs.getLong("id"), rs.getLong("profile_id"), rs.getObject("topic_id", Long.class),
            rs.getObject("started_at", OffsetDateTime.class).toInstant(), end == null ? null : end.toInstant());
    };
    public SessionRepository(JdbcTemplate db) { this.db = db; }
    public long create(long profileId, Long topicId) {
        return db.queryForObject("INSERT INTO dialogue_sessions(profile_id,topic_id) VALUES (?,?) RETURNING id",
            Long.class, profileId, topicId);
    }
    public Optional<DialogueSession> lockOwned(long id, long userId) {
        return db.query("""
            SELECT s.* FROM dialogue_sessions s JOIN learning_profiles p ON p.id=s.profile_id
            WHERE s.id=? AND p.user_id=? FOR UPDATE OF s
            """, MAPPER, id, userId).stream().findFirst();
    }
    public Optional<DialogueSession> findOwned(long id,long userId) {
        return db.query("SELECT s.* FROM dialogue_sessions s JOIN learning_profiles p ON p.id=s.profile_id WHERE s.id=? AND p.user_id=?",MAPPER,id,userId).stream().findFirst();
    }
    public List<DialogueSession> list(long profileId) {
        return db.query("SELECT * FROM dialogue_sessions WHERE profile_id=? ORDER BY id DESC LIMIT 100", MAPPER, profileId);
    }
    public void close(long id) {
        db.update("UPDATE dialogue_sessions SET ended_at=GREATEST(now(),started_at) WHERE id=? AND ended_at IS NULL", id);
    }
}
