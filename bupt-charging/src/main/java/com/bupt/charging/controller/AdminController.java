package com.bupt.charging.controller;

import com.bupt.charging.entity.*;
import com.bupt.charging.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

/**
 * 管理员端控制器 — 中控面板、桩监控、故障处理、队列管理
 */
@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final PileService pileService;
    private final FaultService faultService;
    private final SessionService sessionService;
    private final BillingService billingService;
    private final QueueService queueService;
    private final UserService userService;
    private final SchedulingService schedulingService;
    private final OvertimeService overtimeService;

    /** 管理员中控面板 */
    @GetMapping("/dashboard")
    public String dashboard(Principal principal, Model model) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        model.addAttribute("user", user);
        model.addAttribute("piles", pileService.listAll());
        model.addAttribute("fastQueue", queueService.getQueueByType(PileType.FAST));
        model.addAttribute("slowQueue", queueService.getQueueByType(PileType.SLOW));
        model.addAttribute("activeSessions", sessionService.findAllCharging());
        model.addAttribute("unresolvedFaults", faultService.findUnresolved());
        model.addAttribute("unpaidBills", billingService.findUnpaid());
        model.addAttribute("unpaidOvertime", overtimeService.findUnpaidOvertime());
        model.addAttribute("fastAvailable", pileService.countAvailableByType(PileType.FAST));
        model.addAttribute("slowAvailable", pileService.countAvailableByType(PileType.SLOW));
        return "admin/dashboard";
    }

    /** 桩详情 */
    @GetMapping("/piles/{id}")
    public String pileDetail(@PathVariable Long id, Model model) {
        ChargingPile pile = pileService.findById(id).orElseThrow();
        model.addAttribute("pile", pile);
        model.addAttribute("faults", faultService.findByPile(id));
        return "admin/pile-detail";
    }

    /** 报告故障 */
    @PostMapping("/faults")
    public String reportFault(@RequestParam Long pileId,
                              @RequestParam String description,
                              Principal principal,
                              RedirectAttributes ra) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            faultService.reportFault(pileId, description, user);
            ra.addFlashAttribute("success", "故障已报告，相关会话已中断");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/dashboard";
    }

    /** 解决故障 */
    @PostMapping("/faults/{id}/resolve")
    public String resolveFault(@PathVariable Long id, RedirectAttributes ra) {
        try {
            faultService.resolveFault(id);
            // 解决后尝试从队列调度
            schedulingService.scanAndProcessPending();
            ra.addFlashAttribute("success", "故障已解决，充电桩恢复可用");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/dashboard";
    }

    /** 强制结束会话 */
    @PostMapping("/sessions/{id}/force-end")
    public String forceEndSession(@PathVariable Long id, RedirectAttributes ra) {
        try {
            ChargingSession session = sessionService.terminateSession(id);
            overtimeService.recordExpectedLeave(session, 10);
            ra.addFlashAttribute("success", "会话已被强制终止");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/dashboard";
    }

    /** 查看排队详情 */
    @GetMapping("/queue")
    public String viewQueue(Model model) {
        model.addAttribute("fastQueue", queueService.getQueueByType(PileType.FAST));
        model.addAttribute("slowQueue", queueService.getQueueByType(PileType.SLOW));
        model.addAttribute("fastSize", queueService.queueSize(PileType.FAST));
        model.addAttribute("slowSize", queueService.queueSize(PileType.SLOW));
        return "admin/queue";
    }

    /** 查看账单 */
    @GetMapping("/bills")
    public String viewBills(Model model) {
        model.addAttribute("unpaidBills", billingService.findUnpaid());
        return "admin/bills";
    }
}
