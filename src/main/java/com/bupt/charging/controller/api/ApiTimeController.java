package com.bupt.charging.controller.api;

import com.bupt.charging.config.TimeProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.format.DateTimeFormatter;
import java.util.Map;

@RestController
@RequestMapping("/api/time")
@RequiredArgsConstructor
public class ApiTimeController {

    private final TimeProvider timeProvider;

    @GetMapping("/now")
    public ResponseEntity<?> now() {
        var now = timeProvider.getNow();
        return ResponseEntity.ok(Map.of(
                "iso", now.toString(),
                "time", now.format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                "date", now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")),
                "scale", timeProvider.getTimeScale(),
                "running", timeProvider.isRunning()
        ));
    }
}
