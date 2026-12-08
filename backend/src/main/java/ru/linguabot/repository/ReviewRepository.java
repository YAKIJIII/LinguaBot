package ru.linguabot.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.linguabot.dto.ReviewDto;
import ru.linguabot.entity.ProgressState;

@Repository
public class ReviewRepository {
    private final JdbcTemplate db;
    private final ObjectMapper json;
    public ReviewRepository(JdbcTemplate db,ObjectMapper json){this.db=db;this.json=json;}
    public record Word(long id,String lemma,String translation,boolean basic,boolean phrase,boolean suitable) {}
    public record Mistake(long id,String original,String corrected,int repeated,int errors,int streak) {}
    public record StoredExercise(long id,long profileId,Long wordId,Long mistakeId,String type,String prompt,List<String> answers,LocalDate dueAt,String status) {}
    public record StoredAttempt(long exerciseId,String answer,ReviewDto.AttemptResult result) {}
    public List<Long> profileIds(){return db.query("SELECT id FROM learning_profiles ORDER BY id",(r,n)->r.getLong(1));}
    public Optional<Long> ownerOfExercise(long id,long user){return db.query("SELECT e.profile_id FROM exercises e JOIN learning_profiles p ON p.id=e.profile_id WHERE e.id=? AND p.user_id=?",(r,n)->r.getLong(1),id,user).stream().findFirst();}
    public ProgressState state(long profile){return read(db.queryForObject("SELECT state::text FROM progress WHERE profile_id=?",String.class,profile),ProgressState.class);}
    public void saveState(long profile,ProgressState state){db.update("UPDATE progress SET state=CAST(? AS jsonb) WHERE profile_id=?",write(state),profile);}
    public List<Word> words(String language,int level){return db.query("""
        SELECT id,lemma,translation,level_mask->>0='1' AS basic,
          COALESCE(metadata->>'kind'='phrase',false) AS phrase, level_mask ->> CAST(? AS integer) = '1' AS suitable
        FROM words WHERE language=? ORDER BY id
        """,(r,n)->new Word(r.getLong(1),r.getString(2),r.getString(3),r.getBoolean(4),r.getBoolean(5),r.getBoolean(6)),level,language);}
    public List<Mistake> dueMistakes(long profile,LocalDate day){return db.query("SELECT id,original,corrected,review_count,review_error_count,success_streak FROM mistakes WHERE profile_id=? AND next_review_at<=? ORDER BY next_review_at,id",(r,n)->new Mistake(r.getLong(1),r.getString(2),r.getString(3),r.getInt(4),r.getInt(5),r.getInt(6)),profile,day);}
    public Mistake mistake(long profile,long id){return db.queryForObject("SELECT id,original,corrected,review_count,review_error_count,success_streak FROM mistakes WHERE profile_id=? AND id=?",(r,n)->new Mistake(r.getLong(1),r.getString(2),r.getString(3),r.getInt(4),r.getInt(5),r.getInt(6)),profile,id);}
    public void saveMistake(long profile,long id,ru.linguabot.service.ReviewPolicy.Result result){db.update("UPDATE mistakes SET review_count=?,review_error_count=?,success_streak=?,next_review_at=? WHERE profile_id=? AND id=?",result.repeated(),result.errors(),result.streak(),result.nextReviewAt(),profile,id);}
    public List<StoredExercise> pending(long profile,LocalDate day){return db.query("SELECT * FROM exercises WHERE profile_id=? AND status='pending' AND due_at<=? ORDER BY due_at,id",(r,n)->exerciseRow(r),profile,day);}
    public StoredExercise exercise(long id){return db.queryForObject("SELECT * FROM exercises WHERE id=?",(r,n)->exerciseRow(r),id);}
    private StoredExercise exerciseRow(java.sql.ResultSet r)throws java.sql.SQLException{return new StoredExercise(r.getLong("id"),r.getLong("profile_id"),r.getObject("word_id",Long.class),r.getObject("mistake_id",Long.class),r.getString("type"),r.getString("prompt"),answers(r.getString("accepted_answers")),r.getObject("due_at",LocalDate.class),r.getString("status"));}
    public long createExercise(long profile,Long word,Long mistake,String prompt,String answer,LocalDate day){return db.queryForObject("INSERT INTO exercises(profile_id,word_id,mistake_id,type,prompt,accepted_answers,due_at) VALUES (?,?,?,?,?,CAST(? AS jsonb),?) RETURNING id",Long.class,profile,word,mistake,word==null?"mistake":"word",prompt,write(List.of(answer)),day);}
    public Optional<StoredAttempt> attempt(UUID id,long profile){return db.query("SELECT a.exercise_id,a.answer,a.result::text FROM attempts a JOIN exercises e ON e.id=a.exercise_id WHERE a.id=? AND e.profile_id=?",(r,n)->new StoredAttempt(r.getLong(1),r.getString(2),read(r.getString(3),ReviewDto.AttemptResult.class)),id,profile).stream().findFirst();}
    public boolean saveAttempt(UUID id,long exercise,String answer,ReviewDto.AttemptResult result){return db.update("INSERT INTO attempts(id,exercise_id,answer,correct,result) VALUES (?,?,?,?,CAST(? AS jsonb)) ON CONFLICT DO NOTHING",id,exercise,answer,result.correct(),write(result))==1;}
    public void complete(long id){db.update("UPDATE exercises SET status='completed' WHERE id=?",id);}
    public long repetitions(long profile){return db.queryForObject("SELECT count(*) FROM attempts a JOIN exercises e ON e.id=a.exercise_id WHERE e.profile_id=?",Long.class,profile);}
    public void earn(long profile,String code){db.update("INSERT INTO earned_achievements(profile_id,achievement_id) SELECT ?,id FROM achievements WHERE code=? ON CONFLICT DO NOTHING",profile,code);}
    public List<ReviewDto.Achievement> achievements(long profile){return db.query("SELECT a.code,a.title,e.earned_at FROM earned_achievements e JOIN achievements a ON a.id=e.achievement_id WHERE e.profile_id=? ORDER BY e.earned_at,a.code",(r,n)->new ReviewDto.Achievement(r.getString(1),r.getString(2),r.getObject(3,OffsetDateTime.class).toInstant()),profile);}
    public boolean notified(long profile,LocalDate day){return Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM notifications WHERE profile_id=? AND day=?)",Boolean.class,profile,day));}
    public void notify(long profile,long exercise,String kind,LocalDate day){db.update("INSERT INTO notifications(profile_id,exercise_id,kind,day) VALUES (?,?,?,?)",profile,exercise,kind,day);}
    public List<ReviewDto.Notification> notifications(long profile){return db.query("SELECT id,exercise_id,kind,day,read_at FROM notifications WHERE profile_id=? ORDER BY day DESC,id DESC",(r,n)->{var read=r.getObject(5,OffsetDateTime.class);return new ReviewDto.Notification(r.getLong(1),r.getLong(2),r.getString(3),r.getObject(4,LocalDate.class),read==null?null:read.toInstant());},profile);}
    public boolean markRead(long id,long user){return db.update("UPDATE notifications n SET read_at=COALESCE(n.read_at,now()) FROM learning_profiles p WHERE n.profile_id=p.id AND n.id=? AND p.user_id=?",id,user)==1;}
    private String write(Object o){try{return json.writeValueAsString(o);}catch(JsonProcessingException e){throw new IllegalStateException(e);}}
    private <T> T read(String s,Class<T> c){try{return json.readValue(s,c);}catch(JsonProcessingException e){throw new IllegalStateException(e);}}
    private List<String> answers(String s){try{return json.readValue(s,new TypeReference<List<String>>(){});}catch(JsonProcessingException e){throw new IllegalStateException(e);}}
}
