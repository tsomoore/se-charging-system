package com.bupt.charging.controller.api;

import com.bupt.charging.entity.*;
import com.bupt.charging.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/sessions")
@RequiredArgsConstructor
public class ApiSessionController {

    private final SessionService sessionService;
    private final UserService userService;

    @GetMapping("/active")
    public ResponseEntity<?> listActive() {
        return ResponseEntity.ok(sessionService.findAllCharging());
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> findById(@PathVariable Long id) {
        return sessionService.findById(id)
                .map(s -> ResponseEntity.ok((Object) s))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/end")
    public ResponseEntity<?> endCharging(@PathVariable Long id, @RequestParam(required = false) String reason) {
        try {
            ChargingSession session = sessionService.endCharging(id, reason);
            return ResponseEntity.ok(Map.of("sessionId", session.getId(), "status", session.getStatus().name()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/{id}/terminate")
    public ResponseEntity<?> terminateSession(@PathVariable Long id) {
        try {
            ChargingSession session = sessionService.terminateSession(id);
            return ResponseEntity.ok(Map.of("sessionId", session.getId(), "status", session.getStatus().name()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
