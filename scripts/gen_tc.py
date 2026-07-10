#!/usr/bin/env python3
"""Generate test case JSON files for Phase 2 regression testing."""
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

TOKEN = "eyJhbGciOiJIUzI1NiJ9.eyJ1c2VySWQiOjEsImlhdCI6MTc4MzU4NjA0OSwiZXhwIjoxNzgzNTkzMjQ5fQ.APK9Y8lfZ6lKZraebFNCG-oEENjbXeiMOpR5BR8IIqY"

def hdr(val):
    return [{"name": "token", "value": val, "type": "string"}] if val else []

def pquery(**kw):
    return [{"name": k, "value": str(v), "type": "string", "enable": True} for k, v in kw.items()]

def ppath(**kw):
    return [{"name": k, "value": str(v), "type": "string", "enable": True} for k, v in kw.items()]

def a(name, subj, comp, val, path):
    return {"type": "assertion", "data": {"name": name, "subject": subj, "comparison": comp, "value": val, "path": path}, "defaultEnable": True, "enable": True}

def tc(name, cat, ep_id, method, path, params, body, post):
    return {"name": name, "categoryId": cat, "apiDetailId": ep_id, "method": method, "path": path, "parameters": params, "commonParameters": {}, "requestBody": body, "postProcessors": post, "preProcessors": [], "tagIds": []}

def save(name, data):
    fpath = os.path.join(BASE, name + ".json")
    with open(fpath, 'w', encoding='utf-8') as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
    return fpath

cases = []

# ---- 1. Login (5 cases, already created manually, skip) ----

# ---- 2. Auth Tests: 5 endpoints x 4 variations = 20 cases ----
AUTH_EPS = ["sys-user-list", "sys-role-list", "base-item-list", "pro-work-order-list", "wms-inventory-list"]
for key in AUTH_EPS:
    eid, m, p = EP[key]; nm = EN[key]
    params = {"path": [], "query": pquery(page="1", pageSize="10"), "header": [], "cookie": []}
    body = {"type": "none", "data": ""}

    # Normal
    params["header"] = hdr(TOKEN)
    cases.append(tc(f"回归-鉴权-{nm}-正常Token", CAT_POS, eid, m, p, json.loads(json.dumps(params)), body,
        [a("HTTP 200", "httpCode", "equal", "200", ""), a("code=1", "responseJson", "equal", "1", "$.code"),
         a("Content-Type json", "responseHeader", "include", "application/json", "content-type"),
         a("msg exists", "responseJson", "exists", "", "$.msg"), a("data exists", "responseJson", "exists", "", "$.data"),
         a("total exists", "responseJson", "exists", "", "$.data.total"), a("records array", "responseJson", "exists", "", "$.data.records")]))

    # No token
    params["header"] = hdr("")
    # Remove token header entirely for "no token"
    params["header"] = []
    cases.append(tc(f"回归-鉴权-{nm}-无Token", CAT_SEC, eid, m, p, json.loads(json.dumps(params)), body,
        [a("code!=1(无Token)", "responseJson", "notEqual", "1", "$.code"), a("msg not empty", "responseJson", "isNotEmpty", "", "$.msg"), a("no stack", "responseJson", "notExist", "", "$.stackTrace")]))

    # Empty token
    params["header"] = hdr("")
    cases.append(tc(f"回归-鉴权-{nm}-空Token", CAT_SEC, eid, m, p, json.loads(json.dumps(params)), body,
        [a("code!=1(空Token)", "responseJson", "notEqual", "1", "$.code"), a("msg not empty", "responseJson", "isNotEmpty", "", "$.msg"), a("no stack", "responseJson", "notExist", "", "$.stackTrace")]))

    # Invalid token
    params["header"] = hdr("invalid_random_token_abc123")
    cases.append(tc(f"回归-鉴权-{nm}-无效Token", CAT_SEC, eid, m, p, json.loads(json.dumps(params)), body,
        [a("code!=1(无效Token)", "responseJson", "notEqual", "1", "$.code"), a("msg not empty", "responseJson", "isNotEmpty", "", "$.msg"), a("no stack", "responseJson", "notExist", "", "$.stackTrace")]))

# ---- 3. Pagination Tests: 7 endpoints x 5 = 35 cases ----
PAGE_EPS = ["sys-user-list", "sys-role-list", "base-item-list", "pro-work-order-list", "qms-inspection-list", "wms-inventory-list", "saf-safety-event-list"]
for key in PAGE_EPS:
    eid, m, p = EP[key]; nm = EN[key]
    body = {"type": "none", "data": ""}

    def pagetest(label, page, ps, extra_asserts=None):
        params = {"path": [], "query": pquery(page=page, pageSize=ps), "header": hdr(TOKEN), "cookie": []}
        post = [a("HTTP 200", "httpCode", "equal", "200", ""), a("msg exists", "responseJson", "exists", "", "$.msg")]
        if extra_asserts:
            post.extend(extra_asserts)
        cases.append(tc(f"回归-分页-{nm}-{label}", CAT_BOUND, eid, m, p, json.loads(json.dumps(params)), body, post))

    pagetest("page1-size1", "1", "1", [a("code=1", "responseJson", "equal", "1", "$.code"), a("data exists", "responseJson", "exists", "", "$.data"), a("total exists", "responseJson", "exists", "", "$.data.total"), a("records array", "responseJson", "exists", "", "$.data.records")])
    pagetest("page0", "0", "10")
    pagetest("page-1", "-1", "10")
    pagetest("size0", "1", "0")
    pagetest("page超出范围", "99999", "10", [a("code=1", "responseJson", "equal", "1", "$.code"), a("data exists", "responseJson", "exists", "", "$.data"), a("records exists", "responseJson", "exists", "", "$.data.records")])

# ---- 4. ID Query Tests: 5 endpoints x 4 = 20 cases ----
ID_EPS = ["sys-user-detail", "base-item-detail", "pro-work-order-detail", "qms-inspection-detail", "wms-inventory-detail"]
for key in ID_EPS:
    eid, m, p = EP[key]; nm = EN[key]
    body = {"type": "none", "data": ""}

    def idtest(label, id_val, cat, extra_asserts=None):
        params = {"path": ppath(id=id_val), "query": [], "header": hdr(TOKEN), "cookie": []}
        post = [a("HTTP 200", "httpCode", "equal", "200", ""), a("msg exists", "responseJson", "exists", "", "$.msg"), a("no stack", "responseJson", "notExist", "", "$.stackTrace")]
        if extra_asserts:
            post.extend(extra_asserts)
        cases.append(tc(f"回归-ID-{nm}-{label}", cat, eid, m, p, json.loads(json.dumps(params)), body, post))

    idtest("合法ID=1", "1", CAT_POS, [a("code=1", "responseJson", "equal", "1", "$.code"), a("Content-Type json", "responseHeader", "include", "application/json", "content-type"), a("data exists", "responseJson", "exists", "", "$.data")])
    idtest("不存在ID=999999", "999999", CAT_BOUND)
    idtest("ID=0", "0", CAT_BOUND)
    idtest("ID=负1", "-1", CAT_BOUND)

# ---- 5. Search/Filter Tests: 3 endpoints x 3 = 9 cases ----
SEARCH_TESTS = [
    ("sys-oper-log-list", [("module", "用户管理")]),
    ("qms-defect-list", []),
    ("wms-stock-doc-list", []),
]
for key, extra in SEARCH_TESTS:
    eid, m, p = EP[key]; nm = EN[key]
    body = {"type": "none", "data": ""}
    base_q = dict(extra)

    def stest(label, qparams, extra_asserts=None):
        params = {"path": [], "query": pquery(page="1", pageSize="10", **qparams), "header": hdr(TOKEN), "cookie": []}
        post = [a("HTTP 200", "httpCode", "equal", "200", ""), a("code=1", "responseJson", "equal", "1", "$.code"), a("data exists", "responseJson", "exists", "", "$.data"), a("total exists", "responseJson", "exists", "", "$.data.total"), a("records array", "responseJson", "exists", "", "$.data.records")]
        if extra_asserts:
            post.extend(extra_asserts)
        cases.append(tc(f"回归-搜索-{nm}-{label}", CAT_BOUND, eid, m, p, json.loads(json.dumps(params)), body, post))

    stest("正常筛选", dict(base_q))
    stest("无匹配关键字", {"keyword": "xyznonexistent999", **base_q}, [a("records exists", "responseJson", "exists", "", "$.data.records")])
    stest("空关键字", {"keyword": "", **base_q})

# ---- 6. Missing Params: 2 cases ----
eid, m, p = EP["login"]
cases.append(tc("回归-参数-登录-缺失请求体", CAT_NEG, eid, m, p,
    {"path": [], "query": [], "header": [], "cookie": []},
    {"type": "none", "data": ""},
    [a("HTTP 200", "httpCode", "equal", "200", ""), a("code!=1", "responseJson", "notEqual", "1", "$.code"), a("msg not empty", "responseJson", "isNotEmpty", "", "$.msg"), a("no stack", "responseJson", "notExist", "", "$.stackTrace")]))

# Sys-user-detail missing id parameter
eid2, m2, p2 = EP["sys-user-detail"]
cases.append(tc("回归-参数-用户详情-缺失ID参数", CAT_NEG, eid2, m2, p2,
    {"path": [], "query": [], "header": hdr(TOKEN), "cookie": []},
    {"type": "none", "data": ""},
    [a("HTTP status check", "httpCode", "equal", "200", ""), a("msg exists", "responseJson", "exists", "", "$.msg"), a("no stack", "responseJson", "notExist", "", "$.stackTrace")]))

# Save all
for i, c in enumerate(cases):
    name = f"tc_{i:04d}"
    save(name, c)

print(f"Generated {len(cases)} JSON files in {BASE}")
print("Run the following to create all test cases:")
print(f"  for f in {BASE}/tc_*.json; do apifox test-case create --project 8555860 --branch ai/20260709-from-main-auth-param-regression-test --file \"$f\"; done")
