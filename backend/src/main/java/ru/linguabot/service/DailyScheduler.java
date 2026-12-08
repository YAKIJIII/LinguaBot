package ru.linguabot.service;

import java.time.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.linguabot.repository.ReviewRepository;

@Component
public class DailyScheduler {
    private static final Logger LOG=LoggerFactory.getLogger(DailyScheduler.class);
    private final ReviewRepository repository;
    private final ReviewService service;
    public DailyScheduler(ReviewRepository repository,ReviewService service){this.repository=repository;this.service=service;}
    @Scheduled(cron="${linguabot.scheduler.cron:0 0 9 * * *}",zone="UTC")
    public void run(){
        LocalDate day=LocalDate.now(ZoneOffset.UTC);
        for(long id:repository.profileIds()){
            try{service.daily(id,day);}catch(RuntimeException e){LOG.warn("Daily assignment failed for profile {}: {}",id,e.getClass().getSimpleName());}
        }
    }
}
