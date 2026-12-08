package ru.linguabot.controller;

import jakarta.validation.Valid;
import java.util.List;
import ru.linguabot.entity.DialogueSession;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ru.linguabot.dto.LearningDto;
import ru.linguabot.service.DialogueService;

@RestController
@RequestMapping("/api/v1")
public class DialogueController {
    private final DialogueService dialogue;
    public DialogueController(DialogueService dialogue) { this.dialogue = dialogue; }
    @GetMapping("/profiles/{id}/sessions")
    public List<DialogueSession> list(@AuthenticationPrincipal Long userId, @PathVariable long id) {
        return dialogue.list(userId, id);
    }
    @PostMapping("/profiles/{id}/sessions") @ResponseStatus(HttpStatus.CREATED)
    public LearningDto.SessionCreated start(@AuthenticationPrincipal Long userId, @PathVariable long id,
            @Valid @RequestBody(required = false) LearningDto.CreateSession request) {
        return new LearningDto.SessionCreated(dialogue.start(userId, id, request == null ? null : request.topicId()));
    }
    @PostMapping("/sessions/{id}/close") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void close(@AuthenticationPrincipal Long userId, @PathVariable long id) { dialogue.close(userId, id); }
}
