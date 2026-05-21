package com.bupt.charging.service;

import com.bupt.charging.config.TimeProvider;
import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.ChargingPileRepository;
import com.bupt.charging.repository.PileQueueRepository;
import com.bupt.charging.repository.ChargingRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.Map;
import java.util.LinkedHashMap;

/**
 * 充电桩管理服务
 */
@Service
@Transactional(readOnly = true)
public class PileService {

    private final ChargingPileRepository pileRepository;
    private final PileQueueRepository pileQueueRepository;
    private final ChargingRequestRepository requestRepository;
    private final WebSocketPushService pushService;
    private final SchedulingService schedulingService;
    private final ConfigService configService;
    private final TimeProvider timeProvider;

    public PileService(ChargingPileRepository pileRepository,
                       PileQueueRepository pileQueueRepository,
                       ChargingRequestRepository requestRepository,
                       WebSocketPushService pushService,
                       @org.springframework.context.annotation.Lazy SchedulingService schedulingService,
                       ConfigService configService,
                       TimeProvider timeProvider) {
        this.pileRepository = pileRepository;
        this.pileQueueRepository = pileQueueRepository;
        this.requestRepository = requestRepository;
        this.pushService = pushService;
        this.schedulingService = schedulingService;
        this.configService = configService;
        this.timeProvider = timeProvider;
    }

    /** 初始化充电桩（应用启动时调用，按配置动态建桩——仅首次运行） */
    @Transactional
    public void initDefaultPiles() {
        if (pileRepository.count() > 0) return;

        ChargingConfig config = configService.get();
        int nextNum = getMaxPileNumber() + 1;
        for (int i = 0; i < config.getFastPileCount(); i++) {
            pileRepository.save(createPile(String.format("P%02d", nextNum++),
                    PileType.FAST, "快充桩 #" + (i + 1)));
        }
        for (int i = 0; i < config.getSlowPileCount(); i++) {
            pileRepository.save(createPile(String.format("P%02d", nextNum++),
                    PileType.SLOW, "慢充桩 #" + (i + 1)));
        }
    }

    /** 解析所有已存在的桩编号（P01→1, P15→15），取最大值 */
    private int getMaxPileNumber() {
        return pileRepository.findAll().stream()
                .map(p -> {
                    try { return Integer.parseInt(p.getPileNumber().replace("P", "")); }
                    catch (NumberFormatException e) { return 0; }
                })
                .max(Integer::compareTo)
                .orElse(0);
    }

    /**
     * 保存配置并同步充电桩数量（原子事务）
     * 解决 configService.setParameters 和 syncPilesWithConfig 分属两事务的割裂问题
     */
    @Transactional
    public void updateConfigAndSync(ChargingConfig updated) {
        configService.setParameters(updated);
        syncPilesWithConfig();
    }

    /**
     * 按当前配置同步充电桩数量
     * 有活跃会话的桩不删除，改为停用；数量不足则新建
     * 注意：快充和慢充分开处理，每次处理后重新加载列表，避免编号冲突
     */
    @Transactional
    public void syncPilesWithConfig() {
        ChargingConfig config = configService.get();
        List<ChargingPile> all = pileRepository.findAll();

        long fastCount = all.stream().filter(p -> p.getType() == PileType.FAST).count();
        long slowCount = all.stream().filter(p -> p.getType() == PileType.SLOW).count();

        // 快充桩：多了停用，少了新建
        syncPileType(PileType.FAST, fastCount, config.getFastPileCount());

        // 重新加载列表（快充可能已新建桩），再处理慢充
        all = pileRepository.findAll();
        slowCount = all.stream().filter(p -> p.getType() == PileType.SLOW).count();
        syncPileType(PileType.SLOW, slowCount, config.getSlowPileCount());

        pushService.pushAllPiles(pileRepository.findAll());
    }

    private void syncPileType(PileType type, long current, int target) {
        List<ChargingPile> all = pileRepository.findAll();
        List<ChargingPile> typed = all.stream()
                .filter(p -> p.getType() == type)
                .collect(Collectors.toList());

        if (current > target) {
            // 多了：从末尾开始停用多余的桩（优先停用无活跃会话的）
            int toDisable = (int) (current - target);
            for (int i = typed.size() - 1; i >= 0 && toDisable > 0; i--) {
                ChargingPile p = typed.get(i);
                if (p.getStatus() != PileStatus.OCCUPIED && p.getStatus() != PileStatus.FAULT) {
                    p.setStatus(PileStatus.MAINTENANCE);
                    pileRepository.save(p);
                    toDisable--;
                }
            }
        } else if (current < target) {
            // 少了：新建桩，编号从当前最大桩号+1开始
            int toCreate = (int) (target - current);
            int nextNum = getMaxPileNumber() + 1;
            String prefix = type == PileType.FAST ? "快充桩" : "慢充桩";
            for (int i = 0; i < toCreate; i++) {
                pileRepository.save(createPile(String.format("P%02d", nextNum++),
                        type, prefix + " #" + (typed.size() + i + 1)));
            }
        }
    }

    private ChargingPile createPile(String number, PileType type, String location) {
        ChargingPile p = new ChargingPile();
        p.setPileNumber(number);
        p.setType(type);
        p.setLocation(location);
        p.setStatus(PileStatus.AVAILABLE);
        return p;
    }

    public List<ChargingPile> listAll() {
        return pileRepository.findAll();
    }

    public Optional<ChargingPile> findById(Long id) {
        return pileRepository.findById(id);
    }

    public Optional<ChargingPile> findByNumber(String number) {
        return pileRepository.findByPileNumber(number);
    }

    public List<ChargingPile> findAvailableByType(PileType type) {
        return pileRepository.findByTypeAndStatus(type, PileStatus.AVAILABLE);
    }

    public long countAvailableByType(PileType type) {
        return pileRepository.countByTypeAndStatus(type, PileStatus.AVAILABLE);
    }

    /** 统计所有可用桩数量 */
    public long countAvailable() {
        return pileRepository.countByStatus(PileStatus.AVAILABLE);
    }

    /** 标记桩为占用 */
    @Transactional
    public void markOccupied(Long pileId) {
        pileRepository.findById(pileId).ifPresent(p -> {
            p.setStatus(PileStatus.OCCUPIED);
            pileRepository.save(p);
        });
    }

    /** 标记桩为空闲 */
    @Transactional
    public void markAvailable(Long pileId) {
        pileRepository.findById(pileId).ifPresent(p -> {
            p.setStatus(PileStatus.AVAILABLE);
            pileRepository.save(p);
        });
    }

    /** 标记桩为故障 */
    @Transactional
    public void markFault(Long pileId) {
        pileRepository.findById(pileId).ifPresent(p -> {
            p.setStatus(PileStatus.FAULT);
            pileRepository.save(p);
        });
    }

    /** 标记桩为维护 */
    @Transactional
    public void markMaintenance(Long pileId) {
        pileRepository.findById(pileId).ifPresent(p -> {
            p.setStatus(PileStatus.MAINTENANCE);
            pileRepository.save(p);
        });
    }

    /** 管理员启停切换：AVAILABLE↔MAINTENANCE */
    @Transactional
    public ChargingPile togglePile(Long pileId) {
        ChargingPile pile = pileRepository.findById(pileId)
                .orElseThrow(() -> new IllegalArgumentException("充电桩不存在: " + pileId));

        if (pile.getStatus() == PileStatus.OCCUPIED) {
            throw new IllegalStateException("充电中，无法切换状态");
        }
        if (pile.getStatus() == PileStatus.FAULT) {
            throw new IllegalStateException("故障中，无法切换状态");
        }

        if (pile.getStatus() == PileStatus.AVAILABLE) {
            pile.setStatus(PileStatus.MAINTENANCE);
        } else if (pile.getStatus() == PileStatus.MAINTENANCE) {
            pile.setStatus(PileStatus.AVAILABLE);
        }

        pileRepository.save(pile);
        pushService.pushAllPiles(listAll());

        if (pile.getStatus() == PileStatus.AVAILABLE) {
            schedulingService.scanAndProcessPending();
        }

        return pile;
    }

    /** 管理员启动充电桩 */
    @Transactional
    public ChargingPile startPile(Long pileId) {
        ChargingPile pile = pileRepository.findById(pileId)
                .orElseThrow(() -> new IllegalArgumentException("充电桩不存在: " + pileId));

        if (pile.getStatus() != PileStatus.FAULT && pile.getStatus() != PileStatus.MAINTENANCE) {
            throw new IllegalStateException("当前状态无需启动: " + pile.getStatus());
        }

        pile.setStatus(PileStatus.AVAILABLE);
        pileRepository.save(pile);

        pushService.pushAllPiles(listAll());

        // 启动后触发调度，看看是否有等待车辆可分配
        schedulingService.triggerNextAssignment(pile);

        return pile;
    }

    /** 管理员停止充电桩 */
    @Transactional
    public ChargingPile stopPile(Long pileId) {
        ChargingPile pile = pileRepository.findById(pileId)
                .orElseThrow(() -> new IllegalArgumentException("充电桩不存在: " + pileId));

        if (pile.getStatus() == PileStatus.MAINTENANCE) {
            throw new IllegalStateException("充电桩已处于停用状态");
        }

        // 如有正在充电的会话需要中断
        pile.setStatus(PileStatus.MAINTENANCE);
        pileRepository.save(pile);

        pushService.pushAllPiles(listAll());

        return pile;
    }

    /** 新增累计统计：充电次数+1，充电时长累加，充电电量累加 */
    @Transactional
    public void addCumulativeStats(Long pileId, double powerKwh, long durationMinutes) {
        pileRepository.findById(pileId).ifPresent(p -> {
            p.setCumulativeChargeCount(p.getCumulativeChargeCount() + 1);
            p.setCumulativeChargeTimeMinutes(p.getCumulativeChargeTimeMinutes() + durationMinutes);
            p.setCumulativeChargePower(p.getCumulativeChargePower() + powerKwh);
            pileRepository.save(p);
        });
    }

    /** 获取某桩等候车辆详情：用户ID、电池容量、请求电量、排队时长 */
    public List<Map<String, Object>> getWaitingVehicles(Long pileId) {
        List<PileQueue> queue = pileQueueRepository.findByPileIdOrderByPositionAsc(pileId);

        return queue.stream().map(pq -> {
            ChargingRequest req = pq.getRequest();
            Vehicle vehicle = req.getVehicle();
            User user = req.getSubmitter();

            Map<String, Object> info = new LinkedHashMap<>();
            info.put("userId", user.getId());
            info.put("userName", user.getName());
            info.put("plateNumber", vehicle.getPlateNumber());
            info.put("batteryCapacity", vehicle.getBatteryCapacity());
            info.put("requestedKwh", req.getRequestedKwh());
            info.put("position", pq.getPosition());
            info.put("queueNumber", req.getQueueNumber());
            info.put("waitMinutes", pq.getEstimatedWaitMinutes());
            info.put("joinedAt", pq.getJoinedAt());

            // 实际排队时长
            if (pq.getJoinedAt() != null) {
                long actualWaitMin = Duration.between(pq.getJoinedAt(), timeProvider.getNow()).toMinutes();
                info.put("actualWaitMinutes", actualWaitMin);
            }

            return info;
        }).collect(Collectors.toList());
    }
}
