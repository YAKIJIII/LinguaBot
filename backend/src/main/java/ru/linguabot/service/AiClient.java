package ru.linguabot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import ru.linguabot.dto.AiDto;
import ru.linguabot.error.ApiException;

@Component
public class AiClient {
    private final ObjectMapper json;
    private final String baseUrl, token;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    public AiClient(ObjectMapper json, @Value("${linguabot.ai.url}") String baseUrl,
                    @Value("${linguabot.ai.token}") String token) {
        this.json=json; this.baseUrl=baseUrl.replaceAll("/+$", ""); this.token=token;
    }
    public AiDto.Assessment assess(String language, List<String> samples) {
        var result=post("/assess", Map.of("language",language,"samples",samples), AiDto.Assessment.class);
        if (result==null || result.level()==null || !Set.of("A1","A2","B1","B2","C1").contains(result.level()) ||
            !result.provisional() || result.features()==null) throw invalid();
        return result;
    }
    public AiDto.TutorReply tutor(AiDto.TutorRequest request) {
        var r=post("/tutor/reply",request,AiDto.TutorReply.class);
        if (r==null || !valid(r.reply(),2000) || r.corrections()==null || r.corrections().size()>5 ||
            r.suggestedWordIds()==null || r.suggestedWordIds().size()>10 || r.suggestedWordIds().stream().anyMatch(i -> i==null || i<=0)) throw invalid();
        for (var c:r.corrections()) {
            if (c==null || !valid(c.category(),100) || !valid(c.original(),2000) || !valid(c.corrected(),2000) ||
                !valid(c.explanation(),2000) || !request.text().contains(c.original()) || c.original().equals(c.corrected())) throw invalid();
        }
        var allowed=request.words().stream().filter(w -> w.language().equals(request.language()) &&
            w.levelMask().get(List.of("A1","A2","B1","B2","C1").indexOf(request.level()))==1).map(AiDto.Word::id).toList();
        return new AiDto.TutorReply(r.reply(),r.corrections(),r.suggestedWordIds().stream().filter(allowed::contains).distinct().toList());
    }
    private static boolean valid(String text,int max) {return text!=null && !text.isBlank() && text.length()<=max;}
    private <T> T post(String path,Object body,Class<T> type) {
        if (token.isBlank()) throw unavailable();
        HttpResponse<String> response;
        try {
            var request=HttpRequest.newBuilder(URI.create(baseUrl+"/internal/v1"+path))
                .timeout(Duration.ofSeconds(35)).header("Content-Type","application/json")
                .header("X-Service-Token",token).POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
            response=http.send(request,HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {Thread.currentThread().interrupt(); throw unavailable();}
          catch (IOException | IllegalArgumentException e) {throw unavailable();}
        if (response.statusCode()==502) throw invalid();
        if (response.statusCode()!=200) throw unavailable();
        try {return json.readValue(response.body(),type);} catch (IOException e) {throw invalid();}
    }
    private static ApiException invalid() {return new ApiException(HttpStatus.BAD_GATEWAY,"AI_INVALID_RESPONSE","Некорректный ответ AI.");}
    private static ApiException unavailable() {return new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"AI_UNAVAILABLE","Собеседник временно недоступен.");}
}
