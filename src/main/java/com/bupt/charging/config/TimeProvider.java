package com.bupt.charging.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 时间提供者 — 支持时间倍速模拟
 * <p>
 * 默认 1x（真实时间）。管理员可启动模拟模式：
 * <ul>
 *   <li>设定纪元起始时间（如 06:00）</li>
 *   <li>设定倍速（如 10x，则 1 秒真实时间 = 10 秒模拟时间）</li>
 * </ul>
 * 切换倍速时不跳变：记录当前模拟位置，重新锚定。
 * <p>
 * 通过静态方法 {@link #now()} 供 JPA 实体等非 Spring 管理的类使用。
 */
@Slf4j
@Component
public class TimeProvider {

    private static final AtomicReference<TimeProvider> INSTANCE = new AtomicReference<>();

    private volatile boolean running = false;
    private volatile LocalDateTime epoch;
    private volatile double timeScale = 1.0;
    private volatile LocalDateTime anchorReal;
    private volatile LocalDateTime anchorSim;

    public TimeProvider() {
        INSTANCE.set(this);
    }

    // ==================== 公共 API ====================

    /**
     * 静态访问入口 — 供 BaseEntity 等非 Spring 管理的类调用
     */
    public static LocalDateTime now() {
        TimeProvider tp = INSTANCE.get();
        return tp != null ? tp.getNow() : LocalDateTime.now();
    }

    /**
     * 获取当前时间（模拟模式返回虚拟时间，否则返回真实时间）
     */
    public LocalDateTime getNow() {
        if (!running) {
            return LocalDateTime.now();
        }
        long elapsedMs = Duration.between(anchorReal, LocalDateTime.now()).toMillis();
        long simMs = (long) (elapsedMs * timeScale);
        return anchorSim.plusNanos(simMs * 1_000_000);
    }

    /**
     * 启动模拟
     *
     * @param epoch 模拟纪元起始（如 LocalDateTime.of(today, LocalTime.of(6, 0))）
     * @param scale 倍速（≥1）
     */
    public void startSimulation(LocalDateTime epoch, double scale) {
        if (scale < 1.0) {
            throw new IllegalArgumentException("倍速不能小于 1");
        }
        if (!running) {
            // 冷启动
            this.epoch = epoch;
            this.running = true;
            this.timeScale = scale;
            this.anchorReal = LocalDateTime.now();
            this.anchorSim = epoch;
        } else {
            // 已运行中 → 重新设置纪元并重锚
            LocalDateTime currentSim = getNow();
            this.epoch = epoch;
            this.timeScale = scale;
            this.anchorReal = LocalDateTime.now();
            this.anchorSim = currentSim; // 保持时间连续
        }
        log.info("时间模拟已启动: epoch={}, scale={}x", epoch, scale);
    }

    /**
     * 更改倍速（不改变纪元，保持当前时间连续）
     */
    public void setTimeScale(double scale) {
        if (!running) {
            this.timeScale = scale;
            return;
        }
        if (scale < 1.0) {
            throw new IllegalArgumentException("倍速不能小于 1");
        }
        // 保持当前模拟时间连续：重新锚定
        LocalDateTime currentSim = getNow();
        this.timeScale = scale;
        this.anchorReal = LocalDateTime.now();
        this.anchorSim = currentSim;
        log.info("时间倍速切换至: {}x", scale);
    }

    /**
     * 停止模拟，恢复真实时间
     */
    public void stopSimulation() {
        this.running = false;
        this.timeScale = 1.0;
        log.info("时间模拟已停止，恢复真实时间");
    }

    public boolean isRunning() {
        return running;
    }

    public double getTimeScale() {
        return timeScale;
    }

    public LocalDateTime getEpoch() {
        return epoch;
    }

    public LocalDateTime getAnchorSim() {
        return anchorSim;
    }

    /**
     * 返回当前状态快照
     */
    public TimeStatus getStatus() {
        LocalDateTime now = getNow();
        return new TimeStatus(running, timeScale, epoch, now, anchorSim,
                running ? Duration.between(epoch, now) : null);
    }

    // ==================== 值对象 ====================

    public record TimeStatus(
            boolean running,
            double timeScale,
            LocalDateTime epoch,
            LocalDateTime currentTime,
            LocalDateTime anchorSim,
            Duration elapsedSinceEpoch
    ) {}
}
