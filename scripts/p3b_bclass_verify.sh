#!/bin/bash
# B-Class Exception Re-verification Script
# Tests: POST empty body, FK not exist, CHAR(1) overflow, duplicate code, PUT/DELETE non-existent ID, no token
# Date: 2026-07-10

BASE="http://localhost:8080"
TOKEN="eyJhbGciOiJIUzI1NiJ9.eyJ1c2VySWQiOjEsImlhdCI6MTc4MzY2NTc4MywiZXhwIjoxNzgzNjcyOTgzfQ.OO5oXfr6KTVSWBTfNJdywQIdCpn5ci0bY5u_C6U0TCY"
PASS=0
FAIL=0
RESULTS=""

# 300-char string for CHAR(1) overflow test
LONG300=$(python3 -c "print('A'*300)" 2>/dev/null || printf 'A%.0s' {1..300})

# Helper function
run_test() {
  local module="$1"
  local test_name="$2"
  local method="$3"
  local url="$4"
  local body="$5"
  local expected_in_msg="$6"
  local expected_http="$7"
  local use_token="$8"
  local actual_http
  local actual_body

  echo ""
  echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
  echo "[$module] $test_name"
  echo "  $method $url"

  if [ "$use_token" = "no" ]; then
    if [ "$method" = "POST" ]; then
      response=$(curl -s -w "\n%{http_code}" -X POST "$url" -H "Content-Type: application/json" -d "$body" 2>&1)
    elif [ "$method" = "PUT" ]; then
      response=$(curl -s -w "\n%{http_code}" -X PUT "$url" -H "Content-Type: application/json" -d "$body" 2>&1)
    elif [ "$method" = "DELETE" ]; then
      response=$(curl -s -w "\n%{http_code}" -X DELETE "$url" 2>&1)
    else
      response=$(curl -s -w "\n%{http_code}" -X GET "$url" 2>&1)
    fi
  else
    if [ "$method" = "POST" ]; then
      response=$(curl -s -w "\n%{http_code}" -X POST "$url" -H "Content-Type: application/json" -H "token: $TOKEN" -d "$body" 2>&1)
    elif [ "$method" = "PUT" ]; then
      response=$(curl -s -w "\n%{http_code}" -X PUT "$url" -H "Content-Type: application/json" -H "token: $TOKEN" -d "$body" 2>&1)
    elif [ "$method" = "DELETE" ]; then
      response=$(curl -s -w "\n%{http_code}" -X DELETE "$url" -H "token: $TOKEN" 2>&1)
    else
      response=$(curl -s -w "\n%{http_code}" -X GET "$url" -H "token: $TOKEN" 2>&1)
    fi
  fi

  actual_http=$(echo "$response" | tail -1)
  actual_body=$(echo "$response" | sed '$d')

  echo "  HTTP Status: $actual_http"
  echo "  Body: $(echo "$actual_body" | head -c 200)"

  # Check expected HTTP status
  if [ -n "$expected_http" ] && [ "$actual_http" != "$expected_http" ]; then
    echo "  ❌ FAIL: Expected HTTP $expected_http, got $actual_http"
    FAIL=$((FAIL+1))
    RESULTS="$RESULTS\n❌ [$module] $test_name: HTTP $actual_http != expected $expected_http"
    return
  fi

  # Check expected message
  if echo "$actual_body" | grep -qi "$expected_in_msg"; then
    echo "  ✅ PASS: Found expected message '$expected_in_msg'"
    PASS=$((PASS+1))
  elif echo "$actual_body" | grep -q '"数据操作冲突"'; then
    echo "  ❌ FAIL: Still returning generic DB error '数据操作冲突，可能存在关联数据约束'"
    FAIL=$((FAIL+1))
    RESULTS="$RESULTS\n❌ [$module] $test_name: Still showing generic DB error"
  else
    echo "  ❌ FAIL: Did not find expected message '$expected_in_msg'"
    echo "  Full body: $actual_body"
    FAIL=$((FAIL+1))
    RESULTS="$RESULTS\n❌ [$module] $test_name: Expected '$expected_in_msg' not found in response"
  fi
}

echo "============================================"
echo "  B-Class Exception Re-Verification"
echo "  Started at $(date)"
echo "============================================"

# ============================================
# TEST A: POST empty body (expect field validation errors)
# ============================================
echo ""
echo ">>> TEST A: POST empty body"

run_test "base-equipment" "POST {}" "POST" "$BASE/admin/base-equipment" "{}" "不能为空" "" "yes"
run_test "base-bom" "POST {}" "POST" "$BASE/admin/base-bom" "{}" "不能为空" "" "yes"
run_test "base-route" "POST {}" "POST" "$BASE/admin/base-route" "{}" "不能为空" "" "yes"
run_test "eqm-maintenance" "POST {}" "POST" "$BASE/admin/eqm-maintenance" "{}" "不能为空" "" "yes"
run_test "eqm-repair-order" "POST {}" "POST" "$BASE/admin/eqm-repair-order" "{}" "不能为空" "" "yes"

# ============================================
# TEST B: POST FK not exist
# ============================================
echo ""
echo ">>> TEST B: POST FK not exist"

# base-equipment: unitId=99999 (no work units exist)
run_test "base-equipment" "FK unitId=99999" "POST" "$BASE/admin/base-equipment" \
  '{"equipmentCode":"apifox_p3b_verify_fk01","equipmentName":"FK测试","unitId":99999,"status":"1"}' \
  "工作单元不存在" "" "yes"

# base-bom: itemId=99999 (no items exist)
run_test "base-bom" "FK itemId=99999" "POST" "$BASE/admin/base-bom" \
  '{"itemId":99999,"bomCode":"apifox_p3b_verify_fk_bom01","detailsJson":"[]"}' \
  "物料不存在" "" "yes"

# base-route: itemId=99999 (no items exist)
run_test "base-route" "FK itemId=99999" "POST" "$BASE/admin/base-route" \
  '{"itemId":99999,"routeCode":"apifox_p3b_verify_fk_route01","stepsJson":"[]"}' \
  "物料不存在" "" "yes"

# eqm-maintenance: equipmentId=99999 (only equipment ID 2 exists)
run_test "eqm-maintenance" "FK equipmentId=99999" "POST" "$BASE/admin/eqm-maintenance" \
  '{"equipmentId":99999,"maintenanceType":"1","planTime":"2026-07-10T15:00:00"}' \
  "设备不存在" "" "yes"

# eqm-repair-order: equipmentId=99999
run_test "eqm-repair-order" "FK equipmentId=99999" "POST" "$BASE/admin/eqm-repair-order" \
  '{"equipmentId":99999,"faultDesc":"测试故障"}' \
  "设备不存在" "" "yes"

# ============================================
# TEST C: POST CHAR(1) field overflow (300 chars)
# ============================================
echo ""
echo ">>> TEST C: POST CHAR(1) field overflow"

# base-equipment: status 300 chars (no @NotBlank on status, so other fields must be valid)
run_test "base-equipment" "status=300chars" "POST" "$BASE/admin/base-equipment" \
  "{\"equipmentCode\":\"apifox_p3b_verify_char01\",\"equipmentName\":\"CHAR测试\",\"status\":\"$LONG300\"}" \
  "长度不能超过1" "" "yes"

# base-bom: status 300 chars (itemId=99999, but @Size should catch first)
run_test "base-bom" "status=300chars" "POST" "$BASE/admin/base-bom" \
  "{\"itemId\":99999,\"bomCode\":\"apifox_p3b_verify_char_bom01\",\"detailsJson\":\"[]\",\"status\":\"$LONG300\"}" \
  "长度不能超过1" "" "yes"

# base-route: status 300 chars
run_test "base-route" "status=300chars" "POST" "$BASE/admin/base-route" \
  "{\"itemId\":99999,\"routeCode\":\"apifox_p3b_verify_char_route01\",\"stepsJson\":\"[]\",\"status\":\"$LONG300\"}" \
  "长度不能超过1" "" "yes"

# eqm-maintenance: maintenanceType 300 chars (has @NotBlank + @Size)
run_test "eqm-maintenance" "maintenanceType=300chars" "POST" "$BASE/admin/eqm-maintenance" \
  "{\"equipmentId\":99999,\"maintenanceType\":\"$LONG300\",\"planTime\":\"2026-07-10T15:00:00\"}" \
  "长度不能超过1" "" "yes"

# eqm-repair-order: status 300 chars
run_test "eqm-repair-order" "status=300chars" "POST" "$BASE/admin/eqm-repair-order" \
  "{\"equipmentId\":99999,\"faultDesc\":\"CHAR测试\",\"status\":\"$LONG300\"}" \
  "长度不能超过1" "" "yes"

# ============================================
# TEST D: POST duplicate code
# ============================================
echo ""
echo ">>> TEST D: POST duplicate code (only modules with unique code)"

# base-equipment: equipmentCode "1" already exists
run_test "base-equipment" "dup equipmentCode=1" "POST" "$BASE/admin/base-equipment" \
  '{"equipmentCode":"1","equipmentName":"重复编码测试","status":"1"}' \
  "设备编码已存在" "" "yes"

# base-bom: Need to create one first, then duplicate.
# First create a valid bom (using equipmentId equivalent? no... we need itemId)
# Since no items exist, create a fake item first, or skip
echo ""
echo "  ⚠️ base-bom/dup: No items in system, cannot create valid BOM for dup test"
echo "  ⚠️ Running POST with FK error data to verify FK check works before dup check"
run_test "base-bom" "itemId=99999 (FK fail not dup)" "POST" "$BASE/admin/base-bom" \
  '{"itemId":99999,"bomCode":"apifox_p3b_verify_bom_unique","detailsJson":"[]"}' \
  "物料不存在" "" "yes"

# base-route: same issue, no items
echo ""
echo "  ⚠️ base-route/dup: No items in system, cannot create valid route for dup test"
run_test "base-route" "itemId=99999 (FK fail not dup)" "POST" "$BASE/admin/base-route" \
  '{"itemId":99999,"routeCode":"apifox_p3b_verify_route_unique","stepsJson":"[]"}' \
  "物料不存在" "" "yes"

# ============================================
# TEST E: PUT non-existent ID
# ============================================
echo ""
echo ">>> TEST E: PUT non-existent ID (ID=99999)"

run_test "base-equipment" "PUT id=99999" "PUT" "$BASE/admin/base-equipment/99999" \
  '{"equipmentCode":"nonexist","equipmentName":"不存在","status":"1"}' \
  "数据不存在" "" "yes"

run_test "base-bom" "PUT id=99999" "PUT" "$BASE/admin/base-bom/99999" \
  '{"itemId":99999,"bomCode":"nonexist","detailsJson":"[]","status":"1"}' \
  "数据不存在" "" "yes"

run_test "base-route" "PUT id=99999" "PUT" "$BASE/admin/base-route/99999" \
  '{"itemId":99999,"routeCode":"nonexist","stepsJson":"[]","status":"1"}' \
  "数据不存在" "" "yes"

run_test "eqm-maintenance" "PUT id=99999" "PUT" "$BASE/admin/eqm-maintenance/99999" \
  '{"equipmentId":99999,"maintenanceType":"1","planTime":"2026-07-10T15:00:00","status":"1"}' \
  "数据不存在" "" "yes"

run_test "eqm-repair-order" "PUT id=99999" "PUT" "$BASE/admin/eqm-repair-order/99999" \
  '{"equipmentId":99999,"faultDesc":"不存在","status":"1"}' \
  "数据不存在" "" "yes"

# ============================================
# TEST F: DELETE non-existent ID
# ============================================
echo ""
echo ">>> TEST F: DELETE non-existent ID (ID=99999)"

run_test "base-equipment" "DELETE id=99999" "DELETE" "$BASE/admin/base-equipment/99999" "" \
  "数据不存在" "" "yes"

run_test "base-bom" "DELETE id=99999" "DELETE" "$BASE/admin/base-bom/99999" "" \
  "数据不存在" "" "yes"

run_test "base-route" "DELETE id=99999" "DELETE" "$BASE/admin/base-route/99999" "" \
  "数据不存在" "" "yes"

run_test "eqm-maintenance" "DELETE id=99999" "DELETE" "$BASE/admin/eqm-maintenance/99999" "" \
  "数据不存在" "" "yes"

run_test "eqm-repair-order" "DELETE id=99999" "DELETE" "$BASE/admin/eqm-repair-order/99999" "" \
  "数据不存在" "" "yes"

# ============================================
# TEST G: No token (expect HTTP 401)
# ============================================
echo ""
echo ">>> TEST G: No token (expect HTTP 401)"

run_test "base-equipment" "No token GET" "GET" "$BASE/admin/base-equipment/list" "" \
  "token无效" "401" "no"

run_test "base-bom" "No token POST" "POST" "$BASE/admin/base-bom" "{}" \
  "token无效" "401" "no"

run_test "eqm-repair-order" "No token PUT" "PUT" "$BASE/admin/eqm-repair-order/99999" \
  '{"equipmentId":99999,"faultDesc":"test"}' \
  "token无效" "401" "no"

# ============================================
# SUMMARY
# ============================================
echo ""
echo "============================================"
echo "  RESULTS SUMMARY"
echo "============================================"
echo "  ✅ PASS: $PASS"
echo "  ❌ FAIL: $FAIL"
if [ $FAIL -gt 0 ]; then
  echo ""
  echo "  FAILURES:"
  echo -e "$RESULTS"
fi
echo ""
echo "  Finished at $(date)"
echo "============================================"
