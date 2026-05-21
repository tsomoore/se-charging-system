/* WebSocket 客户端核心
 * 依赖：SockJS + STOMP.js（通过 CDN 加载）
 * 用法：页面引入此 JS 后调用 ChargingWS.subscribe()
 */

const ChargingWS = (function() {
    let stompClient = null;

    function connect(onConnected) {
        const socket = new SockJS('/ws');
        stompClient = Stomp.over(socket);
        stompClient.connect({}, function() {
            onConnected && onConnected();
        });
    }

    function subscribe(topic, callback) {
        if (!stompClient) return;
        return stompClient.subscribe(topic, function(msg) {
            callback(JSON.parse(msg.body));
        });
    }

    /** 管理面板全订阅 */
    function subscribeAdmin(onPiles, onFast, onSlow, onSessions, onBills) {
        connect(function() {
            subscribe('/topic/piles', onPiles);
            subscribe('/topic/queue/fast', onFast);
            subscribe('/topic/queue/slow', onSlow);
            subscribe('/topic/sessions', onSessions);
            subscribe('/topic/bills', onBills);
        });
    }

    /** 车主面板订阅 */
    function subscribeOwner(onPileStatus, onFast, onSlow, onSessions, onBills) {
        connect(function() {
            subscribe('/topic/pile-status', onPileStatus);
            subscribe('/topic/queue/fast', onFast);
            subscribe('/topic/queue/slow', onSlow);
            subscribe('/topic/sessions', onSessions);
            subscribe('/topic/bills', onBills);
        });
    }

    return { connect, subscribe, subscribeAdmin, subscribeOwner };
})();
