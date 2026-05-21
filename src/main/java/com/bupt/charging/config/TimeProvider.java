package com.bupt.charging.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Component
public class TimeProvider {

    private static final AtomicReference<TimeProvider> INSTANCE = new AtomicReference<>();

    @Value("${simulation.time-scale:1}")
    private double configuredScale;

    @Value("${simulation.epoch:06:00}")
    private String configuredEpoch;

    private volatile boolean running = false;
    private volatile LocalDateTime epoch;
    private volatile double timeScale = 1.0;
    private volatile LocalDateTime anchorReal;
    private volatile LocalDateTime anchorSim;

    public TimeProvider() {
        INSTANCE.set(this);
    }

    @PostConstruct
    public void init() {
        if (configuredScale > 1.0) {
            LocalTime lt = LocalTime.parse(configuredEpoch);
            LocalDateTime epochDt = LocalDateTime.of(LocalDateTime.now().toLocalDate(), lt);
            if (lt.isAfter(LocalTime.now())) {
                epochDt = epochDt.minusDays(1);
            }
            startSimulation(epochDt, configuredScale);
        }
    }

    public static LocalDateTime now() {
        TimeProvider tp = INSTANCE.get();
        return tp != null ? tp.getNow() : LocalDateTime.now();
    }

    public LocalDateTime getNow() {
        if (!running) {
            return LocalDateTime.now();
        }
        long elapsedMs = Duration.between(anchorReal, LocalDateTime.now()).toMillis();
        long simMs = (long) (elapsedMs * timeScale);
        return anchorSim.plusNanos(simMs * 1_000_000);
    }

    public void startSimulation(LocalDateTime epoch, double scale) {
        if (scale < 1.0) {
            throw new IllegalArgumentException("倍速不能小于 1");
        }
        if (!running) {
            this.epoch = epoch;
            this.running = true;
            this.timeScale = scale;
            this.anchorReal = LocalDateTime.now();
            this.anchorSim = epoch;
        } else {
            LocalDateTime currentSim = getNow();
            this.epoch = epoch;
            this.timeScale = scale;
            this.anchorReal = LocalDateTime.now();
            this.anchorSim = currentSim;
        }
        log.info("时间模拟已启动: epoch={}, scale={}x", epoch, scale);
    }

    public void setTimeScale(double scale) {
        if (!running) {
            this.timeScale = scale;
            return;
        }
        if (scale < 1.0) {
            throw new IllegalArgumentException("倍速不能小于 1");
        }
        LocalDateTime currentSim = getNow();
        this.timeScale = scale;
        this.anchorReal = LocalDateTime.now();
        this.anchorSim = currentSim;
        log.info("时间倍速切换至: {}x", scale);
    }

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

    public TimeStatus getStatus() {
        LocalDateTime now = getNow();
        return new TimeStatus(running, timeScale, epoch, now, anchorSim,
                running ? Duration.between(epoch, now) : null);
    }

    public record TimeStatus(
            boolean running,
            double timeScale,
            LocalDateTime epoch,
            LocalDateTime currentTime,
            LocalDateTime anchorSim,
            Duration elapsedSinceEpoch
    ) {}
}
