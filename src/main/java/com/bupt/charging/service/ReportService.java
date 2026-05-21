package com.bupt.charging.service;

import com.bupt.charging.config.TimeProvider;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.ChargingDetailRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/**
 * 报表服务 — 管理员日/周/月统计报表
 * 需求：时间(日/周/月)、桩编号、累计次数、累计时长、累计电量、充电费、服务费、总费用
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private final ChargingDetailRepository detailRepository;
    private final PileService pileService;
    private final TimeProvider timeProvider;

    public ReportResult createReport(String timeRange) {
        LocalDate today = timeProvider.getNow().toLocalDate();
        return switch (timeRange) {
            case "day" -> buildReport("日报表", today.atStartOfDay(), today.atTime(LocalTime.MAX));
            case "week" -> buildReport("周报表",
                    today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay(),
                    today.atTime(LocalTime.MAX));
            case "month" -> buildReport("月报表",
                    today.withDayOfMonth(1).atStartOfDay(),
                    today.atTime(LocalTime.MAX));
            default -> throw new IllegalArgumentException("timeRange must be day/week/month");
        };
    }

    public ReportResult dailyReport() {
        LocalDate today = timeProvider.getNow().toLocalDate();
        LocalDateTime start = today.atStartOfDay();
        LocalDateTime end = today.atTime(LocalTime.MAX);
        return buildReport("日报表", start, end);
    }

    public ReportResult weeklyReport() {
        LocalDate today = timeProvider.getNow().toLocalDate();
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDateTime start = monday.atStartOfDay();
        LocalDateTime end = today.atTime(LocalTime.MAX);
        return buildReport("周报表", start, end);
    }

    public ReportResult monthlyReport() {
        LocalDate today = timeProvider.getNow().toLocalDate();
        LocalDate firstDay = today.withDayOfMonth(1);
        LocalDateTime start = firstDay.atStartOfDay();
        LocalDateTime end = today.atTime(LocalTime.MAX);
        return buildReport("月报表", start, end);
    }

    // ======== 内部方法 ========

    private ReportResult buildReport(String title, LocalDateTime start, LocalDateTime end) {
        List<ChargingPile> piles = pileService.listAll();
        List<PileReport> pileReports = new ArrayList<>();
        double grandTotalFee = 0.0;
        long grandTotalCount = 0;

        for (ChargingPile pile : piles) {
            List<ChargingDetail> details = detailRepository
                    .findBySession_Pile_IdAndGeneratedAtBetween(pile.getId(), start, end);

            long count = details.size();
            int totalMinutes = details.stream().mapToInt(ChargingDetail::getDurationMinutes).sum();
            double totalEnergy = details.stream().mapToDouble(ChargingDetail::getEnergyConsumed).sum();
            double totalChargingFee = details.stream().mapToDouble(ChargingDetail::getChargingFee).sum();
            double totalServiceFee = details.stream().mapToDouble(ChargingDetail::getServiceFee).sum();
            double totalFee = totalChargingFee + totalServiceFee;

            pileReports.add(new PileReport(
                    pile.getPileNumber(), pile.getType(),
                    count, totalMinutes, Math.round(totalEnergy * 100.0) / 100.0,
                    Math.round(totalChargingFee * 100.0) / 100.0,
                    Math.round(totalServiceFee * 100.0) / 100.0,
                    Math.round(totalFee * 100.0) / 100.0
            ));
            grandTotalCount += count;
            grandTotalFee += totalFee;
        }

        return new ReportResult(title, start, end, pileReports, grandTotalCount,
                Math.round(grandTotalFee * 100.0) / 100.0);
    }

    // ======== 数据类 ========

    public static class PileReport {
        public String pileNumber;
        public PileType pileType;
        public long chargeCount;
        public int totalMinutes;
        public double totalEnergy;
        public double chargingFee;
        public double serviceFee;
        public double totalFee;

        public PileReport(String pileNumber, PileType pileType, long chargeCount,
                          int totalMinutes, double totalEnergy, double chargingFee,
                          double serviceFee, double totalFee) {
            this.pileNumber = pileNumber;
            this.pileType = pileType;
            this.chargeCount = chargeCount;
            this.totalMinutes = totalMinutes;
            this.totalEnergy = totalEnergy;
            this.chargingFee = chargingFee;
            this.serviceFee = serviceFee;
            this.totalFee = totalFee;
        }
    }

    public static class ReportResult {
        public String title;
        public LocalDateTime startTime;
        public LocalDateTime endTime;
        public List<PileReport> piles;
        public long totalCount;
        public double totalFee;

        public ReportResult(String title, LocalDateTime startTime, LocalDateTime endTime,
                            List<PileReport> piles, long totalCount, double totalFee) {
            this.title = title;
            this.startTime = startTime;
            this.endTime = endTime;
            this.piles = piles;
            this.totalCount = totalCount;
            this.totalFee = totalFee;
        }
    }
}
