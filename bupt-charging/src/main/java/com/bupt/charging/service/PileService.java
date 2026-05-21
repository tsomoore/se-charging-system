package com.bupt.charging.service;

import com.bupt.charging.entity.ChargingPile;
import com.bupt.charging.entity.PileStatus;
import com.bupt.charging.entity.PileType;
import com.bupt.charging.repository.ChargingPileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * 充电桩管理服务
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PileService {

    private final ChargingPileRepository pileRepository;

    /** 初始化五桩（应用启动时调用） */
    @Transactional
    public void initDefaultPiles() {
        if (pileRepository.count() > 0) return;
        pileRepository.save(createPile("P01", PileType.FAST,  "快充桩 #1"));
        pileRepository.save(createPile("P02", PileType.FAST,  "快充桩 #2"));
        pileRepository.save(createPile("P03", PileType.SLOW,  "慢充桩 #3"));
        pileRepository.save(createPile("P04", PileType.SLOW,  "慢充桩 #4"));
        pileRepository.save(createPile("P05", PileType.SLOW,  "慢充桩 #5"));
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
}
