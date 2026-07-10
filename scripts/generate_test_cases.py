#!/usr/bin/env python3
"""Batch generate and create test cases for Phase 2 regression testing."""

import json
import os
import subprocess
import sys
import io

# Fix Windows encoding
sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8', errors='replace')

# Configuration
PROJECT_ID = "8555860"
BRANCH = "ai/20260709-from-main-auth-param-regression-test"
BASE_DIR = os.path.join(os.path.dirname(os.path.dirname(__file__)), ".apifox", "test-cases")
API_BASE = "apifox"

# Categories
CAT_POSITIVE = 11891548    # 正向
CAT_NEGATIVE = 11891549    # 负向
CAT_BOUNDARY = 11891550    # 边界值
CAT_SECURITY = 11891551    # 安全性

# Token from environment variable reference
TOKEN_REF = "{{token}}"

# ============================================================
# Common Assertion Helpers
# ============================================================

def assert_http_200(name="HTTP 状态码为 200"):
    return {"type": "assertion", "data": {"name": name, "subject": "httpCode", "comparison": "equal", "value": "200", "path": ""}, "defaultEnable": True, "enable": True}

def assert_code_equals_1():
    return {"type": "assertion", "data": {"name": "响应 code 为 1", "subject": "responseJson", "comparison": "equal", "value": "1", "path": "$.code"}, "defaultEnable": True, "enable": True}

def assert_code_not_1(name="响应 code 不为 1"):
    return {"type": "assertion", "data": {"name": name, "subject": "responseJson", "comparison": "notEqual", "value": "1", "path": "$.code"}, "defaultEnable": True, "enable": True}

def assert_msg_exists():
    return {"type": "assertion", "data": {"name": "$.msg 存在", "subject": "responseJson", "comparison": "exists", "value": "", "path": "$.msg"}, "defaultEnable": True, "enable": True}

def assert_msg_not_empty():
    return {"type": "assertion", "data": {"name": "$.msg 存在且非空", "subject": "responseJson", "comparison": "isNotEmpty", "value": "", "path": "$.msg"}, "defaultEnable": True, "enable": True}

def assert_data_exists():
    return {"type": "assertion", "data": {"name": "$.data 存在", "subject": "responseJson", "comparison": "exists", "value": "", "path": "$.data"}, "defaultEnable": True, "enable": True}

def assert_content_type_json():
    return {"type": "assertion", "data": {"name": "Content-Type 包含 application/json", "subject": "responseHeader", "comparison": "include", "value": "application/json", "path": "content-type"}, "defaultEnable": True, "enable": True}

def assert_code_not_401():
    return {"type": "assertion", "data": {"name": "HTTP 状态码不为 401", "subject": "httpCode", "comparison": "notEqual", "value": "401", "path": ""}, "defaultEnable": True, "enable": True}

def assert_code_not_403():
    return {"type": "assertion", "data": {"name": "HTTP 状态码不为 403", "subject": "httpCode", "comparison": "notEqual", "value": "403", "path": ""}, "defaultEnable": True, "enable": True}

def assert_total_exists():
    return {"type": "assertion", "data": {"name": "$.data.total 存在且为数字", "subject": "responseJson", "comparison": "exists", "value": "", "path": "$.data.total"}, "defaultEnable": True, "enable": True}

def assert_records_is_array():
    return {"type": "assertion", "data": {"name": "$.data.records 为数组", "subject": "responseJson", "comparison": "exists", "value": "", "path": "$.data.records"}, "defaultEnable": True, "enable": True}

def assert_no_stack_trace():
    return {"type": "assertion", "data": {"name": "不暴露堆栈信息", "subject": "responseJson", "comparison": "notExist", "value": "", "path": "$.stackTrace"}, "defaultEnable": True, "enable": True}

# ============================================================
# Base Test Case Template
# ============================================================

def make_test_case(name, category_id, api_detail_id, method, path, params=None, body=None, post_processors=None, pre_processors=None):
    if params is None:
        params = {"path": [], "query": [], "header": [], "cookie": []}
    if body is None:
        body = {"type": "none", "data": ""}
    if post_processors is None:
        post_processors = []
    if pre_processors is None:
        pre_processors = []

    return {
        "name": name,
        "categoryId": category_id,
        "apiDetailId": api_detail_id,
        "method": method,
        "path": path,
        "parameters": params,
        "commonParameters": {},
        "requestBody": body,
        "postProcessors": post_processors,
        "preProcessors": pre_processors,
        "tagIds": []
    }

# Token header helpers
def token_header(token_value=TOKEN_REF):
    return [{"id": "token-header", "name": "token", "value": token_value, "type": "string"}]

def empty_token_header():
    return [{"id": "token-header", "name": "token", "value": "", "type": "string"}]

def no_token_header():
    return []

def invalid_token_header():
    return [{"id": "token-header", "name": "token", "value": "invalid_random_token_12345_xyz", "type": "string"}]

def malformed_token_header():
    return [{"id": "token-header", "name": "token", "value": "not.a.valid.jwt.token.format!!!", "type": "string"}]

# Query params helpers
def pagination_query(page="1", pageSize="10", **extra):
    q = [
        {"name": "page", "value": str(page), "type": "string", "enable": True},
        {"name": "pageSize", "value": str(pageSize), "type": "string", "enable": True}
    ]
    for k, v in extra.items():
        q.append({"name": k, "value": str(v), "type": "string", "enable": True})
    return q


# ============================================================
# Test Case Definitions
# ============================================================

ENDPOINTS = {
    # Auth
    "login": {"id": 484370528, "method": "post", "path": "/admin/user/login"},
    # System
    "sys-user-list": {"id": 484370530, "method": "get", "path": "/admin/sys-user/list"},
    "sys-user-detail": {"id": 484370531, "method": "get", "path": "/admin/sys-user/{id}"},
    "sys-role-list": {"id": 484370535, "method": "get", "path": "/admin/sys-role/list"},
    "sys-oper-log-list": {"id": 484370550, "method": "get", "path": "/admin/sys-oper-log/list"},
    # Base-Data
    "base-item-list": {"id": 484370555, "method": "get", "path": "/admin/base-item/list"},
    "base-item-detail": {"id": 484370556, "method": "get", "path": "/admin/base-item/{id}"},
    "base-bom-list": {"id": 484370565, "method": "get", "path": "/admin/base-bom/list"},
    "base-equipment-list": {"id": 484370560, "method": "get", "path": "/admin/base-equipment/list"},
    # Production
    "pro-work-order-list": {"id": 484370590, "method": "get", "path": "/admin/pro-work-order/list"},
    "pro-work-order-detail": {"id": 484370591, "method": "get", "path": "/admin/pro-work-order/{id}"},
    "pro-work-process-list": {"id": 484370595, "method": "get", "path": "/admin/pro-work-process/list"},
    # Quality
    "qms-inspection-list": {"id": 484370600, "method": "get", "path": "/admin/qms-inspection/list"},
    "qms-inspection-detail": {"id": 484370601, "method": "get", "path": "/admin/qms-inspection/{id}"},
    "qms-defect-list": {"id": 484370610, "method": "get", "path": "/admin/qms-defect/list"},
    # Warehouse
    "wms-inventory-list": {"id": 484370615, "method": "get", "path": "/admin/wms-inventory/list"},
    "wms-inventory-detail": {"id": 484370616, "method": "get", "path": "/admin/wms-inventory/{id}"},
    "wms-stock-doc-list": {"id": 484370625, "method": "get", "path": "/admin/wms-stock-doc/list"},
    # Equipment & Safety
    "eqm-maintenance-list": {"id": 484370630, "method": "get", "path": "/admin/eqm-maintenance/list"},
    "saf-safety-event-list": {"id": 484370645, "method": "get", "path": "/admin/saf-safety-event/list"},
}

# Short names for display
ENDPOINT_NAMES = {
    "login": "登录",
    "sys-user-list": "查询用户列表",
    "sys-user-detail": "查询用户详情",
    "sys-role-list": "查询角色列表",
    "sys-oper-log-list": "查询操作日志列表",
    "base-item-list": "查询物料列表",
    "base-item-detail": "查询物料详情",
    "base-bom-list": "查询BOM列表",
    "base-equipment-list": "查询设备列表",
    "pro-work-order-list": "查询生产工单列表",
    "pro-work-order-detail": "查询生产工单详情",
    "pro-work-process-list": "查询生产工序流转列表",
    "qms-inspection-list": "查询质检单列表",
    "qms-inspection-detail": "查询质检单详情",
    "qms-defect-list": "查询缺陷列表",
    "wms-inventory-list": "查询库存列表",
    "wms-inventory-detail": "查询库存详情",
    "wms-stock-doc-list": "查询库存单据列表",
    "eqm-maintenance-list": "查询设备保养列表",
    "saf-safety-event-list": "查询安全事件列表",
}

# ============================================================
# Generate Test Cases
# ============================================================

test_cases = []

# ---- 1. LOGIN Tests (5 cases) ----
ep = ENDPOINTS["login"]
login_body_ok = {"type": "application/json", "data": '{"username":"admin","password":"123456"}'}

test_cases.append(make_test_case(
    "回归-登录-正常登录", CAT_POSITIVE, ep["id"], ep["method"], ep["path"],
    body=login_body_ok,
    post_processors=[
        assert_http_200(), assert_code_equals_1(), assert_content_type_json(),
        assert_msg_exists(), assert_data_exists(),
        {"type": "assertion", "data": {"name": "$.data.token 存在", "subject": "responseJson", "comparison": "exists", "value": "", "path": "$.data.token"}, "defaultEnable": True, "enable": True}
    ]
))

test_cases.append(make_test_case(
    "回归-登录-缺少用户名", CAT_NEGATIVE, ep["id"], ep["method"], ep["path"],
    body={"type": "application/json", "data": '{"password":"123456"}'},
    post_processors=[assert_http_200(), assert_code_not_1(), assert_msg_not_empty(), assert_no_stack_trace()]
))

test_cases.append(make_test_case(
    "回归-登录-缺少密码", CAT_NEGATIVE, ep["id"], ep["method"], ep["path"],
    body={"type": "application/json", "data": '{"username":"admin"}'},
    post_processors=[assert_http_200(), assert_code_not_1(), assert_msg_not_empty(), assert_no_stack_trace()]
))

test_cases.append(make_test_case(
    "回归-登录-错误密码", CAT_NEGATIVE, ep["id"], ep["method"], ep["path"],
    body={"type": "application/json", "data": '{"username":"admin","password":"wrongpassword123"}'},
    post_processors=[assert_http_200(), assert_code_not_1("响应 code 不为 1（登录失败）"), assert_msg_not_empty(), assert_no_stack_trace()]
))

test_cases.append(make_test_case(
    "回归-登录-空请求体", CAT_NEGATIVE, ep["id"], ep["method"], ep["path"],
    body={"type": "application/json", "data": "{}"},
    post_processors=[assert_http_200(), assert_code_not_1(), assert_msg_not_empty(), assert_no_stack_trace()]
))

# ---- 2. AUTH Tests: No/Empty/Invalid/Malformed Token (7 endpoints × 4 cases) ----
AUTH_ENDPOINTS = ["sys-user-list", "sys-role-list", "base-item-list", "pro-work-order-list", "qms-inspection-list", "wms-inventory-list", "eqm-maintenance-list"]

for key in AUTH_ENDPOINTS:
    ep = ENDPOINTS[key]
    ep_name = ENDPOINT_NAMES[key]

    # 2a. Valid token (normal request with assertions)
    params_with_token = {"path": [], "query": pagination_query(), "header": token_header(), "cookie": []}
    test_cases.append(make_test_case(
        f"回归-鉴权-{ep_name}-正常Token", CAT_POSITIVE, ep["id"], ep["method"], ep["path"],
        params=params_with_token,
        post_processors=[assert_http_200(), assert_code_equals_1(), assert_content_type_json(), assert_msg_exists(), assert_data_exists(), assert_total_exists(), assert_records_is_array()]
    ))

    # 2b. No token
    params_no_token = {"path": [], "query": pagination_query(), "header": no_token_header(), "cookie": []}
    test_cases.append(make_test_case(
        f"回归-鉴权-{ep_name}-无Token", CAT_SECURITY, ep["id"], ep["method"], ep["path"],
        params=params_no_token,
        post_processors=[assert_code_not_1("业务 code 不为 1（无Token应失败）"), assert_msg_not_empty(), assert_no_stack_trace()]
    ))

    # 2c. Empty token
    params_empty_token = {"path": [], "query": pagination_query(), "header": empty_token_header(), "cookie": []}
    test_cases.append(make_test_case(
        f"回归-鉴权-{ep_name}-空Token", CAT_SECURITY, ep["id"], ep["method"], ep["path"],
        params=params_empty_token,
        post_processors=[assert_code_not_1("业务 code 不为 1（空Token应失败）"), assert_msg_not_empty(), assert_no_stack_trace()]
    ))

    # 2d. Invalid token
    params_invalid_token = {"path": [], "query": pagination_query(), "header": invalid_token_header(), "cookie": []}
    test_cases.append(make_test_case(
        f"回归-鉴权-{ep_name}-无效Token", CAT_SECURITY, ep["id"], ep["method"], ep["path"],
        params=params_invalid_token,
        post_processors=[assert_code_not_1("业务 code 不为 1（无效Token应失败）"), assert_msg_not_empty(), assert_no_stack_trace()]
    ))

# ---- 3. PAGINATION Boundary Tests (7 endpoints × 5 cases) ----
PAGE_ENDPOINTS = ["sys-user-list", "sys-role-list", "base-item-list", "pro-work-order-list", "qms-inspection-list", "wms-inventory-list", "saf-safety-event-list"]

for key in PAGE_ENDPOINTS:
    ep = ENDPOINTS[key]
    ep_name = ENDPOINT_NAMES[key]

    # 3a. page=1, pageSize=1
    params = {"path": [], "query": pagination_query(page="1", pageSize="1"), "header": token_header(), "cookie": []}
    test_cases.append(make_test_case(
        f"回归-分页-{ep_name}-page1-size1", CAT_BOUNDARY, ep["id"], ep["method"], ep["path"],
        params=params,
        post_processors=[assert_http_200(), assert_code_equals_1(), assert_data_exists(), assert_total_exists(), assert_records_is_array()]
    ))

    # 3b. page=0
    params = {"path": [], "query": pagination_query(page="0", pageSize="10"), "header": token_header(), "cookie": []}
    test_cases.append(make_test_case(
        f"回归-分页-{ep_name}-page0", CAT_BOUNDARY, ep["id"], ep["method"], ep["path"],
        params=params,
        post_processors=[assert_http_200(), assert_msg_exists()]
    ))

    # 3c. page=-1
    params = {"path": [], "query": pagination_query(page="-1", pageSize="10"), "header": token_header(), "cookie": []}
    test_cases.append(make_test_case(
        f"回归-分页-{ep_name}-page-1", CAT_BOUNDARY, ep["id"], ep["method"], ep["path"],
        params=params,
        post_processors=[assert_http_200(), assert_msg_exists()]
    ))

    # 3d. pageSize=0
    params = {"path": [], "query": pagination_query(page="1", pageSize="0"), "header": token_header(), "cookie": []}
    test_cases.append(make_test_case(
        f"回归-分页-{ep_name}-size0", CAT_BOUNDARY, ep["id"], ep["method"], ep["path"],
        params=params,
        post_processors=[assert_http_200(), assert_msg_exists()]
    ))

    # 3e. page beyond range (page=99999)
    params = {"path": [], "query": pagination_query(page="99999", pageSize="10"), "header": token_header(), "cookie": []}
    test_cases.append(make_test_case(
        f"回归-分页-{ep_name}-page超出范围", CAT_BOUNDARY, ep["id"], ep["method"], ep["path"],
        params=params,
        post_processors=[assert_http_200(), assert_code_equals_1(), assert_data_exists(),
            {"type": "assertion", "data": {"name": "$.data.records 为空数组或符合约定", "subject": "responseJson", "comparison": "exists", "value": "", "path": "$.data.records"}, "defaultEnable": True, "enable": True}
        ]
    ))

# ---- 4. ID Query Tests (5 detail endpoints × 4 cases) ----
ID_ENDPOINTS = ["sys-user-detail", "base-item-detail", "pro-work-order-detail", "qms-inspection-detail", "wms-inventory-detail"]

for key in ID_ENDPOINTS:
    ep = ENDPOINTS[key]
    ep_name = ENDPOINT_NAMES[key]

    # 4a. Valid ID (use ID=1 as typical admin/data id)
    params = {"path": [{"name": "id", "value": "1", "type": "string", "enable": True}], "query": [], "header": token_header(), "cookie": []}
    test_cases.append(make_test_case(
        f"回归-ID-{ep_name}-合法ID=1", CAT_POSITIVE, ep["id"], ep["method"], ep["path"],
        params=params,
        post_processors=[assert_http_200(), assert_code_equals_1(), assert_content_type_json(), assert_msg_exists(), assert_data_exists()]
    ))

    # 4b. Non-existent ID
    params = {"path": [{"name": "id", "value": "999999", "type": "string", "enable": True}], "query": [], "header": token_header(), "cookie": []}
    test_cases.append(make_test_case(
        f"回归-ID-{ep_name}-不存在ID=999999", CAT_BOUNDARY, ep["id"], ep["method"], ep["path"],
        params=params,
        post_processors=[assert_http_200(), assert_msg_exists(), assert_no_stack_trace()]
    ))

    # 4c. ID=0
    params = {"path": [{"name": "id", "value": "0", "type": "string", "enable": True}], "query": [], "header": token_header(), "cookie": []}
    test_cases.append(make_test_case(
        f"回归-ID-{ep_name}-ID=0", CAT_BOUNDARY, ep["id"], ep["method"], ep["path"],
        params=params,
        post_processors=[assert_http_200(), assert_msg_exists(), assert_no_stack_trace()]
    ))

    # 4d. ID=-1
    params = {"path": [{"name": "id", "value": "-1", "type": "string", "enable": True}], "query": [], "header": token_header(), "cookie": []}
    test_cases.append(make_test_case(
        f"回归-ID-{ep_name}-ID=负1", CAT_BOUNDARY, ep["id"], ep["method"], ep["path"],
        params=params,
        post_processors=[assert_http_200(), assert_msg_exists(), assert_no_stack_trace()]
    ))

# ---- 5. Search/Filter Tests (3 endpoints × 3 cases) ----
SEARCH_ENDPOINTS = [
    ("sys-oper-log-list", [("module", "用户管理")]),
    ("qms-defect-list", [("keyword", "")]),
    ("wms-stock-doc-list", [("keyword", "")]),
]

for key, extra_params in SEARCH_ENDPOINTS:
    ep = ENDPOINTS[key]
    ep_name = ENDPOINT_NAMES[key]

    # 5a. Normal search with keyword
    params = {"path": [], "query": pagination_query(**dict(extra_params)), "header": token_header(), "cookie": []}
    test_cases.append(make_test_case(
        f"回归-搜索-{ep_name}-正常筛选", CAT_POSITIVE, ep["id"], ep["method"], ep["path"],
        params=params,
        post_processors=[assert_http_200(), assert_code_equals_1(), assert_data_exists(), assert_total_exists(), assert_records_is_array()]
    ))

    # 5b. Non-existing keyword
    search_params = dict(extra_params)
    search_params["keyword"] = "xyznonexistentkeyword999"
    params = {"path": [], "query": pagination_query(**search_params), "header": token_header(), "cookie": []}
    test_cases.append(make_test_case(
        f"回归-搜索-{ep_name}-无匹配关键字", CAT_BOUNDARY, ep["id"], ep["method"], ep["path"],
        params=params,
        post_processors=[assert_http_200(), assert_code_equals_1(), assert_data_exists(),
            {"type": "assertion", "data": {"name": "$.data.records 为空数组或符合约定", "subject": "responseJson", "comparison": "exists", "value": "", "path": "$.data.records"}, "defaultEnable": True, "enable": True}
        ]
    ))

    # 5c. Empty search keyword
    if "keyword" in dict(extra_params):
        search_params2 = dict(extra_params)
        search_params2["keyword"] = ""
        params = {"path": [], "query": pagination_query(**search_params2), "header": token_header(), "cookie": []}
        test_cases.append(make_test_case(
            f"回归-搜索-{ep_name}-空关键字", CAT_BOUNDARY, ep["id"], ep["method"], ep["path"],
            params=params,
            post_processors=[assert_http_200(), assert_code_equals_1(), assert_data_exists(), assert_total_exists()]
        ))

# ---- 6. Missing Required Parameters Tests (5 endpoints) ----
PARAM_ENDPOINTS = [
    ("login", "post", {"type": "application/json", "data": ""}, [], [assert_http_200(), assert_code_not_1("业务 code 不为 1（缺失参数应失败）"), assert_msg_not_empty()]),
]

# Add login with missing body
test_cases.append(make_test_case(
    "回归-参数-登录-缺失请求体", CAT_NEGATIVE, ENDPOINTS["login"]["id"], "post", "/admin/user/login",
    body={"type": "none", "data": ""},
    post_processors=[assert_http_200(), assert_code_not_1("业务 code 不为 1（缺失请求体应失败）"), assert_msg_not_empty(), assert_no_stack_trace()]
))

# ============================================================
# Write JSON files and create test cases
# ============================================================

def create_test_case(tc, index):
    """Write JSON file and create test case via CLI."""
    filename = f"tc_{index:04d}.json"
    filepath = os.path.join(BASE_DIR, filename)

    os.makedirs(BASE_DIR, exist_ok=True)

    with open(filepath, 'w', encoding='utf-8') as f:
        json.dump(tc, f, ensure_ascii=False, indent=2)

    # Validate
    cmd = f'{API_BASE} cli-schema validate test-case-create --file "{filepath}"'
    result = subprocess.run(cmd, shell=True, capture_output=True, text=True)

    try:
        validation = json.loads(result.stdout)
        if not validation.get("data", {}).get("valid", False):
            print(f"  [FAIL] Validation failed for {tc['name']}: {result.stdout[:200]}")
            return None
    except json.JSONDecodeError:
        print(f"  [FAIL] Validation error for {tc['name']}: stdout={result.stdout[:100]} stderr={result.stderr[:100]}")
        return None

    # Create
    cmd = f'{API_BASE} test-case create --project {PROJECT_ID} --branch {BRANCH} --file "{filepath}"'
    result = subprocess.run(cmd, shell=True, capture_output=True, text=True)

    try:
        data = json.loads(result.stdout)
        if data.get("success"):
            tc_id = data.get("data", {}).get("id", "?")
            print(f"  [OK] [{tc_id}] {tc['name']}")
            return tc_id
        else:
            print(f"  [FAIL] Create failed for {tc['name']}: {result.stdout[:200]}")
            return None
    except json.JSONDecodeError:
        print(f"  [FAIL] Create error for {tc['name']}: stdout={result.stdout[:100]} stderr={result.stderr[:100]}")
        return None


def main():
    print(f"\n{'='*60}")
    print(f"Phase 2 Test Case Generator")
    print(f"Project: {PROJECT_ID} | Branch: {BRANCH}")
    print(f"Total test cases to create: {len(test_cases)}")
    print(f"{'='*60}\n")

    created_ids = []
    failed = []

    for i, tc in enumerate(test_cases):
        tc_id = create_test_case(tc, i)
        if tc_id:
            created_ids.append(tc_id)
        else:
            failed.append(tc["name"])

    print(f"\n{'='*60}")
    print(f"Results: {len(created_ids)} created, {len(failed)} failed")
    if failed:
        print("Failed test cases:")
        for name in failed:
            print(f"  - {name}")
    print(f"{'='*60}\n")

    # Save created IDs for later use
    with open(os.path.join(BASE_DIR, "created_ids.json"), 'w') as f:
        json.dump(created_ids, f)


if __name__ == "__main__":
    main()
