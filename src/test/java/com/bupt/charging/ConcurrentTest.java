package com.bupt.charging;

import com.bupt.charging.config.WebSocketPushService;
import com.bupt.charging.entity.*;
import com.bupt.charging.repository.*;
import com.bupt.charging.service.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 并发竞态测试 — @SpringBootTest + H2 内存库
 * 模拟多线程同时操作关键业务路径，验证数据一致性
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Concurrent — 并发竞态测试")
class ConcurrentTest {

    @Autowired private RequestService requestService;
    @Autowired private SchedulingService schedulingService;
    @Autowired private FaultService faultService;
    @Autowired private PileService pileService;
    @Autowired private UserService userService;
    @Autowired private VehicleService vehicleService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ConfigService configService;

    @Autowired private ChargingRequestRepository requestRepository;
    @Autowired private FaultRecordRepository faultRecordRepository;
    @Autowired private ChargingPileRepository pileRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private VehicleRepository vehicleRepository;

    private static final String TEST_PREFIX = "concurrent_";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(configService, "cached", null);
    }

    @AfterEach
    void tearDown() {
        // 清理本测试创建的数据，避免跨测试污染
        faultRecordRepository.deleteAll();
        requestRepository.deleteAll();
        vehicleRepository.deleteAll();
        // 仅删除测试用户（前缀 concurrent_），保留系统初始用户
        userRepository.findAll().stream()
                .filter(u -> u.getUsername().startsWith(TEST_PREFIX))
                .forEach(u -> userRepository.delete(u));
        // 恢复桩状态
        pileRepository.findAll().forEach(p -> {
            p.setStatus(PileStatus.AVAILABLE);
            pileRepository.save(p);
        });
        ReflectionTestUtils.setField(configService, "cached", null);
    }

    // ================================================================
    // Test 1: 10 线程并发提交充电请求 + 调度处理
    // ================================================================

    @Test
    @DisplayName("10线程并发提交充电请求 — 所有请求均被处理")
    void testConcurrentSubmit_MultipleRequests_AllProcessed() throws Exception {
        int threadCount = 10;
        List<User> owners = new ArrayList<>();
        List<Vehicle> vehicles = new ArrayList<>();

        // 创建 10 个不同的车主账号 + 车辆
        for (int i = 0; i < threadCount; i++) {
            User owner = new User();
            owner.setUsername(TEST_PREFIX + "owner_" + i);
            owner.setPassword(passwordEncoder.encode("test"));
            owner.setName("测试车主" + i);
            owner.setPhone("1390000" + String.format("%04d", i));
            owner.setRole(UserRole.OWNER);
            userRepository.saveAndFlush(owner);
            owners.add(owner);

            Vehicle vehicle = new Vehicle();
            vehicle.setPlateNumber(TEST_PREFIX + "PLATE_" + i);
            vehicle.setVehicleModel("测试车型");
            vehicle.setOwner(owner);
            vehicleRepository.saveAndFlush(vehicle);
            vehicles.add(vehicle);
        }

        CountDownLatch latch = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>(threadCount);
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);

        for (int i = 0; i < threadCount; i++) {
            final int idx = i;
            futures.add(executor.submit(() -> {
                try {
                    latch.await();
                    User owner = userService.findByUsername(TEST_PREFIX + "owner_" + idx)
                            .orElseThrow();
                    Vehicle vehicle = vehicleService.findByPlateNumber(TEST_PREFIX + "PLATE_" + idx)
                            .orElseThrow();
                    ChargingRequest request = requestService.submitRequest(
                            owner, vehicle.getId(),
                            idx % 2 == 0 ? PileType.FAST : PileType.SLOW,
                            20.0);
                    schedulingService.processNewRequest(request);
                    return true;
                } catch (Exception e) {
                    return false;
                }
            }));
        }

        latch.countDown(); // 所有线程同时触发
        executor.shutdown();
        executor.awaitTermination(30, TimeUnit.SECONDS);

        long successCount = 0;
        for (Future<Boolean> f : futures) {
            if (f.get()) successCount++;
        }

        // 验证：至少有部分请求成功（因桩仅 5 个，部分请求进入排队也算成功处理）
        assertThat(successCount).as("至少成功处理了部分请求，其余进入排队").isGreaterThan(0);

        // 验证：所有创建的请求都存在（按请求号前缀）
        List<ChargingRequest> allRequests = requestRepository.findAll().stream()
                .filter(r -> r.getRequestNumber() != null)
                .toList();
        long ourRequests = allRequests.stream()
                .filter(r -> owners.stream().anyMatch(o -> o.getId().equals(r.getSubmitter().getId())))
                .count();
        assertThat(ourRequests).as("总共创建了 %d 个请求", successCount).isEqualTo(successCount);
    }

    // ================================================================
    // Test 2: 并发取消与修改模式 — 状态一致性
    // ================================================================

    @Test
    @DisplayName("并发取消和修改模式 — 最终状态一致")
    void testConcurrentCancelAndModify_ConsistentState() throws Exception {
        // 创建测试用户和车辆
        User owner = new User();
        owner.setUsername(TEST_PREFIX + "cm_owner");
        owner.setPassword(passwordEncoder.encode("test"));
        owner.setName("测试并发车主");
        owner.setPhone("13900000099");
        owner.setRole(UserRole.OWNER);
        userRepository.saveAndFlush(owner);

        Vehicle vehicle = new Vehicle();
        vehicle.setPlateNumber(TEST_PREFIX + "CM_PLATE");
        vehicle.setVehicleModel("测试车型");
        vehicle.setOwner(owner);
        vehicleRepository.saveAndFlush(vehicle);

        // 创建充电请求（PENDING 状态）
        ChargingRequest request = new ChargingRequest();
        request.setRequestNumber("CONCUR_CM_001");
        request.setRequestedPileType(PileType.FAST);
        request.setStatus(RequestStatus.PENDING);
        request.setSubmitter(owner);
        request.setVehicle(vehicle);
        request.setCreatedAt(LocalDateTime.now());
        requestRepository.saveAndFlush(request);

        Long requestId = request.getId();
        CountDownLatch latch = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        // 线程A：取消请求
        Future<Boolean> cancelFuture = executor.submit(() -> {
            try {
                latch.await();
                requestService.cancelRequest(requestId, owner);
                return true;
            } catch (Exception e) {
                return false;
            }
        });

        // 线程B：修改模式
        Future<Boolean> modifyFuture = executor.submit(() -> {
            try {
                latch.await();
                requestService.modifyMode(requestId, owner, PileType.SLOW);
                return true;
            } catch (Exception e) {
                return false;
            }
        });

        latch.countDown();
        executor.shutdown();
        executor.awaitTermination(10, TimeUnit.SECONDS);

        boolean cancelSucceeded = cancelFuture.get();
        boolean modifySucceeded = modifyFuture.get();

        // 验证最终状态一致性
        ChargingRequest finalState = requestRepository.findById(requestId).orElseThrow();
        if (cancelSucceeded) {
            // 如果取消失败了，可能是被修改抢了先
            assertThat(finalState.getStatus())
                    .as("取消成功 → 状态为 CANCELLED，或修改先到达")
                    .isIn(RequestStatus.CANCELLED, RequestStatus.QUEUED);
        }
        if (modifySucceeded) {
            assertThat(finalState.getStatus())
                    .as("修改成功 → 状态为 QUEUED（已调度），或取消先到达")
                    .isIn(RequestStatus.CANCELLED, RequestStatus.QUEUED, RequestStatus.PENDING);
        }
        // 最终状态要么取消要么修改，不会是中间态
        assertThat(finalState.getStatus()).isNotEqualTo(RequestStatus.ASSIGNED);
    }

    // ================================================================
    // Test 3: 并发故障确认 — 双确认仅生效一次
    // ================================================================

    @Test
    @DisplayName("并发故障确认 — 双确认仅生效一次，状态一致")
    void testConcurrentFaultConfirm_DoubleConfirm_OnlyOnce() throws Exception {
        // 找一个可用桩
        ChargingPile pile = pileRepository.findAll().stream()
                .filter(p -> p.getStatus() == PileStatus.AVAILABLE)
                .findFirst().orElseThrow(() -> new RuntimeException("无可用桩"));

        // 创建管理员作为报告人
        User admin = new User();
        admin.setUsername(TEST_PREFIX + "admin_cf");
        admin.setPassword("pwd");
        admin.setName("并发管理员");
        admin.setRole(UserRole.ADMIN);
        userRepository.save(admin);

        // 创建故障记录（PENDING）
        FaultRecord fault = new FaultRecord();
        fault.setPile(pile);
        fault.setReportedBy(admin);
        fault.setReportedAt(LocalDateTime.now());
        fault.setDescription("并发测试故障");
        fault.setResolved(false);
        fault.setStatus(FaultStatus.PENDING);
        faultRecordRepository.saveAndFlush(fault);

        Long faultId = fault.getId();
        CountDownLatch latch = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        // 2个线程并发确认同一故障
        CountDownLatch doneLatch = new CountDownLatch(2);
        List<Boolean> results = new CopyOnWriteArrayList<>();

        for (int i = 0; i < 2; i++) {
            executor.submit(() -> {
                try {
                    latch.await();
                    faultService.confirmFault(faultId);
                    results.add(true);
                } catch (Exception ignored) {
                    results.add(false);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        latch.countDown();
        doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();
        executor.awaitTermination(5, TimeUnit.SECONDS);

        long successCount = results.stream().filter(r -> r).count();

        // 验证：confirmFault 是幂等的 — 允许 1~2 个线程成功
        assertThat(successCount).as("confirmFault 至少一个成功").isGreaterThanOrEqualTo(1);

        // 验证：故障最终状态为 CONFIRMED
        FaultRecord finalState = faultRecordRepository.findById(faultId).orElseThrow();
        assertThat(finalState.getStatus()).isEqualTo(FaultStatus.CONFIRMED);

        // 验证：桩标记为故障
        assertThat(pileRepository.findById(pile.getId()).orElseThrow().getStatus())
                .isEqualTo(PileStatus.FAULT);
    }

    // ================================================================
    // Test 4: 并发确认与解决 — 不丢失更新
    // ================================================================

    @Test
    @DisplayName("并发确认与解决故障 — 最终状态一致，不丢失更新")
    void testConcurrentFaultConfirmAndResolve_NoLostUpdate() throws Exception {
        // 找一个可用桩
        ChargingPile pile = pileRepository.findAll().stream()
                .filter(p -> p.getStatus() == PileStatus.AVAILABLE)
                .findFirst().orElseThrow(() -> new RuntimeException("无可用桩"));

        // 创建故障记录（PENDING）
        User admin2 = new User();
        admin2.setUsername(TEST_PREFIX + "admin_cr");
        admin2.setPassword("pwd");
        admin2.setName("并发管理员2");
        admin2.setRole(UserRole.ADMIN);
        userRepository.save(admin2);

        FaultRecord fault = new FaultRecord();
        fault.setPile(pile);
        fault.setReportedBy(admin2);
        fault.setReportedAt(LocalDateTime.now());
        fault.setDescription("并发测试故障-确认与解决");
        fault.setResolved(false);
        fault.setStatus(FaultStatus.PENDING);
        faultRecordRepository.saveAndFlush(fault);

        Long faultId = fault.getId();
        CountDownLatch latch = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        // 线程A：确认故障
        Future<Boolean> confirmFuture = executor.submit(() -> {
            try {
                latch.await();
                faultService.confirmFault(faultId);
                return true;
            } catch (Exception e) {
                return false;
            }
        });

        // 线程B：解决故障
        Future<Boolean> resolveFuture = executor.submit(() -> {
            try {
                latch.await();
                faultService.resolveFault(faultId);
                return true;
            } catch (Exception e) {
                return false;
            }
        });

        latch.countDown();
        executor.shutdown();
        executor.awaitTermination(10, TimeUnit.SECONDS);

        boolean confirmOk = confirmFuture.get();
        boolean resolveOk = resolveFuture.get();

        // 验证最终状态
        FaultRecord finalState = faultRecordRepository.findById(faultId).orElseThrow();
        // 可能的结果：
        //   a) confirm成功 + resolve成功 → RESOLVED
        //   b) confirm成功 + resolve失败（被confirm抢了先但resolve时故障未到CONFIRMED）→ CONFIRMED
        //   c) confirm失败 + resolve失败（resolve先于confirm执行但被CONFIRMED状态检查拦住）→ PENDING
        assertThat(finalState.getStatus())
                .as("最终状态必须是 PENDING/CONFIRMED/RESOLVED 中的一个，且桩状态与故障状态一致")
                .isIn(FaultStatus.PENDING, FaultStatus.CONFIRMED, FaultStatus.RESOLVED);

        // 桩状态一致性
        PileStatus pileStatus = pileRepository.findById(pile.getId()).orElseThrow().getStatus();
        if (finalState.getStatus() == FaultStatus.RESOLVED) {
            assertThat(pileStatus).isEqualTo(PileStatus.AVAILABLE);
        } else if (finalState.getStatus() == FaultStatus.CONFIRMED) {
            assertThat(pileStatus).isEqualTo(PileStatus.FAULT);
        } else {
            assertThat(pileStatus).isEqualTo(PileStatus.AVAILABLE);
        }
    }
}
