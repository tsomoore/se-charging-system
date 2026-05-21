package com.bupt.charging.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 首页 & 登录
 */
@Controller
public class IndexController {

    @GetMapping("/")
    public String index(Authentication auth) {
        if (auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))) {
            return "redirect:/admin/dashboard";
        }
        return "redirect:/owner/dashboard";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }
}
