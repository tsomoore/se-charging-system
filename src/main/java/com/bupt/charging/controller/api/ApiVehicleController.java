package com.bupt.charging.controller.api;

import com.bupt.charging.entity.User;
import com.bupt.charging.service.UserService;
import com.bupt.charging.service.VehicleService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/vehicles")
@RequiredArgsConstructor
public class ApiVehicleController {

    private final VehicleService vehicleService;
    private final UserService userService;

    @GetMapping
    public ResponseEntity<?> findByOwner(Principal principal) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        return ResponseEntity.ok(vehicleService.findByOwnerId(user.getId()));
    }
}
