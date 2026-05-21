package com.bupt.charging.controller.api;

import com.bupt.charging.entity.ChargingConfig;
import com.bupt.charging.service.ConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/config")
@RequiredArgsConstructor
public class ApiConfigController {

    private final ConfigService configService;

    @GetMapping
    public ResponseEntity<?> getConfig() {
        return ResponseEntity.ok(configService.get());
    }
}
