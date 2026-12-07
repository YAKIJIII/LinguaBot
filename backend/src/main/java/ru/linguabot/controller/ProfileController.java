package ru.linguabot.controller;

import java.util.List;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ru.linguabot.dto.LearningDto;
import ru.linguabot.entity.LearningProfile;
import ru.linguabot.service.ProfileService;

@RestController
@RequestMapping("/api/v1/profiles")
public class ProfileController {
    private final ProfileService profiles;
    public ProfileController(ProfileService profiles) { this.profiles = profiles; }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public LearningProfile create(@AuthenticationPrincipal Long userId, @Valid @RequestBody LearningDto.CreateProfile request) {
        return profiles.create(userId, request.language());
    }
    @GetMapping
    public List<LearningProfile> list(@AuthenticationPrincipal Long userId) { return profiles.list(userId); }
}
