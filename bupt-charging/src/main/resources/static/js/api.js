/* ============================================================
   BUPT 充电站 — api.js
   统一 Fetch 封装 + 错误处理
   版本: v1.1 | 日期: 2026-05-09 | 黄锦
   第二轮修正：路径对齐 38 个 REST 端点
   用法: Api.get('/api/xxx').then(...)
   ============================================================ */

const Api = (function () {
    'use strict';

    // ── 基础配置 ──
    const BASE_URL = '';
    const DEFAULT_TIMEOUT = 15000; // 15 秒超时

    // ── CSRF Token：从 meta 标签或 cookie 中获取 ──
    function getCsrfToken() {
        const meta = document.querySelector('meta[name="_csrf"]');
        if (meta) return meta.getAttribute('content');
        // fallback: cookie
        const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]*)/);
        return match ? decodeURIComponent(match[1]) : null;
    }

    function getCsrfHeader() {
        const meta = document.querySelector('meta[name="_csrf_header"]');
        return meta ? meta.getAttribute('content') : 'X-XSRF-TOKEN';
    }

    // ── 获取认证 headers ──
    function getAuthHeaders() {
        const headers = {
            'Accept': 'application/json',
            'Content-Type': 'application/json'
        };
        const token = getCsrfToken();
        if (token) {
            headers[getCsrfHeader()] = token;
        }
        return headers;
    }

    // ── 超时 Promise ──
    function timeoutPromise(ms) {
        return new Promise((_, reject) => {
            setTimeout(() => reject(new Error('请求超时')), ms);
        });
    }

    // ── 核心请求函数 ──
    async function request(method, url, body, options = {}) {
        const fullUrl = BASE_URL + url;
        const config = {
            method: method.toUpperCase(),
            headers: getAuthHeaders(),
            ...options
        };

        if (body !== undefined && body !== null) {
            config.body = JSON.stringify(body);
        }

        try {
            const response = await Promise.race([
                fetch(fullUrl, config),
                timeoutPromise(options.timeout || DEFAULT_TIMEOUT)
            ]);

            // ── 处理 HTTP 状态码 ──
            if (response.status === 204) {
                return null;
            }

            // 尝试解析 JSON
            const contentType = response.headers.get('Content-Type') || '';
            let data;
            if (contentType.includes('application/json')) {
                data = await response.json();
            } else {
                data = await response.text();
            }

            if (!response.ok) {
                const errMsg = (data && data.message) || data || `HTTP ${response.status}`;
                const error = new Error(errMsg);
                error.status = response.status;
                error.data = data;
                throw error;
            }

            return data;
        } catch (err) {
            if (err.status) throw err; // 已封装
            throw new Error(err.message || '网络错误，请检查连接');
        }
    }

    // ── 公开 API ──
    return {
        get:    (url, opts) => request('GET',    url, undefined, opts),
        post:   (url, body, opts) => request('POST',   url, body, opts),
        put:    (url, body, opts) => request('PUT',    url, body, opts),
        delete: (url, opts) => request('DELETE', url, undefined, opts),
        patch:  (url, body, opts) => request('PATCH',  url, body, opts),

        // ── 上传文件 ──
        upload: async (url, formData, opts = {}) => {
            const fullUrl = BASE_URL + url;
            const config = {
                method: 'POST',
                body: formData,
                headers: {
                    'Accept': 'application/json'
                    // 不设置 Content-Type，让浏览器自动处理 multipart
                },
                ...opts
            };

            try {
                const response = await Promise.race([
                    fetch(fullUrl, config),
                    timeoutPromise(opts.timeout || 30000)
                ]);
                if (!response.ok) {
                    const data = await response.json().catch(() => ({}));
                    throw new Error(data.message || `上传失败 (${response.status})`);
                }
                return response.json();
            } catch (err) {
                throw new Error(err.message || '上传失败');
            }
        }
    };
})();

// ============================================================
// 业务 API 封装（按 38 个 REST 端点）
// ============================================================

/* ─── 充电请求 ─── */
const RequestApi = {
    /** POST /api/requests — 提交充电请求 */
    submit: (vehicleId, pileType) =>
        Api.post('/api/requests', { vehicleId, pileType }),

    /** GET /api/requests/{id} — 查询请求状态 */
    get: (id) => Api.get(`/api/requests/${id}`),

    /** POST /api/requests/{id}/cancel — 取消请求 */
    cancel: (id) => Api.post(`/api/requests/${id}/cancel`),
};

/* ─── 充电会话 ─── */
const SessionApi = {
    /** GET /api/sessions/mine — 我的会话列表 */
    list: () => Api.get('/api/sessions/mine'),

    /** GET /api/sessions/{id} — 会话详情 */
    get: (id) => Api.get(`/api/sessions/${id}`),

    /** POST /api/sessions/{id}/end — 结束充电 */
    end: (id) => Api.post(`/api/sessions/${id}/end`),

    /** GET /api/sessions/active — 管理员查看活跃会话 */
    listAll: () => Api.get('/api/sessions/active'),

    /** GET /api/sessions/{id} — 管理员查看会话详情 */
    getDetail: (id) => Api.get(`/api/sessions/${id}`),

    /** POST /api/sessions/{id}/terminate — 强制终止 */
    terminate: (id) => Api.post(`/api/sessions/${id}/terminate`),
};

/* ─── 队列 ─── */
const QueueApi = {
    /** GET /api/queue/status — 排队状态 */
    status: () => Api.get('/api/queue/status'),

    /** GET /api/queue/fast — 管理员查看快充队列 */
    listFast: () => Api.get('/api/queue/fast'),

    /** GET /api/queue/slow — 管理员查看慢充队列 */
    listSlow: () => Api.get('/api/queue/slow'),

    /** POST /api/queue/{id}/cancel — 管理员取消排队 */
    cancel: (id) => Api.post(`/api/queue/${id}/cancel`),
};

/* ─── 账单 ─── */
const BillApi = {
    /** GET /api/bills/mine — 我的账单列表 */
    list: () => Api.get('/api/bills/mine'),

    /** GET /api/bills/{id} — 账单明细 */
    get: (id) => Api.get(`/api/bills/${id}`),

    /** POST /api/bills/{id}/pay — 支付账单 */
    pay: (id) => Api.post(`/api/bills/${id}/pay`),

    /** GET /api/bills/unpaid — 管理员查看未付账单 */
    listAll: () => Api.get('/api/bills/unpaid'),
};

/* ─── 充电桩 ─── */
const PileApi = {
    /** GET /api/piles — 充电桩列表 */
    list: () => Api.get('/api/piles'),

    /** GET /api/piles/{id} — 桩详情 */
    get: (id) => Api.get(`/api/piles/${id}`),
};

/* ─── 故障 ─── */
const FaultApi = {
    /** POST /api/faults — 报告故障 */
    report: (pileId, description) =>
        Api.post('/api/faults', { pileId, description }),

    /** GET /api/faults/unresolved — 未解决故障列表 */
    list: () => Api.get('/api/faults/unresolved'),

    /** POST /api/faults/{id}/resolve — 解决故障 */
    resolve: (id) => Api.post(`/api/faults/${id}/resolve`),
};

/* ─── 车辆 ─── */
const VehicleApi = {
    /** GET /api/vehicles — 我的车辆 */
    list: () => Api.get('/api/vehicles'),

    /** POST /api/vehicles — 添加车辆 */
    add: (plateNumber, vehicleModel) =>
        Api.post('/api/vehicles', { plateNumber, vehicleModel }),

    /** POST /api/vehicles/{id}/delete — 删除车辆 */
    delete: (id) => Api.post(`/api/vehicles/${id}/delete`),
};

/* ─── 超时停车 ─── */
const OvertimeApi = {
    /** GET /api/overtime — 超时停车记录列表 */
    list: () => Api.get('/api/overtime'),
};

/* ─── 导出 ─── */
if (typeof module !== 'undefined' && module.exports) {
    module.exports = { Api, RequestApi, SessionApi, QueueApi, BillApi, PileApi, FaultApi, VehicleApi, OvertimeApi };
}
