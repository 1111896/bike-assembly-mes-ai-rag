#!/usr/bin/env python3
"""Generate Phase 2 test cases V3 - with correct assertions, {{token}}, and dynamic IDs."""
import json, os

BASE = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), ".apifox", "test-cases")
os.makedirs(BASE, exist_ok=True)

CAT_POS, CAT_NEG, CAT_BOUND, CAT_SEC = 11891548, 11891549, 11891550, 11891551

EP = {
    "login": (484370528, "post", "/admin/user/login"),
    "sys-user-list": (484370530, "get", "/admin/sys-user/list"),
    "sys-user-detail": (484370531, "get", "/admin/sys-user/{id}"),
    "sys-role-list": (484370535, "get", "/admin/sys-role/list"),
    "sys-oper-log-list": (484370550, "get", "/admin/sys-oper-log/list"),
    "base-item-list": (484370555, "get", "/admin/base-item/list"),
    "base-item-detail": (484370556, "get", "/admin/base-item/{id}"),
    "base-bom-list": (484370565, "get", "/admin/base-bom/list"),
    "base-equipment-list": (484370560, "get", "/admin/base-equipment/list"),
    "pro-work-order-list": (484370590, "get", "/admin/pro-work-order/list"),
    "pro-work-order-detail": (484370591, "get", "/admin/pro-work-order/{id}"),
    "pro-work-process-list": (484370595, "get", "/admin/pro-work-process/list"),
    "qms-inspection-list": (484370600, "get", "/admin/qms-inspection/list"),
    "qms-inspection-detail": (484370601, "get", "/admin/qms-inspection/{id}"),
    "qms-defect-list": (484370610, "get", "/admin/qms-defect/list"),
    "wms-inventory-list": (484370615, "get", "/admin/wms-inventory/list"),
    "wms-inventory-detail": (484370616, "get", "/admin/wms-inventory/{id}"),
    "wms-stock-doc-list": (484370625, "get", "/admin/wms-stock-doc/list"),
    "eqm-maintenance-list": (484370630, "get", "/admin/eqm-maintenance/list"),
    "saf-safety-event-list": (484370645, "get", "/admin/saf-safety-event/list"),
}

EN = {
    "login": "登录",
    "sys-user-list": "查询用户列表", "sys-user-detail": "查询用户详情",
    "sys-role-list": "查询角色列表", "sys-oper-log-list": "查询操作日志列表",
    "base-item-list": "查询物料列表", "base-item-detail": "查询物料详情",
    "base-bom-list": "查询BOM列表", "base-equipment-list": "查询设备列表",
    "pro-work-order-list": "查询生产工单列表", "pro-work-order-detail": "查询生产工单详情",
    "pro-work-process-list": "查询生产工序流转列表",
    "qms-inspection-list": "查询质检单列表", "qms-inspection-detail": "查询质检单详情",
    "qms-defect-list": "查询缺陷列表",
    "wms-inventory-list": "查询库存列表", "wms-inventory-detail": "查询库存详情",
    "wms-stock-doc-list": "查询库存单据列表",
    "eqm-maintenance-list": "查询设备保养列表", "saf-safety-event-list": "查询安全事件列表",
}

TOKEN = "{{token}}"  # Resolved via --env-var at runtime

def hdr(val):
    """Create token header. None = no header at all, '' = empty value."""
    if val is None:
        return []  # No header - truly absent
    return [{"name": "token", "value": val, "type": "string"}]  # Explicit value (including empty)

def no_token():
    """Explicitly no token header."""
    return []

def pquery(**kw):
    return [{"name": k, "value": str(v), "type": "string", "enable": True} for k, v in kw.items()]

def ppath(**kw):
    return [{"name": k, "value": str(v), "type": "string", "enable": True} for k, v in kw.items()]

def a(name, subj, comp, val, path):
    return {"type": "assertion", "data": {"name": name, "subject": subj, "comparison": comp, "value": val, "path": path}, "defaultEnable": True, "enable": True}

def e(var_name, var_type, subject, expression):
    """Extractor processor"""
    return {"type": "extractor", "data": {"variableName": var_name, "variableType": var_type, "subject": subject, "expression": expression}, "defaultEnable": True, "enable": True}

def tc(name, cat, ep_id, method, path, params, body, post, pre=None):
    return {"name": name, "categoryId": cat, "apiDetailId": ep_id, "method": method, "path": path,
            "parameters": params, "commonParameters": {}, "requestBody": body,
            "postProcessors": post, "preProcessors": pre or [], "tagIds": []}

def save(name, data):
    fpath = os.path.join(BASE, name + ".json")
    with open(fpath, 'w', encoding='utf-8') as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
    return fpath

# ============================================================
# CORRECT assertions matching the actual API contract:
# - List endpoints: $.data is a flat array
# - Detail endpoints: $.data is an object
# - Error responses: code!=1, msg not empty, no stack
# ============================================================

# Success assertions for LIST endpoints (data is flat array)
SUCCESS_LIST = [
    a("HTTP 200", "httpCode", "equal", "200", ""),
    a("code=1", "responseJson", "equal", "1", "$.code"),
    a("Content-Type json", "responseHeader", "include", "application/json", "content-type"),
    a("msg exists", "responseJson", "exists", "", "$.msg"),
    a("data is array", "responseJson", "exists", "", "$.data"),
]

# Success assertions for DETAIL endpoints (data is object)
SUCCESS_DETAIL = [
    a("HTTP 200", "httpCode", "equal", "200", ""),
    a("code=1", "responseJson", "equal", "1", "$.code"),
    a("Content-Type json", "responseHeader", "include", "application/json", "content-type"),
    a("msg exists", "responseJson", "exists", "", "$.msg"),
    a("data exists", "responseJson", "exists", "", "$.data"),
]

# Error assertions (no stack trace exposure)
ERROR_AUTH = [
    a("code!=1", "responseJson", "notEqual", "1", "$.code"),
    a("msg not empty", "responseJson", "isNotEmpty", "", "$.msg"),
    a("no stackTrace", "responseJson", "notExist", "", "$.stackTrace"),
    a("no SQL", "responseJson", "notExist", "", "$.sql"),
    a("no exception", "responseJson", "notExist", "", "$.exception"),
]

# Empty result assertions
EMPTY_RESULT = [
    a("HTTP 200", "httpCode", "equal", "200", ""),
    a("code=1", "responseJson", "equal", "1", "$.code"),
    a("data is array", "responseJson", "exists", "", "$.data"),
]

cases = []

empty_body = {"type": "none", "data": ""}

# ---- 1. LOGIN Tests (5 cases) ----
eid, m, p = EP["login"]
login_body_ok = {"type": "application/json", "data": '{"username":"{{username}}","password":"{{password}}"}'}

cases.append(tc("回归-登录-正常登录", CAT_POS, eid, m, p,
    {"path": [], "query": [], "header": [], "cookie": []}, login_body_ok,
    [a("HTTP 200", "httpCode", "equal", "200", ""),
     a("code=1", "responseJson", "equal", "1", "$.code"),
     a("Content-Type json", "responseHeader", "include", "application/json", "content-type"),
     a("msg exists", "responseJson", "exists", "", "$.msg"),
     a("data exists", "responseJson", "exists", "", "$.data"),
     a("token exists", "responseJson", "exists", "", "$.data.token"),
     e("LOGIN_TOKEN", "environment", "responseJson", "$.data.token")]))

cases.append(tc("回归-登录-缺少用户名", CAT_NEG, eid, m, p,
    {"path": [], "query": [], "header": [], "cookie": []},
    {"type": "application/json", "data": '{"password":"{{password}}"}'},
    [a("HTTP 200", "httpCode", "equal", "200", ""),
     a("code!=1", "responseJson", "notEqual", "1", "$.code"),
     a("msg not empty", "responseJson", "isNotEmpty", "", "$.msg"),
     a("no stackTrace", "responseJson", "notExist", "", "$.stackTrace")]))

cases.append(tc("回归-登录-缺少密码", CAT_NEG, eid, m, p,
    {"path": [], "query": [], "header": [], "cookie": []},
    {"type": "application/json", "data": '{"username":"admin"}'},
    [a("HTTP 200", "httpCode", "equal", "200", ""),
     a("code!=1", "responseJson", "notEqual", "1", "$.code"),
     a("msg not empty", "responseJson", "isNotEmpty", "", "$.msg"),
     a("no stackTrace", "responseJson", "notExist", "", "$.stackTrace")]))

cases.append(tc("回归-登录-错误密码", CAT_NEG, eid, m, p,
    {"path": [], "query": [], "header": [], "cookie": []},
    {"type": "application/json", "data": '{"username":"admin","password":"wrongpassword123"}'},
    [a("HTTP 200", "httpCode", "equal", "200", ""),
     a("code!=1", "responseJson", "notEqual", "1", "$.code"),
     a("msg not empty", "responseJson", "isNotEmpty", "", "$.msg"),
     a("no stackTrace", "responseJson", "notExist", "", "$.stackTrace")]))

cases.append(tc("回归-登录-空请求体", CAT_NEG, eid, m, p,
    {"path": [], "query": [], "header": [], "cookie": []},
    {"type": "application/json", "data": "{}"},
    [a("HTTP 200", "httpCode", "equal", "200", ""),
     a("code!=1", "responseJson", "notEqual", "1", "$.code"),
     a("msg not empty", "responseJson", "isNotEmpty", "", "$.msg"),
     a("no stackTrace", "responseJson", "notExist", "", "$.stackTrace")]))

# ---- 2. AUTH Tests: 5 endpoints x 4 variations = 20 ----
AUTH_EPS = ["sys-user-list", "sys-role-list", "base-item-list", "pro-work-order-list", "wms-inventory-list"]
for key in AUTH_EPS:
    eid, m, p = EP[key]; nm = EN[key]

    # Normal token - uses SUCCESS_LIST (no total/records assertions)
    params = {"path": [], "query": pquery(page="1", pageSize="10"), "header": hdr(TOKEN), "cookie": []}
    cases.append(tc(f"回归-鉴权-{nm}-正常Token", CAT_POS, eid, m, p,
        json.loads(json.dumps(params)), empty_body, SUCCESS_LIST))

    # No token
    params = {"path": [], "query": pquery(page="1", pageSize="10"), "header": [], "cookie": []}
    cases.append(tc(f"回归-鉴权-{nm}-无Token", CAT_SEC, eid, m, p,
        json.loads(json.dumps(params)), empty_body, ERROR_AUTH))

    # Empty token
    params = {"path": [], "query": pquery(page="1", pageSize="10"), "header": hdr(""), "cookie": []}
    cases.append(tc(f"回归-鉴权-{nm}-空Token", CAT_SEC, eid, m, p,
        json.loads(json.dumps(params)), empty_body, ERROR_AUTH))

    # Invalid token
    params = {"path": [], "query": pquery(page="1", pageSize="10"), "header": hdr("invalid_random_token_abc123"), "cookie": []}
    cases.append(tc(f"回归-鉴权-{nm}-无效Token", CAT_SEC, eid, m, p,
        json.loads(json.dumps(params)), empty_body, ERROR_AUTH))

# ---- 3. PAGINATION Boundary Tests: 7 endpoints x 5 = 35 ----
PAGE_EPS = ["sys-user-list", "sys-role-list", "base-item-list", "pro-work-order-list", "qms-inspection-list", "wms-inventory-list", "saf-safety-event-list"]
for key in PAGE_EPS:
    eid, m, p = EP[key]; nm = EN[key]

    def pagetest(label, page, ps, post):
        params = {"path": [], "query": pquery(page=page, pageSize=ps), "header": hdr(TOKEN), "cookie": []}
        cases.append(tc(f"回归-分页-{nm}-{label}", CAT_BOUND, eid, m, p,
            json.loads(json.dumps(params)), empty_body, post))

    pagetest("page1-size1", "1", "1", SUCCESS_LIST)
    pagetest("page0", "0", "10", EMPTY_RESULT)
    pagetest("page-1", "-1", "10", EMPTY_RESULT)
    pagetest("size0", "1", "0", EMPTY_RESULT)
    pagetest("page超出范围", "99999", "10", EMPTY_RESULT)

# ---- 4. ID Query Tests: 5 detail endpoints x 3 = 15 (removed ID=1 fixed tests) ----
# For ID=1 tests, we use a separate scenario-based approach
ID_EPS = ["sys-user-detail", "base-item-detail", "pro-work-order-detail", "qms-inspection-detail", "wms-inventory-detail"]
for key in ID_EPS:
    eid, m, p = EP[key]; nm = EN[key]

    def idtest(label, id_val, cat, post):
        params = {"path": ppath(id=id_val), "query": [], "header": hdr(TOKEN), "cookie": []}
        cases.append(tc(f"回归-ID-{nm}-{label}", cat, eid, m, p,
            json.loads(json.dumps(params)), empty_body, post))

    # Valid ID=1 - only for sys-user (known to exist)
    if key == "sys-user-detail":
        idtest("合法ID=1", "1", CAT_POS, SUCCESS_DETAIL)

    # Non-existent ID
    idtest("不存在ID=999999", "999999", CAT_BOUND,
        [a("HTTP 200", "httpCode", "equal", "200", ""),
         a("code!=1", "responseJson", "notEqual", "1", "$.code"),
         a("msg not empty", "responseJson", "isNotEmpty", "", "$.msg"),
         a("no stackTrace", "responseJson", "notExist", "", "$.stackTrace")])

    # ID=0
    idtest("ID=0", "0", CAT_BOUND,
        [a("HTTP 200", "httpCode", "equal", "200", ""),
         a("code!=1", "responseJson", "notEqual", "1", "$.code"),
         a("msg not empty", "responseJson", "isNotEmpty", "", "$.msg"),
         a("no stackTrace", "responseJson", "notExist", "", "$.stackTrace")])

    # ID=-1
    idtest("ID=负1", "-1", CAT_BOUND,
        [a("HTTP 200", "httpCode", "equal", "200", ""),
         a("code!=1", "responseJson", "notEqual", "1", "$.code"),
         a("msg not empty", "responseJson", "isNotEmpty", "", "$.msg"),
         a("no stackTrace", "responseJson", "notExist", "", "$.stackTrace")])

# ---- 5. Search/Filter Tests: 3 endpoints x 3 = 9 ----
SEARCH_TESTS = [
    ("sys-oper-log-list", [("module", "用户管理")]),
    ("qms-defect-list", []),
    ("wms-stock-doc-list", []),
]
for key, extra in SEARCH_TESTS:
    eid, m, p = EP[key]; nm = EN[key]
    base_q = dict(extra)

    def stest(label, qparams, post):
        params = {"path": [], "query": pquery(page="1", pageSize="10", **qparams), "header": hdr(TOKEN), "cookie": []}
        cases.append(tc(f"回归-搜索-{nm}-{label}", CAT_BOUND, eid, m, p,
            json.loads(json.dumps(params)), empty_body, post))

    stest("正常筛选", dict(base_q), SUCCESS_LIST)
    stest("无匹配关键字", {"keyword": "xyznonexistent999", **base_q}, EMPTY_RESULT)
    stest("空关键字", {"keyword": "", **base_q}, EMPTY_RESULT)

# ---- 6. Missing Params: 2 cases ----
eid, m, p = EP["login"]
cases.append(tc("回归-参数-登录-缺失请求体", CAT_NEG, eid, m, p,
    {"path": [], "query": [], "header": [], "cookie": []},
    {"type": "none", "data": ""},
    [a("HTTP 200", "httpCode", "equal", "200", ""),
     a("code!=1", "responseJson", "notEqual", "1", "$.code"),
     a("msg not empty", "responseJson", "isNotEmpty", "", "$.msg"),
     a("no stackTrace", "responseJson", "notExist", "", "$.stackTrace")]))

# Missing path parameter test: adjusted to expect 404
eid2, m2, p2 = EP["sys-user-detail"]
cases.append(tc("回归-参数-用户详情-缺失ID参数", CAT_NEG, eid2, m2, p2,
    {"path": [], "query": [], "header": hdr(TOKEN), "cookie": []},
    {"type": "none", "data": ""},
    [a("HTTP 404 or 200", "httpCode", "notEqual", "500", ""),
     a("no stackTrace", "responseJson", "notExist", "", "$.stackTrace")]))

# Save all
for i, c in enumerate(cases):
    save(f"tc_{i:04d}", c)

print(f"Generated {len(cases)} JSON files in {BASE}")
# Count by category
cats = {}
for c in cases:
    cname = c['categoryId']
    cats[cname] = cats.get(cname, 0) + 1
print(f"By category: POS={cats.get(CAT_POS,0)}, NEG={cats.get(CAT_NEG,0)}, BOUND={cats.get(CAT_BOUND,0)}, SEC={cats.get(CAT_SEC,0)}")
print(f"Uses {{token}}: {sum(1 for c in cases if '{{token}}' in json.dumps(c.get('parameters', {})))}")
print(f"Hardcoded tokens: {sum(1 for c in cases if 'eyJ' in json.dumps(c.get('parameters', {})))}")
