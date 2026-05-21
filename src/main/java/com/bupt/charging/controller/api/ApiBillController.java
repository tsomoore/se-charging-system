package com.bupt.charging.controller.api;

import com.bupt.charging.entity.*;
import com.bupt.charging.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api/bills")
@RequiredArgsConstructor
public class ApiBillController {

    private final BillingService billingService;
    private final UserService userService;

    @GetMapping("/{id}")
    public ResponseEntity<?> findById(@PathVariable Long id, Principal principal) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        return billingService.findById(id)
                .map(b -> {
                    if (user.getRole() == UserRole.ADMIN ||
                        b.getSession().getRequest().getSubmitter().getId().equals(user.getId())) {
                        return ResponseEntity.ok((Object) b);
                    }
                    return ResponseEntity.status(403).body((Object) Map.of("error", "无权查看"));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/pay")
    public ResponseEntity<?> pay(@PathVariable Long id) {
        try {
            billingService.payBill(id);
            return ResponseEntity.ok(Map.of("message", "账单已支付"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
