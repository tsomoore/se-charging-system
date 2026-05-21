package com.bupt.charging.controller.api;

import com.bupt.charging.entity.User;
import com.bupt.charging.service.ChargingDetailService;
import com.bupt.charging.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/details")
@RequiredArgsConstructor
public class ApiDetailController {

    private final ChargingDetailService detailService;
    private final UserService userService;

    @GetMapping
    public ResponseEntity<?> findByOwner(Principal principal) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        return ResponseEntity.ok(detailService.findByOwner(user.getId()));
    }
}
