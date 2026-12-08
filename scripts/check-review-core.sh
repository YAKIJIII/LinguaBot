#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
src=backend/src/main/java/ru/linguabot
javac -encoding UTF-8 -d "$work" "$src/service/ReviewPolicy.java" "$src/entity/ProgressState.java"
cat > "$work/ReviewCoreCheck.java" <<'JAVA'
import java.time.LocalDate;
import java.util.List;
import ru.linguabot.service.ReviewPolicy;
import ru.linguabot.entity.ProgressState;
class ReviewCoreCheck {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        var day=LocalDate.of(2026,12,8);
        var r=new ReviewPolicy.Result(0,0,0,day);
        for(int days:new int[]{1,3,7,14,30,30}){
            r=ReviewPolicy.advance(r.repeated(),r.errors(),r.streak(),true,day);
            check(r.nextReviewAt().equals(day.plusDays(days)));
        }
        r=ReviewPolicy.advance(r.repeated(),r.errors(),r.streak(),false,day);
        check(r.repeated()==7 && r.errors()==1 && r.streak()==0 && r.nextReviewAt().equals(day.plusDays(1)));
        System.out.println("PASS: intervals and reset");
        var empty=new ProgressState(List.of(),List.of(),List.of(),List.of(),List.of());
        var state=empty.review(8,true,day).review(9,false,day).review(8,true,day.plusDays(1));
        check(state.wordIds().equals(List.of(8L,9L)) && state.timesRepeated().equals(List.of(2,1)) && state.errorCounts().equals(List.of(0,1)) && state.successStreaks().equals(List.of(2,0)));
        check(state.next(8).equals(day.plusDays(4)) && !state.due(8,day.plusDays(3)) && state.due(8,day.plusDays(4)) && empty.wordIds().isEmpty());
        try{state.wordIds().add(10L);throw new AssertionError();}catch(UnsupportedOperationException expected){}
        try{new ProgressState(List.of(1L),List.of(),List.of(),List.of(),List.of());throw new AssertionError();}catch(IllegalArgumentException expected){}
        System.out.println("PASS: ECS indexing, due dates, immutability and invalid data");
        check(ReviewPolicy.normalize("  TE\u0301  ").equals("té"));
        System.out.println("PASS: Unicode and case normalization");
    }
}
JAVA
javac -encoding UTF-8 -cp "$work" -d "$work" "$work/ReviewCoreCheck.java"
java -cp "$work" ReviewCoreCheck
