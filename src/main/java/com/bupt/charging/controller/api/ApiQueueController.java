package com.bupt.charging.controller.api;

import com.bupt.charging.entity.PileType;
import com.bupt.charging.service.PileService;
import com.bupt.charging.service.QueueService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/queue")
@RequiredArgsConstructor
public class ApiQueueController {

    private final QueueService queueService;
    private final PileService pileService;

    @GetMapping
    public ResponseEntity<?> getQueue() {
        return ResponseEntity.ok(Map.of(
                "fastQueue", queueService.getQueue(PileType.FAST),
                "slowQueue", queueService.getQueue(PileType.SLOW),
                "fastQueueSize", queueService.getQueueSize(PileType.FAST),
                "slowQueueSize", queueService.getQueueSize(PileType.SLOW)
        ));
    }

    @GetMapping("/piles")
    public ResponseEntity<?> getPileQueues() {
        var piles = pileService.listAll();
        var result = new java.util.LinkedHashMap<String, Object>();
        for (var pile : piles) {
            result.put(pile.getPileNumber(), queueService.getPileQueue(pile.getId()));
        }
        return ResponseEntity.ok(result);
    }
}
