package com.bupt.charging.controller.api;

import com.bupt.charging.entity.PileType;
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

    @GetMapping
    public ResponseEntity<?> getQueue() {
        return ResponseEntity.ok(Map.of(
                "fastQueue", queueService.getSharedWaiting(PileType.FAST),
                "slowQueue", queueService.getSharedWaiting(PileType.SLOW),
                "fastQueueSize", queueService.sharedWaitingSize(PileType.FAST),
                "slowQueueSize", queueService.sharedWaitingSize(PileType.SLOW)
        ));
    }
}
