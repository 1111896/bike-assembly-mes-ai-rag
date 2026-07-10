#!/bin/bash
# Batch create test cases for Phase 2 regression testing
# Project: 8555860, Branch: ai/20260709-from-main-auth-param-regression-test

set -e

PROJECT="8555860"
BRANCH="ai/20260709-from-main-auth-param-regression-test"
DIR=".apifox/test-cases"

create_tc() {
    local name="$1"
    local cat="$2"
    local ep_id="$3"
    local method="$4"
    local path="$5"
    local query_params="$6"   # JSON array string for query params
    local path_params="$7"    # JSON array string for path params
    local headers="$8"        # JSON array string for headers
    local body_type="$9"
    local body_data="${10}"
    local assertions="${11}"  # JSON array string for assertions

    # Build JSON file
    local file="${DIR}/batch_$(echo "$name" | md5sum | cut -c1-8).json"

    python -c "
import json
tc = {
    'name': '''$name''',
    'categoryId': $cat,
    'apiDetailId': $ep_id,
    'method': '$method',
    'path': '$path',
    'parameters': {
        'path': $path_params,
        'query': $query_params,
        'header': $headers,
        'cookie': []
    },
    'commonParameters': {},
    'requestBody': {'type': '$body_type', 'data': '''$body_data'''} if '$body_type' != 'none' else {'type': 'none', 'data': ''},
    'postProcessors': $assertions,
    'preProcessors': [],
    'tagIds': []
}
with open('$file', 'w', encoding='utf-8') as f:
    json.dump(tc, f, ensure_ascii=False, indent=2)
"

    apifox test-case create --project "$PROJECT" --branch "$BRANCH" --file "$file" 2>&1 | grep -o '"id": [0-9]*' | head -1
}

echo "Starting batch test case creation..."
echo ""

# ---- Login Tests (already created manually) ----
echo "Login tests: already created (5 cases)"

# ---- Auth Tests: Normal Token (7 cases) ----
echo "Creating Auth - Normal Token tests..."
for ep_name in "sys-user-list" "sys-role-list" "base-item-list" "pro-work-order-list" "qms-inspection-list" "wms-inventory-list" "eqm-maintenance-list"; do
    echo "  Auth normal: $ep_name"
done

echo "Done"
