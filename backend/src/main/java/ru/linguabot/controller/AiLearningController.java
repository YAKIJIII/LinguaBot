package ru.linguabot.controller;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ru.linguabot.dto.AiDto;
import ru.linguabot.service.AiLearningService;

@RestController
@RequestMapping("/api/v1")
public class AiLearningController {
    private final AiLearningService learning;
    public AiLearningController(AiLearningService learning){this.learning=learning;}
    @PostMapping("/profiles/{id}/assessment")
    public AiDto.Assessment assess(@AuthenticationPrincipal Long user,@PathVariable long id,@Valid @RequestBody AiDto.AssessmentRequest request){
        return learning.assess(user,id,request.samples());
    }
    @PostMapping("/sessions/{id}/messages")
    public AiDto.TutorReply send(@AuthenticationPrincipal Long user,@PathVariable long id,@Valid @RequestBody AiDto.MessageRequest request){
        return learning.send(user,id,request);
    }
    @GetMapping("/sessions/{id}/messages")
    public AiDto.History history(@AuthenticationPrincipal Long user,@PathVariable long id,
        @RequestParam(required=false) Long cursor,@RequestParam(defaultValue="20") int limit){
        return learning.history(user,id,cursor,limit);
    }
}
