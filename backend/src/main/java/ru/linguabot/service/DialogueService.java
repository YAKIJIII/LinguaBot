package ru.linguabot.service;

import java.util.List;
import ru.linguabot.entity.DialogueSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.linguabot.error.ApiException;
import ru.linguabot.repository.ProfileRepository;
import ru.linguabot.repository.SessionRepository;
import ru.linguabot.repository.TopicRepository;

@Service
public class DialogueService {
    private final ProfileRepository profiles;
    private final TopicRepository topics;
    private final SessionRepository sessions;
    public DialogueService(ProfileRepository profiles, TopicRepository topics, SessionRepository sessions) {
        this.profiles = profiles; this.topics = topics; this.sessions = sessions;
    }
    @Transactional(readOnly = true)
    public List<DialogueSession> list(long userId, long profileId) {
        profiles.findOwned(profileId, userId).orElseThrow(ApiException::notFound);
        return sessions.list(profileId);
    }
    @Transactional
    public long start(long userId, long profileId, Long topicId) {
        var profile = profiles.findOwned(profileId, userId).orElseThrow(ApiException::notFound);
        if (topicId != null && !topics.existsForLanguage(topicId, profile.language()))
            throw ApiException.invalid("Тема не существует или относится к другому языку.");
        long id = sessions.create(profileId, topicId);
        profiles.touch(profileId);
        return id;
    }
    @Transactional
    public void close(long userId, long sessionId) {
        var session = sessions.lockOwned(sessionId, userId).orElseThrow(ApiException::notFound);
        if (session.endedAt() == null) {
            sessions.close(sessionId);
            profiles.touch(session.profileId());
        }
    }
}
