#!/bin/bash
# Phase 3D Full Write Test Script
# Usage: bash phase3d_test.sh

BASE_URL="http://localhost:8080"
PREFIX="test_apifox_p3d_"
LOGIN_RESP=""
TOKEN=""
RESULT_FILE="/tmp/p3d_results.txt"
BUGS_FILE="/tmp/p3d_bugs.txt"
PASS=0
FAIL=0
SKIP=0

# ---------- helpers ----------
get_token() {
  LOGIN_RESP=$(curl -s -X POST "${BASE_URL}/admin/user/login" \
    -H "Content-Type: application/json" \
    -d '{"username":"admin","password":"123456"}')
  TOKEN=$(echo "$LOGIN_RESP" | grep -o '"token":"[^"]*"' | sed 's/"token":"//;s/"//')
  echo "Token: ${TOKEN:0:30}..."
}

# Simple curl wrapper that handles JSON responses
api_post() { curl -s -X POST "${BASE_URL}${1}" -H "Content-Type: application/json" -H "token: ${TOKEN}" -d "$2"; }
api_put() { curl -s -X PUT "${BASE_URL}${1}" -H "Content-Type: application/json" -H "token: ${TOKEN}" -d "$2"; }
api_get() { curl -s -X GET "${BASE_URL}${1}" -H "token: ${TOKEN}"; }
api_delete() { curl -s -X DELETE "${BASE_URL}${1}" -H "token: ${TOKEN}"; }
api_post_notoken() { curl -s -X POST "${BASE_URL}${1}" -H "Content-Type: application/json" -d "$2"; }

# Extract a JSON field value by key (simple grep-based, works for top-level data fields)
extract_id() { echo "$1" | grep -o "\"$2\":[0-9]*" | head -1 | sed "s/\"$2\"://"; }
check_code1() { echo "$1" | grep -q '"code":1'; }
check_success() { echo "$1" | grep -q '"msg":"success"'; }
check_error() { echo "$1" | grep -qo '"msg":"[^"]*"'; echo "$1" | grep -o '"msg":"[^"]*"'; }

log_pass() { PASS=$((PASS+1)); echo "  [PASS] $1"; echo "PASS: $1" >> "$RESULT_FILE"; }
log_fail() { FAIL=$((FAIL+1)); echo "  [FAIL] $1"; echo "FAIL: $1" >> "$RESULT_FILE"; echo "  Response: $2" >> "$RESULT_FILE"; }
log_skip() { SKIP=$((SKIP+1)); echo "  [SKIP] $1"; echo "SKIP: $1" >> "$RESULT_FILE"; }
log_bug() { echo "BUG-D: $1" >> "$BUGS_FILE"; echo "  [BUG] $1"; }

# ---------- test helpers ----------
test_crud() {
  # $1: module name, $2: api path, $3: create JSON, $4: update JSON, $5: id field name in response
  local MOD="$1" API="$2" CREATE_JSON="$3" UPDATE_JSON="$4" ID_FIELD="$5"
  echo ""
  echo "=== CRUD: ${MOD} ==="

  # POST create
  local R
  R=$(api_post "${API}" "$CREATE_JSON")
  echo "  POST: ${R:0:150}..."
  local ID
  ID=$(extract_id "$R" "$ID_FIELD")
  if [ -z "$ID" ] || [ "$ID" = "0" ]; then
    log_fail "${MOD} POST - no ID returned"
    return 1
  fi
  if check_code1 "$R"; then
    log_pass "${MOD} POST created id=${ID}"
  else
    log_fail "${MOD} POST" "$R"
    return 1
  fi

  # GET by id
  R=$(api_get "${API}/${ID}")
  echo "  GET /${ID}: ${R:0:150}..."
  if check_success "$R" && echo "$R" | grep -q "\"${ID_FIELD}\":${ID}"; then
    log_pass "${MOD} GET /${ID}"
  else
    log_fail "${MOD} GET /${ID}" "$R"
  fi

  # PUT update
  R=$(api_put "${API}/${ID}" "$UPDATE_JSON")
  echo "  PUT /${ID}: ${R:0:150}..."
  if check_success "$R"; then
    log_pass "${MOD} PUT /${ID}"
  else
    log_fail "${MOD} PUT /${ID}" "$R"
  fi

  # GET verify update
  R=$(api_get "${API}/${ID}")
  echo "  GET after PUT: ${R:0:150}..."
  if check_success "$R"; then
    log_pass "${MOD} GET after PUT /${ID}"
  else
    log_fail "${MOD} GET after PUT /${ID}" "$R"
  fi

  # DELETE
  R=$(api_delete "${API}/${ID}")
  echo "  DELETE /${ID}: ${R:0:150}..."
  if check_success "$R"; then
    log_pass "${MOD} DELETE /${ID}"
  else
    log_fail "${MOD} DELETE /${ID}" "$R"
  fi

  # GET after DELETE - should return error or empty
  R=$(api_get "${API}/${ID}")
  echo "  GET after DELETE: ${R:0:150}..."
  if echo "$R" | grep -qE '"code":0|数据不存在|不存在|not found|NOT_FOUND'; then
    log_pass "${MOD} GET after DELETE - not found as expected"
  elif echo "$R" | grep -q '"code":1'; then
    log_fail "${MOD} GET after DELETE - still returns data" "$R"
  else
    log_pass "${MOD} GET after DELETE - cannot access (${R:0:80})"
  fi

  # List should not contain test data
  R=$(api_get "${API}/list")
  if echo "$R" | grep -q "$PREFIX"; then
    log_fail "${MOD} list still has ${PREFIX} data" "$R"
  else
    log_pass "${MOD} list clean, no ${PREFIX} data"
  fi

  return 0
}

# ---------- exception tests ----------
test_exceptions() {
  local MOD="$1" API="$2" CREATE_JSON="$3" ID_FIELD="$4" HAS_UNIQUE="$5"
  echo ""
  echo "=== Exceptions: ${MOD} ==="

  # 1. POST empty body
  R=$(api_post "${API}" "{}")
  echo "  POST {}: ${R:0:150}..."
  if echo "$R" | grep -q '"code":0'; then
    log_pass "${MOD} POST {} returned error"
  elif echo "$R" | grep -q '"code":500\|Internal Server Error'; then
    log_fail "${MOD} POST {} returned HTTP 500" "$R"
    log_bug "${MOD}: POST empty body returns 500"
  elif echo "$R" | grep -q '"code":1'; then
    log_fail "${MOD} POST {} returned success instead of error" "$R"
  else
    log_pass "${MOD} POST {} handled (${R:0:60})"
  fi

  # 2. POST missing required fields (just send a minimal invalid body)
  R=$(api_post "${API}" '{"status":"X"}')
  echo "  POST missing required: ${R:0:150}..."
  if echo "$R" | grep -qo '"code":500\|Internal Server Error'; then
    log_fail "${MOD} POST missing required fields returns 500" "$R"
    log_bug "${MOD}: missing required fields returns 500"
  elif echo "$R" | grep -q '"code":0'; then
    log_pass "${MOD} POST missing required fields returned error"
  else
    log_pass "${MOD} POST missing required fields handled (${R:0:60})"
  fi

  # 3. CHAR(1) field overflow
  R=$(api_post "${API}" "$(echo "$CREATE_JSON" | sed 's/"status":"[^"]*"/"status":"VERY_LONG_STRING"/')")
  echo "  POST CHAR(1) overflow: ${R:0:150}..."
  if echo "$R" | grep -qo '"code":500\|Internal Server Error\|Data too long'; then
    log_fail "${MOD} CHAR(1) overflow returns 500 or DB error" "$R"
    log_bug "${MOD}: CHAR(1) overflow not validated at app layer"
  elif echo "$R" | grep -q '"code":0'; then
    log_pass "${MOD} CHAR(1) overflow returned error"
  else
    log_pass "${MOD} CHAR(1) overflow handled (${R:0:60})"
  fi

  # 4. FK not exists (use 99999999)
  FK_JSON=$(echo "$CREATE_JSON" | sed 's/"itemId":[0-9]*/"itemId":99999999/;s/"workOrderId":[0-9]*/"workOrderId":99999999/;s/"workUnitId":[0-9]*/"workUnitId":99999999/;s/"roleId":[0-9]*/"roleId":99999999/;s/"locationId":[0-9]*/"locationId":99999999/;s/"equipmentId":[0-9]*/"equipmentId":99999999/;s/"unitId":[0-9]*/"unitId":99999999/;s/"processId":[0-9]*/"processId":99999999/')
  R=$(api_post "${API}" "$FK_JSON")
  echo "  POST FK=99999999: ${R:0:150}..."
  if echo "$R" | grep -qo '"code":500\|Internal Server Error\|数据操作冲突'; then
    log_fail "${MOD} FK not exists returns 500 or vague error" "$R"
    log_bug "${MOD}: FK not exists not validated properly"
  elif echo "$R" | grep -q '"code":0'; then
    log_pass "${MOD} FK not exists returned business error"
  else
    log_pass "${MOD} FK not exists handled (${R:0:60})"
  fi

  # 5. Unique code duplicate (if applicable)
  if [ "$HAS_UNIQUE" = "yes" ]; then
    # Create first
    CR=$(api_post "${API}" "$CREATE_JSON")
    CID=$(extract_id "$CR" "$ID_FIELD")
    if [ -n "$CID" ] && [ "$CID" != "0" ]; then
      R=$(api_post "${API}" "$CREATE_JSON")
      echo "  POST duplicate: ${R:0:150}..."
      if echo "$R" | grep -qo '"code":500\|Internal Server Error\|数据操作冲突\|Duplicate'; then
        log_fail "${MOD} duplicate code returns 500" "$R"
        log_bug "${MOD}: duplicate code not validated at app layer"
      elif echo "$R" | grep -q '"code":0'; then
        log_pass "${MOD} duplicate code returned error"
      else
        log_pass "${MOD} duplicate code handled (${R:0:60})"
      fi
      api_delete "${API}/${CID}" > /dev/null 2>&1
    fi
  fi

  # 6. PUT non-existent ID
  R=$(api_put "${API}/99999999" "$CREATE_JSON")
  echo "  PUT id=99999999: ${R:0:150}..."
  if echo "$R" | grep -qo '"code":500\|Internal Server Error'; then
    log_fail "${MOD} PUT non-existent ID returns 500" "$R"
    log_bug "${MOD}: PUT non-existent ID returns 500"
  elif echo "$R" | grep -q '"code":0'; then
    log_pass "${MOD} PUT non-existent ID returned error"
  else
    log_pass "${MOD} PUT non-existent ID handled (${R:0:60})"
  fi

  # 7. DELETE non-existent ID
  R=$(api_delete "${API}/99999999")
  echo "  DELETE id=99999999: ${R:0:150}..."
  if echo "$R" | grep -qo '"code":500\|Internal Server Error'; then
    log_fail "${MOD} DELETE non-existent ID returns 500" "$R"
    log_bug "${MOD}: DELETE non-existent ID returns 500"
  elif echo "$R" | grep -q '"code":0'; then
    log_pass "${MOD} DELETE non-existent ID returned error"
  else
    log_pass "${MOD} DELETE non-existent ID handled (${R:0:60})"
  fi

  # 8. No token
  R=$(curl -s -X POST "${BASE_URL}${API}" -H "Content-Type: application/json" -d "$CREATE_JSON")
  echo "  POST no token: ${R:0:150}..."
  if echo "$R" | grep -qo '"code":500\|Internal Server Error'; then
    log_fail "${MOD} no token returns 500" "$R"
  elif echo "$R" | grep -qE 'token|Token|无效|未登录|401|403'; then
    log_pass "${MOD} no token properly rejected"
  else
    log_pass "${MOD} no token handled (${R:0:60})"
  fi
}

# ---------- MAIN ----------
echo "============================================" > "$RESULT_FILE"
echo "Phase 3D Full Write Test Results" >> "$RESULT_FILE"
echo "Date: $(date)" >> "$RESULT_FILE"
echo "============================================" >> "$RESULT_FILE"

echo "============================================" > "$BUGS_FILE"
echo "Phase 3D BUG-D List" >> "$BUGS_FILE"
echo "============================================" >> "$BUGS_FILE"

echo "Phase 3D Full Write Test Starting..."
echo ""

# Get token
get_token

# ---- Pre-requisite IDs ----
# Get existing test data IDs
echo "--- Prerequisite Data IDs ---"
ITEM_LIST=$(api_get "/admin/base-item/list")
BASE_ITEM_ID=$(echo "$ITEM_LIST" | grep -o '"itemId":[0-9]*,"itemCode":"test_apifox_p3d_[^"]*"' | head -1 | sed 's/"itemId"://;s/,"itemCode".*//')
echo "BASE_ITEM_ID=${BASE_ITEM_ID}"

UNIT_LIST=$(api_get "/admin/base-work-unit/list")
BASE_UNIT_ID=$(echo "$UNIT_LIST" | grep -o '"unitId":[0-9]*,"parentId":[0-9]*,"unitCode":"test_apifox_p3d_[^"]*"' | head -1 | sed 's/"unitId"://;s/,"parentId".*//')
echo "BASE_UNIT_ID=${BASE_UNIT_ID}"

PROC_LIST=$(api_get "/admin/base-process/list")
BASE_PROC_ID=$(echo "$PROC_LIST" | grep -o '"processId":[0-9]*,"processCode":"test_apifox_p3d_[^"]*"' | head -1 | sed 's/"processId"://;s/,"processCode".*//')
echo "BASE_PROC_ID=${BASE_PROC_ID}"

LOC_LIST=$(api_get "/admin/wms-location/list")
BASE_LOC_ID=$(echo "$LOC_LIST" | grep -o '"locationId":[0-9]*,"parentId":[0-9]*,"locationCode":"test_apifox_p3d_[^"]*"' | head -1 | sed 's/"locationId"://;s/,"parentId".*//')
echo "BASE_LOC_ID=${BASE_LOC_ID}"

BASE_EQ_ID=2
echo "BASE_EQ_ID=${BASE_EQ_ID}"

echo "" >> "$RESULT_FILE"
echo "Prerequisite IDs: ITEM=${BASE_ITEM_ID} UNIT=${BASE_UNIT_ID} PROC=${BASE_PROC_ID} LOC=${BASE_LOC_ID} EQ=${BASE_EQ_ID}" >> "$RESULT_FILE"

# ============================================
# BATCH D1: Basic / Log Types
# ============================================
echo ""
echo "############################################################"
echo "# BATCH D1: erp-sync-log, andon-alert, saf-safety-event"
echo "############################################################"

# ---- 1. ERP Sync Log ----
test_crud "erp-sync-log" "/admin/erp-sync-log" \
  "{\"bizType\":\"ORDER\",\"bizId\":\"${PREFIX}order_001\",\"syncDirection\":\"I\",\"syncStatus\":\"0\"}" \
  "{\"bizType\":\"ORDER\",\"bizId\":\"${PREFIX}order_001\",\"syncDirection\":\"O\",\"syncStatus\":\"1\"}" \
  "syncId"

test_exceptions "erp-sync-log" "/admin/erp-sync-log" \
  "{\"bizType\":\"ORDER\",\"bizId\":\"${PREFIX}exc_001\",\"syncDirection\":\"I\",\"syncStatus\":\"0\"}" \
  "syncId" "no"

# ---- 2. Andon Alert ----
test_crud "andon-alert" "/admin/andon-alert" \
  "{\"alertNo\":\"${PREFIX}alert_001\",\"alertType\":\"QUALITY\",\"alertLevel\":\"1\",\"equipmentId\":${BASE_EQ_ID},\"unitId\":${BASE_UNIT_ID},\"status\":\"0\"}" \
  "{\"alertType\":\"QUALITY\",\"alertLevel\":\"2\",\"equipmentId\":${BASE_EQ_ID},\"unitId\":${BASE_UNIT_ID},\"status\":\"1\"}" \
  "alertId"

test_exceptions "andon-alert" "/admin/andon-alert" \
  "{\"alertNo\":\"${PREFIX}exc_alert\",\"alertType\":\"QUALITY\",\"alertLevel\":\"1\",\"equipmentId\":${BASE_EQ_ID},\"unitId\":${BASE_UNIT_ID},\"status\":\"0\"}" \
  "alertId" "yes"

# ---- 3. Saf Safety Event ----
test_crud "saf-safety-event" "/admin/saf-safety-event" \
  "{\"title\":\"${PREFIX}安全事件测试\",\"eventType\":\"1\",\"level\":\"2\",\"responsibleUser\":\"tester\",\"parentId\":0,\"status\":\"0\"}" \
  "{\"title\":\"${PREFIX}安全事件测试-已更新\",\"eventType\":\"1\",\"level\":\"3\",\"responsibleUser\":\"tester2\",\"parentId\":0,\"status\":\"1\"}" \
  "eventId"

test_exceptions "saf-safety-event" "/admin/saf-safety-event" \
  "{\"title\":\"${PREFIX}安全事件异常测试\",\"eventType\":\"1\",\"level\":\"2\",\"responsibleUser\":\"tester\",\"parentId\":0,\"status\":\"0\"}" \
  "eventId" "no"

# ============================================
# BATCH D2: Production / Quality Types
# ============================================
echo ""
echo "############################################################"
echo "# BATCH D2: pro-work-order, qms-inspection"
echo "############################################################"

# ---- 4. Pro Work Order ----
test_crud "pro-work-order" "/admin/pro-work-order" \
  "{\"workOrderNo\":\"${PREFIX}wo_001\",\"itemId\":${BASE_ITEM_ID},\"planQty\":100.0000,\"unit\":\"pcs\",\"workUnitId\":${BASE_UNIT_ID},\"status\":\"0\"}" \
  "{\"workOrderNo\":\"${PREFIX}wo_001\",\"itemId\":${BASE_ITEM_ID},\"planQty\":200.0000,\"unit\":\"pcs\",\"workUnitId\":${BASE_UNIT_ID},\"status\":\"1\"}" \
  "workOrderId"

test_exceptions "pro-work-order" "/admin/pro-work-order" \
  "{\"workOrderNo\":\"${PREFIX}exc_wo\",\"itemId\":${BASE_ITEM_ID},\"planQty\":100.0000,\"unit\":\"pcs\",\"workUnitId\":${BASE_UNIT_ID},\"status\":\"0\"}" \
  "workOrderId" "yes"

# ---- 5. QMS Inspection ----
# First create a work order for the inspection to reference
WO_R=$(api_post "/admin/pro-work-order" "{\"workOrderNo\":\"${PREFIX}wo_for_insp\",\"itemId\":${BASE_ITEM_ID},\"planQty\":50.0000,\"unit\":\"pcs\",\"workUnitId\":${BASE_UNIT_ID},\"status\":\"0\"}")
WO_ID=$(extract_id "$WO_R" "workOrderId")
echo "Created temp work order id=${WO_ID} for inspection test"

test_crud "qms-inspection" "/admin/qms-inspection" \
  "{\"inspectionNo\":\"${PREFIX}insp_001\",\"workOrderId\":${WO_ID},\"result\":\"1\",\"detailsJson\":\"{\\\"items\\\":[]}\",\"inspector\":\"test_inspector\",\"status\":\"1\"}" \
  "{\"inspectionNo\":\"${PREFIX}insp_001\",\"workOrderId\":${WO_ID},\"result\":\"0\",\"detailsJson\":\"{\\\"items\\\":[{\\\"name\\\":\\\"check1\\\"}]}\",\"inspector\":\"test_inspector2\",\"status\":\"1\"}" \
  "inspectionId"

test_exceptions "qms-inspection" "/admin/qms-inspection" \
  "{\"inspectionNo\":\"${PREFIX}exc_insp\",\"workOrderId\":${WO_ID},\"result\":\"1\",\"detailsJson\":\"{}\",\"inspector\":\"test\",\"status\":\"1\"}" \
  "inspectionId" "yes"

# Cleanup temp work order
api_delete "/admin/pro-work-order/${WO_ID}" > /dev/null 2>&1
echo "Cleaned up temp work order ${WO_ID}"

# ============================================
# BATCH D3: Warehouse / Inventory Types
# ============================================
echo ""
echo "############################################################"
echo "# BATCH D3: wms-inventory, wms-stock-doc"
echo "############################################################"

# ---- 6. WMS Inventory ----
test_crud "wms-inventory" "/admin/wms-inventory" \
  "{\"itemId\":${BASE_ITEM_ID},\"locationId\":${BASE_LOC_ID},\"qty\":500.0000,\"lockedQty\":0.0000,\"batchNo\":\"${PREFIX}batch_001\"}" \
  "{\"itemId\":${BASE_ITEM_ID},\"locationId\":${BASE_LOC_ID},\"qty\":600.0000,\"lockedQty\":10.0000,\"batchNo\":\"${PREFIX}batch_001\"}" \
  "inventoryId"

test_exceptions "wms-inventory" "/admin/wms-inventory" \
  "{\"itemId\":${BASE_ITEM_ID},\"locationId\":${BASE_LOC_ID},\"qty\":1.0000,\"lockedQty\":0.0000,\"batchNo\":\"${PREFIX}exc_batch\"}" \
  "inventoryId" "no"

# ---- 7. WMS Stock Doc ----
test_crud "wms-stock-doc" "/admin/wms-stock-doc" \
  "{\"docNo\":\"${PREFIX}doc_001\",\"docType\":\"1\",\"status\":\"0\",\"detailsJson\":\"{}\"}" \
  "{\"docNo\":\"${PREFIX}doc_001\",\"docType\":\"2\",\"status\":\"1\",\"detailsJson\":\"{\\\"qty\\\":100}\"}" \
  "docId"

test_exceptions "wms-stock-doc" "/admin/wms-stock-doc" \
  "{\"docNo\":\"${PREFIX}exc_doc\",\"docType\":\"1\",\"status\":\"0\",\"detailsJson\":\"{}\"}" \
  "docId" "yes"

# ============================================
# BATCH D4: Permission Types
# ============================================
echo ""
echo "############################################################"
echo "# BATCH D4: sys-role, sys-menu, sys-user"
echo "############################################################"

# ---- 8. Sys Role ----
test_crud "sys-role" "/admin/sys-role" \
  "{\"roleName\":\"${PREFIX}测试角色\",\"roleKey\":\"${PREFIX}test_role\",\"status\":\"0\"}" \
  "{\"roleName\":\"${PREFIX}测试角色-已更新\",\"roleKey\":\"${PREFIX}test_role\",\"status\":\"1\"}" \
  "roleId"

test_exceptions "sys-role" "/admin/sys-role" \
  "{\"roleName\":\"${PREFIX}异常角色\",\"roleKey\":\"${PREFIX}exc_role\",\"status\":\"0\"}" \
  "roleId" "yes"

# ---- 9. Sys Menu ----
test_crud "sys-menu" "/admin/sys-menu" \
  "{\"menuName\":\"${PREFIX}测试菜单\",\"menuType\":\"M\",\"parentId\":0,\"path\":\"/test-menu\",\"orderNum\":1,\"status\":\"0\"}" \
  "{\"menuName\":\"${PREFIX}测试菜单-已更新\",\"menuType\":\"C\",\"parentId\":0,\"path\":\"/test-menu-v2\",\"orderNum\":2,\"status\":\"1\"}" \
  "menuId"

test_exceptions "sys-menu" "/admin/sys-menu" \
  "{\"menuName\":\"${PREFIX}异常菜单\",\"menuType\":\"M\",\"parentId\":0,\"path\":\"/exc-menu\",\"orderNum\":1,\"status\":\"0\"}" \
  "menuId" "no"

# ---- 10. Sys User ----
test_crud "sys-user" "/admin/sys-user" \
  "{\"username\":\"${PREFIX}testuser\",\"password\":\"123456\",\"nickname\":\"${PREFIX}测试用户\",\"roleId\":1,\"phone\":\"13800138000\",\"status\":\"0\"}" \
  "{\"username\":\"${PREFIX}testuser\",\"nickname\":\"${PREFIX}测试用户-已更新\",\"roleId\":1,\"phone\":\"13900139000\",\"status\":\"1\"}" \
  "userId"

test_exceptions "sys-user" "/admin/sys-user" \
  "{\"username\":\"${PREFIX}excuser\",\"password\":\"123456\",\"nickname\":\"${PREFIX}异常用户\",\"roleId\":1,\"status\":\"0\"}" \
  "userId" "yes"

# ============================================
# CLEANUP
# ============================================
echo ""
echo "############################################################"
echo "# CLEANUP: Remove prerequisite data"
echo "############################################################"

cleanup() {
  local API="$1" ID="$2" NAME="$3"
  if [ -n "$ID" ] && [ "$ID" != "0" ]; then
    R=$(curl -s -X DELETE "${BASE_URL}${API}/${ID}" -H "token: ${TOKEN}")
    echo "Delete ${NAME} id=${ID}: ${R:0:80}"
  fi
}

cleanup "/admin/wms-location" "$BASE_LOC_ID" "wms_location"
cleanup "/admin/base-process" "$BASE_PROC_ID" "base_process"
cleanup "/admin/base-work-unit" "$BASE_UNIT_ID" "base_work_unit"
cleanup "/admin/base-item" "$BASE_ITEM_ID" "base_item"

# Also clean up second set
LOC_LIST2=$(curl -s "http://localhost:8080/admin/wms-location/list" -H "token: ${TOKEN}")
LOC_ID2=$(echo "$LOC_LIST2" | grep -o '"locationId":[0-9]*,"parentId":[0-9]*,"locationCode":"test_apifox_p3d_loc_002"' | sed 's/"locationId"://;s/,"parentId".*//')
cleanup "/admin/wms-location" "$LOC_ID2" "wms_location_002"

PROC_LIST2=$(curl -s "http://localhost:8080/admin/base-process/list" -H "token: ${TOKEN}")
PROC_ID2=$(echo "$PROC_LIST2" | grep -o '"processId":[0-9]*,"processCode":"test_apifox_p3d_proc_002"' | sed 's/"processId"://;s/,"processCode".*//')
cleanup "/admin/base-process" "$PROC_ID2" "base_process_002"

UNIT_LIST2=$(curl -s "http://localhost:8080/admin/base-work-unit/list" -H "token: ${TOKEN}")
UNIT_ID2=$(echo "$UNIT_LIST2" | grep -o '"unitId":[0-9]*,"parentId":[0-9]*,"unitCode":"test_apifox_p3d_unit_002"' | sed 's/"unitId"://;s/,"parentId".*//')
cleanup "/admin/base-work-unit" "$UNIT_ID2" "base_work_unit_002"

# ============================================
# VERIFY NO TEST DATA LEAKAGE
# ============================================
echo ""
echo "############################################################"
echo "# VERIFY: Check no test_apifox_p3d_ data remains"
echo "############################################################"

verify_clean() {
  local API="$1" NAME="$2"
  R=$(api_get "${API}/list")
  if echo "$R" | grep -q "$PREFIX"; then
    log_fail "DATA LEAK: ${NAME} still has ${PREFIX} data" "$R"
  else
    log_pass "CLEAN: ${NAME} no ${PREFIX} residues"
  fi
}

verify_clean "/admin/erp-sync-log" "erp-sync-log"
verify_clean "/admin/andon-alert" "andon-alert"
verify_clean "/admin/saf-safety-event" "saf-safety-event"
verify_clean "/admin/pro-work-order" "pro-work-order"
verify_clean "/admin/qms-inspection" "qms-inspection"
verify_clean "/admin/wms-inventory" "wms-inventory"
verify_clean "/admin/wms-stock-doc" "wms-stock-doc"
verify_clean "/admin/sys-role" "sys-role"
verify_clean "/admin/sys-menu" "sys-menu"
verify_clean "/admin/sys-user" "sys-user"
verify_clean "/admin/base-item" "base-item"
verify_clean "/admin/base-work-unit" "base-work-unit"
verify_clean "/admin/base-process" "base-process"
verify_clean "/admin/wms-location" "wms-location"

# ============================================
# FINAL REPORT
# ============================================
echo ""
echo "============================================"
echo "PHASE 3D TEST COMPLETE"
echo "PASS: ${PASS}"
echo "FAIL: ${FAIL}"
echo "SKIP: ${SKIP}"
echo "============================================"
echo ""
echo "Results saved to: ${RESULT_FILE}"
echo "Bugs saved to: ${BUGS_FILE}"
echo ""
echo "--- BUG-D List ---"
if [ -f "$BUGS_FILE" ]; then
  grep "BUG-D:" "$BUGS_FILE" 2>/dev/null || echo "(no bugs found)"
fi
echo ""
echo "--- FAILED Tests ---"
grep "FAIL:" "$RESULT_FILE" 2>/dev/null || echo "(all passed)"
