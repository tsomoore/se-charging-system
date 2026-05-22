package com.bupt.charging.service;

import com.bupt.charging.config.TimeProvider;
import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.ChargingSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * 充电会话服务 — UC_05 到场开始充电、UC_07 结束充电
 * 管理会话生命周期：创建 → 充电中 → 结束
 */
@Slf4j
@Service
@Transactional
public class SessionService {

    private final ChargingSessionRepository sessionRepository;
    private final PileService pileService;
    private final BillingService billingService;
    private final ChargingDetailService detailService;
    private final SchedulingService schedulingService;
    private final WebSocketPushService pushService;
    private final OvertimeService overtimeService;
    private final ConfigService configService;
    private final TimeProvider timeProvider;

    public SessionService(ChargingSessionRepository sessionRepository,
                          PileService pileService,
                          BillingService billingService,
                          ChargingDetailService detailService,
                          @org.springframework.context.annotation.Lazy SchedulingService schedulingService,
                          WebSocketPushService pushService,
                          OvertimeService overtimeService,
                          ConfigService configService,
                          TimeProvider timeProvider) {
        this.sessionRepository = sessionRepository;
        this.pileService = pileService;
        this.billingService = billingService;
        this.detailService = detailService;
        this.schedulingService = schedulingService;
        this.pushService = pushService;
        this.overtimeService = overtimeService;
        this.configService = configService;
        this.timeProvider = timeProvider;
    }

    @Value("${charging.fast-charge-rate:1.0}")
    private double fastChargeRate;  // deprecated, kept for config compatibility

    @Value("${charging.slow-charge-rate:0.33}")
    private double slowChargeRate;  // deprecated, kept for config compatibility

    private static final double FAST_POWER_KW = 30.0;
    private static final double SLOW_POWER_KW = 10.0;

    private static double powerKw(PileType type) {
        return type == PileType.FAST ? FAST_POWER_KW : SLOW_POWER_KW;
    }

    public ChargingSession notifyStartCharging(ChargingRequest request, ChargingPile pile) {
        request.setCalledAt(timeProvider.getNow());
        request.setStatus(RequestStatus.IN_PROGRESS);
        request.setAssignedPile(pile);
        pileService.markOccupied(pile.getId());
        return startSession(request, pile);
    }

    public ChargingSession startSession(ChargingRequest request, ChargingPile pile) {
        ChargingSession session = new ChargingSession();
        session.setSessionNumber(generateSessionNumber());
        session.setPile(pile);
        session.setRequest(request);
        session.setVehicle(request.getVehicle());
        session.setStartTime(timeProvider.getNow());

        double power = powerKw(pile.getType());
        Double kwh = request.getRequestedKwh();
        double effectiveKwh = kwh != null ? kwh : (pile.getType() == PileType.FAST ? 60.0 : 30.0);
        int estimatedMinutes = (int) Math.ceil(effectiveKwh / power * 60);
        session.setEstimatedEndTime(timeProvider.getNow().plusMinutes(estimatedMinutes));

        session.setStatus(SessionStatus.CHARGING);

        ChargingSession saved = sessionRepository.save(session);
        request.setStatus(RequestStatus.IN_PROGRESS);
        // WebSocket 推送（不阻塞主业务事务）
        try {
            pushService.pushSessions(saved);
            pushService.pushAllPiles(pileService.listAll());
        } catch (Exception e) {
            log.error("WebSocket 推送失败（新建会话 {}）：{}", saved.getSessionNumber(), e.getMessage(), e);
        }
        log.info("会话 {} 开始：桩 {}，车辆 {}",
                saved.getSessionNumber(), pile.getPileNumber(),
                request.getVehicle().getPlateNumber());
        return saved;
    }

    /**
     * UC_05 车主到场签到 → 正式开始充电
     * 由 OwnerController.arrive() 调用
     */
    public ChargingSession arriveAndStartSession(ChargingRequest request) {
        ChargingPile pile = request.getAssignedPile();
        if (pile == null) {
            throw new IllegalStateException("请求尚未分配充电桩");
        }
        if (request.getStatus() != RequestStatus.IN_PROGRESS) {
            throw new IllegalStateException("请求状态异常：" + request.getStatus());
        }

        ChargingSession session = new ChargingSession();
        session.setSessionNumber(generateSessionNumber());
        session.setPile(pile);
        session.setRequest(request);
        session.setVehicle(request.getVehicle());
        session.setStartTime(timeProvider.getNow());

        double power = powerKw(pile.getType());
        Double kwh = request.getRequestedKwh();
        double effectiveKwh = kwh != null ? kwh : (pile.getType() == PileType.FAST ? 60.0 : 30.0);
        int estimatedMinutes = (int) Math.ceil(effectiveKwh / power * 60);
        session.setEstimatedEndTime(timeProvider.getNow().plusMinutes(estimatedMinutes));

        session.setStatus(SessionStatus.CHARGING);

        ChargingSession saved = sessionRepository.save(session);
        // request 状态保持 IN_PROGRESS，关联 session
        try {
            pushService.pushSessions(saved);
            pushService.pushAllPiles(pileService.listAll());
        } catch (Exception e) {
            log.error("WebSocket 推送失败（签到会话 {}）：{}", saved.getSessionNumber(), e.getMessage(), e);
        }
        log.info("车主到场签到 → 会话 {} 开始：桩 {}，车辆 {}",
                saved.getSessionNumber(), pile.getPileNumber(),
                request.getVehicle().getPlateNumber());
        return saved;
    }

    /** 正常结束充电 */
    public ChargingSession endCharging(Long sessionId, String reason) {
        ChargingSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("会话不存在"));

        if (session.getStatus() != SessionStatus.CHARGING) {
            throw new IllegalStateException("会话非充电中状态，无法结束");
        }

        session.setEndTime(timeProvider.getNow());
        session.setStatus(SessionStatus.COMPLETED);

        // 记录结束原因
        if (reason != null) {
            session.setReason(reason);
        }

        // 计算充电时长
        long minutes = java.time.Duration.between(session.getStartTime(), session.getEndTime()).toMinutes();
        session.setActualDurationMinutes((int) minutes);

        // 计算消耗电量：按实际时长 × 功率
        // 若请求指定了目标电量，不超过该值
        double power = powerKw(session.getPile().getType());
        double energy = minutes / 60.0 * power;
        if (session.getRequest() != null && session.getRequest().getRequestedKwh() != null) {
            double target = session.getRequest().getRequestedKwh();
            if (energy > target) {
                energy = target;
            }
        }
        session.setEnergyConsumed(Math.round(energy * 100.0) / 100.0);

        sessionRepository.save(session);

        // 更新充电桩累计统计
        pileService.addCumulativeStats(session.getPile().getId(), session.getEnergyConsumed(), minutes);

        // 更新请求状态：会话已结束，请求也随之完成
        session.getRequest().setStatus(RequestStatus.COMPLETED);

        // 释放充电桩
        pileService.markAvailable(session.getPile().getId());

        // 生成账单
        Bill bill = billingService.createBill(session);

        // 生成详单（正常结束）
        detailService.generateDetail(session, bill, ChargingDetail.DetailEndType.NORMAL);

        // 触发超时停车监控（UC_10）
        int buffer = configService.get().getFreeLeaveBufferMinutes();
        overtimeService.recordExpectedLeave(session, buffer);

        // 触发调度：检查队列中是否有等待者
        schedulingService.triggerNextAssignment(session.getPile());

        // WebSocket 推送（不阻塞主业务事务）
        try {
            pushService.pushPileStatus(pileService.findById(session.getPile().getId()).orElse(null));
            pushService.pushAllPiles(pileService.listAll());
            pushService.pushSessions(session);
            pushService.pushBills(bill);
        } catch (Exception e) {
            log.error("WebSocket 推送失败（结束会话 {}）：{}", session.getSessionNumber(), e.getMessage(), e);
        }

        log.info("会话 {} 结束：充电 {} 分钟，耗电 {} kWh",
                session.getSessionNumber(), minutes, session.getEnergyConsumed());
        return session;
    }

    /** 异常中断（故障导致） */
    public ChargingSession interruptSession(Long sessionId, String reason) {
        ChargingSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("会话不存在"));

        if (session.getStatus() != SessionStatus.CHARGING) {
            throw new IllegalStateException("会话非充电中状态");
        }

        session.setEndTime(timeProvider.getNow());
        session.setStatus(SessionStatus.FAULT_INTERRUPTED);

        long minutes = java.time.Duration.between(session.getStartTime(), session.getEndTime()).toMinutes();
        session.setActualDurationMinutes((int) minutes);

        double power = powerKw(session.getPile().getType());
        double energy = minutes / 60.0 * power;
        session.setEnergyConsumed(Math.round(energy * 100.0) / 100.0);

        sessionRepository.save(session);

        // 更新充电桩累计统计
        pileService.addCumulativeStats(session.getPile().getId(), session.getEnergyConsumed(), minutes);

        // 故障中断：请求标记为完成（已按实充电量计费），桩已由 FaultService 标为 FAULT
        session.getRequest().setStatus(RequestStatus.COMPLETED);

        // 生成账单（按实际充电量计费）
        Bill bill = billingService.createBill(session);

        // 生成详单（故障终止）
        detailService.generateDetail(session, bill, ChargingDetail.DetailEndType.FAULT);

        // WebSocket 推送（不阻塞主业务事务）
        try {
            pushService.pushPileStatus(pileService.findById(session.getPile().getId()).orElse(null));
            pushService.pushAllPiles(pileService.listAll());
            pushService.pushSessions(session);
            pushService.pushBills(bill);
        } catch (Exception e) {
            log.error("WebSocket 推送失败（故障中断会话 {}）：{}", session.getSessionNumber(), e.getMessage(), e);
        }

        log.warn("会话 {} 因故障中断：{}", session.getSessionNumber(), reason);
        return session;
    }

    /** 用户提前终止 */
    public ChargingSession terminateSession(Long sessionId) {
        ChargingSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("会话不存在"));

        if (session.getStatus() != SessionStatus.CHARGING) {
            throw new IllegalStateException("会话非充电中状态");
        }

        session.setEndTime(timeProvider.getNow());
        session.setStatus(SessionStatus.TERMINATED);

        long minutes = java.time.Duration.between(session.getStartTime(), session.getEndTime()).toMinutes();
        session.setActualDurationMinutes((int) minutes);

        double power = powerKw(session.getPile().getType());
        double energy = minutes / 60.0 * power;
        session.setEnergyConsumed(Math.round(energy * 100.0) / 100.0);

        sessionRepository.save(session);

        // 更新充电桩累计统计
        pileService.addCumulativeStats(session.getPile().getId(), session.getEnergyConsumed(), minutes);

        // 请求状态更新
        session.getRequest().setStatus(RequestStatus.COMPLETED);

        pileService.markAvailable(session.getPile().getId());
        Bill bill = billingService.createBill(session);
        detailService.generateDetail(session, bill, ChargingDetail.DetailEndType.USER_END);
        schedulingService.triggerNextAssignment(session.getPile());

        // WebSocket 推送（不阻塞主业务事务）
        try {
            pushService.pushPileStatus(pileService.findById(session.getPile().getId()).orElse(null));
            pushService.pushAllPiles(pileService.listAll());
            pushService.pushSessions(session);
            pushService.pushBills(bill);
        } catch (Exception e) {
            log.error("WebSocket 推送失败（提前终止会话 {}）：{}", session.getSessionNumber(), e.getMessage(), e);
        }

        log.info("会话 {} 被用户提前终止", session.getSessionNumber());
        return session;
    }

    public Optional<ChargingSession> findById(Long id) {
        return sessionRepository.findById(id);
    }

    public Optional<ChargingSession> findActiveByPile(Long pileId) {
        return sessionRepository.findByPileIdAndStatus(pileId, SessionStatus.CHARGING);
    }

    public List<ChargingSession> findByOwner(Long ownerId) {
        return sessionRepository.findByVehicle_Owner_Id(ownerId);
    }

    /** 只查某车主 CHARGING 状态的活跃会话（仪表盘「进行中会话」统计用） */
    public List<ChargingSession> findActiveByOwner(Long ownerId) {
        return sessionRepository.findByVehicle_Owner_IdAndStatus(ownerId, SessionStatus.CHARGING);
    }

    public List<ChargingSession> findAllCharging() {
        List<ChargingSession> sessions = sessionRepository.findByStatus(SessionStatus.CHARGING);
        LocalDateTime now = timeProvider.getNow();
        for (ChargingSession s : sessions) {
            if (s.getStartTime() == null) continue;
            long minutes = Duration.between(s.getStartTime(), now).toMinutes();
            double power = powerKw(s.getPile().getType());
            double energy = minutes / 60.0 * power;
            if (s.getRequest() != null && s.getRequest().getRequestedKwh() != null) {
                energy = Math.min(energy, s.getRequest().getRequestedKwh());
            }
            s.setLiveMinutes(minutes);
            s.setLiveEnergy(Math.round(energy * 100.0) / 100.0);
            s.setLiveCost(Math.round(computeCost(s.getStartTime(), now, power, energy) * 100.0) / 100.0);
        }
        return sessions;
    }

    private double computeCost(LocalDateTime start, LocalDateTime end, double powerKw, double totalEnergy) {
        double cost = 0;
        double remaining = totalEnergy;
        LocalDateTime t = start;
        while (remaining > 0.001 && t.isBefore(end)) {
            double rate = electricityPrice(t.getHour()) + 0.8;
            int nextTransition = nextRateTransition(t.getHour());
            LocalDateTime segEnd = t.withHour(nextTransition).withMinute(0).withSecond(0).withNano(0);
            if (segEnd.isBefore(t) || segEnd.equals(t)) segEnd = segEnd.plusHours(nextTransition == 0 ? 24 : 0);
            if (segEnd.isAfter(end)) segEnd = end;
            double segHours = Duration.between(t, segEnd).toSeconds() / 3600.0;
            double segEnergy = Math.min(segHours * powerKw, remaining);
            cost += segEnergy * rate;
            remaining -= segEnergy;
            t = segEnd;
        }
        return cost;
    }

    private double electricityPrice(int hour) {
        if ((hour >= 10 && hour < 15) || (hour >= 18 && hour < 21)) return 1.0;
        if ((hour >= 7 && hour < 10) || (hour >= 15 && hour < 18) || (hour >= 21 && hour < 23)) return 0.7;
        return 0.4;
    }

    private int nextRateTransition(int hour) {
        int[] transitions = {7, 10, 15, 18, 21, 23};
        for (int t : transitions) if (t > hour) return t;
        return 7;
    }

    public List<ChargingSession> findOverdueCharging(LocalDateTime now) {
        return sessionRepository.findOverdueCharging(now);
    }

    private String generateSessionNumber() {
        String date = timeProvider.getNow().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        long count = sessionRepository.count() + 1;
        return String.format("SES-%s-%04d", date, count);
    }
}
