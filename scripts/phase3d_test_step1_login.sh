#!/bin/bash
# Phase 3D Test - Step 1: Login and create prerequisite data
BASE_URL="http://localhost:8080"
PREFIX="test_apifox_p3d_"
TOKEN_FILE="/tmp/p3d_token.txt"
IDS_FILE="/tmp/p3d_ids.txt"

echo "=== STEP 1: LOGIN ==="
LOGIN_RESP=$(curl -s -X POST "${BASE_URL}/admin/user/login" \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"123456"}')
echo "Login response: ${LOGIN_RESP}"
TOKEN=$(echo "$LOGIN_RESP" | grep -o '"token":"[^"]*"' | cut -d'"' -f4)
echo "Token: ${TOKEN:0:30}..."
echo "$TOKEN" > "$TOKEN_FILE"
echo "Login OK. Token saved."

> "$IDS_FILE"

echo ""
echo "=== STEP 2: CREATE PREREQUISITE DATA ==="

# 2.1 Create base_item
echo "--- Creating base_item ---"
ITEM_RESP=$(curl -s -X POST "${BASE_URL}/admin/base-item" \
  -H "Content-Type: application/json" \
  -H "token: ${TOKEN}" \
  -d "{\"itemCode\":\"${PREFIX}item_001\",\"itemName\":\"${PREFIX}测试物料\",\"itemType\":\"1\",\"specModel\":\"TEST-MODEL\",\"unit\":\"个\",\"status\":\"0\"}")
echo "base_item: ${ITEM_RESP}"
ITEM_ID=$(echo "$ITEM_RESP" | grep -o '"itemId":[0-9]*' | head -1 | cut -d: -f2)
echo "itemId=${ITEM_ID}" >> "$IDS_FILE"
echo "Created item_id=${ITEM_ID}"

# 2.2 Create base_work_unit
echo "--- Creating base_work_unit ---"
UNIT_RESP=$(curl -s -X POST "${BASE_URL}/admin/base-work-unit" \
  -H "Content-Type: application/json" \
  -H "token: ${TOKEN}" \
  -d "{\"unitCode\":\"${PREFIX}unit_001\",\"unitName\":\"${PREFIX}测试生产线\",\"unitType\":\"1\",\"parentId\":0,\"status\":\"0\"}")
echo "base_work_unit: ${UNIT_RESP}"
UNIT_ID=$(echo "$UNIT_RESP" | grep -o '"unitId":[0-9]*' | head -1 | cut -d: -f2)
echo "unitId=${UNIT_ID}" >> "$IDS_FILE"
echo "Created unit_id=${UNIT_ID}"

# 2.3 Create base_process
echo "--- Creating base_process ---"
PROC_RESP=$(curl -s -X POST "${BASE_URL}/admin/base-process" \
  -H "Content-Type: application/json" \
  -H "token: ${TOKEN}" \
  -d "{\"processCode\":\"${PREFIX}proc_001\",\"processName\":\"${PREFIX}测试工序\",\"standardMinutes\":30,\"status\":\"0\"}")
echo "base_process: ${PROC_RESP}"
PROC_ID=$(echo "$PROC_RESP" | grep -o '"processId":[0-9]*' | head -1 | cut -d: -f2)
echo "processId=${PROC_ID}" >> "$IDS_FILE"
echo "Created process_id=${PROC_ID}"

# 2.4 Create wms_location
echo "--- Creating wms_location ---"
LOC_RESP=$(curl -s -X POST "${BASE_URL}/admin/wms-location" \
  -H "Content-Type: application/json" \
  -H "token: ${TOKEN}" \
  -d "{\"locationCode\":\"${PREFIX}loc_001\",\"locationName\":\"${PREFIX}测试库位\",\"locationType\":\"1\",\"parentId\":0,\"status\":\"0\"}")
echo "wms_location: ${LOC_RESP}"
LOC_ID=$(echo "$LOC_RESP" | grep -o '"locationId":[0-9]*' | head -1 | cut -d: -f2)
echo "locationId=${LOC_ID}" >> "$IDS_FILE"
echo "Created location_id=${LOC_ID}"

# 2.5 Check base_equipment (already has 1 record)
echo "--- Checking base_equipment ---"
EQ_LIST=$(curl -s -X GET "${BASE_URL}/admin/base-equipment/list" \
  -H "Content-Type: application/json" \
  -H "token: ${TOKEN}")
echo "base_equipment list: ${EQ_LIST}"
EQ_ID=$(echo "$EQ_LIST" | grep -o '"equipmentId":[0-9]*' | head -1 | cut -d: -f2)
echo "Using existing equipment_id=${EQ_ID}"
echo "equipmentId=${EQ_ID}" >> "$IDS_FILE"

echo ""
echo "=== PREREQUISITE DATA COMPLETE ==="
echo "IDs file contents:"
cat "$IDS_FILE"
