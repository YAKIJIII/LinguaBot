package ru.linguabot.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import ru.linguabot.entity.LearningProfile;

@Repository
public class ProfileRepository {
    private final JdbcTemplate db;
    private static final RowMapper<LearningProfile> MAPPER = (rs, row) -> new LearningProfile(
        rs.getLong("id"), rs.getLong("user_id"), rs.getString("language"), rs.getString("level"),
        rs.getBoolean("provisional"), rs.getObject("last_activity_at", OffsetDateTime.class).toInstant());

    public ProfileRepository(JdbcTemplate db) { this.db = db; }
    public LearningProfile create(long userId, String language) {
        return db.queryForObject("INSERT INTO learning_profiles(user_id,language) VALUES (?,?) RETURNING *",
            MAPPER, userId, language);
    }
    public void initializeProgress(long profileId) {
        db.update("INSERT INTO progress(profile_id) VALUES (?)", profileId);
    }
    public List<LearningProfile> findAllOwned(long userId) {
        return db.query("SELECT * FROM learning_profiles WHERE user_id=? ORDER BY id", MAPPER, userId);
    }
    public Optional<LearningProfile> findOwned(long id, long userId) {
        return db.query("SELECT * FROM learning_profiles WHERE id=? AND user_id=?", MAPPER, id, userId)
            .stream().findFirst();
    }
    public Optional<LearningProfile> lockOwned(long id,long userId) {
        return db.query("SELECT * FROM learning_profiles WHERE id=? AND user_id=? FOR UPDATE", MAPPER,id,userId).stream().findFirst();
    }
    public Optional<LearningProfile> lock(long id) {
        return db.query("SELECT * FROM learning_profiles WHERE id=? FOR UPDATE", MAPPER,id).stream().findFirst();
    }
    public void updateLevel(long id,String level,boolean provisional) {
        db.update("UPDATE learning_profiles SET level=?,provisional=?,last_activity_at=now() WHERE id=?",level,provisional,id);
    }
    public void touch(long profileId) {
        db.update("UPDATE learning_profiles SET last_activity_at=now() WHERE id=?", profileId);
    }
}
