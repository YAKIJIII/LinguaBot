package ru.linguabot.service;

import org.springframework.stereotype.Service;
import ru.linguabot.dto.ReviewDto;
import ru.linguabot.entity.LearningProfile;
import ru.linguabot.entity.ProgressState;
import ru.linguabot.repository.ReviewRepository;
import java.util.stream.Collectors;

@Service
public class GamificationService {
    private final ReviewRepository reviews;
    public GamificationService(ReviewRepository reviews){this.reviews=reviews;}
    public ReviewDto.Progress statistics(LearningProfile p,ProgressState state){
        var wordIds=reviews.words(p.language(),0).stream().filter(w->!w.phrase()).map(ReviewRepository.Word::id).collect(Collectors.toSet());
        long learned=0;
        for(int i=0;i<state.wordIds().size();i++) if(wordIds.contains(state.wordIds().get(i)) && state.successStreaks().get(i)>=3)learned++;
        return new ReviewDto.Progress(p.level(),p.provisional(),learned,reviews.repetitions(p.id()),reviews.achievements(p.id()));
    }
    // Called inside the same transaction as attempt and progress updates.
    public void award(LearningProfile p,ProgressState state){
        var s=statistics(p,state);
        if(s.repetitions()>=1)reviews.earn(p.id(),"FIRST_EXERCISE");
        if(s.learnedWords()>=10)reviews.earn(p.id(),"TEN_WORDS");
        if(s.repetitions()>=10)reviews.earn(p.id(),"TEN_REVIEWS");
    }
}
