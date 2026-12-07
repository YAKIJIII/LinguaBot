package ru.linguabot.controller;

import java.util.List;
import org.springframework.web.bind.annotation.*;
import ru.linguabot.entity.Topic;
import ru.linguabot.error.ApiException;
import ru.linguabot.repository.TopicRepository;

@RestController
@RequestMapping("/api/v1/topics")
public class TopicController {
    private final TopicRepository topics;
    public TopicController(TopicRepository topics) { this.topics = topics; }
    @GetMapping
    public List<Topic> list(@RequestParam String language) {
        if (!List.of("en", "es", "de").contains(language)) throw ApiException.invalid("Неизвестный язык.");
        return topics.findByLanguage(language);
    }
}
