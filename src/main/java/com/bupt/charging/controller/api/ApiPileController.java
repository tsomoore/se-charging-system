package com.bupt.charging.controller.api;

import com.bupt.charging.entity.*;
import com.bupt.charging.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/piles")
@RequiredArgsConstructor
public class ApiPileController {

    private final PileService pileService;

    @GetMapping
    public ResponseEntity<?> listAll() {
        return ResponseEntity.ok(pileService.listAll());
    }

    @PostMapping("/{id}/toggle")
    public ResponseEntity<?> toggle(@PathVariable Long id) {
        try {
            ChargingPile pile = pileService.togglePile(id);
            return ResponseEntity.ok(Map.of("pileId", pile.getId(), "status", pile.getStatus().name()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
