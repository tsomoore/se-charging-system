package com.bupt.charging.controller;

import com.bupt.charging.entity.*;
import com.bupt.charging.repository.ChargingRequestRepository;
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
    private final ChargingRequestRepository requestRepository;
    private final PileService pileService;
    private final FaultService faultService;

    /** 车主首页 / 仪表盘 */
    @GetMapping("/dashboard")
    public String dashboard(Principal principal, Model model) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        model.addAttribute("user", user);
        model.addAttribute("vehicles", vehicleService.findByOwnerId(user.getId()));
        model.addAttribute("requests", requestService.findBySubmitter(user.getId()));
        model.addAttribute("sessions", sessionService.findByOwner(user.getId()));
        model.addAttribute("activeSessions", sessionService.findActiveByOwner(user.getId()));
        model.addAttribute("bills", billingService.queryBillInfoByOwner(user.getId()));
        model.addAttribute("fastQueueSize", queueService.getQueueSize(PileType.FAST));
        model.addAttribute("slowQueueSize", queueService.getQueueSize(PileType.SLOW));
        model.addAttribute("piles", pileService.listAll());
        return "owner/dashboard";
    }

    /** 提交充电请求 */
    @PostMapping("/requests")
    public String requestCharge(@RequestParam Long vehicleId,
                                @RequestParam PileType pileType,
                                @RequestParam(required = false) Double requestedKwh,
                                Principal principal,
                                RedirectAttributes ra) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            ChargingRequest req = requestService.requestCharge(user, vehicleId, pileType, requestedKwh);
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

    /** 修改充电模式 — 仅等候区可用 */
    @PostMapping("/requests/{id}/modify-mode")
    public String modifyMode(@PathVariable Long id,
                             @RequestParam PileType newType,
                             Principal principal, RedirectAttributes ra) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            ChargingRequest req = requestService.modifyMode(id, user, newType);
            ra.addFlashAttribute("success", "模式已改为" + (newType == PileType.FAST ? "快充" : "慢充")
                    + "，新排队号：" + req.getQueueNumber());
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/owner/dashboard";
    }

    /** 修改请求充电量 — 仅等候区可用 */
    @PostMapping("/requests/{id}/modify-kwh")
    public String modifyKwh(@PathVariable Long id,
                            @RequestParam Double newKwh,
                            Principal principal, RedirectAttributes ra) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            ChargingRequest req = requestService.modifyRequestedKwh(id, user, newKwh);
            ra.addFlashAttribute("success", "充电量已修改为 " + newKwh + " kWh，排队号不变：" + req.getQueueNumber());
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/owner/dashboard";
    }

    /** UC_05 车主到场签到 */
    @PostMapping("/arrive/{requestId}")
    public String arrive(@PathVariable Long requestId, Principal principal, RedirectAttributes ra) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            ChargingRequest req = requestRepository.findById(requestId)
                    .orElseThrow(() -> new IllegalArgumentException("请求不存在"));
            if (!req.getSubmitter().getId().equals(user.getId())) {
                throw new IllegalArgumentException("无权操作该请求");
            }
            if (req.getSession() != null) {
                throw new IllegalStateException("该请求已签到，会话已开始");
            }
            if (req.getStatus() == RequestStatus.TIMEOUT) {
                throw new IllegalStateException("到场超时，请求已失效");
            }
            ChargingSession session = sessionService.arriveAndStartSession(req);
            ra.addFlashAttribute("success", "签到成功，充电已开始：" + session.getSessionNumber());
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/owner/dashboard";
    }

    /** 结束充电 */
    @PostMapping("/sessions/{id}/end")
    public String endCharging(@PathVariable Long id, Principal principal, RedirectAttributes ra) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            ChargingSession session = sessionService.findById(id).orElseThrow();
            if (!session.getRequest().getSubmitter().getId().equals(user.getId())) {
                throw new IllegalArgumentException("无权操作该会话");
            }
            session = sessionService.endCharging(id, "用户手动结束");
            ra.addFlashAttribute("success", "充电已结束，账单已生成");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/owner/dashboard";
    }

    /** 支付账单 */
    @PostMapping("/bills/{id}/pay")
    public String pay(@PathVariable Long id, Principal principal, RedirectAttributes ra) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            Bill bill = billingService.findById(id).orElseThrow();
            if (!bill.getSession().getRequest().getSubmitter().getId().equals(user.getId())) {
                throw new IllegalArgumentException("无权操作该账单");
            }
            billingService.pay(id);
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
    public String viewQueue(Principal principal, Model model) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        List<ChargingPile> piles = pileService.listAll();
        model.addAttribute("user", user);
        model.addAttribute("fastQueue", queueService.getQueue(PileType.FAST));
        model.addAttribute("slowQueue", queueService.getQueue(PileType.SLOW));
        model.addAttribute("piles", piles);
        model.addAttribute("activeSessions", sessionService.findAllCharging());
        // Per-pile queues
        java.util.Map<String, java.util.List<PileQueue>> pileQueues =
            new java.util.LinkedHashMap<>();
        for (ChargingPile p : piles) {
            pileQueues.put(p.getPileNumber(), queueService.getPileQueue(p.getId()));
        }
        model.addAttribute("pileQueues", pileQueues);
        // Find user's own active request for highlighting
        requestService.findBySubmitter(user.getId()).stream()
            .filter(r -> r.getStatus() == RequestStatus.QUEUED
                      || r.getStatus() == RequestStatus.ASSIGNED
                      || r.getStatus() == RequestStatus.IN_PROGRESS)
            .findFirst()
            .ifPresent(r -> {
                model.addAttribute("myRequest", r);
                model.addAttribute("myStatus", r.getStatus().name());
            });
        return "owner/queue";
    }

    /** 查看所有账单 */
    @GetMapping("/bills")
    public String queryBillInfo(Principal principal, Model model) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        model.addAttribute("user", user);
        model.addAttribute("bills", billingService.queryBillInfoByOwner(user.getId()));
        return "owner/bills";
    }

    /** 查看账单详情 */
    @GetMapping("/bills/{id}")
    public String billDetail(@PathVariable Long id, Principal principal, Model model) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        Bill bill = billingService.findById(id).orElseThrow();
        if (!bill.getSession().getRequest().getSubmitter().getId().equals(user.getId())) {
            throw new IllegalArgumentException("无权查看该账单");
        }
        model.addAttribute("user", user);
        model.addAttribute("bill", bill);
        return "owner/bill-detail";
    }

    /** 添加车辆 */
    @PostMapping("/vehicles")
    public String addVehicle(@RequestParam String plateNumber,
                             @RequestParam String vehicleModel,
                             Principal principal, RedirectAttributes ra) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            vehicleService.addVehicle(user, plateNumber, vehicleModel);
            ra.addFlashAttribute("success", "车辆已添加：" + plateNumber);
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/owner/dashboard";
    }

    /** 删除车辆 */
    @PostMapping("/vehicles/{id}/delete")
    public String deleteVehicle(@PathVariable Long id, Principal principal, RedirectAttributes ra) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            vehicleService.deleteVehicle(id, user);
            ra.addFlashAttribute("success", "车辆已删除");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/owner/dashboard";
    }

    /** 故障上报表单页 */
    @GetMapping("/faults/report")
    public String reportFaultForm(Principal principal, Model model,
                                   @RequestParam(required = false) Long pileId) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        model.addAttribute("user", user);
        model.addAttribute("piles", pileService.listAll());
        if (pileId != null) {
            model.addAttribute("pileId", pileId);
        }
        return "owner/report-fault";
    }

    /** 提交故障报告 */
    @PostMapping("/faults/report")
    public String submitFaultReport(@RequestParam Long pileId,
                                     @RequestParam String description,
                                     Principal principal,
                                     RedirectAttributes ra) {
        User user = userService.findByUsername(principal.getName()).orElseThrow();
        try {
            faultService.reportFault(pileId, description, user);
            ra.addFlashAttribute("success", "故障已提交，等待管理员确认");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/owner/dashboard";
    }
}
