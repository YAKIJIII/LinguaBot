package ru.linguabot.repository;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.linguabot.entity.Topic;

@Repository
public class TopicRepository {
    private final JdbcTemplate db;
    public TopicRepository(JdbcTemplate db) { this.db = db; }
    public List<Topic> findByLanguage(String language) {
        return db.query("SELECT id,language,title FROM topics WHERE language=? ORDER BY id",
            (rs, row) -> new Topic(rs.getLong("id"), rs.getString("language"), rs.getString("title")), language);
    }
    public boolean existsForLanguage(long id, String language) {
        return Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM topics WHERE id=? AND language=?)",
            Boolean.class, id, language));
    }
}
