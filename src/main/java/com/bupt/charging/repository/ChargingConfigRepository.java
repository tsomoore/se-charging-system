package com.bupt.charging.repository;

import com.bupt.charging.entity.ChargingConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ChargingConfigRepository extends JpaRepository<ChargingConfig, Long> {
}
