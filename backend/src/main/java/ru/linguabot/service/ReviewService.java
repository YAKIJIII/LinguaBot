package ru.linguabot.service;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.linguabot.dto.ReviewDto;
import ru.linguabot.entity.LearningProfile;
import ru.linguabot.error.ApiException;
import ru.linguabot.repository.*;

@Service
public class ReviewService {
    private final ProfileRepository profiles;
    private final ReviewRepository reviews;
    private final GamificationService games;
    private static final List<String> LEVELS=List.of("A1","A2","B1","B2","C1");
    public ReviewService(ProfileRepository profiles,ReviewRepository reviews,GamificationService games){this.profiles=profiles;this.reviews=reviews;this.games=games;}
    private static LocalDate today(){return LocalDate.now(ZoneOffset.UTC);}
    private static ReviewDto.Exercise view(ReviewRepository.StoredExercise e){return new ReviewDto.Exercise(e.id(),e.type(),e.prompt(),e.dueAt());}
    @Transactional(readOnly=true)
    public List<ReviewDto.Exercise> list(long user,long profile){
        profiles.findOwned(profile,user).orElseThrow(ApiException::notFound);
        return reviews.pending(profile,today()).stream().map(ReviewService::view).toList();
    }
    @Transactional
    public List<ReviewDto.Exercise> generate(long user,long id){
        var p=profiles.lockOwned(id,user).orElseThrow(ApiException::notFound);
        LocalDate day=today();
        if(reviews.pending(id,day).isEmpty())choose(p,day,false);
        return reviews.pending(id,day).stream().map(ReviewService::view).toList();
    }
    @Transactional
    public ReviewDto.AttemptResult answer(long user,long id,ReviewDto.AttemptRequest request){
        long profile=reviews.ownerOfExercise(id,user).orElseThrow(ApiException::notFound);
        var p=profiles.lockOwned(profile,user).orElseThrow(ApiException::notFound);
        var e=reviews.exercise(id);
        var old=reviews.attempt(request.attemptId(),profile);
        if(old.isPresent()){
            if(old.get().exerciseId()!=id || !old.get().answer().equals(request.answer()))throw ApiException.conflict("UUID уже использован для другой попытки.");
            return old.get().result();
        }
        LocalDate day=today();
        if(!e.status().equals("pending") || e.dueAt().isAfter(day))throw ApiException.conflict("Упражнение недоступно.");
        boolean correct=e.answers().stream().map(ReviewPolicy::normalize).anyMatch(a->a.equals(ReviewPolicy.normalize(request.answer())));
        var state=reviews.state(profile);
        LocalDate next;
        if(e.wordId()!=null){
            state=state.review(e.wordId(),correct,day);
            next=state.next(e.wordId());
            reviews.saveState(profile,state);
        }else{
            var m=reviews.mistake(profile,e.mistakeId());
            var result=ReviewPolicy.advance(m.repeated(),m.errors(),m.streak(),correct,day);
            next=result.nextReviewAt(); reviews.saveMistake(profile,m.id(),result);
        }
        var result=new ReviewDto.AttemptResult(correct,correct?"Верно!":"Правильный ответ: "+e.answers().getFirst(),next);
        // A UUID collision with another profile also rolls back the progress update.
        if(!reviews.saveAttempt(request.attemptId(),id,request.answer(),result))throw ApiException.conflict("UUID или упражнение уже использованы.");
        reviews.complete(id);profiles.touch(profile);games.award(p,state);
        return result;
    }
    @Transactional(readOnly=true)
    public ReviewDto.Progress progress(long user,long id){
        var p=profiles.findOwned(id,user).orElseThrow(ApiException::notFound);
        return games.statistics(p,reviews.state(id));
    }
    @Transactional(readOnly=true)
    public List<ReviewDto.Notification> notifications(long user,long id){
        profiles.findOwned(id,user).orElseThrow(ApiException::notFound);return reviews.notifications(id);
    }
    @Transactional
    public void markRead(long user,long id){if(!reviews.markRead(id,user))throw ApiException.notFound();}
    @Transactional
    public void daily(long id,LocalDate day){
        var found=profiles.lock(id); if(found.isEmpty() || reviews.notified(id,day))return;
        var p=found.get();
        boolean inactive=!p.lastActivityAt().atOffset(ZoneOffset.UTC).toLocalDate().isAfter(day.minusDays(3));
        Long exercise=choose(p,day,inactive);
        String kind=inactive?"inactivity":"daily";
        if(exercise==null && inactive){exercise=choose(p,day,false);kind="daily";}
        if(exercise!=null)reviews.notify(id,exercise,kind,day);
    }
    // Caller holds profile row lock. Pending exercises are reused; future reviews are not accelerated.
    private Long choose(LearningProfile p,LocalDate day,boolean inactive){
        var state=reviews.state(p.id());
        var words=reviews.words(p.language(),LEVELS.indexOf(p.level()));
        var pending=reviews.pending(p.id(),day);
        if(inactive){
            var phraseIds=new HashSet<Long>();for(var w:words)if(w.phrase()&&w.basic())phraseIds.add(w.id());
            for(var e:pending)if(phraseIds.contains(e.wordId()))return e.id();
            for(var w:words)if(w.phrase()&&w.basic()&&state.due(w.id(),day))return createWord(p,w,day);
            // No basic phrase is due; do not generate a misleading inactivity notification.
            return null;
        }
        if(!pending.isEmpty())return pending.getFirst().id();
        var mistakes=reviews.dueMistakes(p.id(),day);
        if(!mistakes.isEmpty()){
            var m=mistakes.getFirst();return reviews.createExercise(p.id(),null,m.id(),"Исправьте фразу: "+m.original(),m.corrected(),day);
        }
        // Previously studied words may be repeated after a change of level.
        for(var w:words)if(state.wordIds().contains(w.id())&&state.due(w.id(),day))return createWord(p,w,day);
        for(var w:words)if(!w.phrase()&&w.suitable()&&state.due(w.id(),day))return createWord(p,w,day);
        for(var w:words)if(w.basic()&&state.due(w.id(),day))return createWord(p,w,day);
        return null;
    }
    private long createWord(LearningProfile p,ReviewRepository.Word word,LocalDate day){
        return reviews.createExercise(p.id(),word.id(),null,"Переведите на изучаемый язык: "+word.translation(),word.lemma(),day);
    }
}
