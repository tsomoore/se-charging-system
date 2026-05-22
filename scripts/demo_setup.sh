#!/bin/bash
# 演示准备脚本 — 一键重置并创建22个测试账号
# 用法: bash scripts/demo_setup.sh

set -e
BASE="http://localhost:8080"

echo "======== 1. 清理 ========"
kill $(lsof -t -i:8080) 2>/dev/null || true
sleep 2
rm -rf data/
echo "  ✓ 数据已清除"

echo "======== 2. 启动服务 ========"
java -jar target/bupt-charging-station.jar > /tmp/charging.log 2>&1 &
for i in $(seq 1 30); do
    curl -s -o /dev/null "$BASE/login" 2>/dev/null && break || sleep 2
done
echo "  ✓ 服务已启动"

echo "======== 3. 创建22个测试账号 ========"
for i in $(seq 1 22); do
    pw="testv${i}"
    curl -s -c /tmp/demo_v${i}.txt -X POST "$BASE/register" \
      -d "username=v${i}&password=${pw}&confirmPassword=${pw}&name=V${i}车主&phone=138000${i}" \
      -L -o /dev/null
    curl -s -b /tmp/demo_v${i}.txt -X POST "$BASE/owner/vehicles" \
      -d "plateNumber=V${i}&vehicleModel=测试车${i}" -o /dev/null
    echo "  v${i} ✓"
done

echo ""
echo "======== 完成 ========"
echo "  账号: v1 ~ v22"
echo "  密码: testv1 ~ testv22"
echo "  管理员: admin / admin"
echo ""
echo "  打开: http://localhost:8080"
echo "  管理员监控: http://localhost:8080/admin/sessions"
echo "  车主排队: http://localhost:8080/owner/queue"
echo ""
echo "  自动化测试: python3 scripts/run_test.py"