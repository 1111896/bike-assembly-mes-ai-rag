// Produces deterministic, internally consistent synthetic fixtures; no real production records.
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '../..');
const R = sql => ({ sql });
const value = x => x && typeof x === 'object' && 'sql' in x ? x.sql : x == null ? 'NULL'
  : typeof x === 'number' ? String(x) : "'" + String(x).replaceAll('\\', '\\\\').replaceAll("'", "''") + "'";
const json = x => JSON.stringify(x);
const plus = (time, minutes) => R(`DATE_ADD(${value(time)}, INTERVAL ${minutes} MINUTE)`);
const day = (days, clock = '08:00:00') => R(`TIMESTAMP(DATE_SUB(@seed_history_day, INTERVAL ${days} DAY), '${clock}')`);
const now = minutes => plus(R('@seed_now'), minutes);
const actor = role => R(`@seed_${role}_id`);
const name = role => R(`@seed_${role}_name`);
const code = (prefix, id) => R(`CONCAT('${prefix}-', DATE_FORMAT(@seed_day,'%Y%m%d'), '-${String(id).padStart(4,'0')}')`);
const tables = new Map();
function add(table, row) { if (!tables.has(table)) tables.set(table, []); tables.get(table).push(row); return row; }
const created = R('DATE_SUB(@seed_day, INTERVAL 40 DAY)');
const materials = [
  [1,'P-MTB275','27.5寸山地自行车','P','铝合金 / 3×7速 / 液压碟刹','台'],
  [2,'P-ROAD700','700C公路自行车','P','铝合金 / 2×9速 / 圈刹','台'],
  [3,'P-CITY700','700C城市通勤自行车','P','铝合金 / 1×7速 / 机械碟刹','台'],
  [4,'M-FRM-MTB','山地车铝合金车架','S','MTB-27.5 / 车架总成','件'],
  [5,'M-FRM-ROAD','公路车铝合金车架','S','ROAD-700C / 车架总成','件'],
  [6,'M-FRM-CITY','通勤车铝合金车架','S','CITY-700C / 车架总成','件'],
  [7,'M-FORK-MTB','27.5寸避震前叉','M','MTB-27.5','件'],
  [8,'M-FORK-ROAD','700C公路刚性前叉','M','ROAD-700C','件'],
  [9,'M-FORK-CITY','700C通勤刚性前叉','M','CITY-700C','件'],
  [10,'M-WHL-MTB','27.5寸山地前后轮组','M','27.5×2.10 / 前后轮一套','套'],
  [11,'M-WHL-ROAD','700C公路前后轮组','M','700×28C / 前后轮一套','套'],
  [12,'M-WHL-CITY','700C通勤前后轮组','M','700×38C / 前后轮一套','套'],
  [13,'M-BAR-MTB','山地平把组件','M','平把与把立','套'],
  [14,'M-BAR-ROAD','公路弯把组件','M','弯把与把立','套'],
  [15,'M-BAR-CITY','通勤燕把组件','M','燕把与把立','套'],
  [16,'M-BRK-MTB','山地液压碟刹组件','M','前后制动组件','套'],
  [17,'M-BRK-ROAD','公路双枢轴圈刹组件','M','前后制动组件','套'],
  [18,'M-BRK-CITY','通勤机械碟刹组件','M','前后制动组件','套'],
  [19,'M-DRV-MTB','山地21速传动组件','M','3×7速 / 不含链条','套'],
  [20,'M-DRV-ROAD','公路18速传动组件','M','2×9速 / 不含链条','套'],
  [21,'M-DRV-CITY','通勤7速传动组件','M','1×7速 / 不含链条','套'],
  [22,'M-SDL-MTB','山地车座垫','M','MTB座垫','件'],
  [23,'M-SDL-ROAD','公路车座垫','M','ROAD座垫','件'],
  [24,'M-SDL-CITY','通勤车座垫','M','CITY舒适座垫','件'],
  [25,'M-PEDAL','通用平踏脚踏','M','左右脚踏一对','对'],
  [26,'M-FASTENER','整车装配紧固件包','M','按工艺卡配置','包'],
  [27,'M-CARTON','整车包装纸箱','M','适配27.5寸及700C整车','个'],
  [28,'M-SEATPOST','铝合金座管','M','27.2mm / 配套车架','件'],
  [29,'M-REFLECTOR','整车反光器组件','M','前后及辐条反光器','套'],
  [30,'M-CHAIN7','7速自行车链条','M','适配7速飞轮','条'],
  [31,'M-CHAIN9','9速自行车链条','M','适配9速飞轮','条']
];
for (const [id, itemCode, itemName, type, spec, unit] of materials) add('base_item', {
  item_id:id,item_code:itemCode,item_name:itemName,item_type:type,spec_model:spec,unit,status:'0',create_time:created
});
const itemMap = new Map(materials.map(m => [m[0], m]));
for (const [id,parent,c,n,type] of [[1,0,'DEPT-ASM','整车装配部','D'],[2,1,'WS-ASM','整车装配车间','W'],
  [3,2,'LINE-A','柔性装配A线','L'],[4,2,'LINE-B','柔性装配B线','L']]) {
  add('base_work_unit',{unit_id:id,parent_id:parent,unit_code:c,unit_name:n,unit_type:type,leader:name('planner'),status:'0',create_time:created});
}
for (let line=0;line<2;line++) for(let i=0;i<4;i++) add('base_work_unit',{
  unit_id:5+line*4+i,parent_id:3+line,unit_code:`ST-${line?'B':'A'}-${i+1}`,
  unit_name:`${line?'B':'A'}线${['预装工位','总装工位','扭矩复核工位','终检工位'][i]}`,unit_type:'S',leader:name('operator'),status:'0',create_time:created
});
const processNames = ['车架与前叉预装','车把及座垫安装','前后轮组安装','传动系统安装','制动系统安装','关键连接件扭矩复核','制动与变速功能检验','整车终检与包装'];
const minutes = [4,4,5,7,6,4,5,5];
processNames.forEach((n,i)=>add('base_process',{process_id:i+1,process_code:`PROC-ASM-${String(i+1).padStart(2,'0')}`,process_name:n,standard_minutes:minutes[i],status:'0',create_time:created}));
const boms = new Map();
for(let product=1;product<=3;product++) {
  const ids=[3+product,6+product,9+product,12+product,15+product,18+product,21+product,25,26,27,28,29,product===2?31:30];
  const details=ids.map(id=>({itemId:id,itemCode:itemMap.get(id)[1],itemName:itemMap.get(id)[2],qty:1,unit:itemMap.get(id)[5]}));
  boms.set(product,details);
  add('base_bom',{bom_id:product,item_id:product,bom_code:`BOM-${itemMap.get(product)[1]}`,version:'V1.0',details_json:json(details),status:'0',create_time:created});
  add('base_route',{route_id:product,item_id:product,route_code:`ROUTE-${itemMap.get(product)[1]}`,version:'V1.0',
    steps_json:json(processNames.map((n,i)=>({seq:i+1,stepSeq:i+1,processId:i+1,processCode:`PROC-ASM-${String(i+1).padStart(2,'0')}`,processName:n,standardMinutes:minutes[i],needQc:i>=5}))),status:'0',create_time:created});
}
for(let line=0;line<2;line++) for(let p=1;p<=8;p++) add('base_equipment',{
  equipment_id:line*8+p,equipment_code:`EQ-${line?'B':'A'}-${String(p).padStart(2,'0')}`,
  equipment_name:`${line?'B':'A'}线${['车架定位装配台','车把座垫装配台','轮组定位装配台','传动系统装配台','制动系统装配台','数显扭矩检测台','制动变速功能检测台','整车终检台'][p-1]}`,
  unit_id:5+line*4+Math.min(3,Math.floor((p-1)/2)),model:`ASM-${String(p).padStart(2,'0')}`,status:'0',running_status:'0',create_time:created
});
for(const [id,n,status,running,unit] of [[17,'A线备用扭矩检测台','0','1',7],[18,'B线备用轮组校正仪','0','1',10],
  [19,'已停用旧式装配台','1','0',5],[20,'保养中的备用功能检测台','0','1',12]]) add('base_equipment',{
  equipment_id:id,equipment_code:`EQ-SPARE-${id}`,equipment_name:n,unit_id:unit,model:'ASM-SPARE',status,running_status:running,create_time:created
});
const standards = [
  [6,'车把把立连接扭矩','按对应型号工艺卡逐项复核连接扭矩','数显扭矩复核','工艺卡范围内'],
  [6,'前后轮固定检查','轮组安装到位，固定件按工艺卡锁紧','装配检查','固定可靠'],
  [7,'前后制动功能','制动动作有效，轮组无持续拖滞','功能检测台','动作有效、无拖滞'],
  [7,'全档位换挡功能','逐档切换顺畅，链条无脱落','全档位功能检查','全档位切换顺畅'],
  [8,'整车外观及型号标识','外观无明显缺陷，型号与工单一致','目视及扫码核对','外观、标识符合工艺要求'],
  [8,'包装配件完整性','包装、说明附件及反光器与装箱清单一致','装箱清单核对','装箱清单齐全']
];
standards.forEach((s,i)=>add('qms_inspection_item',{inspection_item_id:i+1,process_id:s[0],item_name:s[1],standard:s[2],check_method:s[3],status:'0',create_time:created}));
let logId=0, processRecordId=0, inspectionId=0, defectId=0;
function log(type,id,from,to,action,time,user='operator') {
  add('pro_status_transition_log',{log_id:++logId,entity_type:type,entity_id:id,from_status:from,to_status:to,action,
    operator_user_id:actor(user),operator_name:name(user),remark:'演示初始化：按状态机生成的场景记录',transition_time:time});
}
function inspect(order, record, p, result, status, round, parent, time, confirm, handled=false) {
  const id=++inspectionId;
  const details=status==='0'?[]:standards.filter(s=>s[0]===p).map(s=>{
    const failed=result==='F'&&s[1].includes('换挡');
    return {itemName:s[1],standard:s[2],actualValue:failed?'换挡定位偏差，需调整':s[4],result:failed?'F':'P',note:failed?'调整后进行新一轮复检':'按工艺卡完成检查'};
  });
  add('qms_inspection',{inspection_id:id,inspection_no:code('QC',id),work_order_id:order.work_order_id,process_id:p,
    process_record_id:record,result,details_json:json(details),inspector:status==='0'?null:name('inspector'),
    inspector_user_id:status==='0'?null:actor('inspector'),inspection_time:status==='0'?null:time,status,
    inspection_round:round,parent_inspection_id:parent,confirmed_by:status==='2'?name('inspector'):null,
    confirmed_user_id:status==='2'?actor('inspector'):null,confirm_time:status==='2'?confirm:null,version:status==='0'?0:status==='1'?1:2,
    create_time:plus(time,-2)});
  if(result==='F') add('qms_defect',{defect_id:++defectId,inspection_id:id,work_order_id:order.work_order_id,process_id:p,
    defect_type:'换挡定位偏差',qty:1,handle_result:handled?'已调整后拨定位并复检合格':null,status:handled?'1':'0',create_time:confirm});
  return id;
}
const orders=[];
function order(id, product, line, status, qty, start, end, daysAgo=0) {
  const row={work_order_id:id,work_order_no:code('MO',id),order_no:code('SO',id),item_id:product,plan_qty:qty,unit:'台',
    plan_start_time:start,plan_end_time:plus(start,540),work_unit_id:3+line,route_id:product,
    assignee_user_id:status==='0'?null:actor('operator'),status,version:status==='0'?0:status==='4'?1:status==='6'?2:4,
    actual_start_time:['0','4','6'].includes(status)?null:start,actual_end_time:['2','3'].includes(status)?end:null,create_time:plus(start,-1440)};
  add('pro_work_order',row); orders.push({row,line,product,daysAgo});
  log('WORK_ORDER',id,'N','0','seed_create',row.create_time,'planner');
  if(status!=='0') log('WORK_ORDER',id,'0','4','release',plus(start,-60),'planner');
  if(!['0','4','6'].includes(status)) log('WORK_ORDER',id,'4','1','start_production',start);
  return row;
}
function steps(order,line,current,state,start,rework=false) {
  let offset=0;
  for(let p=1;p<=8;p++) {
    const id=++processRecordId; const s=plus(start,offset); const duration=minutes[p-1]*order.plan_qty;
    let end=plus(s,duration); let status=p<current?'2':p===current?state:'0';
    if(current===9) status='2';
    const started=!['0','9','8'].includes(status);
    let count=0, qc= p>=6&&status==='2'?'1':p>=6&&status==='3'?'0':['5','6'].includes(status)?'2':null;
    log('WORK_PROCESS',id,'N',p===1?'9':'0','auto_generate',plus(start,-59),'planner');
    if(started) {
      if(p>1) log('WORK_PROCESS',id,'0','9','mark_ready',s);
      log('WORK_PROCESS',id,'9','1','start',s);
    }
    if(status==='2'&&p>=6) {
      log('WORK_PROCESS',id,'1','3','unified_report_qc',end);
      if(rework&&p===7) {
        const first=inspect(order,id,p,'F','2',1,null,plus(end,3),plus(end,4),true);
        log('WORK_PROCESS',id,'3','5','qc_fail',plus(end,4),'inspector');
        log('WORK_PROCESS',id,'5','6','rework_start',plus(end,8));
        end=plus(end,23); count=1;
        log('WORK_PROCESS',id,'6','3','rework_complete',end);
        inspect(order,id,p,'P','2',2,first,plus(end,3),plus(end,4),true);
      } else inspect(order,id,p,'P','2',1,null,plus(end,3),plus(end,4),true);
      log('WORK_PROCESS',id,'3','4','qc_pass',plus(end,4),'inspector');
      log('WORK_PROCESS',id,'4','2','qualified_complete',plus(end,4),'inspector');
    } else if(status==='2') log('WORK_PROCESS',id,'1','2','unified_report_complete',end);
    else if(status==='3') {
      log('WORK_PROCESS',id,'1','3','unified_report_qc',end);
      const entered=order.work_order_id===41;
      inspect(order,id,p,entered?'P':'0',entered?'1':'0',1,null,plus(end,3),null);
    } else if(['5','6'].includes(status)) {
      log('WORK_PROCESS',id,'1','3','unified_report_qc',end);
      inspect(order,id,p,'F','2',1,null,plus(end,3),plus(end,4),false);
      log('WORK_PROCESS',id,'3','5','qc_fail',plus(end,4),'inspector');
      if(status==='6') {count=1;log('WORK_PROCESS',id,'5','6','rework_start',plus(end,8));}
    }
    if(status==='8') log('WORK_PROCESS',id,p===1?'9':'0','8','cancel',plus(start,10),'planner');
    add('pro_work_process',{process_record_id:id,work_order_id:order.work_order_id,process_id:p,equipment_id:line*8+p,
      operator:started?name('operator'):null,operator_user_id:started?actor('operator'):null,
      start_time:started?s:null,end_time:['2','3','5','6'].includes(status)?end:null,
      report_qty:['2','3','5','6'].includes(status)?order.plan_qty:status==='1'?Math.min(3,order.plan_qty-1):0,
      qc_result:qc,status,version:started?3+count:0,step_seq:p,rework_count:count,
      qc_result_note:count?'演示场景：调整后拨定位后复检':null,create_time:plus(start,-59)});
    offset+=duration+(status==='2'&&p>=6?6:2)+(count&&status==='2'?23:0);
  }
  return plus(start,offset-2);
}
for(let i=0;i<36;i++) {
  const id=i+1, daysAgo=27-Math.floor(i*28/36), qty=6+(i%4)*2, line=i%2;
  const start=day(daysAgo), closed=daysAgo>1&&i%4===0;
  const o=order(id,1+(i%3),line,closed?'3':'2',qty,start,null,daysAgo);
  o.actual_end_time=steps(o,line,9,'2',start,i%6===2);
  log('WORK_ORDER',id,'1','2','complete',o.actual_end_time);
  if(closed) log('WORK_ORDER',id,'2','3','close',plus(o.actual_end_time,60),'planner');
}
const scenarios=[[37,1,0,'4',8,1,'9'],[38,2,1,'4',8,1,'9'],[39,3,0,'1',10,3,'1'],
  [40,1,1,'1',8,6,'3'],[41,2,0,'1',8,7,'3'],[42,3,1,'1',10,7,'5'],
  [43,1,0,'1',8,7,'6'],[44,2,1,'5',10,4,'1'],[45,3,0,'1',10,5,'1']];
for(const [id,product,line,status,qty,current,state] of scenarios) {
  const duration=minutes.slice(0,current).reduce((a,b)=>a+b,0)*qty+(current-1)*2+(current>6?4:0);
  const start=id===45?R("TIMESTAMP(DATE_SUB(@seed_day,INTERVAL 1 DAY),'08:00:00')")
    :status==='4'?R("TIMESTAMP(DATE_ADD(@seed_day,INTERVAL 1 DAY),'08:00:00')"):now(-duration-30);
  const o=order(id,product,line,status,qty,start,null);
  if(status==='4') o.create_time=now(-120);
  if(id===45) o.plan_end_time=R("TIMESTAMP(DATE_SUB(@seed_day,INTERVAL 1 DAY),'17:00:00')");
  else if(status!=='4') o.plan_end_time=now(180);
  steps(o,line,current,state,start);
  if(status==='5') log('WORK_ORDER',id,'1','5','pause',now(-15),'planner');
}
for(let id=46;id<=47;id++) {
  const draft=order(id,id-45,id%2,'0',12,R(`TIMESTAMP(DATE_ADD(@seed_day,INTERVAL ${id-45} DAY),'08:00:00')`),null);
  draft.create_time=now(-60);
  tables.get('pro_status_transition_log').filter(l=>l.entity_type==='WORK_ORDER'&&l.entity_id===id).forEach(l=>l.transition_time=now(-60));
}
const cancelled=order(48,2,1,'6',8,day(3),null,3);
steps(cancelled,1,0,'8',day(3)); // overridden below: all generated steps are cancelled.
for(const p of tables.get('pro_work_process').filter(p=>p.work_order_id===48)) p.status='8';
for(const p of tables.get('pro_work_process').filter(p=>p.work_order_id===48)) log('WORK_PROCESS',p.process_record_id,p.step_seq===1?'9':'0','8','cancel',plus(day(3),10),'planner');
log('WORK_ORDER',48,'4','6','cancel',plus(day(3),10),'planner');
// Released orders were planned for tomorrow, but were released today; align their audit timestamps.
for(const l of tables.get('pro_status_transition_log')) {
  const isReleasedOrder=l.entity_type==='WORK_ORDER'&&[37,38].includes(l.entity_id);
  const p=l.entity_type==='WORK_PROCESS'?tables.get('pro_work_process').find(p=>p.process_record_id===l.entity_id):null;
  if(isReleasedOrder) l.transition_time=l.to_status==='0'?now(-120):now(-90);
  if(p&&[37,38].includes(p.work_order_id)) {l.transition_time=now(-89);p.create_time=now(-89);}
}
// Equipment faults are on spare assets; active assembly never uses an unavailable asset.
for(const [id,eq,status,ago,finished] of [[1,17,'0',120,null],[2,18,'1',180,null],[3,1,'2',2880,2760],[4,10,'2',7200,7080]]) add('eqm_repair_order',{
  repair_id:id,equipment_id:eq,fault_desc:['备用检测台扭矩读数漂移','备用校正仪定位夹具松动','定位气缸响应迟缓','定位夹具回位不顺畅'][id-1],
  report_user:name('operator'),reporter_user_id:actor('operator'),report_time:now(-ago),repair_user:status==='0'?null:name('maintainer'),
  handler_user_id:status==='0'?null:actor('maintainer'),finish_time:finished==null?null:now(-finished),status,
  result_desc:status==='2'?'已更换磨损部件并完成复测':status==='1'?'正在校准定位夹具':null
});
for(const [id,eq,status,days] of [[1,3,'2',12],[2,12,'2',7],[3,20,'1',0],[4,6,'0',-3],[5,14,'0',-5]]) add('eqm_maintenance',{
  maintenance_id:id,equipment_id:eq,maintenance_type:'P',plan_time:id===3?now(-90):day(days,'09:00:00'),
  finish_time:status==='2'?day(days,'10:00:00'):null,responsible_user:name('maintainer'),status,remark:'演示计划保养：清洁、润滑及功能复核'
});
let alertId=0;
for(const [wo,eq,type,level,status] of [[null,17,'设备异常','2','0'],[null,18,'设备异常','2','1'],[44,null,'物料短缺','2','0'],[42,null,'质量异常','2','1'],[45,null,'生产进度异常','1','0']]) {
  add('andon_alert',{alert_id:++alertId,alert_no:code('ANDON',alertId),work_order_id:wo,unit_id:wo?orders.find(o=>o.row.work_order_id===wo).row.work_unit_id:eq===17?3:4,
    equipment_id:eq,alert_type:type,alert_level:level,reporter_user_id:actor('operator'),handler_user_id:status==='1'?actor(type==='设备异常'?'maintainer':'inspector'):null,
    status,create_time:now(wo===42?-20:-60),handle_time:null,escalation_status:'0'});
}
for(const defect of tables.get('qms_defect').filter(d=>d.status==='1')) add('andon_alert',{
  alert_id:++alertId,alert_no:code('ANDON',alertId),work_order_id:defect.work_order_id,unit_id:orders.find(o=>o.row.work_order_id===defect.work_order_id).row.work_unit_id,
  equipment_id:null,alert_type:'质量异常',alert_level:'1',reporter_user_id:actor('inspector'),handler_user_id:actor('operator'),status:'2',
  create_time:defect.create_time,handle_time:plus(defect.create_time,25),escalation_status:'0'
});
for(const [id,parent,c,n,type] of [[1,0,'WH-RAW','零部件仓','W'],[2,0,'WH-FG','成品仓','W'],[3,1,'AREA-RAW','来料存储区','A'],
  [4,2,'AREA-FG','成品待发区','A'],[5,1,'AREA-LINE','线边备料区','A'],[6,2,'AREA-SHIP','发货复核区','A'],
  [7,3,'BIN-FRAME','车架前叉货位','L'],[8,3,'BIN-PARTS','组件及辅料货位','L'],[9,5,'BIN-LINE-A','A线线边货位','L'],
  [10,5,'BIN-LINE-B','B线线边货位','L'],[11,4,'BIN-FG','整车成品货位','L']]) add('wms_location',{
    location_id:id,parent_id:parent,location_code:c,location_name:n,location_type:type,status:'0',create_time:created
});
let inventoryId=0,docId=0,flowId=0;
const inventoryMap=new Map();
function inventory(item,loc,batch) {
  const key=`${item}/${loc}/${batch}`;
  if(!inventoryMap.has(key)) {
    inventoryMap.set(key,++inventoryId);
    add('wms_inventory',{inventory_id:inventoryId,item_id:item,location_id:loc,qty:0,locked_qty:0,batch_no:batch,update_time:created});
  }
  return inventoryMap.get(key);
}
function stockDoc(type,details,time,related=null,status='2') {
  const id=++docId, docNo=code(type==='I'?'RK':type==='O'?'CK':'YK',id);
  add('wms_stock_doc',{doc_id:id,doc_no:docNo,doc_type:type,related_order_no:related,status,details_json:json(details),create_time:time});
  if(status!=='2') return;
  for(const d of details) {
    const changes=type==='T'?[[d.locationId,-d.qty],[d.targetLocationId,d.qty]]:[[d.locationId,type==='O'?-d.qty:d.qty]];
    for(const [loc,qty] of changes) add('wms_stock_flow',{flow_id:++flowId,doc_id:id,doc_no:docNo,inventory_id:inventory(d.itemId,loc,d.batchNo),
      item_id:d.itemId,location_id:loc,batch_no:d.batchNo,change_qty:qty,before_qty:0,after_qty:0,flow_type:type,
      related_order_no:related,create_by:actor('stock'),create_time:time});
  }
}
const materialNeed=new Map();
for(const o of orders.filter(o=>!['0','6'].includes(o.row.status))) for(const part of boms.get(o.product)) materialNeed.set(part.itemId,(materialNeed.get(part.itemId)||0)+part.qty*o.row.plan_qty);
for(const [item,need] of materialNeed) stockDoc('I',[{itemId:item,locationId:item<=9?7:8,qty:need*2+100,batchNo:`MAT-${item}`}],day(30,'09:00:00'),R("CONCAT('PO-',DATE_FORMAT(@seed_day,'%Y%m'),'-OPENING')"));
for(const o of orders.filter(o=>!['0','6'].includes(o.row.status))) {
  const start=o.row.status==='4'?now(-10):o.row.actual_start_time;
  const details=boms.get(o.product).map(part=>({itemId:part.itemId,locationId:part.itemId<=9?7:8,targetLocationId:9+o.line,qty:part.qty*o.row.plan_qty,batchNo:`MAT-${part.itemId}`}));
  stockDoc('T',details,plus(start,-30),o.row.work_order_no);
  stockDoc('O',details.map(d=>({itemId:d.itemId,locationId:d.targetLocationId,qty:d.qty,batchNo:d.batchNo})),plus(start,-20),o.row.work_order_no);
  if(['2','3'].includes(o.row.status)) {
    const finished={itemId:o.product,locationId:11,qty:o.row.plan_qty,batchNo:`FG-${o.row.work_order_id}`};
    stockDoc('I',[finished],plus(o.row.actual_end_time,5),o.row.work_order_no);
    if(o.row.status==='3') stockDoc('O',[finished],plus(o.row.actual_end_time,90),o.row.order_no);
  }
}
stockDoc('I',[{itemId:25,locationId:8,qty:100,batchNo:'MAT-PENDING'}],now(-20),null,'0');
stockDoc('T',[{itemId:26,locationId:8,targetLocationId:9,qty:5,batchNo:'MAT-26'}],now(-15),null,'1');
for(const [id,status,days,title] of [[1,'2',15,'装配车间通道巡查'],[2,'2',7,'线边物料堆放整改'],[3,'1',0,'A线防护罩紧固复核'],[4,'0',0,'B线线边周转箱摆放检查']]) add('saf_safety_event',{
  event_id:id,parent_id:0,event_type:'1',title,level:'1',responsible_user:name('planner'),status,
  event_time:days?day(days,'09:00:00'):now(-90),close_time:status==='2'?day(days,'11:00:00'):null
});
for(const [id,status,days,title] of [[1,'2',20,'整车装配作业规范培训'],[2,'2',8,'制动与变速检验操作培训'],[3,'0',-3,'设备日常点检与安全操作培训']]) add('saf_training',{
  training_id:id,training_title:title,training_type:'岗位技能',trainer:name(id===2?'inspector':'planner'),
  start_time:day(days,'09:00:00'),end_time:day(days,'11:00:00'),users_json:R('JSON_ARRAY(@seed_operator_name,@seed_inspector_name,@seed_maintainer_name)'),status
});
const resetTables=['qms_defect','qms_inspection','pro_status_transition_log','pro_message_consume_log','pro_idempotency_record','erp_sync_log','andon_alert','eqm_maintenance','eqm_repair_order','wms_stock_flow','wms_stock_doc','wms_inventory','saf_training','saf_safety_event','pro_work_process','pro_work_order','base_bom','base_route','base_equipment','qms_inspection_item','base_process','base_work_unit','wms_location','base_item','sys_oper_log'];
const checks=[];
function check(label,query){checks.push([label,query]);}
check('table_structure',`SELECT 32-COUNT(*) FROM information_schema.TABLES WHERE table_schema=DATABASE() AND table_name IN (${['sys_user','sys_role','sys_menu','sys_role_menu','sys_config','sys_user_password_history','user_refresh_token',...resetTables].map(value).join(',')})`);
check('inspection_time_nullable',"SELECT COUNT(*) FROM information_schema.COLUMNS WHERE table_schema=DATABASE() AND table_name='qms_inspection' AND column_name='inspection_time' AND is_nullable<>'YES'");
check('bom_parts',`SELECT COUNT(*) FROM base_bom b JOIN JSON_TABLE(b.details_json,'$[*]' COLUMNS(item_id BIGINT PATH '$.itemId',qty DECIMAL(18,4) PATH '$.qty',unit VARCHAR(16) PATH '$.unit')) j LEFT JOIN base_item i ON i.item_id=j.item_id WHERE i.item_id IS NULL OR j.qty<=0 OR j.unit<>i.unit`);
check('route_steps',`SELECT COUNT(*) FROM base_route r JOIN JSON_TABLE(r.steps_json,'$[*]' COLUMNS(seq FOR ORDINALITY,step_seq INT PATH '$.seq',process_id BIGINT PATH '$.processId')) j LEFT JOIN base_process p ON p.process_id=j.process_id WHERE p.process_id IS NULL OR j.seq<>j.step_seq`);
check('order_route_product',"SELECT COUNT(*) FROM pro_work_order w LEFT JOIN base_route r ON r.route_id=w.route_id WHERE r.route_id IS NULL OR r.item_id<>w.item_id OR w.plan_qty<=0");
check('order_process_count',"SELECT COUNT(*) FROM pro_work_order w WHERE (w.status='0' AND EXISTS(SELECT 1 FROM pro_work_process p WHERE p.work_order_id=w.work_order_id)) OR (w.status<>'0' AND (SELECT COUNT(*) FROM pro_work_process p WHERE p.work_order_id=w.work_order_id)<>(SELECT JSON_LENGTH(r.steps_json) FROM base_route r WHERE r.route_id=w.route_id))");
check('process_route_match',`SELECT COUNT(*) FROM pro_work_process p JOIN pro_work_order w ON w.work_order_id=p.work_order_id JOIN base_route r ON r.route_id=w.route_id LEFT JOIN JSON_TABLE(r.steps_json,'$[*]' COLUMNS(seq INT PATH '$.seq',process_id BIGINT PATH '$.processId')) j ON j.seq=p.step_seq WHERE j.process_id IS NULL OR j.process_id<>p.process_id`);
check('process_qty',"SELECT COUNT(*) FROM pro_work_process p JOIN pro_work_order w ON w.work_order_id=p.work_order_id WHERE p.report_qty<0 OR p.report_qty>w.plan_qty OR (p.status IN ('2','3','5','6') AND p.report_qty<>w.plan_qty) OR (p.status IN ('0','9') AND p.report_qty<>0)");
check('process_status',"SELECT COUNT(*) FROM pro_work_process WHERE status NOT IN ('0','1','2','3','4','5','6','7','8','9')");
check('order_status',"SELECT COUNT(*) FROM pro_work_order WHERE status NOT IN ('0','1','2','3','4','5','6')");
check('predecessor_completed',"SELECT COUNT(*) FROM pro_work_process p WHERE p.status IN ('1','3','4','5','6','9') AND EXISTS(SELECT 1 FROM pro_work_process x WHERE x.work_order_id=p.work_order_id AND x.step_seq<p.step_seq AND x.status NOT IN ('2','7'))");
check('completed_order_steps',"SELECT COUNT(*) FROM pro_work_order w WHERE w.status IN ('2','3') AND (w.actual_start_time IS NULL OR w.actual_end_time IS NULL OR EXISTS(SELECT 1 FROM pro_work_process p WHERE p.work_order_id=w.work_order_id AND p.status NOT IN ('2','7')))");
check('active_order_frontier',"SELECT COUNT(*) FROM pro_work_order w WHERE w.status IN ('1','4','5') AND (SELECT COUNT(*) FROM pro_work_process p WHERE p.work_order_id=w.work_order_id AND p.status IN ('1','3','4','5','6','9'))<>1");
check('cancelled_order_steps',"SELECT COUNT(*) FROM pro_work_order w JOIN pro_work_process p ON p.work_order_id=w.work_order_id WHERE w.status='6' AND p.status<>'8'");
check('process_times',"SELECT COUNT(*) FROM pro_work_process WHERE (status IN ('1','2','3','5','6') AND start_time IS NULL) OR (status='1' AND end_time IS NOT NULL) OR (end_time IS NOT NULL AND end_time<start_time) OR start_time>NOW() OR end_time>NOW()");
check('order_times',"SELECT COUNT(*) FROM pro_work_order WHERE plan_end_time<plan_start_time OR actual_end_time<actual_start_time OR actual_start_time>NOW() OR actual_end_time>NOW() OR create_time>NOW()");
check('quality_link',"SELECT COUNT(*) FROM qms_inspection q LEFT JOIN pro_work_process p ON p.process_record_id=q.process_record_id WHERE p.process_record_id IS NULL OR p.work_order_id<>q.work_order_id OR p.process_id<>q.process_id");
check('active_quality_status',"SELECT COUNT(*) FROM qms_inspection q JOIN pro_work_process p ON p.process_record_id=q.process_record_id WHERE q.status IN ('0','1') AND p.status<>'3'");
check('waiting_quality_unique',"SELECT COUNT(*) FROM pro_work_process p WHERE p.status='3' AND (SELECT COUNT(*) FROM qms_inspection q WHERE q.process_record_id=p.process_record_id AND q.status IN ('0','1'))<>1");
check('quality_fields',"SELECT COUNT(*) FROM qms_inspection WHERE status NOT IN ('0','1','2') OR (status='0' AND (result<>'0' OR inspection_time IS NOT NULL OR inspector_user_id IS NOT NULL OR confirm_time IS NOT NULL)) OR (status IN ('1','2') AND (result NOT IN ('P','F') OR inspection_time IS NULL OR inspector_user_id IS NULL)) OR (status='1' AND confirm_time IS NOT NULL) OR (status='2' AND (confirm_time IS NULL OR confirmed_user_id IS NULL OR confirm_time<inspection_time)) OR inspection_time>NOW() OR confirm_time>NOW()");
check('quality_round_chain',"SELECT COUNT(*) FROM qms_inspection q LEFT JOIN qms_inspection p ON p.inspection_id=q.parent_inspection_id WHERE (q.inspection_round=1 AND q.parent_inspection_id IS NOT NULL) OR (q.inspection_round>1 AND (p.inspection_id IS NULL OR p.process_record_id<>q.process_record_id OR p.inspection_round+1<>q.inspection_round OR p.result<>'F' OR p.confirm_time>q.inspection_time))");
check('duplicate_quality_round',"SELECT COUNT(*) FROM (SELECT process_record_id,inspection_round FROM qms_inspection GROUP BY process_record_id,inspection_round HAVING COUNT(*)>1) x");
check('completed_quality_pass',"SELECT COUNT(*) FROM pro_work_process p WHERE p.status='2' AND EXISTS(SELECT 1 FROM qms_inspection_item i WHERE i.process_id=p.process_id AND i.status='0') AND (COALESCE(p.qc_result,'')<>'1' OR NOT EXISTS(SELECT 1 FROM qms_inspection q WHERE q.process_record_id=p.process_record_id AND q.status='2' AND q.result='P' AND q.inspection_round=(SELECT MAX(x.inspection_round) FROM qms_inspection x WHERE x.process_record_id=p.process_record_id)))");
check('rejected_quality_fail',"SELECT COUNT(*) FROM pro_work_process p WHERE p.status IN ('5','6') AND (COALESCE(p.qc_result,'')<>'2' OR NOT EXISTS(SELECT 1 FROM qms_inspection q WHERE q.process_record_id=p.process_record_id AND q.status='2' AND q.result='F'))");
check('defect_source',"SELECT COUNT(*) FROM qms_defect d LEFT JOIN qms_inspection q ON q.inspection_id=d.inspection_id WHERE q.inspection_id IS NULL OR q.result<>'F' OR q.status<>'2' OR d.work_order_id<>q.work_order_id OR d.process_id<>q.process_id OR d.qty<=0 OR (d.status='1' AND COALESCE(d.handle_result,'')='')");
check('equipment_active_repair',"SELECT COUNT(*) FROM base_equipment e WHERE e.running_status<>'1' AND (EXISTS(SELECT 1 FROM eqm_repair_order r WHERE r.equipment_id=e.equipment_id AND r.status IN ('0','1')) OR EXISTS(SELECT 1 FROM eqm_maintenance m WHERE m.equipment_id=e.equipment_id AND m.status='1'))");
check('running_equipment_available',"SELECT COUNT(*) FROM pro_work_process p JOIN base_equipment e ON e.equipment_id=p.equipment_id WHERE p.status IN ('1','6') AND (e.status<>'0' OR e.running_status<>'0')");
check('repair_fields',"SELECT COUNT(*) FROM eqm_repair_order WHERE (status='0' AND (handler_user_id IS NOT NULL OR finish_time IS NOT NULL)) OR (status='1' AND (handler_user_id IS NULL OR finish_time IS NOT NULL)) OR (status='2' AND (handler_user_id IS NULL OR finish_time IS NULL OR finish_time<report_time)) OR report_time>NOW() OR finish_time>NOW()");
check('stock_details',`SELECT COUNT(*) FROM wms_stock_doc d JOIN JSON_TABLE(d.details_json,'$[*]' COLUMNS(item_id BIGINT PATH '$.itemId',location_id BIGINT PATH '$.locationId',target_id BIGINT PATH '$.targetLocationId' NULL ON EMPTY,qty DECIMAL(18,4) PATH '$.qty')) j LEFT JOIN base_item i ON i.item_id=j.item_id LEFT JOIN wms_location l ON l.location_id=j.location_id LEFT JOIN wms_location t ON t.location_id=j.target_id WHERE i.item_id IS NULL OR l.location_id IS NULL OR l.location_type<>'L' OR j.qty<=0 OR (d.doc_type='T' AND (t.location_id IS NULL OR t.location_type<>'L' OR j.target_id=j.location_id))`);
check('stock_flow_arithmetic',"SELECT COUNT(*) FROM wms_stock_flow WHERE before_qty+change_qty<>after_qty OR before_qty<0 OR after_qty<0 OR create_time>NOW()");
check('stock_flow_chain',"SELECT COUNT(*) FROM (SELECT before_qty,COALESCE(LAG(after_qty) OVER(PARTITION BY inventory_id ORDER BY create_time,flow_id),0) previous_qty FROM wms_stock_flow) x WHERE before_qty<>previous_qty");
check('stock_balances',"SELECT COUNT(*) FROM wms_inventory i LEFT JOIN (SELECT inventory_id,SUM(change_qty) qty FROM wms_stock_flow GROUP BY inventory_id) f ON f.inventory_id=i.inventory_id WHERE i.qty<>COALESCE(f.qty,0) OR i.qty<0 OR i.locked_qty<0 OR i.locked_qty>i.qty");
check('stock_flow_doc',"SELECT COUNT(*) FROM wms_stock_flow f LEFT JOIN wms_stock_doc d ON d.doc_id=f.doc_id LEFT JOIN wms_inventory i ON i.inventory_id=f.inventory_id WHERE d.doc_id IS NULL OR d.status<>'2' OR i.inventory_id IS NULL OR i.item_id<>f.item_id OR i.location_id<>f.location_id OR NOT(i.batch_no<=>f.batch_no) OR d.doc_type<>f.flow_type OR f.doc_no<>d.doc_no");
check('stock_doc_flow_count',"SELECT COUNT(*) FROM wms_stock_doc d WHERE (SELECT COUNT(*) FROM wms_stock_flow f WHERE f.doc_id=d.doc_id)<>IF(d.status='2',JSON_LENGTH(d.details_json)*IF(d.doc_type='T',2,1),0)");
check('stock_transfer_conservation',"SELECT COUNT(*) FROM (SELECT doc_id,item_id,SUM(change_qty) delta FROM wms_stock_flow WHERE flow_type='T' GROUP BY doc_id,item_id HAVING SUM(change_qty)<>0) x");
check('inventory_unique_lot',"SELECT COUNT(*) FROM (SELECT item_id,location_id,COALESCE(batch_no,'') batch FROM wms_inventory GROUP BY item_id,location_id,COALESCE(batch_no,'') HAVING COUNT(*)>1) x");
check('work_order_assignee',"SELECT COUNT(*) FROM pro_work_order w LEFT JOIN sys_user u ON u.user_id=w.assignee_user_id WHERE w.status NOT IN ('0','6') AND (u.user_id IS NULL OR u.status<>'0')");
check('inspection_actor',"SELECT COUNT(*) FROM qms_inspection q LEFT JOIN sys_user u ON u.user_id=q.inspector_user_id LEFT JOIN sys_user c ON c.user_id=q.confirmed_user_id WHERE (q.status IN ('1','2') AND u.user_id IS NULL) OR (q.status='2' AND c.user_id IS NULL)");
check('alert_fields',"SELECT COUNT(*) FROM andon_alert WHERE (status='0' AND (handler_user_id IS NOT NULL OR handle_time IS NOT NULL)) OR (status='1' AND (handler_user_id IS NULL OR handle_time IS NOT NULL)) OR (status='2' AND (handler_user_id IS NULL OR handle_time IS NULL OR handle_time<create_time)) OR create_time>NOW() OR handle_time>NOW()");
check('safety_closure',"SELECT COUNT(*) FROM saf_safety_event WHERE (status='2' AND (close_time IS NULL OR close_time<event_time)) OR (status<>'2' AND close_time IS NOT NULL) OR event_time>NOW() OR close_time>NOW()");
check('training_times',"SELECT COUNT(*) FROM saf_training WHERE end_time<start_time OR (status='2' AND end_time>NOW()) OR JSON_TYPE(users_json)<>'ARRAY'");
const verify=`-- MySQL 8.0.16+: a nonzero violation count raises CHECK constraint failure.\n-- Works after initialization and during normal workflow use; checks relationships, not fixed row counts.\nSET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;\nDROP TEMPORARY TABLE IF EXISTS demo_validation_result;\nCREATE TEMPORARY TABLE demo_validation_result (check_name VARCHAR(80) PRIMARY KEY, violations BIGINT NOT NULL CHECK (violations=0));\n`+
  checks.map(([label,q])=>`INSERT INTO demo_validation_result SELECT ${value(label)}, (${q});`).join('\n')+
  '\nSELECT check_name,violations FROM demo_validation_result ORDER BY check_name;\nDROP TEMPORARY TABLE demo_validation_result;\n';
const header=`-- Generated by scripts/data/generate-demo-data.cjs. Synthetic development fixtures, not real production data.\n-- Replaces ONLY master/business data. Preserves users, credentials, roles, menus, configuration and sessions.\n-- Run against an explicitly selected development database after backup; no FOREIGN_KEY_CHECKS bypass.\nSET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;\nSET @seed_now=CURRENT_TIMESTAMP();\nSET @seed_day=CURRENT_DATE();\nSET @seed_history_day=DATE_SUB(CURRENT_DATE(),INTERVAL IF(HOUR(CURRENT_TIMESTAMP())>=17,0,1) DAY);\n`;
let seed=header;
for(const role of ['admin','planner','operator','inspector','maintainer']) seed+=`SET @seed_${role}_id=(SELECT u.user_id FROM sys_user u JOIN sys_role r ON r.role_id=u.role_id WHERE r.role_key='${role}' AND u.status='0' ORDER BY u.user_id LIMIT 1);\nSET @seed_${role}_name=(SELECT COALESCE(NULLIF(nickname,''),username) FROM sys_user WHERE user_id=@seed_${role}_id);\n`;
seed+=`SET @seed_stock_id=COALESCE((SELECT u.user_id FROM sys_user u JOIN sys_role r ON r.role_id=u.role_id WHERE r.role_key='warehouse' AND u.status='0' ORDER BY u.user_id LIMIT 1),@seed_admin_id);\nCREATE TEMPORARY TABLE demo_seed_guard (ok INT CHECK (ok=1));\nINSERT INTO demo_seed_guard VALUES (IF(@seed_admin_id IS NOT NULL AND @seed_planner_id IS NOT NULL AND @seed_operator_id IS NOT NULL AND @seed_inspector_id IS NOT NULL AND @seed_maintainer_id IS NOT NULL,1,0));\nDROP TEMPORARY TABLE demo_seed_guard;\n`;
seed+=`-- Align pending-inspection timestamps with the service contract before the data transaction.\nALTER TABLE qms_inspection MODIFY inspection_time DATETIME NULL DEFAULT NULL COMMENT '实际检验时间；待检为空';\nSTART TRANSACTION;\n`;
seed+=resetTables.map(t=>`DELETE FROM \`${t}\`;`).join('\n')+'\n';
const insertionOrder=['base_item','base_work_unit','base_process','base_bom','base_route','base_equipment','qms_inspection_item','pro_work_order','pro_work_process','qms_inspection','qms_defect','eqm_repair_order','eqm_maintenance','andon_alert','wms_location','wms_inventory','wms_stock_doc','wms_stock_flow','saf_safety_event','saf_training','pro_status_transition_log'];
for(const table of insertionOrder) {
  const rows=tables.get(table); const columns=[...new Set(rows.flatMap(Object.keys))];
  for(let i=0;i<rows.length;i+=100) seed+=`\nINSERT INTO \`${table}\` (${columns.map(c=>'`'+c+'`').join(',')}) VALUES\n`+
    rows.slice(i,i+100).map(row=>'('+columns.map(c=>value(row[c])).join(',')+')').join(',\n')+';\n';
}
seed+=`\n-- Derive before/after quantities chronologically from zero opening balances.\nUPDATE wms_stock_flow f JOIN (SELECT flow_id, SUM(change_qty) OVER(PARTITION BY inventory_id ORDER BY create_time,flow_id ROWS UNBOUNDED PRECEDING) balance FROM wms_stock_flow) x ON x.flow_id=f.flow_id SET f.before_qty=x.balance-f.change_qty,f.after_qty=x.balance;\nUPDATE wms_inventory i JOIN (SELECT inventory_id,SUM(change_qty) qty,MAX(create_time) last_time FROM wms_stock_flow GROUP BY inventory_id) x ON x.inventory_id=i.inventory_id SET i.qty=x.qty,i.update_time=x.last_time;\n`;
seed+=verify+'\nCOMMIT;\n';
fs.writeFileSync(path.join(root,'sql/dev_seed_full.sql'),seed);
fs.writeFileSync(path.join(root,'sql/verify_database.sql'),verify);
const counts=Object.fromEntries([...tables].map(([table,rows])=>[table,rows.length]));
fs.writeFileSync(path.join(root,'sql/demo-seed-manifest.json'),JSON.stringify({synthetic:true,generatedBy:'scripts/data/generate-demo-data.cjs',checks:checks.length,counts,preservedTables:['sys_user','sys_role','sys_menu','sys_role_menu','sys_config','sys_user_password_history','user_refresh_token']},null,2)+'\n');
console.log(JSON.stringify({checks:checks.length,counts},null,2));
