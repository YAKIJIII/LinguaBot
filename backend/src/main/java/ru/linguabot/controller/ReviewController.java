package ru.linguabot.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ru.linguabot.dto.ReviewDto;
import ru.linguabot.service.ReviewService;

@RestController
@RequestMapping("/api/v1")
public class ReviewController {
    private final ReviewService service;
    public ReviewController(ReviewService service){this.service=service;}
    @GetMapping("/profiles/{id}/exercises")
    public List<ReviewDto.Exercise> list(@AuthenticationPrincipal Long user,@PathVariable long id){return service.list(user,id);}
    @PostMapping("/profiles/{id}/exercises/generate")
    public List<ReviewDto.Exercise> generate(@AuthenticationPrincipal Long user,@PathVariable long id){return service.generate(user,id);}
    @PostMapping("/exercises/{id}/attempts")
    public ReviewDto.AttemptResult attempt(@AuthenticationPrincipal Long user,@PathVariable long id,@Valid @RequestBody ReviewDto.AttemptRequest request){return service.answer(user,id,request);}
    @GetMapping("/profiles/{id}/progress")
    public ReviewDto.Progress progress(@AuthenticationPrincipal Long user,@PathVariable long id){return service.progress(user,id);}
    @GetMapping("/profiles/{id}/notifications")
    public List<ReviewDto.Notification> notifications(@AuthenticationPrincipal Long user,@PathVariable long id){return service.notifications(user,id);}
    @PatchMapping("/notifications/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(@AuthenticationPrincipal Long user,@PathVariable long id,@Valid @RequestBody ReviewDto.ReadRequest request){service.markRead(user,id);}
}
