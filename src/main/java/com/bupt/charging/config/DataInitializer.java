package com.bupt.charging.config;

import com.bupt.charging.entity.UserRole;
import com.bupt.charging.service.PileService;
import com.bupt.charging.service.UserService;
import com.bupt.charging.service.VehicleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 应用启动时初始化演示数据
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserService userService;
    private final VehicleService vehicleService;
    private final PileService pileService;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        initUsers();
        initPiles();
    }

    private void initUsers() {
        if (userService.existsByUsername("admin")) return;

        // 管理员
        var admin = userService.register("admin",
                passwordEncoder.encode("admin"),
                "管理员", "13800000000", UserRole.ADMIN);
        log.info("初始化管理员：admin / admin");

        // 车主演示账号
        var owner = userService.register("owner",
                passwordEncoder.encode("owner"),
                "张三", "13900000001", UserRole.OWNER);

        // 车主2
        var owner2 = userService.register("owner2",
                passwordEncoder.encode("owner2"),
                "李四", "13900000002", UserRole.OWNER);

        // 给车主配车辆
        vehicleService.registerVehicle("京A12345", "特斯拉 Model 3", owner);
        vehicleService.registerVehicle("京B67890", "比亚迪 汉", owner);
        vehicleService.registerVehicle("京C11111", "蔚来 ES6", owner2);

        log.info("初始化车主账号：owner / owner，owner2 / owner2");
    }

    private void initPiles() {
        pileService.initDefaultPiles();
    }
}
