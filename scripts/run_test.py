#!/usr/bin/env python3
"""验收测试 — 倍速1:10, 模拟6:00-11:00, 30条事件
用法: python3 scripts/run_test.py [--skip-setup]
"""

import sys, json, time, os, subprocess
from datetime import datetime

BASE = os.environ.get("BASE_URL", "http://localhost:8080")
COOKIE_DIR = "/tmp/charging_cookies"
LOG_FILE = "test_output.log"


def curl(args, json_output=True):
    r = subprocess.run(
        ["curl", "-s", "-S"] + args,
        capture_output=True, text=True, timeout=15
    )
    if r.returncode != 0 and r.stderr:
        return {"_error": r.stderr.strip()}
    raw = r.stdout.strip()
    if not raw:
        return {"_empty": True}
    if json_output:
        try:
            return json.loads(raw)
        except json.JSONDecodeError:
            return {"_raw": raw[:300]}
    return {"_raw": raw[:300]}


def cookie_file(who):
    return f"{COOKIE_DIR}/{who}.txt"


def login(who, password=None):
    if password is None:
        password = who
    cf = cookie_file(who)
    curl(["-c", cf, "-X", "POST", f"{BASE}/login",
          "-d", f"username={who}&password={password}", "-L", "-o", "/dev/null"], json_output=False)
    return cf


def post_form(who, path, data, expect_json=True):
    cf = cookie_file(who)
    d = "&".join(f"{k}={v}" for k, v in data.items())
    if expect_json:
        return curl(["-b", cf, "-X", "POST", f"{BASE}{path}", "-d", d])
    curl(["-b", cf, "-X", "POST", f"{BASE}{path}", "-d", d, "-o", "/dev/null"], json_output=False)
    return {"_ok": True}


def get_json(who, path):
    cf = cookie_file(who)
    return curl(["-b", cf, f"{BASE}{path}"])


def sim_time():
    r = get_json("admin", "/api/time/now")
    return r.get("time", "???")


def wait_until_sim(target_h, target_m, poll=0.5):
    target_str = f"{target_h:02d}:{target_m:02d}"
    while True:
        cur = sim_time()
        if cur and cur >= target_str:
            return
        time.sleep(poll)


from datetime import datetime, timedelta

def electricity_price(hour):
    if 10 <= hour < 15 or 18 <= hour < 21:
        return 1.0
    if 7 <= hour < 10 or 15 <= hour < 18 or 21 <= hour < 23:
        return 0.7
    return 0.4

SERVICE_FEE = 0.8

def compute_energy_cost(session, pile_type, sim_dt):
    start_str = session.get("startTime")
    if not start_str or not sim_dt:
        return 0.0, 0.0
    try:
        start_dt = datetime.fromisoformat(start_str)
    except (ValueError, TypeError):
        return 0.0, 0.0
    elapsed = (sim_dt - start_dt).total_seconds()
    if elapsed <= 0:
        return 0.0, 0.0
    power_kw = 30.0 if pile_type == "FAST" else 10.0
    target = session.get("request", {}).get("requestedKwh")
    total_energy = min(elapsed / 3600.0 * power_kw, target if target else float("inf"))

    # Pro-rate cost across electricity rate periods
    cost = 0.0
    remaining = total_energy
    t = start_dt
    rate_t = start_dt

    while remaining > 0.0001 and t < sim_dt:
        rate = electricity_price(t.hour) + SERVICE_FEE
        h = t.hour
        # Find next rate transition
        next_h = None
        for th in [7, 10, 15, 18, 21, 23]:
            if th > h:
                next_h = th
                break
        if next_h is None:
            next_h = 24 + 7
        trans = t.replace(hour=next_h % 24, minute=0, second=0, microsecond=0)
        if next_h >= 24 or trans <= t:
            trans += timedelta(days=1)
        seg_end = min(trans, sim_dt)
        seg_hours = (seg_end - t).total_seconds() / 3600.0
        seg_energy = min(seg_hours * power_kw, remaining)
        cost += seg_energy * rate
        remaining -= seg_energy
        t = seg_end

    return total_energy, cost


def snapshot(who="admin"):
    sim_raw = get_json("admin", "/api/time/now")
    sim_dt = None
    if isinstance(sim_raw, dict) and sim_raw.get("iso"):
        try:
            sim_dt = datetime.fromisoformat(sim_raw["iso"])
        except (ValueError, TypeError):
            pass

    piles = get_json(who, "/api/piles")
    sessions = get_json(who, "/api/sessions/active")
    queue = get_json(who, "/api/queue")
    pile_queues = get_json(who, "/api/queue/piles")

    session_by_pile = {}
    if isinstance(sessions, list):
        for s in sessions:
            pid = s.get("pile", {}).get("id")
            if pid:
                session_by_pile[pid] = s

    parts = []
    wait_parts = []

    if isinstance(piles, list):
        for p in piles:
            pid = p["id"]
            pn = p["pileNumber"]
            st = p["status"]
            pt = p.get("type", "SLOW")
            if st == "OCCUPIED" and pid in session_by_pile:
                s = session_by_pile[pid]
                plate = s.get("vehicle", {}).get("plateNumber", "?")
                energy, cost = compute_energy_cost(s, pt, sim_dt)
                parts.append(f"{pn}=({plate},{energy:.2f},{cost:.2f})")
            elif st == "FAULT":
                parts.append(f"{pn}=故障")
            elif st == "OCCUPIED":
                parts.append(f"{pn}=(?,?,?)")
            else:
                parts.append(f"{pn}=空闲")
            pq = pile_queues.get(pn, []) if isinstance(pile_queues, dict) else []
            if isinstance(pq, list):
                for item in pq:
                    req = item.get("request", {})
                    req_plate = req.get("vehicle", {}).get("plateNumber", "?")
                    req_kwh = req.get("requestedKwh", 0)
                    req_pt = "F" if pt == "FAST" else "T"
                    if req_plate != "?":
                        parts.append(f"{pn}Q=[{req_plate},{req_pt},{req_kwh}]")

    if isinstance(queue, dict):
        for qtype in ("fastQueue", "slowQueue"):
            q = queue.get(qtype, [])
            if isinstance(q, list):
                for item in q:
                    q_plate = item.get("vehicle", {}).get("plateNumber", "?")
                    q_pt = "F" if qtype == "fastQueue" else "T"
                    q_kwh = item.get("requestedKwh", 0)
                    if q_plate != "?":
                        wait_parts.append(f"({q_plate},{q_pt},{q_kwh})")

    result = " | ".join(parts)
    if wait_parts:
        result += " || 等候区:" + " ".join(wait_parts)
    return result


log_fh = open(LOG_FILE, "w", encoding="utf-8")


def log(msg):
    ts = datetime.now().strftime("%H:%M:%S")
    line = f"[{ts}] {msg}"
    print(line, flush=True)
    log_fh.write(line + "\n")
    log_fh.flush()


def setup():
    log("=== 创建测试用户 + 车辆 ===")
    os.makedirs(COOKIE_DIR, exist_ok=True)

    for i in range(1, 23):
        pw = f"testv{i}"
        curl(["-c", cookie_file(f"v{i}"), "-X", "POST", f"{BASE}/register",
              "-d", f"username=v{i}&password={pw}&confirmPassword={pw}&name=V{i}&phone=138000{i:04d}",
              "-L", "-o", "/dev/null"], json_output=False)
        login(f"v{i}", pw)

        post_form(f"v{i}", "/owner/vehicles", {
            "plateNumber": f"V{i}", "vehicleModel": f"测试车{i}"
        }, expect_json=False)

    vmap = {}
    for i in range(1, 23):
        vehicles = get_json(f"v{i}", "/api/vehicles")
        if isinstance(vehicles, list) and vehicles:
            vmap[f"V{i}"] = vehicles[0]["id"]
            log(f"  v{i}: vehicleId={vehicles[0]['id']}")
        else:
            log(f"  v{i}: FAILED — {str(vehicles)[:80]}")

    log(f"  映射: {len(vmap)}/22")
    login("admin")
    return vmap


# (sim_h, sim_m, type, target, mode, value)
# A=申请 C=修改 O=取消 B=故障  mode: T=SLOW F=FAST O=取消
# 数据来源: 作业验收用例（包含参数说明）.xlsx
EVENTS = [
    (6,  0,  "A", "V1",  "T", 40),
    (6,  5,  "A", "V2",  "T", 30),
    (6, 10,  "A", "V3",  "F", 60),
    (6, 20,  "A", "V2",  "O",  0),
    (6, 25,  "A", "V4",  "T", 20),
    (6, 30,  "A", "V5",  "T", 20),
    (6, 40,  "A", "V6",  "T", 20),
    (6, 50,  "A", "V7",  "T", 10),
    (7,  0,  "A", "V8",  "F", 90),
    (7, 10,  "A", "V9",  "F", 30),
    (7, 15,  "A", "V10", "T", 10),
    (7, 20,  "A", "V11", "F", 60),
    (7, 25,  "A", "V12", "T", 10),
    (7, 30,  "A", "V13", "T", 7.5),
    (7, 35,  "A", "V14", "F", 75),
    (7, 40,  "A", "V15", "F", 45),
    (8,  0,  "A", "V16", "T", 5),
    (8, 20,  "A", "V17", "T", 15),
    (8, 30,  "A", "V18", "T", 20),
    (8, 35,  "A", "V19", "T", 25),
    (9,  0,  "A", "V20", "F", 30),
    (9, 10,  "A", "V7",  "O",  0),
    (9, 20,  "A", "V11", "O",  0),
    (9, 30,  "A", "V18", "O",  0),
    (9, 35,  "A", "V20", "O",  0),
    (9, 50,  "A", "V21", "F", 30),
    (10,  0, "A", "V22", "T", 10),
    (10,  5, "C", "V19", "F", 25),
    (10, 10, "C", "V21", "F", 10),
    (10, 20, "C", "V22", "F", 10),
    (10, 30, "B", "T1",  "O", 60),
    (10, 50, "B", "F1",  "O", 120),
]

PILE_ID = {"F1": 1, "F2": 2, "F3": 3, "T1": 4, "T2": 5}


def execute_events(vmap):
    log("=== 执行事件序列 ===")
    log(f"  {len(EVENTS)} events | sim={sim_time()}")

    req_map = {}

    for idx, (sh, sm, etype, target, mode, val) in enumerate(EVENTS):
        t = f"{sh:02d}:{sm:02d}"
        log(f"── [{idx+1}/{len(EVENTS)}] target={t} ──")

        wait_until_sim(sh, sm)
        log(f"  sim={sim_time()}")

        if etype == "A" and mode == "O":
            rid = req_map.get(target)
            if rid:
                r = post_form(target.lower(), f"/api/requests/{rid}/cancel", {})
                log(f"  {target} cancel #{rid}: {json.dumps(r, ensure_ascii=False)[:120]}")
                req_map.pop(target, None)
            else:
                log(f"  {target}: no requestId to cancel")

        elif etype == "A":
            vid = vmap.get(target)
            if not vid:
                log(f"  {target}: no vehicleId, skip")
                continue
            pt = "FAST" if mode == "F" else "SLOW"
            r = post_form(target.lower(), "/api/requests", {
                "vehicleId": str(vid), "pileType": pt, "requestedKwh": str(val)
            })
            if "requestId" in r:
                req_map[target] = r["requestId"]
                log(f"  {target} {pt} {val}kWh → req={r['requestId']} #{r.get('requestNumber','?')}")
            else:
                log(f"  {target} FAILED: {json.dumps(r, ensure_ascii=False)[:120]}")

        elif etype == "C":
            rid = req_map.get(target)
            if not rid:
                log(f"  {target}: no requestId to modify")
                continue
            vid = vmap.get(target)
            if not vid:
                log(f"  {target}: no vehicleId")
                continue
            nt = "FAST" if mode == "F" else "SLOW"
            # Cancel current (end charging if active, dequeue if waiting)
            cr = post_form(target.lower(), f"/api/requests/{rid}/cancel", {})
            log(f"  {target} cancel #{rid}: {json.dumps(cr, ensure_ascii=False)[:120]}")
            # Re-submit with new parameters
            sr = post_form(target.lower(), "/api/requests", {
                "vehicleId": str(vid), "pileType": nt, "requestedKwh": str(val)
            })
            if "requestId" in sr:
                req_map[target] = sr["requestId"]
                log(f"  {target} re-submit {nt} {val}kWh → req={sr['requestId']} #{sr.get('requestNumber','?')}")
            else:
                log(f"  {target} re-submit FAILED: {json.dumps(sr, ensure_ascii=False)[:120]}")

        elif etype == "B":
            pid = PILE_ID.get(target, 1)
            r = post_form("admin", "/api/faults", {
                "pileId": str(pid), "description": f"测试故障-{target}"
            })
            log(f"  fault {target}(id={pid}): {json.dumps(r, ensure_ascii=False)[:120]}")
            if "faultId" in r:
                post_form("admin", f"/api/faults/{r['faultId']}/confirm", {})
                log(f"  confirmed fault #{r['faultId']}")

        log(f"  piles: {snapshot()}")
        log("")

    log("=== ALL EVENTS DONE ===")
    log(f"  sim={sim_time()} piles={snapshot()}")


if __name__ == "__main__":
    skip = "--skip-setup" in sys.argv
    os.makedirs(COOKIE_DIR, exist_ok=True)

    # Wait for server + login admin
    for _ in range(60):
        login("admin")
        r = get_json("admin", "/api/time/now")
        if r.get("time"):
            break
        time.sleep(2)

    log("=" * 40)
    log("  充电站验收测试  1:10  6:00-11:00")
    log("=" * 40)
    log(f"  server={BASE} sim={sim_time()}")

    if skip:
        log("skip setup")
        os.makedirs(COOKIE_DIR, exist_ok=True)
        vmap = {}
        for i in range(1, 23):
            login(f"v{i}", f"testv{i}")
            r = get_json(f"v{i}", "/api/vehicles")
            if isinstance(r, list) and r:
                vmap[f"V{i}"] = r[0]["id"]
        log(f"  vehicles: {len(vmap)}/22")
    else:
        vmap = setup()

    if len(vmap) < 5:
        log(f"WARNING: only {len(vmap)} vehicles")

    execute_events(vmap)
    log_fh.close()
    print(f"\nLog: {LOG_FILE}")
