package com.bupt.charging.controller.api;

import com.bupt.charging.entity.User;
import com.bupt.charging.service.OvertimeService;
import com.bupt.charging.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api/overtime")
@RequiredArgsConstructor
public class ApiOvertimeController {

    private final OvertimeService overtimeService;
    private final UserService userService;

    @GetMapping
    public ResponseEntity<?> findByOwner(Principal principal) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        return ResponseEntity.ok(overtimeService.findByOwner(user.getId()));
    }
}
