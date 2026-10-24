const http = require('http');
const TOKEN = process.argv[2];
const BASE = 'localhost';
const PORT = 8080;

function request(method, path, data) {
  return new Promise((resolve, reject) => {
    const body = data ? JSON.stringify(data) : '';
    const options = {
      hostname: BASE, port: PORT, path, method,
      headers: body ? { 'token': TOKEN, 'Content-Type': 'application/json', 'Content-Length': Buffer.byteLength(body) } : { 'token': TOKEN }
    };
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

async function requestNoAuth(method, path, data) {
  return new Promise((resolve) => {
    const body = JSON.stringify(data);
    const options = {
      hostname: BASE, port: PORT, path, method,
      headers: { 'Content-Type': 'application/json', 'Content-Length': Buffer.byteLength(body) }
    };
    const req = http.request(options, (res) => {
      let b = ''; res.on('data', c => b += c); res.on('end', () => resolve({ code: res.statusCode, body: b }));
    });
    req.write(body);
    req.end();
  });
}

const tests = [
  { mod: 'base-item', postPath: '/admin/base-item', getPath: (id) => '/admin/base-item/' + id, delPath: (id) => '/admin/base-item/' + id,
    create: { itemCode: 'apifox_p3_putdel_item', itemName: 'PUT-DEL测试', itemType: '0', unit: 'pcs' },
    update: { itemName: 'PUT-DEL测试-已修改' }, verifyField: 'itemName', expectedVal: 'PUT-DEL测试-已修改' },
  { mod: 'base-work-unit', postPath: '/admin/base-work-unit', getPath: (id) => '/admin/base-work-unit/' + id, delPath: (id) => '/admin/base-work-unit/' + id,
    create: { unitCode: 'apifox_p3_putdel_unit', unitName: 'PUT-DEL测试', unitType: '0' },
    update: { unitName: 'PUT-DEL测试-已修改' }, verifyField: 'unitName', expectedVal: 'PUT-DEL测试-已修改' },
  { mod: 'base-process', postPath: '/admin/base-process', getPath: (id) => '/admin/base-process/' + id, delPath: (id) => '/admin/base-process/' + id,
    create: { processCode: 'apifox_p3_putdel_proc', processName: 'PUT-DEL测试' },
    update: { processName: 'PUT-DEL测试-已修改' }, verifyField: 'processName', expectedVal: 'PUT-DEL测试-已修改' },
  { mod: 'sys-config', postPath: '/admin/sys-config', getPath: (id) => '/admin/sys-config/' + id, delPath: (id) => '/admin/sys-config/' + id,
    create: { configKey: 'apifox_p3_putdel_cfg', configName: 'PUT-DEL测试', configValue: 'val1' },
    update: { configValue: 'val2' }, verifyField: 'configValue', expectedVal: 'val2' },
  { mod: 'sys-oper-log', postPath: '/admin/sys-oper-log', getPath: (id) => '/admin/sys-oper-log/' + id, delPath: (id) => '/admin/sys-oper-log/' + id,
    create: { module: 'PUT-DEL测试', operType: 'UPDATE' },
    update: { operType: 'DELETE' }, verifyField: 'operType', expectedVal: 'DELETE' },
  { mod: 'wms-location', postPath: '/admin/wms-location', getPath: (id) => '/admin/wms-location/' + id, delPath: (id) => '/admin/wms-location/' + id,
    create: { locationCode: 'apifox_p3_putdel_loc', locationName: 'PUT-DEL测试', locationType: '0' },
    update: { locationName: 'PUT-DEL测试-已修改' }, verifyField: 'locationName', expectedVal: 'PUT-DEL测试-已修改' },
  { mod: 'saf-training', postPath: '/admin/saf-training', getPath: (id) => '/admin/saf-training/' + id, delPath: (id) => '/admin/saf-training/' + id,
    create: { trainingTitle: 'apifox_p3_putdel_train' },
    update: { trainingTitle: 'apifox_p3_putdel_train_modified' }, verifyField: 'trainingTitle', expectedVal: 'apifox_p3_putdel_train_modified' },
  { mod: 'qms-inspection-item', postPath: '/admin/qms-inspection-item', getPath: (id) => '/admin/qms-inspection-item/' + id, delPath: (id) => '/admin/qms-inspection-item/' + id,
    create: { itemName: 'apifox_p3_putdel_insp', standard: '标准A' },
    update: { standard: '标准B' }, verifyField: 'standard', expectedVal: '标准B' },
];

let pass = 0, fail = 0;

async function run() {
  for (const t of tests) {
    const label = '[' + t.mod + ']';
    try {
      // 1. POST create
      const createResp = await request('POST', t.postPath, t.create);
      const id = createResp.data ? Object.values(createResp.data)[0] : null;
      if (!id || createResp.code !== 1) {
        console.log(label + ' POST FAIL: ' + JSON.stringify(createResp).substring(0, 200));
        fail++; continue;
      }
      console.log(label + ' POST ok id=' + id);
      pass++;

      // 2. PUT update
      const putResp = await request('PUT', t.getPath(id), t.update);
      if (putResp.code !== 1) {
        console.log(label + ' PUT FAIL: ' + JSON.stringify(putResp).substring(0, 200));
        fail++;
        await request('DELETE', t.delPath(id));
        continue;
      }
      console.log(label + ' PUT ok');
      pass++;

      // 3. GET verify
      const getResp = await request('GET', t.getPath(id));
      const val = getResp.data ? getResp.data[t.verifyField] : null;
      if (val !== t.expectedVal) {
        console.log(label + ' GET FAIL: expected ' + t.verifyField + '=' + t.expectedVal + ', got ' + val);
        fail++;
        await request('DELETE', t.delPath(id));
        continue;
      }
      console.log(label + ' GET ok (' + t.verifyField + '=' + val + ')');
      pass++;

      // 4. DELETE
      const delResp = await request('DELETE', t.delPath(id));
      if (delResp.code !== 1) {
        console.log(label + ' DELETE FAIL: ' + JSON.stringify(delResp).substring(0, 200));
        fail++; continue;
      }
      console.log(label + ' DELETE ok');
      pass++;

      // 5. GET confirm deleted
      const confirmResp = await request('GET', t.getPath(id));
      if (confirmResp.code !== 0) {
        console.log(label + ' DELETE-CONFIRM FAIL: still accessible code=' + confirmResp.code);
        fail++;
      } else {
        console.log(label + ' DELETE-CONFIRM ok (not found)');
        pass++;
      }
    } catch (e) {
      console.log(label + ' ERROR: ' + e.message);
      fail++;
    }
  }

  // Exception tests
  console.log('\n=== 异常用例 ===');

  // PUT with non-existent ID
  let r = await request('PUT', '/admin/base-item/99999', { itemName: 'test' });
  if (r.code === 0) { console.log('OK PUT non-existent ID: code=0 msg=' + r.msg); pass++; }
  else { console.log('FAIL PUT non-existent ID: ' + JSON.stringify(r).substring(0, 150)); fail++; }

  // DELETE non-existent ID
  r = await request('DELETE', '/admin/base-item/99999');
  if (r.code === 0) { console.log('OK DELETE non-existent ID: code=0 msg=' + r.msg); pass++; }
  else { console.log('FAIL DELETE non-existent ID: ' + JSON.stringify(r).substring(0, 150)); fail++; }

  // PUT with empty body validation
  r = await request('PUT', '/admin/base-item/3', {});
  if (r.code === 0 && r.msg) { console.log('OK PUT empty body validation: code=0 msg=' + r.msg); pass++; }
  else { console.log('FAIL PUT empty body: ' + JSON.stringify(r).substring(0, 150)); fail++; }

  // No token
  const noAuthResp = await requestNoAuth('POST', '/admin/base-item', { itemCode: 'noauth', itemName: 'x', itemType: '0', unit: 'x' });
  if (noAuthResp.code === 401) { console.log('OK No token: HTTP 401'); pass++; }
  else { console.log('FAIL No token: HTTP ' + noAuthResp.code); fail++; }

  console.log('\n=== RESULT: ' + pass + '/' + (pass + fail) + ' passed ===');
}
run().catch(console.error);
