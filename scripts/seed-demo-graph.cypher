// Public demo facts, reviewed against docs/05-数据模型与状态机设计.md.
UNWIND [
  {from: 'BOM', fromType: 'BOM', to: '物料', toType: 'MATERIAL', kind: 'USES',
   evidence: 'BaseBom 保存产品的组件明细（detailsJson）。'},
  {from: '工单', fromType: 'WORK_ORDER', to: '工艺路线', toType: 'ROUTE', kind: 'ROUTES_THROUGH',
   evidence: '生产工单的 routeId 指向工艺路线 base_route。'},
  {from: '工艺路线', fromType: 'ROUTE', to: '工序', toType: 'PROCESS', kind: 'HAS_STEP',
   evidence: '工序派工记录的 stepSeq 是工艺路线顺序号。'},
  {from: '返工', fromType: 'PROCESS', to: '复检', toType: 'INSPECTION', kind: 'REQUIRES',
   evidence: '返工后必须重新质检，不允许直接完工。'}
] AS fact
MERGE (a:KnowledgeEntity {id: 'mes-demo:public:' + fact.from})
SET a.name = fact.from, a.type = fact.fromType, a.scope = 'PUBLIC'
MERGE (b:KnowledgeEntity {id: 'mes-demo:public:' + fact.to})
SET b.name = fact.to, b.type = fact.toType, b.scope = 'PUBLIC'
MERGE (a)-[r:RELATION {demoKey: fact.from + ':' + fact.to}]->(b)
SET r.source = '演示种子 · docs/05-数据模型与状态机设计.md',
    r.evidence = fact.evidence, r.type = fact.kind, r.reviewStatus = 'APPROVED', r.scope = 'PUBLIC';
