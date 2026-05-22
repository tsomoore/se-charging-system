#!/bin/bash
# 快速创建 22 个测试车主账户 + 车辆
# 用法: bash scripts/setup_test_accounts.sh
BASE="http://localhost:8080"

for i in $(seq 1 22); do
    pw="testv${i}"
    curl -s -c /tmp/acct_v${i}.txt -X POST "$BASE/register" \
      -d "username=v${i}&password=${pw}&confirmPassword=${pw}&name=V${i}车主&phone=138000${i}" \
      -L -o /dev/null
    curl -s -b /tmp/acct_v${i}.txt -X POST "$BASE/owner/vehicles" \
      -d "plateNumber=V${i}&vehicleModel=测试车${i}" -o /dev/null
    echo "v${i} ✓"
done
echo "完成：22 个账户已创建，密码 testv1~testv22"