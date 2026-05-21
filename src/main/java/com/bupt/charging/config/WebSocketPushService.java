package com.bupt.charging.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

/**
 * WebSocket 推送服务封装
 * 统一管理所有推送主题
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WebSocketPushService {

    private final SimpMessagingTemplate messaging;

    // ─── 推送主题常量 ───
    public static final String TOPIC_PILE_STATUS  = "/topic/pile-status";   // 单桩状态变更
    public static final String TOPIC_PILES_ALL    = "/topic/piles";         // 全部桩状态刷新
    public static final String TOPIC_FAST_QUEUE   = "/topic/queue/fast";    // 快充队列更新
    public static final String TOPIC_SLOW_QUEUE   = "/topic/queue/slow";    // 慢充队列更新
    public static final String TOPIC_SESSIONS     = "/topic/sessions";      // 会话状态更新
    public static final String TOPIC_BILLS        = "/topic/bills";         // 账单更新

    /**
     * 推送单桩状态变更
     */
    public void pushPileStatus(Object payload) {
        messaging.convertAndSend(TOPIC_PILE_STATUS, payload);
    }

    /**
     * 推送全部桩状态
     */
    public void pushAllPiles(Object payload) {
        messaging.convertAndSend(TOPIC_PILES_ALL, payload);
    }

    /**
     * 推送快充队列
     */
    public void pushFastQueue(Object payload) {
        messaging.convertAndSend(TOPIC_FAST_QUEUE, payload);
    }

    /**
     * 推送慢充队列
     */
    public void pushSlowQueue(Object payload) {
        messaging.convertAndSend(TOPIC_SLOW_QUEUE, payload);
    }

    /**
     * 推送会话更新
     */
    public void pushSessions(Object payload) {
        messaging.convertAndSend(TOPIC_SESSIONS, payload);
    }

    /**
     * 推送账单更新
     */
    public void pushBills(Object payload) {
        messaging.convertAndSend(TOPIC_BILLS, payload);
    }
}
