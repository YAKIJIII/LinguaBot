package ru.linguabot.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.linguabot.dto.AiDto;

@Repository
public class MessageRepository {
    private final JdbcTemplate db;
    private final ObjectMapper json;
    public MessageRepository(JdbcTemplate db,ObjectMapper json) {this.db=db;this.json=json;}
    public record Existing(String text,AiDto.TutorReply result) {}
    public Optional<Existing> existing(long session,UUID request) {
        return db.query("""
            SELECT u.text,a.payload::text AS payload FROM messages u JOIN messages a
              ON a.session_id=u.session_id AND a.request_id=u.request_id AND a.role='assistant'
            WHERE u.session_id=? AND u.request_id=? AND u.role='user'
            """, (rs,n)->new Existing(rs.getString("text"),read(rs.getString("payload"), AiDto.TutorReply.class)), session,request).stream().findFirst();
    }
    public List<AiDto.Turn> context(long session) {
        var rows=db.query("SELECT role,text FROM messages WHERE session_id=? ORDER BY id DESC LIMIT 10",
            (rs,n)->new AiDto.Turn(rs.getString("role"),rs.getString("text")),session);
        Collections.reverse(rows);return rows;
    }
    public AiDto.History history(long session, Long cursor,int limit) {
        var rows=db.query("""
            SELECT id,role,text,created_at,payload::text AS payload FROM messages WHERE session_id=? AND id<? ORDER BY id DESC LIMIT ?
            """,(rs,n)->new AiDto.StoredMessage(rs.getLong("id"),rs.getString("role"),rs.getString("text"),
            rs.getObject("created_at",OffsetDateTime.class).toInstant(),
            historyCorrections(rs.getString("role"), rs.getString("payload"))),session,cursor==null?Long.MAX_VALUE:cursor,limit+1);
        Long next=rows.size()>limit?rows.get(limit-1).id():null;
        return new AiDto.History(List.copyOf(rows.subList(0,Math.min(limit,rows.size()))),next);
    }
    private List<AiDto.Correction> historyCorrections(String role, String payload) {
        if (!"assistant".equals(role) || payload == null) return List.of();
        var reply = read(payload, AiDto.TutorReply.class);
        return reply == null || reply.corrections() == null ? List.of() : reply.corrections();
    }
    public void save(long session,UUID request,String text,AiDto.TutorReply result) {
        db.update("INSERT INTO messages(session_id,request_id,role,text) VALUES (?,?,'user',?)",session,request,text);
        db.update("INSERT INTO messages(session_id,request_id,role,text,payload) VALUES (?,?,'assistant',?,CAST(? AS jsonb))",
            session,request,result.reply(),write(result));
    }
    public List<AiDto.Correction> commonErrors(long profile) {
        return db.query("SELECT category,original,corrected,explanation FROM mistakes WHERE profile_id=? ORDER BY count DESC,id LIMIT 5",
            (rs,n)->new AiDto.Correction(rs.getString(1),rs.getString(2),rs.getString(3),rs.getString(4)),profile);
    }
    public void saveErrors(long profile,List<AiDto.Correction> errors) {
        for (var c:errors) db.update("""
            INSERT INTO mistakes(profile_id,category,original,corrected,explanation) VALUES (?,?,?,?,?)
            ON CONFLICT(profile_id,category,corrected) DO UPDATE SET count=mistakes.count+1,
                original=EXCLUDED.original,explanation=EXCLUDED.explanation
            """,profile,c.category(),c.original(),c.corrected(),c.explanation());
    }
    public List<AiDto.Word> words(String language, String level) {
        int index = List.of("A1", "A2", "B1", "B2", "C1").indexOf(level);
        if (index < 0) throw new IllegalArgumentException("Unknown level");
        // Filter before limiting; otherwise advanced entries at the end of the dictionary are lost.
        return db.query("""
            SELECT id,language,lemma,level_mask::text FROM words
            WHERE language=? AND level_mask ->> CAST(? AS integer) = '1'
            ORDER BY random() LIMIT 200
            """, (rs,n)->new AiDto.Word(rs.getLong(1),rs.getString(2),rs.getString(3),mask(rs.getString(4))),language,index);
    }
    public String topic(Long id) {
        if(id==null)return null;
        return db.query("SELECT title FROM topics WHERE id=?",(rs,n)->rs.getString(1),id).stream().findFirst().orElse(null);
    }
    private String write(Object o) {try{return json.writeValueAsString(o);}catch(JsonProcessingException e){throw new IllegalStateException(e);}}
    private <T> T read(String s,Class<T> c) {try{return json.readValue(s,c);}catch(JsonProcessingException e){throw new IllegalStateException(e);}}
    private List<Integer> mask(String s) {try{return json.readValue(s,new TypeReference<List<Integer>>(){});}catch(JsonProcessingException e){throw new IllegalStateException(e);}}
}
