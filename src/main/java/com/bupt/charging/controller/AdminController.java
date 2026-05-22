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
    private final ConfigService configService;
    private final ReportService reportService;

    /** 管理员中控面板 */
    @GetMapping("/dashboard")
    public String dashboard(Principal principal, Model model) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        model.addAttribute("user", user);
        model.addAttribute("piles", pileService.listAll());
        model.addAttribute("fastQueue", queueService.getQueue(PileType.FAST));
        model.addAttribute("slowQueue", queueService.getQueue(PileType.SLOW));
        model.addAttribute("sessions", sessionService.findAllCharging());
        model.addAttribute("faults", faultService.findUnresolved());
        model.addAttribute("unpaidBills", billingService.findUnpaid());
        model.addAttribute("unpaidOvertime", overtimeService.findUnpaidOvertime());
        model.addAttribute("fastAvailable", pileService.countAvailableByType(PileType.FAST));
        model.addAttribute("slowAvailable", pileService.countAvailableByType(PileType.SLOW));
        List<ChargingPile> allPiles = pileService.listAll();
        model.addAttribute("fastTotal", allPiles.stream().filter(p -> p.getType() == PileType.FAST).count());
        model.addAttribute("slowTotal", allPiles.stream().filter(p -> p.getType() == PileType.SLOW).count());
        model.addAttribute("stationEnabled", configService.get().isStationEnabled());
        return "admin/dashboard";
    }

    /** 活跃会话实时视图 — 使用 /api/sessions/active */
    @GetMapping("/sessions")
    public String sessions() {
        return "admin/sessions";
    }

    /** 桩队列总览 — 使用 /api/queue/piles */
    @GetMapping("/pile-queues")
    public String pileQueues() {
        return "admin/pile-queues";
    }

    /** 调度请求 (scheduleRequest) — 手动触发调度 */
    @PostMapping("/schedule-request")
    public String scheduleRequest(RedirectAttributes ra) {
        try {
            schedulingService.scanAndProcessPending();
            ra.addFlashAttribute("success", "调度请求已执行");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/dashboard";
    }

    /** 桩详情 */
    @GetMapping("/piles/{id}")
    public String checkChargingPile(@PathVariable Long id, Model model) {
        ChargingPile pile = pileService.findById(id).orElseThrow();
        model.addAttribute("pile", pile);
        model.addAttribute("faults", faultService.findByPile(id));
        model.addAttribute("activeSession", sessionService.findActiveByPile(id).orElse(null));
        model.addAttribute("pileQueue", queueService.getPileQueue(id));
        return "admin/pile-detail";
    }

    @GetMapping("/piles/{id}/queue")
    public String checkChargingPileQueue(@PathVariable Long id, Model model) {
        ChargingPile pile = pileService.findById(id).orElseThrow();
        model.addAttribute("pile", pile);
        model.addAttribute("pileQueue", queueService.getPileQueue(id));
        return "admin/pile-queue";
    }

    /** 报告故障 */
    @PostMapping("/faults")
    public String reportFault(@RequestParam Long pileId,
                              @RequestParam String description,
                              @RequestParam(required = false) String redirectUrl,
                              Principal principal,
                              RedirectAttributes ra) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            FaultRecord fault = faultService.reportFault(pileId, description, user);
            // 管理员自己报告的故障，直接确认，无需二次确认
            if (user.getRole() == UserRole.ADMIN) {
                faultService.confirmFault(fault.getId());
                ra.addFlashAttribute("success", "故障已报告并自动确认，充电桩已标记为故障状态");
            } else {
                ra.addFlashAttribute("success", "故障已提交，等待管理员确认");
            }
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        if (redirectUrl != null && !redirectUrl.isEmpty()) {
            return "redirect:" + redirectUrl;
        }
        return "redirect:/admin/dashboard";
    }

    /** 确认故障 */
    @PostMapping("/faults/{id}/confirm")
    public String confirmFault(@PathVariable Long id, RedirectAttributes ra) {
        try {
            FaultRecord fault = faultService.findById(id).orElseThrow();
            faultService.confirmFault(id);
            ra.addFlashAttribute("success", "故障已确认，充电桩已标记为故障状态");
            return "redirect:/admin/piles/" + fault.getPile().getId();
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/dashboard";
        }
    }

    /** 驳回故障 */
    @PostMapping("/faults/{id}/reject")
    public String rejectFault(@PathVariable Long id,
                              @RequestParam String reason,
                              RedirectAttributes ra) {
        try {
            FaultRecord fault = faultService.findById(id).orElseThrow();
            faultService.rejectFault(id, reason);
            ra.addFlashAttribute("success", "故障已驳回");
            return "redirect:/admin/piles/" + fault.getPile().getId();
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/dashboard";
        }
    }

    /** 解决故障 */
    @PostMapping("/faults/{id}/resolve")
    public String resolveFault(@PathVariable Long id, RedirectAttributes ra) {
        try {
            // 先查出桩 ID，再解决，用于重定向回桩详情
            FaultRecord fault = faultService.findById(id).orElseThrow();
            Long pileId = fault.getPile().getId();
            faultService.resolveFault(id);
            // 解决后尝试从队列调度
            schedulingService.scanAndProcessPending();
            ra.addFlashAttribute("success", "故障已解决，充电桩恢复可用");
            return "redirect:/admin/piles/" + pileId;
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/dashboard";
        }
    }

    /** 强制结束会话 */
    @PostMapping("/sessions/{id}/force-end")
    public String forceEndSession(@PathVariable Long id, RedirectAttributes ra) {
        try {
            ChargingSession session = sessionService.terminateSession(id);
            ra.addFlashAttribute("success", "会话已被强制终止");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/dashboard";
    }

    /** 查看排队详情 */
    @GetMapping("/queue")
    public String getQueue(Model model) {
        model.addAttribute("fastQueue", queueService.getQueue(PileType.FAST));
        model.addAttribute("slowQueue", queueService.getQueue(PileType.SLOW));
        model.addAttribute("fastSize", queueService.getQueueSize(PileType.FAST));
        model.addAttribute("slowSize", queueService.getQueueSize(PileType.SLOW));
        model.addAttribute("availableCount", pileService.countAvailable());
        model.addAttribute("totalCount", pileService.listAll().size());
        return "admin/queue";
    }

    /** 取消排队 */
    @PostMapping("/queue/{id}/cancel")
    public String cancelQueuing(@PathVariable Long id, RedirectAttributes ra) {
        try {
            queueService.cancelQueuing(id);
            ra.addFlashAttribute("success", "排队已取消");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/queue";
    }

    /** 调整排队顺序 */
    @PostMapping("/queue/reorder")
    public String reorderQueue(@RequestParam Long requestId, @RequestParam int position, RedirectAttributes ra) {
        try {
            queueService.reorderInSharedWaiting(requestId, position);
            ra.addFlashAttribute("success", "排队顺序已调整");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/queue";
    }

    /** 切换桩启停状态 */
    @PostMapping("/piles/{id}/toggle")
    public String togglePile(@PathVariable Long id,
                             @RequestParam(required = false) String redirectUrl,
                             RedirectAttributes ra) {
        try {
            ChargingPile pile = pileService.togglePile(id);
            String action = pile.getStatus() == PileStatus.MAINTENANCE ? "已停用" : "已启用";
            ra.addFlashAttribute("success", "充电桩 " + pile.getPileNumber() + " " + action);
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        if (redirectUrl != null && !redirectUrl.isEmpty()) {
            return "redirect:" + redirectUrl;
        }
        return "redirect:/admin/dashboard";
    }

    /** 切换充电站全局启停 */
    @PostMapping("/manage-charge-station")
    public String manageChargeStation(RedirectAttributes ra) {
        ChargingConfig config = configService.get();
        config.setStationEnabled(!config.isStationEnabled());
        configService.save(config);
        String action = config.isStationEnabled() ? "已开启" : "已暂停";
        ra.addFlashAttribute("success", "充电站服务" + action);
        return "redirect:/admin/dashboard";
    }

    /** 查看账单 */
    @GetMapping("/bills")
    public String createBill(Model model) {
        model.addAttribute("unpaidBills", billingService.findUnpaid());
        model.addAttribute("paidBills", billingService.findPaid());
        return "admin/bills";
    }

    /** 会话详情 */
    @GetMapping("/sessions/{id}")
    public String sessionDetail(@PathVariable Long id, Model model) {
        ChargingSession session = sessionService.findById(id).orElseThrow();
        model.addAttribute("session", session);
        return "admin/session-detail";
    }

    /** 系统配置页面 */
    @GetMapping("/config")
    public String viewConfig(Model model) {
        model.addAttribute("config", configService.get());
        return "admin/config";
    }

    /** 保存系统配置 */
    @PostMapping("/config")
    public String saveConfig(ChargingConfig form, Model model) {
        pileService.updateConfigAndSync(form);
        model.addAttribute("success", "配置已保存，充电桩数量已同步");
        model.addAttribute("config", configService.get());
        return "admin/config";
    }

    /** 报表页面 */
    @GetMapping("/reports")
    public String createReport(Model model) {
        model.addAttribute("dailyReport", reportService.dailyReport());
        model.addAttribute("weeklyReport", reportService.weeklyReport());
        model.addAttribute("monthlyReport", reportService.monthlyReport());
        return "admin/reports";
    }
}
