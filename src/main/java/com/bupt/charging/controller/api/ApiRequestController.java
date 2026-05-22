package com.bupt.charging.controller.api;

import com.bupt.charging.entity.*;
import com.bupt.charging.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api/requests")
@RequiredArgsConstructor
public class ApiRequestController {

    private final RequestService requestService;
    private final SchedulingService schedulingService;
    private final UserService userService;

    @PostMapping
    public ResponseEntity<?> submit(@RequestParam Long vehicleId,
                                    @RequestParam PileType pileType,
                                    @RequestParam(required = false) Double requestedKwh,
                                    Principal principal) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            ChargingRequest req = requestService.requestCharge(user, vehicleId, pileType, requestedKwh);
            schedulingService.processNewRequest(req);
            return ResponseEntity.ok(Map.of("requestId", req.getId(), "requestNumber", req.getRequestNumber(), "status", req.getStatus().name(), "requestedKwh", req.getRequestedKwh()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<?> cancel(@PathVariable Long id, Principal principal) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            requestService.cancelRequest(id, user);
            return ResponseEntity.ok(Map.of("message", "请求已取消"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/{id}/modify-mode")
    public ResponseEntity<?> modifyMode(@PathVariable Long id, @RequestParam PileType newType, Principal principal) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            ChargingRequest req = requestService.modifyMode(id, user, newType);
            return ResponseEntity.ok(Map.of("requestId", req.getId(), "queueNumber", req.getQueueNumber()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/{id}/modify-kwh")
    public ResponseEntity<?> modifyKwh(@PathVariable Long id, @RequestParam Double newKwh, Principal principal) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            ChargingRequest req = requestService.modifyRequestedKwh(id, user, newKwh);
            return ResponseEntity.ok(Map.of("requestId", req.getId(), "requestedKwh", req.getRequestedKwh()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/{id}/end")
    public ResponseEntity<?> endCharging(@PathVariable Long id, Principal principal) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            requestService.endCharging(id, user);
            return ResponseEntity.ok(Map.of("message", "充电已结束"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
