// Phase 3B: base-equipment write API smoke test (v2 — after DTO validation fix)
// POST → PUT → GET verify → DELETE → GET confirm
// Uses valid unitId from base_work_unit list

const http = require('http');
const BASE = 'localhost';
const PORT = 8080;
const PREFIX = 'apifox_p3b_';  // B-class test prefix

let TOKEN = '';
let createdId = null;
let usedUnitId = null;
let pass = 0, fail = 0;
let results = [];

function request(method, path, data) {
  return new Promise((resolve, reject) => {
    const body = data ? JSON.stringify(data) : '';
    const headers = { 'token': TOKEN };
    if (body) {
      headers['Content-Type'] = 'application/json';
      headers['Content-Length'] = Buffer.byteLength(body);
    }
    const options = { hostname: BASE, port: PORT, path, method, headers };
    const req = http.request(options, (res) => {
      let body = '';
      res.on('data', chunk => body += chunk);
      res.on('end', () => {
        try { resolve({ httpCode: res.statusCode, ...JSON.parse(body) }); }
        catch(e) { resolve({ httpCode: res.statusCode, raw: body }); }
      });
    });
    req.on('error', reject);
    if (body) req.write(body);
    req.end();
  });
}

function record(test, status, detail) {
  results.push({ test, status, detail });
  const icon = status === 'PASS' ? '✅' : '❌';
  console.log(`${icon} [${status}] ${test}: ${detail}`);
  if (status === 'PASS') pass++; else fail++;
}

async function run() {
  console.log('=== Phase 3B v2: base-equipment 写接口通路测试 (DTO校验修复后) ===\n');

  // ── Step 0: Login ──
  try {
    const loginResp = await new Promise((resolve, reject) => {
      const body = JSON.stringify({ username: 'admin', password: '123456' });
      const options = {
        hostname: BASE, port: PORT, path: '/admin/user/login', method: 'POST',
        headers: { 'Content-Type': 'application/json', 'Content-Length': Buffer.byteLength(body) }
      };
      const req = http.request(options, (res) => {
        let b = ''; res.on('data', c => b += c); res.on('end', () => {
          try { resolve({ httpCode: res.statusCode, ...JSON.parse(b) }); }
          catch(e) { resolve({ httpCode: res.statusCode, raw: b }); }
        });
      });
      req.on('error', reject);
      req.write(body);
      req.end();
    });
    if (loginResp.code === 1 && loginResp.data && loginResp.data.token) {
      TOKEN = loginResp.data.token;
      record('0. Login', 'PASS', 'token obtained');
    } else {
      record('0. Login', 'FAIL', JSON.stringify(loginResp).substring(0, 150));
      console.log('\n=== RESULT: ' + pass + '/' + (pass + fail) + ' passed ===');
      return;
    }
  } catch (e) {
    record('0. Login', 'FAIL', e.message);
    console.log('\n=== RESULT: ' + pass + '/' + (pass + fail) + ' passed ===');
    return;
  }

  // ── Step 1: Find valid unitId from base_work_unit list ──
  try {
    const listResp = await request('GET', '/admin/base-work-unit/list');
    if (listResp.code === 1 && listResp.data && listResp.data.length > 0) {
      usedUnitId = listResp.data[0].unitId;
      record('1. FK unitId', 'PASS', 'found unitId=' + usedUnitId + ' from base_work_unit list');
    } else {
      // No existing work units, create one
      const createUnitResp = await request('POST', '/admin/base-work-unit', {
        unitCode: PREFIX + 'unit_' + Date.now(),
        unitName: PREFIX + '测试生产单元',
        unitType: '0'
      });
      if (createUnitResp.code === 1 && createUnitResp.data) {
        usedUnitId = createUnitResp.data.unitId;
        record('1. FK unitId', 'PASS', 'created unitId=' + usedUnitId);
      } else {
        record('1. FK unitId', 'FAIL', 'cannot get or create unitId: ' + JSON.stringify(createUnitResp).substring(0, 150));
        console.log('\n=== RESULT: ' + pass + '/' + (pass + fail) + ' passed ===');
        return;
      }
    }
  } catch (e) {
    record('1. FK unitId', 'FAIL', e.message);
    console.log('\n=== RESULT: ' + pass + '/' + (pass + fail) + ' passed ===');
    return;
  }

  // ── Step 2: POST create ──
  const testCode = PREFIX + 'eq_' + Date.now();
  const createData = {
    equipmentCode: testCode,
    equipmentName: PREFIX + '测试设备',
    unitId: usedUnitId,
    model: 'TEST-MODEL-001',
    status: '0'
  };

  try {
    const postResp = await request('POST', '/admin/base-equipment', createData);
    if (postResp.code === 1 && postResp.data && postResp.data.equipmentId) {
      createdId = postResp.data.equipmentId;
      record('2. POST create', 'PASS', 'equipmentId=' + createdId + ', code=' + testCode);
    } else {
      record('2. POST create', 'FAIL', JSON.stringify(postResp).substring(0, 300));
      createdId = null;
    }
  } catch (e) {
    record('2. POST create', 'FAIL', e.message);
    createdId = null;
  }

  if (!createdId) {
    if (usedUnitId && results.find(r => r.test === '1. FK unitId' && r.detail.includes('created unitId'))) {
      await request('DELETE', '/admin/base-work-unit/' + usedUnitId);
      console.log('  (cleaned up FK unitId=' + usedUnitId + ')');
    }
    console.log('\n=== RESULT: ' + pass + '/' + (pass + fail) + ' passed ===');
    return;
  }

  // ── Step 3: PUT update ──
  try {
    const putResp = await request('PUT', '/admin/base-equipment/' + createdId, {
      equipmentName: PREFIX + '测试设备-已修改',
      model: 'TEST-MODEL-002'
    });
    if (putResp.code === 1) {
      record('3. PUT update', 'PASS', 'equipmentName + model updated via partial PUT');
    } else {
      record('3. PUT update', 'FAIL', JSON.stringify(putResp).substring(0, 200));
    }
  } catch (e) {
    record('3. PUT update', 'FAIL', e.message);
  }

  // ── Step 4: GET verify ──
  try {
    const getResp = await request('GET', '/admin/base-equipment/' + createdId);
    if (getResp.code === 1 && getResp.data) {
      const nameOk = getResp.data.equipmentName === PREFIX + '测试设备-已修改';
      const modelOk = getResp.data.model === 'TEST-MODEL-002';
      if (nameOk && modelOk) {
        record('4. GET verify', 'PASS', 'equipmentName=' + getResp.data.equipmentName + ', model=' + getResp.data.model);
      } else {
        record('4. GET verify', 'FAIL',
          'expected equipmentName=' + PREFIX + '测试设备-已修改' + ' model=TEST-MODEL-002, got ' +
          'equipmentName=' + getResp.data.equipmentName + ' model=' + getResp.data.model);
      }
    } else {
      record('4. GET verify', 'FAIL', JSON.stringify(getResp).substring(0, 200));
    }
  } catch (e) {
    record('4. GET verify', 'FAIL', e.message);
  }

  // ── Step 5: DELETE ──
  const deletedId = createdId; // capture before clearing
  try {
    const delResp = await request('DELETE', '/admin/base-equipment/' + createdId);
    if (delResp.code === 1) {
      record('5. DELETE', 'PASS', 'equipmentId=' + deletedId + ' deleted');
      createdId = null;
    } else {
      record('5. DELETE', 'FAIL', JSON.stringify(delResp).substring(0, 200));
    }
  } catch (e) {
    record('5. DELETE', 'FAIL', e.message);
  }

  // ── Step 6: GET confirm deletion ──
  try {
    const confirmResp = await request('GET', '/admin/base-equipment/' + deletedId);
    if (confirmResp.code === 0) {
      record('6. GET confirm deleted', 'PASS', 'code=0 (not found)');
    } else {
      record('6. GET confirm deleted', 'FAIL', 'still accessible: code=' + confirmResp.code + ' ' + JSON.stringify(confirmResp).substring(0, 150));
    }
  } catch (e) {
    record('6. GET confirm deleted', 'FAIL', e.message);
  }

  // ── Exception tests ──
  console.log('\n--- 异常用例 ---');

  // E1: POST empty body — DTO validation should catch missing required fields
  try {
    const r = await request('POST', '/admin/base-equipment', {});
    if (r.code === 0 && r.msg && r.msg.includes('不能为空')) {
      record('E1. POST empty body', 'PASS', 'code=0 msg=' + r.msg);
    } else if (r.code === 0 && r.msg) {
      record('E1. POST empty body', 'PASS*', 'code=0 but msg not specific: ' + r.msg);
    } else {
      record('E1. POST empty body', 'FAIL', 'expected code=0 with validation error, got ' + JSON.stringify(r).substring(0, 200));
    }
  } catch (e) {
    record('E1. POST empty body', 'FAIL', e.message);
  }

  // E2: POST status超长 (CHAR(1) > 1) — DTO @Size should catch it
  try {
    const r = await request('POST', '/admin/base-equipment', {
      equipmentCode: PREFIX + 'status_long_' + Date.now(),
      equipmentName: PREFIX + 'status超长测试',
      status: 'too_long_status_test'
    });
    if (r.code === 0 && r.msg && (r.msg.includes('长度不能超过1') || r.msg.includes('长度') || r.msg.includes('status'))) {
      record('E2. POST status超长', 'PASS', 'code=0 msg=' + r.msg);
    } else if (r.code === 0 && r.msg) {
      record('E2. POST status超长', 'PASS*', 'code=0 but msg: ' + r.msg);
    } else {
      record('E2. POST status超长', 'FAIL', 'expected validation error, got ' + JSON.stringify(r).substring(0, 200));
    }
  } catch (e) {
    record('E2. POST status超长', 'FAIL', e.message);
  }

  // E3: POST duplicate equipmentCode
  try {
    const listResp = await request('GET', '/admin/base-equipment/list');
    if (listResp.code === 1 && listResp.data && listResp.data.length > 0) {
      const existingCode = listResp.data[0].equipmentCode;
      const r = await request('POST', '/admin/base-equipment', {
        equipmentCode: existingCode,
        equipmentName: PREFIX + 'duplicate_test'
      });
      if (r.code === 0 && r.msg) {
        record('E3. POST duplicate code', 'PASS', 'code=0 msg=' + r.msg);
      } else {
        record('E3. POST duplicate code', 'FAIL', 'expected code=0, got ' + JSON.stringify(r).substring(0, 200));
      }
    } else {
      record('E3. POST duplicate code', 'SKIP', 'no existing equipment to test duplicate');
      pass++;
    }
  } catch (e) {
    record('E3. POST duplicate code', 'FAIL', e.message);
  }

  // E4: PUT non-existent ID
  try {
    const r = await request('PUT', '/admin/base-equipment/99999', { equipmentName: 'test' });
    if (r.code === 0 && r.msg) {
      record('E4. PUT non-existent ID', 'PASS', 'code=0 msg=' + r.msg);
    } else {
      record('E4. PUT non-existent ID', 'FAIL', JSON.stringify(r).substring(0, 200));
    }
  } catch (e) {
    record('E4. PUT non-existent ID', 'FAIL', e.message);
  }

  // E5: DELETE non-existent ID
  try {
    const r = await request('DELETE', '/admin/base-equipment/99999');
    if (r.code === 0 && r.msg) {
      record('E5. DELETE non-existent ID', 'PASS', 'code=0 msg=' + r.msg);
    } else {
      record('E5. DELETE non-existent ID', 'FAIL', JSON.stringify(r).substring(0, 200));
    }
  } catch (e) {
    record('E5. DELETE non-existent ID', 'FAIL', e.message);
  }

  // E6: No token (401)
  try {
    const noAuthResp = await new Promise((resolve) => {
      const body = JSON.stringify({ equipmentCode: 'noauth', equipmentName: 'x' });
      const options = {
        hostname: BASE, port: PORT, path: '/admin/base-equipment', method: 'POST',
        headers: { 'Content-Type': 'application/json', 'Content-Length': Buffer.byteLength(body) }
      };
      const req = http.request(options, (res) => {
        let b = ''; res.on('data', c => b += c); res.on('end', () => resolve({ httpCode: res.statusCode, body: b }));
      });
      req.write(body);
      req.end();
    });
    if (noAuthResp.httpCode === 401) {
      record('E6. No token', 'PASS', 'HTTP 401');
    } else {
      record('E6. No token', 'FAIL', 'HTTP ' + noAuthResp.httpCode);
    }
  } catch (e) {
    record('E6. No token', 'FAIL', e.message);
  }

  // ── Final cleanup ──
  if (createdId) {
    try {
      await request('DELETE', '/admin/base-equipment/' + createdId);
      console.log('  (final cleanup: deleted equipmentId=' + createdId + ')');
    } catch (e) { /* ignore */ }
  }
  if (usedUnitId && results.find(r => r.test === '1. FK unitId' && r.detail.includes('created unitId'))) {
    try {
      await request('DELETE', '/admin/base-work-unit/' + usedUnitId);
      console.log('  (final cleanup: deleted FK unitId=' + usedUnitId + ')');
    } catch (e) { /* ignore */ }
  }

  // ── Residue check ──
  console.log('\n--- 残留检查 ---');
  try {
    const residueResp = await request('GET', '/admin/base-equipment/list?equipmentCode=' + PREFIX);
    if (residueResp.code === 1) {
      const count = residueResp.data ? residueResp.data.length : 0;
      if (count === 0) {
        record('Residue check', 'PASS', '0 records with prefix ' + PREFIX);
      } else {
        record('Residue check', 'WARN', count + ' records remaining — manual cleanup needed');
      }
    }
  } catch (e) {
    record('Residue check', 'FAIL', e.message);
  }

  // ── Summary ──
  const total = pass + fail;
  console.log('\n========================================');
  console.log('=== Phase 3B v2 base-equipment RESULT: ' + pass + '/' + total + ' passed ===');
  console.log('========================================');

  const failures = results.filter(r => r.status === 'FAIL');
  if (failures.length > 0) {
    console.log('\n❌ Failures:');
    failures.forEach(f => console.log('  - [' + f.test + '] ' + f.detail));
  }
}

run().catch(e => {
  console.error('FATAL:', e);
  process.exit(1);
});
