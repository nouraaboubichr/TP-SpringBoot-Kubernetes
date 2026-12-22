package com.example.demok8s.api;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController
public class HelloController {

    private final String appMessage;

    public HelloController(@Value("${APP_MESSAGE:Hello from Spring Boot on Kubernetes}") String appMessage) {
        this.appMessage = appMessage;
    }

    @GetMapping("/api/hello")
    public Map<String, String> hello() {
        return Map.of(
            "message", appMessage,
            "status", "OK"
        );
    }
}
