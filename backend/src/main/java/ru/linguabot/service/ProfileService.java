package ru.linguabot.service;

import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.linguabot.entity.LearningProfile;
import ru.linguabot.error.ApiException;
import ru.linguabot.repository.ProfileRepository;

@Service
public class ProfileService {
    private final ProfileRepository profiles;
    public ProfileService(ProfileRepository profiles) { this.profiles = profiles; }

    @Transactional
    public LearningProfile create(long userId, String language) {
        try {
            LearningProfile profile = profiles.create(userId, language);
            profiles.initializeProgress(profile.id());
            return profile;
        } catch (DuplicateKeyException e) { throw ApiException.conflict("Профиль этого языка уже существует."); }
    }
    public List<LearningProfile> list(long userId) { return profiles.findAllOwned(userId); }
}
