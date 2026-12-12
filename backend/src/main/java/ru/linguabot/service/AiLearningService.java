package ru.linguabot.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.linguabot.dto.AiDto;
import ru.linguabot.error.ApiException;
import ru.linguabot.repository.*;

@Service
public class AiLearningService {
    private final ProfileRepository profiles;
    private final SessionRepository sessions;
    private final MessageRepository messages;
    private final AiClient ai;
    public AiLearningService(ProfileRepository profiles,SessionRepository sessions,MessageRepository messages,AiClient ai) {
        this.profiles=profiles;this.sessions=sessions;this.messages=messages;this.ai=ai;
    }
    @Transactional
    public AiDto.Assessment assess(long user,long id,List<String> samples) {
        var p=profiles.findOwned(id,user).orElseThrow(ApiException::notFound);
        var result=ai.assess(p.language(),samples);
        profiles.updateLevel(id,result.level(),result.provisional());
        return result;
    }
    @Transactional
    public AiDto.TutorReply send(long user,long id,AiDto.MessageRequest request) {
        // Serialize sends and close operations in a single session. No partial messages on model failure.
        var session=sessions.lockOwned(id,user).orElseThrow(ApiException::notFound);
        var existing=messages.existing(id,request.requestId());
        if(existing.isPresent()) {
            if(!existing.get().text().equals(request.text()))throw ApiException.conflict("UUID уже использован для другого сообщения.");
            return existing.get().result();
        }
        if(session.endedAt()!=null)throw ApiException.conflict("Занятие завершено.");
        var p=profiles.findOwned(session.profileId(),user).orElseThrow(ApiException::notFound);
        var result=ai.tutor(new AiDto.TutorRequest(id,p.language(),p.level(),messages.topic(session.topicId()),
            messages.context(id),request.text(),messages.words(p.language(),p.level()),messages.commonErrors(p.id())));
        messages.save(id,request.requestId(),request.text(),result);
        profiles.touch(p.id()); // Lock profile before modifying mistakes, same order as review service.
        messages.saveErrors(p.id(),result.corrections().stream().distinct().toList());
        return result;
    }
    @Transactional(readOnly=true)
    public AiDto.History history(long user,long id,Long cursor,int limit) {
        sessions.findOwned(id,user).orElseThrow(ApiException::notFound);
        if(limit<1 || limit>100 || (cursor!=null && cursor<=0))throw ApiException.invalid("Некорректная пагинация.");
        return messages.history(id,cursor,limit);
    }
}
