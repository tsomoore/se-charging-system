package com.bupt.charging.controller.api;

import com.bupt.charging.config.TimeProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Map;

@RestController
@RequestMapping("/api/time")
@RequiredArgsConstructor
public class ApiTimeController {

    private final TimeProvider timeProvider;

    @GetMapping("/status")
    public ResponseEntity<?> status() {
        TimeProvider.TimeStatus s = timeProvider.getStatus();
        return ResponseEntity.ok(Map.of(
                "running", s.running(),
                "timeScale", s.timeScale(),
                "currentTime", s.currentTime().toString(),
                "epoch", s.epoch() != null ? s.epoch().toString() : null,
                "elapsedMinutes", s.elapsedSinceEpoch() != null ? s.elapsedSinceEpoch().toMinutes() : 0
        ));
    }

    @PostMapping("/start")
    public ResponseEntity<?> start(@RequestParam(defaultValue = "06:00") String epochTime,
                                   @RequestParam(defaultValue = "10") double scale) {
        try {
            LocalTime lt = LocalTime.parse(epochTime);
            LocalDateTime epoch = LocalDateTime.of(LocalDateTime.now().toLocalDate(), lt);
            timeProvider.startSimulation(epoch, scale);
            return ResponseEntity.ok(Map.of("message", "模拟已启动", "epoch", epoch.toString(), "scale", scale));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/stop")
    public ResponseEntity<?> stop() {
        timeProvider.stopSimulation();
        return ResponseEntity.ok(Map.of("message", "模拟已停止，恢复真实时间"));
    }

    @PostMapping("/scale")
    public ResponseEntity<?> setScale(@RequestParam double scale) {
        try {
            timeProvider.setTimeScale(scale);
            return ResponseEntity.ok(Map.of("message", "倍速已切换", "scale", scale));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
