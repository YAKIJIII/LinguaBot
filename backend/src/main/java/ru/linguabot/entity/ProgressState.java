package ru.linguabot.entity;

import java.time.LocalDate;
import java.util.*;
import ru.linguabot.service.ReviewPolicy;

// Structure of arrays (ECS-style); all arrays share the same index.
public record ProgressState(List<Long> wordIds, List<Integer> timesRepeated, List<Integer> errorCounts,
                            List<LocalDate> nextReviewAt, List<Integer> successStreaks) {
    public ProgressState {
        wordIds=List.copyOf(wordIds); timesRepeated=List.copyOf(timesRepeated); errorCounts=List.copyOf(errorCounts);
        nextReviewAt=List.copyOf(nextReviewAt); successStreaks=List.copyOf(successStreaks);
        int n=wordIds.size();
        if(timesRepeated.size()!=n || errorCounts.size()!=n || nextReviewAt.size()!=n || successStreaks.size()!=n || new HashSet<>(wordIds).size()!=n)
            throw new IllegalArgumentException("Invalid ECS arrays");
        for(int i=0;i<n;i++) if(wordIds.get(i)<=0 || timesRepeated.get(i)<0 || errorCounts.get(i)<0 || errorCounts.get(i)>timesRepeated.get(i) || successStreaks.get(i)<0 || successStreaks.get(i)>timesRepeated.get(i)-errorCounts.get(i))
            throw new IllegalArgumentException("Invalid ECS counters");
    }
    public boolean due(long id, LocalDate day) {
        int i=wordIds.indexOf(id); return i<0 || !nextReviewAt.get(i).isAfter(day);
    }
    public ProgressState review(long id, boolean correct, LocalDate day) {
        var ids=new ArrayList<>(wordIds); var times=new ArrayList<>(timesRepeated); var errors=new ArrayList<>(errorCounts);
        var dates=new ArrayList<>(nextReviewAt); var streaks=new ArrayList<>(successStreaks);
        int i=ids.indexOf(id);
        if(i<0){i=ids.size();ids.add(id);times.add(0);errors.add(0);dates.add(day);streaks.add(0);}
        var result=ReviewPolicy.advance(times.get(i),errors.get(i),streaks.get(i),correct,day);
        times.set(i,result.repeated()); errors.set(i,result.errors()); dates.set(i,result.nextReviewAt()); streaks.set(i,result.streak());
        return new ProgressState(ids,times,errors,dates,streaks);
    }
    public LocalDate next(long id){return nextReviewAt.get(wordIds.indexOf(id));}
}
