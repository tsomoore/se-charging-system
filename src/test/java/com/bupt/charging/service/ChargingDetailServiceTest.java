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
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * ChargingDetailService 单元测试 — 充电详单生成与查询
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ChargingDetailService — 充电详单服务")
class ChargingDetailServiceTest {

    @Mock private ChargingDetailRepository detailRepository;

    @InjectMocks
    private ChargingDetailService chargingDetailService;

    private ChargingSession session;
    private ChargingPile pile;
    private ChargingRequest request;
    private Bill bill;
    private BillItem chargingItem;
    private BillItem serviceItem;
    private User owner;
    private ChargingDetail detail;

    @BeforeEach
    void setUp() {
        owner = new User();
        owner.setId(10L);
        owner.setName("张三");

        pile = new ChargingPile();
        pile.setId(1L);
        pile.setPileNumber("P01");
        pile.setType(PileType.FAST);

        request = new ChargingRequest();
        request.setId(1L);
        request.setRequestNumber("REQ-001");

        session = new ChargingSession();
        session.setId(1L);
        session.setSessionNumber("SES-001");
        session.setPile(pile);
        session.setRequest(request);
        session.setEnergyConsumed(30.0);
        session.setActualDurationMinutes(60);
        session.setStartTime(LocalDateTime.now().minusMinutes(60));
        session.setEndTime(LocalDateTime.now());

        chargingItem = new BillItem();
        chargingItem.setId(1L);
        chargingItem.setItemType(BillItemType.CHARGING_FEE);
        chargingItem.setAmount(30.0);
        chargingItem.setDescription("充电费用");

        serviceItem = new BillItem();
        serviceItem.setId(2L);
        serviceItem.setItemType(BillItemType.SERVICE_FEE);
        serviceItem.setAmount(24.0);
        serviceItem.setDescription("服务费用");

        bill = new Bill();
        bill.setId(1L);
        bill.setBillNumber("BIL-001");
        bill.setSession(session);
        bill.setItems(new ArrayList<>(List.of(chargingItem, serviceItem)));

        detail = new ChargingDetail();
        detail.setId(1L);
        detail.setDetailNumber("DTL-001");
        detail.setGeneratedAt(LocalDateTime.now());
        detail.setSession(session);
        detail.setPileNumber("P01");
        detail.setEnergyConsumed(30.0);
        detail.setDurationMinutes(60);
        detail.setChargingFee(30.0);
        detail.setServiceFee(24.0);
        detail.setTotalFee(54.0);
        detail.setEndType(ChargingDetail.DetailEndType.NORMAL);
    }

    // ==================== generateDetail ====================

    @Test
    @DisplayName("生成详单 — 有账单费用时正确拆分")
    void testGenerateDetail_WithBillItems_CalculatesFees() {
        when(detailRepository.save(any(ChargingDetail.class))).thenAnswer(inv -> inv.getArgument(0));

        ChargingDetail result = chargingDetailService.generateDetail(
                session, bill, ChargingDetail.DetailEndType.NORMAL);

        assertThat(result.getChargingFee()).isEqualTo(30.0);
        assertThat(result.getServiceFee()).isEqualTo(24.0);
        assertThat(result.getTotalFee()).isCloseTo(54.0, within(0.01));
        assertThat(result.getEndType()).isEqualTo(ChargingDetail.DetailEndType.NORMAL);
        assertThat(result.getRequestNumber()).isEqualTo("REQ-001");
    }

    @Test
    @DisplayName("生成详单 — 账单为 null 时费用为 0")
    void testGenerateDetail_NoBill_ZeroFee() {
        when(detailRepository.save(any(ChargingDetail.class))).thenAnswer(inv -> inv.getArgument(0));

        ChargingDetail result = chargingDetailService.generateDetail(
                session, null, ChargingDetail.DetailEndType.USER_END);

        assertThat(result.getChargingFee()).isZero();
        assertThat(result.getServiceFee()).isZero();
        assertThat(result.getTotalFee()).isZero();
    }

    @Test
    @DisplayName("生成详单 — 账单无明细时费用为 0")
    void testGenerateDetail_BillNoItems_ZeroFee() {
        bill.setItems(new ArrayList<>());
        when(detailRepository.save(any(ChargingDetail.class))).thenAnswer(inv -> inv.getArgument(0));

        ChargingDetail result = chargingDetailService.generateDetail(
                session, bill, ChargingDetail.DetailEndType.NORMAL);

        assertThat(result.getChargingFee()).isZero();
        assertThat(result.getServiceFee()).isZero();
    }

    @Test
    @DisplayName("生成详单 — request为null时请求编号为null")
    void testGenerateDetail_NoRequest_RequestNumberNull() {
        session.setRequest(null);
        when(detailRepository.save(any(ChargingDetail.class))).thenAnswer(inv -> inv.getArgument(0));

        ChargingDetail result = chargingDetailService.generateDetail(
                session, bill, ChargingDetail.DetailEndType.FAULT);

        assertThat(result.getRequestNumber()).isNull();
    }

    @Test
    @DisplayName("生成详单 — energyConsumed为null时取0")
    void testGenerateDetail_NullEnergy_DefaultsToZero() {
        session.setEnergyConsumed(null);
        when(detailRepository.save(any(ChargingDetail.class))).thenAnswer(inv -> inv.getArgument(0));

        ChargingDetail result = chargingDetailService.generateDetail(
                session, bill, ChargingDetail.DetailEndType.NORMAL);

        assertThat(result.getEnergyConsumed()).isZero();
    }

    @Test
    @DisplayName("生成详单 — endTime为null时取当前时间")
    void testGenerateDetail_NullEndTime_UsesNow() {
        session.setEndTime(null);
        when(detailRepository.save(any(ChargingDetail.class))).thenAnswer(inv -> inv.getArgument(0));

        ChargingDetail result = chargingDetailService.generateDetail(
                session, bill, ChargingDetail.DetailEndType.NORMAL);

        assertThat(result.getEndTime()).isNotNull();
    }

    // ==================== findByOwner ====================

    @Test
    @DisplayName("按车主查询 — 找到返回详单列表")
    void testFindByOwner_Found_ReturnsList() {
        when(detailRepository.findBySession_Vehicle_Owner_IdOrderByGeneratedAtDesc(owner.getId()))
                .thenReturn(List.of(detail));

        assertThat(chargingDetailService.findByOwner(owner.getId())).hasSize(1);
    }

    @Test
    @DisplayName("按车主查询 — 无记录返回空列表")
    void testFindByOwner_NoDetails_ReturnsEmpty() {
        when(detailRepository.findBySession_Vehicle_Owner_IdOrderByGeneratedAtDesc(99L))
                .thenReturn(List.of());

        assertThat(chargingDetailService.findByOwner(99L)).isEmpty();
    }

    // ==================== findByTimeRange ====================

    @Test
    @DisplayName("按时间范围查询 — 找到返回记录")
    void testFindByTimeRange_Found_ReturnsList() {
        LocalDateTime start = LocalDateTime.now().minusDays(1);
        LocalDateTime end = LocalDateTime.now();
        when(detailRepository.findByGeneratedAtBetweenOrderByGeneratedAtDesc(start, end))
                .thenReturn(List.of(detail));

        assertThat(chargingDetailService.findByTimeRange(start, end)).hasSize(1);
    }

    // ==================== findByPileAndTimeRange ====================

    @Test
    @DisplayName("按桩和时间查询 — 找到返回记录")
    void testFindByPileAndTimeRange_Found_ReturnsList() {
        LocalDateTime start = LocalDateTime.now().minusDays(1);
        LocalDateTime end = LocalDateTime.now();
        when(detailRepository.findBySession_Pile_IdAndGeneratedAtBetween(
                pile.getId(), start, end)).thenReturn(List.of(detail));

        assertThat(chargingDetailService.findByPileAndTimeRange(pile.getId(), start, end)).hasSize(1);
    }

    // ==================== countByPileAndTimeRange ====================

    @Test
    @DisplayName("按桩和时间统计 — 返回正确计数")
    void testCountByPileAndTimeRange_ReturnsCount() {
        LocalDateTime start = LocalDateTime.now().minusDays(1);
        LocalDateTime end = LocalDateTime.now();
        when(detailRepository.countBySession_Pile_IdAndGeneratedAtBetween(
                pile.getId(), start, end)).thenReturn(5L);

        assertThat(chargingDetailService.countByPileAndTimeRange(pile.getId(), start, end)).isEqualTo(5L);
    }
}
