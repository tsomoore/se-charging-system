package com.bupt.charging.controller;

import com.bupt.charging.entity.*;
import com.bupt.charging.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.List;

/**
 * 车主端控制器 — 充电请求、会话、账单
 */
@Controller
@RequestMapping("/owner")
@RequiredArgsConstructor
public class OwnerController {

    private final RequestService requestService;
    private final SchedulingService schedulingService;
    private final SessionService sessionService;
    private final BillingService billingService;
    private final OvertimeService overtimeService;
    private final VehicleService vehicleService;
    private final UserService userService;
    private final QueueService queueService;

    /** 车主首页 / 仪表盘 */
    @GetMapping("/dashboard")
    public String dashboard(Principal principal, Model model) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        model.addAttribute("user", user);
        model.addAttribute("vehicles", vehicleService.findByOwnerId(user.getId()));
        model.addAttribute("requests", requestService.findBySubmitter(user.getId()));
        model.addAttribute("sessions", sessionService.findByOwner(user.getId()));
        model.addAttribute("bills", billingService.findByOwner(user.getId()));
        model.addAttribute("fastQueueSize", queueService.queueSize(PileType.FAST));
        model.addAttribute("slowQueueSize", queueService.queueSize(PileType.SLOW));
        return "owner/dashboard";
    }

    /** 提交充电请求 */
    @PostMapping("/requests")
    public String submitRequest(@RequestParam Long vehicleId,
                                @RequestParam PileType pileType,
                                Principal principal,
                                RedirectAttributes ra) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            ChargingRequest req = requestService.submitRequest(user, vehicleId, pileType);
            schedulingService.processNewRequest(req);
            ra.addFlashAttribute("success", "请求已提交：" + req.getRequestNumber());
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/owner/dashboard";
    }

    /** 取消请求 */
    @PostMapping("/requests/{id}/cancel")
    public String cancelRequest(@PathVariable Long id, Principal principal, RedirectAttributes ra) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            requestService.cancelRequest(id, user);
            ra.addFlashAttribute("success", "请求已取消");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/owner/dashboard";
    }

    /** 结束充电 */
    @PostMapping("/sessions/{id}/end")
    public String endSession(@PathVariable Long id, Principal principal, RedirectAttributes ra) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            ChargingSession session = sessionService.findById(id).orElseThrow();
            if (!session.getRequest().getSubmitter().getId().equals(user.getId())) {
                throw new IllegalArgumentException("无权操作该会话");
            }
            session = sessionService.endSession(id);
            overtimeService.recordExpectedLeave(session, 10);
            ra.addFlashAttribute("success", "充电已结束，账单已生成");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/owner/dashboard";
    }

    /** 支付账单 */
    @PostMapping("/bills/{id}/pay")
    public String payBill(@PathVariable Long id, Principal principal, RedirectAttributes ra) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            Bill bill = billingService.findById(id).orElseThrow();
            if (!bill.getSession().getRequest().getSubmitter().getId().equals(user.getId())) {
                throw new IllegalArgumentException("无权操作该账单");
            }
            billingService.payBill(id);
            ra.addFlashAttribute("success", "账单已支付");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/owner/dashboard";
    }

    /** 车辆离开 */
    @PostMapping("/leave/{sessionId}")
    public String recordLeave(@PathVariable Long sessionId, Principal principal, RedirectAttributes ra) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            ChargingSession session = sessionService.findById(sessionId).orElseThrow();
            if (!session.getRequest().getSubmitter().getId().equals(user.getId())) {
                throw new IllegalArgumentException("无权操作该会话");
            }
            double overtimeMinutes = overtimeService.recordActualLeave(sessionId);
            if (overtimeMinutes > 0) {
                ra.addFlashAttribute("warning", String.format("超时停车 %.0f 分钟，超时费已追加到账单", overtimeMinutes));
            } else {
                ra.addFlashAttribute("success", "已记录离场");
            }
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/owner/dashboard";
    }

    /** 查看排队状态 */
    @GetMapping("/queue")
    public String viewQueue(Model model) {
        model.addAttribute("fastQueue", queueService.getQueueByType(PileType.FAST));
        model.addAttribute("slowQueue", queueService.getQueueByType(PileType.SLOW));
        return "owner/queue";
    }
}
