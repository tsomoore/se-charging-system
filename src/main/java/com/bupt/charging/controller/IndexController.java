package com.bupt.charging.controller;

import com.bupt.charging.entity.User;
import com.bupt.charging.entity.UserRole;
import com.bupt.charging.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 首页、登录、注册
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class IndexController {

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;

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

    /** 注册页面 */
    @GetMapping("/register")
    public String registerForm() {
        return "register";
    }

    /** 处理注册 */
    @PostMapping("/register")
    public String register(@RequestParam String username,
                           @RequestParam String password,
                           @RequestParam String confirmPassword,
                           @RequestParam String name,
                           @RequestParam String phone,
                           Model model,
                           RedirectAttributes ra) {
        // 1. 确认密码一致
        if (!password.equals(confirmPassword)) {
            model.addAttribute("error", "两次输入的密码不一致");
            model.addAttribute("username", username);
            model.addAttribute("name", name);
            model.addAttribute("phone", phone);
            return "register";
        }

        // 2. 密码长度 ≥ 6
        if (password.length() < 6) {
            model.addAttribute("error", "密码长度不能少于6位");
            model.addAttribute("username", username);
            model.addAttribute("name", name);
            model.addAttribute("phone", phone);
            return "register";
        }

        // 3. 用户名唯一性检查
        if (userService.existsByUsername(username)) {
            model.addAttribute("error", "用户名已被占用");
            model.addAttribute("username", username);
            model.addAttribute("name", name);
            model.addAttribute("phone", phone);
            return "register";
        }

        // 4. 注册用户，角色固定 OWNER
        User user = userService.register(username,
                passwordEncoder.encode(password), name, phone, UserRole.OWNER);
        log.info("用户注册成功：{} (角色={})", user.getUsername(), user.getRole());

        // 5. 自动登录
        UsernamePasswordAuthenticationToken authToken =
                new UsernamePasswordAuthenticationToken(username, password);
        Authentication authentication = authenticationManager.authenticate(authToken);
        SecurityContextHolder.getContext().setAuthentication(authentication);

        ra.addFlashAttribute("success", "注册成功，欢迎 " + name + "！");
        return "redirect:/owner/dashboard";
    }
}
