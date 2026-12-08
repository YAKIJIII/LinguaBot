package ru.linguabot.service;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import ru.linguabot.entity.ProgressState;
import static org.junit.jupiter.api.Assertions.*;

class ReviewPolicyTest {
    private final LocalDate day=LocalDate.of(2026,12,8);
    @Test void intervalsAndReset(){
        var r=new ReviewPolicy.Result(0,0,0,day);
        for(int days:new int[]{1,3,7,14,30,30}){
            r=ReviewPolicy.advance(r.repeated(),r.errors(),r.streak(),true,day);
            assertEquals(day.plusDays(days),r.nextReviewAt());
        }
        r=ReviewPolicy.advance(r.repeated(),r.errors(),r.streak(),false,day);
        assertEquals(7,r.repeated());assertEquals(1,r.errors());assertEquals(0,r.streak());assertEquals(day.plusDays(1),r.nextReviewAt());
    }
    @Test void arraysKeepIndicesAndAreImmutable(){
        var empty=new ProgressState(List.of(),List.of(),List.of(),List.of(),List.of());
        var state=empty.review(8,true,day).review(9,false,day).review(8,true,day.plusDays(1));
        assertEquals(List.of(8L,9L),state.wordIds());assertEquals(List.of(2,1),state.timesRepeated());assertEquals(List.of(0,1),state.errorCounts());
        assertEquals(List.of(2,0),state.successStreaks());assertEquals(day.plusDays(4),state.next(8));
        assertFalse(state.due(8,day.plusDays(3)));assertTrue(state.due(8,day.plusDays(4)));
        assertTrue(empty.wordIds().isEmpty());assertThrows(UnsupportedOperationException.class,()->state.wordIds().add(10L));
        assertThrows(IllegalArgumentException.class,()->new ProgressState(List.of(1L),List.of(),List.of(),List.of(),List.of()));
    }
    @Test void normalizesUnicodeAndCase(){assertEquals("té",ReviewPolicy.normalize("  TE\u0301  "));}
}
