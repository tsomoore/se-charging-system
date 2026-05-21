package com.bupt.charging.controller.api;

import com.bupt.charging.entity.*;
import com.bupt.charging.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api/faults")
@RequiredArgsConstructor
public class ApiFaultController {

    private final FaultService faultService;
    private final UserService userService;

    @PostMapping
    public ResponseEntity<?> report(@RequestParam Long pileId,
                                    @RequestParam String description,
                                    Principal principal) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            FaultRecord fault = faultService.reportFault(pileId, description, user);
            return ResponseEntity.ok(Map.of("faultId", fault.getId(), "status", fault.getStatus().name()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/{id}/confirm")
    public ResponseEntity<?> confirm(@PathVariable Long id) {
        try {
            faultService.confirmFault(id);
            return ResponseEntity.ok(Map.of("message", "故障已确认"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<?> reject(@PathVariable Long id, @RequestParam String reason) {
        try {
            faultService.rejectFault(id, reason);
            return ResponseEntity.ok(Map.of("message", "故障已驳回"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
