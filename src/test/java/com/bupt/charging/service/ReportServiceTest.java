package com.bupt.charging.service;

import com.bupt.charging.entity.*;
import com.bupt.charging.repository.ChargingDetailRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * ReportService 单元测试 — 日/周/月报表
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ReportService — 报表统计服务")
class ReportServiceTest {

    @Mock private ChargingDetailRepository detailRepository;
    @Mock private PileService pileService;

    @InjectMocks
    private ReportService reportService;

    private ChargingPile fastPile;
    private ChargingPile slowPile;
    private ChargingDetail detail1;
    private ChargingDetail detail2;

    @BeforeEach
    void setUp() {
        fastPile = new ChargingPile();
        fastPile.setId(1L);
        fastPile.setPileNumber("P01");
        fastPile.setType(PileType.FAST);

        slowPile = new ChargingPile();
        slowPile.setId(2L);
        slowPile.setPileNumber("P02");
        slowPile.setType(PileType.SLOW);

        detail1 = new ChargingDetail();
        detail1.setId(1L);
        detail1.setPileNumber("P01");
        detail1.setDurationMinutes(60);
        detail1.setEnergyConsumed(30.0);
        detail1.setChargingFee(30.0);
        detail1.setServiceFee(24.0);
        detail1.setTotalFee(54.0);

        detail2 = new ChargingDetail();
        detail2.setId(2L);
        detail2.setPileNumber("P02");
        detail2.setDurationMinutes(30);
        detail2.setEnergyConsumed(10.0);
        detail2.setChargingFee(10.0);
        detail2.setServiceFee(8.0);
        detail2.setTotalFee(18.0);
    }

    // ==================== dailyReport ====================

    @Test
    @DisplayName("日报表 — 无充电桩返回空")
    void testDailyReport_NoPiles_EmptyReport() {
        when(pileService.listAll()).thenReturn(List.of());

        ReportService.ReportResult result = reportService.dailyReport();

        assertThat(result.title).isEqualTo("日报表");
        assertThat(result.piles).isEmpty();
        assertThat(result.totalFee).isZero();
        assertThat(result.totalCount).isZero();
    }

    @Test
    @DisplayName("日报表 — 单个桩有数据")
    void testDailyReport_SinglePile_CalculatesStats() {
        when(pileService.listAll()).thenReturn(List.of(fastPile));
        when(detailRepository.findBySession_Pile_IdAndGeneratedAtBetween(
                eq(fastPile.getId()), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(detail1));

        ReportService.ReportResult result = reportService.dailyReport();

        assertThat(result.piles).hasSize(1);
        ReportService.PileReport pr = result.piles.get(0);
        assertThat(pr.pileNumber).isEqualTo("P01");
        assertThat(pr.chargeCount).isEqualTo(1);
        assertThat(pr.totalMinutes).isEqualTo(60);
        assertThat(pr.totalEnergy).isCloseTo(30.0, within(0.01));
        assertThat(pr.chargingFee).isCloseTo(30.0, within(0.01));
        assertThat(pr.serviceFee).isCloseTo(24.0, within(0.01));
        assertThat(pr.totalFee).isCloseTo(54.0, within(0.01));
        assertThat(result.totalFee).isCloseTo(54.0, within(0.01));
        assertThat(result.totalCount).isEqualTo(1);
    }

    @Test
    @DisplayName("日报表 — 两个桩分别统计")
    void testDailyReport_TwoPiles_Aggregated() {
        when(pileService.listAll()).thenReturn(List.of(fastPile, slowPile));
        when(detailRepository.findBySession_Pile_IdAndGeneratedAtBetween(
                eq(fastPile.getId()), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(detail1));
        when(detailRepository.findBySession_Pile_IdAndGeneratedAtBetween(
                eq(slowPile.getId()), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(detail2));

        ReportService.ReportResult result = reportService.dailyReport();

        assertThat(result.piles).hasSize(2);
        assertThat(result.totalFee).isCloseTo(72.0, within(0.01));
        assertThat(result.totalCount).isEqualTo(2);
    }

    // ==================== weeklyReport ====================

    @Test
    @DisplayName("周报表 — 无数据返回空报表")
    void testWeeklyReport_NoPiles_EmptyReport() {
        when(pileService.listAll()).thenReturn(List.of());

        ReportService.ReportResult result = reportService.weeklyReport();

        assertThat(result.title).isEqualTo("周报表");
        assertThat(result.piles).isEmpty();
    }

    // ==================== monthlyReport ====================

    @Test
    @DisplayName("月报表 — 无数据返回空报表")
    void testMonthlyReport_NoPiles_EmptyReport() {
        when(pileService.listAll()).thenReturn(List.of());

        ReportService.ReportResult result = reportService.monthlyReport();

        assertThat(result.title).isEqualTo("月报表");
        assertThat(result.piles).isEmpty();
    }

    // ==================== 边界：桩无数据 ====================

    @Test
    @DisplayName("报表 — 桩无充电数据返回0")
    void testBuildReport_PileNoDetails_ZeroStats() {
        when(pileService.listAll()).thenReturn(List.of(fastPile));
        when(detailRepository.findBySession_Pile_IdAndGeneratedAtBetween(
                eq(fastPile.getId()), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of());

        ReportService.ReportResult result = reportService.dailyReport();

        assertThat(result.piles).hasSize(1);
        ReportService.PileReport pr = result.piles.get(0);
        assertThat(pr.chargeCount).isZero();
        assertThat(pr.totalFee).isZero();
    }
}
