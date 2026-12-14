-- Idempotent administrator AI showcase data. All business examples are synthetic.
-- Run after patch_ai_tasks.sql and patch_ai_workbench.sql.
SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;
START TRANSACTION;

INSERT INTO ai_workspace (owner_id, name, context, created_at, updated_at)
SELECT 1, s.name, s.context, NOW(), NOW()
FROM (
  SELECT '演示工作区 · 生产知识' name, '演示样例工作区。只使用已索引的公共作业资料解释工单、工序状态和现场操作；任务与结果均为虚构演示数据。' context
  UNION ALL SELECT '演示工作区 · 质量追溯', '演示样例工作区。用于展示质检记录、缺陷分类、返工与复检关系；不代表真实生产或质量结论。'
  UNION ALL SELECT '演示工作区 · 图谱分析', '演示样例工作区。用于查询公共知识图谱中的工序、设备、物料、缺陷关系；仅展示已审核关系。'
) s
WHERE NOT EXISTS (SELECT 1 FROM ai_workspace w WHERE w.owner_id=1 AND BINARY w.name=BINARY s.name);

DROP TEMPORARY TABLE IF EXISTS ai_demo_task_seed;
CREATE TEMPORARY TABLE ai_demo_task_seed (
  slug VARCHAR(40) PRIMARY KEY, workspace_name VARCHAR(80) NOT NULL,
  title VARCHAR(120) NOT NULL, question TEXT NOT NULL, answer MEDIUMTEXT NOT NULL,
  mode VARCHAR(16) NOT NULL, status VARCHAR(24) NOT NULL, source_name VARCHAR(255) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO ai_demo_task_seed VALUES
('prod-status','演示工作区 · 生产知识','演示：工单与工序状态说明','请根据知识库说明工单和工序的状态流转，并指出操作员需要关注的节点。','演示样例（虚构数据）。工单用于汇总一批产品的生产任务，工序表示工单中的具体加工步骤。演示流程可按待开始、进行中、待检验、已完成理解；实际允许的状态和操作以系统当前页面及已索引作业资料为准。','RAG','COMPLETED','docs/老师要求-功能对照与验收.md'),
('prod-rework','演示工作区 · 生产知识','演示：返工后如何继续生产','返工完成后，工序接下来通常需要经过哪些确认？','演示样例（虚构数据）。返工处理完成后应按系统流程提交复检，复检通过再继续后续工序；复检不通过时应回到异常处理。此处说明用于演示流程概念，具体状态以系统记录为准。','FUSED','COMPLETED','docs/老师要求-功能对照与验收.md'),
('prod-device','演示工作区 · 生产知识','演示：设备异常处理记录','设备异常时，如何在系统中记录并跟踪处理过程？','演示样例（虚构数据）。先登记设备异常现象、发生时间和关联工序，再由有权限的维修角色处理并回填结果；处理完成后由生产环节确认设备可用。不要把本条作为真实设备状态。','RAG','COMPLETED','docs/ai-workspace-tasks.md'),
('quality-check','演示工作区 · 质量追溯','演示：质检任务处理步骤','请概括质检员领取任务后需要完成的步骤。','演示样例（虚构数据）。质检员进入本人领取的任务，核对关联工单与工序，记录检查结果；发现缺陷时选择或填写缺陷信息，提交后按复检要求跟踪状态。具体字段以页面和已索引资料为准。','RAG','COMPLETED','docs/老师要求-功能对照与验收.md'),
('quality-defect','演示工作区 · 质量追溯','演示：缺陷记录与复检','如何理解缺陷记录、返工和复检之间的关系？','演示样例（虚构数据）。缺陷记录描述检验发现的问题，返工记录描述纠正处理，复检记录确认处理结果；这些记录应关联同一业务对象，便于追踪从发现到关闭的过程。示例不代表真实缺陷。','GRAPHRAG','COMPLETED','docs/ai-workspace-tasks.md'),
('quality-acceptance','演示工作区 · 质量追溯','演示：系统验收关注点','根据验收资料，现场演示应重点检查哪些系统能力？','演示样例（虚构数据）。验收时逐项确认任务书要求的模块可打开、核心流程可以完成、不同角色的数据范围正确，并核对操作结果和关联记录。实际验收项目请以已索引的功能对照与验收资料为准。','RAG','COMPLETED','docs/老师要求-功能对照与验收.md'),
('quality-no-evidence','演示工作区 · 质量追溯','演示：无依据问题的处理','请给出昨天全厂真实不良率和排名。','当前知识库与演示样例中没有可核实的昨天全厂质量统计依据，因此不能给出真实不良率或排名。请在有权限的质量报表中选择日期范围后核对。','RAG','NO_EVIDENCE',''),
('graph-process','演示工作区 · 图谱分析','演示：查询工序相关关系','图谱中如何查看某个工序关联的设备、物料或缺陷？','演示样例（虚构数据）。在知识图谱中以已收录的工序名称检索，检查返回实体、关系方向、审核状态和来源证据；只有已审核关系才应作为图谱问答依据。','GRAPHRAG','COMPLETED','docs/老师要求-功能对照与验收.md'),
('graph-evidence','演示工作区 · 图谱分析','演示：关系来源核对','图谱关系如何确认有资料来源支持？','演示样例（虚构数据）。打开关系详情核对来源文件和证据文本；如果来源为空或关系未审核，不应将它表述为确定事实。','GRAPHRAG','COMPLETED','docs/老师要求-功能对照与验收.md'),
('ai-workspace','演示工作区 · 生产知识','演示：AI 工作区与任务','AI 工作区、任务和对话之间如何关联？','演示样例（虚构数据）。工作区保存当前业务背景，任务记录一次待执行或已完成的分析，对话保留问题、回答、引用和执行轨迹；打开任务可回到其关联对话。','RAG','COMPLETED','docs/ai-workspace-tasks.md'),
('ai-face-ops','演示工作区 · 生产知识','演示：人脸功能运行前检查','展示人脸录入或登录之前应先核对哪些运行状态？','演示样例（虚构数据）。先查看人脸服务健康状态、模型资源和隐私提示，确认当前演示模式；只有获得本人同意后才使用真实摄像头。未完成标定时不能将演示结果宣称为身份识别精度验证。','RAG','DEGRADED','docs/人脸录入与登录-运行说明.md'),
('ai-fallback','演示工作区 · 图谱分析','演示：模型不可用时的说明','本地模型不可用时，系统应如何呈现检索结果？','演示样例（虚构数据）。界面应明确提示模型或检索源不可用，并展示仍可核实的资料来源；不能把规则摘要或空结果描述成模型已完成分析。','FUSED','FALLBACK','docs/ai-workspace-tasks.md');

UPDATE ai_demo_task_seed s
JOIN ai_knowledge_document d
  ON (BINARY d.original_name=BINARY SUBSTRING_INDEX(s.source_name,'/',-1)
      OR BINARY d.source=BINARY SUBSTRING_INDEX(s.source_name,'/',-1))
 AND d.index_status='INDEXED'
SET s.source_name=d.source;
UPDATE ai_demo_task_seed s
SET s.source_name=''
WHERE BINARY s.source_name<>BINARY ''
  AND NOT EXISTS (
    SELECT 1 FROM ai_knowledge_document d
    WHERE d.index_status='INDEXED'
      AND (BINARY d.original_name=BINARY SUBSTRING_INDEX(s.source_name,'/',-1)
           OR BINARY d.source=BINARY SUBSTRING_INDEX(s.source_name,'/',-1))
  );

INSERT INTO ai_conversation (owner_id,title,retrieval_mode,workflow_version_id,created_at,updated_at)
SELECT 1,s.title,s.mode,v.workflow_version_id,NOW(),NOW()
FROM ai_demo_task_seed s
JOIN ai_workflow_version v ON BINARY v.retrieval_mode=BINARY s.mode AND v.status='PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM ai_conversation c WHERE c.owner_id=1 AND BINARY c.title=BINARY s.title);

INSERT INTO ai_conversation_message
  (conversation_id,owner_id,role,content,retrieval_mode,workflow_version_id,status,request_key,request_hash,sources_json,graph_json,created_at)
SELECT c.conversation_id,1,'USER',s.question,s.mode,c.workflow_version_id,'COMPLETED',NULL,NULL,NULL,NULL,NOW()
FROM ai_demo_task_seed s JOIN ai_conversation c ON c.owner_id=1 AND BINARY c.title=BINARY s.title
WHERE NOT EXISTS (SELECT 1 FROM ai_conversation_message m WHERE m.conversation_id=c.conversation_id AND m.role='USER');

INSERT INTO ai_conversation_message
  (conversation_id,owner_id,role,content,retrieval_mode,workflow_version_id,status,reply_to_message_id,request_key,request_hash,sources_json,graph_json,created_at)
SELECT c.conversation_id,1,'ASSISTANT',s.answer,s.mode,c.workflow_version_id,s.status,
       (SELECT m.message_id FROM ai_conversation_message m WHERE m.conversation_id=c.conversation_id AND m.role='USER' ORDER BY m.message_id LIMIT 1),
       CONCAT('demo-showcase-',s.slug),SHA2(s.question,256),
       IF(s.source_name='',JSON_ARRAY(),JSON_ARRAY(s.source_name)),JSON_OBJECT('nodes',JSON_ARRAY(),'edges',JSON_ARRAY()),NOW()
FROM ai_demo_task_seed s JOIN ai_conversation c ON c.owner_id=1 AND BINARY c.title=BINARY s.title
WHERE NOT EXISTS (SELECT 1 FROM ai_conversation_message m WHERE m.conversation_id=c.conversation_id AND m.role='ASSISTANT');

INSERT INTO ai_task
  (task_id,owner_id,workspace_id,conversation_id,title,question,context_snapshot,retrieval_mode,provider,task_type,status,request_key,request_hash,parent_task_id,data_scope,scope_fingerprint,steps_json,content,result_json,plan_id,error_message,created_at,updated_at,started_at,finished_at)
SELECT UUID(),1,w.workspace_id,c.conversation_id,s.title,s.question,w.context,s.mode,'LOCAL','QUERY',s.status,
       CONCAT('demo-showcase-',s.slug),SHA2(CONCAT(s.question,'|demo-showcase-v1'),256),NULL,'ALL',
       'ae47041d49197fecf7d13eeb9b0f26be79ce577e7dfe9bc1759d1b6d0c3672a2',
       JSON_ARRAY(
         JSON_OBJECT('nodeId','guard','stepCode','PERMISSION_GUARD','stepName','权限校验','status','COMPLETED','resultCount',1,'detail','演示账号权限校验完成','durationMs',4),
         JSON_OBJECT('nodeId',IF(BINARY s.mode=BINARY 'GRAPHRAG','graph','rag'),'stepCode',IF(BINARY s.mode=BINARY 'GRAPHRAG','GRAPHRAG_RETRIEVE','RAG_RETRIEVE'),'stepName',IF(BINARY s.mode=BINARY 'GRAPHRAG','图谱检索','资料检索'),'status',IF(BINARY s.status=BINARY 'NO_EVIDENCE','COMPLETED',IF(BINARY s.status=BINARY 'DEGRADED','DEGRADED','COMPLETED')),'resultCount',IF(BINARY s.source_name=BINARY '',0,1),'detail',IF(BINARY s.source_name=BINARY '','未找到可核实来源','演示样例：已索引知识资料'),'durationMs',18),
         JSON_OBJECT('nodeId','llm','stepCode','LLM_GENERATE','stepName','生成回答','status',IF(BINARY s.status=BINARY 'DEGRADED','DEGRADED','COMPLETED'),'resultCount',1,'detail',IF(BINARY s.status=BINARY 'FALLBACK','模型不可用，展示规则说明','演示回答已生成'),'durationMs',36),
         JSON_OBJECT('nodeId','cite','stepCode','CITATION_VALIDATE','stepName','引用校验','status','COMPLETED','resultCount',IF(BINARY s.source_name=BINARY '',0,1),'detail',IF(BINARY s.source_name=BINARY '','无依据问题按规则拒答','核对引用来源'),'durationMs',3)),
       s.answer,
       JSON_OBJECT('role','ASSISTANT','content',s.answer,'retrievalMode',s.mode,'workflowVersionId',c.workflow_version_id,'status',s.status,
         'sources',IF(BINARY s.source_name=BINARY '',JSON_ARRAY(),JSON_ARRAY(s.source_name)),'graphNodes',JSON_ARRAY(),'graphEdges',JSON_ARRAY(),'runSteps',JSON_ARRAY()),
       NULL,NULL,NOW(),NOW(),NOW(),NOW()
FROM ai_demo_task_seed s
JOIN ai_workspace w ON w.owner_id=1 AND BINARY w.name=BINARY s.workspace_name
JOIN ai_conversation c ON c.owner_id=1 AND BINARY c.title=BINARY s.title
WHERE NOT EXISTS (SELECT 1 FROM ai_task t WHERE t.owner_id=1 AND BINARY t.request_key=BINARY CONCAT('demo-showcase-',s.slug));

INSERT INTO ai_workflow_run_step
  (conversation_id,message_id,workflow_version_id,owner_id,step_code,node_id,source_refs_json,step_name,status,result_count,detail,started_at,finished_at,duration_ms)
SELECT c.conversation_id,m.message_id,c.workflow_version_id,1,'PERMISSION_GUARD','guard',JSON_ARRAY(),'权限校验','COMPLETED',1,'演示账号权限校验完成',NOW(3),NOW(3),4
FROM ai_demo_task_seed s JOIN ai_conversation c ON c.owner_id=1 AND BINARY c.title=BINARY s.title
JOIN ai_conversation_message m ON m.conversation_id=c.conversation_id AND m.role='ASSISTANT'
WHERE NOT EXISTS (SELECT 1 FROM ai_workflow_run_step x WHERE x.message_id=m.message_id AND x.step_code='PERMISSION_GUARD');

INSERT INTO ai_workflow_run_step
  (conversation_id,message_id,workflow_version_id,owner_id,step_code,node_id,source_refs_json,step_name,status,result_count,detail,started_at,finished_at,duration_ms)
SELECT c.conversation_id,m.message_id,c.workflow_version_id,1,IF(BINARY s.mode=BINARY 'GRAPHRAG','GRAPHRAG_RETRIEVE','RAG_RETRIEVE'),IF(BINARY s.mode=BINARY 'GRAPHRAG','graph','rag'),
       IF(BINARY s.source_name=BINARY '',JSON_ARRAY(),JSON_ARRAY(s.source_name)),IF(BINARY s.mode=BINARY 'GRAPHRAG','图谱检索','资料检索'),
       IF(BINARY s.status=BINARY 'DEGRADED','DEGRADED','COMPLETED'),IF(BINARY s.source_name=BINARY '',0,1),IF(BINARY s.source_name=BINARY '','未找到可核实来源','演示样例：已索引知识资料'),NOW(3),NOW(3),18
FROM ai_demo_task_seed s JOIN ai_conversation c ON c.owner_id=1 AND BINARY c.title=BINARY s.title
JOIN ai_conversation_message m ON m.conversation_id=c.conversation_id AND m.role='ASSISTANT'
WHERE NOT EXISTS (SELECT 1 FROM ai_workflow_run_step x WHERE x.message_id=m.message_id AND BINARY x.step_code=BINARY IF(BINARY s.mode=BINARY 'GRAPHRAG','GRAPHRAG_RETRIEVE','RAG_RETRIEVE'));

INSERT INTO ai_workflow_run_step
  (conversation_id,message_id,workflow_version_id,owner_id,step_code,node_id,source_refs_json,step_name,status,result_count,detail,started_at,finished_at,duration_ms)
SELECT c.conversation_id,m.message_id,c.workflow_version_id,1,'LLM_GENERATE','llm',JSON_ARRAY(),'生成回答',IF(BINARY s.status=BINARY 'DEGRADED','DEGRADED','COMPLETED'),1,
       IF(BINARY s.status=BINARY 'FALLBACK','模型不可用，展示规则说明','演示回答已生成'),NOW(3),NOW(3),36
FROM ai_demo_task_seed s JOIN ai_conversation c ON c.owner_id=1 AND BINARY c.title=BINARY s.title
JOIN ai_conversation_message m ON m.conversation_id=c.conversation_id AND m.role='ASSISTANT'
WHERE NOT EXISTS (SELECT 1 FROM ai_workflow_run_step x WHERE x.message_id=m.message_id AND x.step_code='LLM_GENERATE');

INSERT INTO ai_workflow_run_step
  (conversation_id,message_id,workflow_version_id,owner_id,step_code,node_id,source_refs_json,step_name,status,result_count,detail,started_at,finished_at,duration_ms)
SELECT c.conversation_id,m.message_id,c.workflow_version_id,1,'CITATION_VALIDATE','cite',IF(BINARY s.source_name=BINARY '',JSON_ARRAY(),JSON_ARRAY(s.source_name)),'引用校验','COMPLETED',IF(BINARY s.source_name=BINARY '',0,1),
       IF(BINARY s.source_name=BINARY '','无依据问题按规则拒答','核对引用来源'),NOW(3),NOW(3),3
FROM ai_demo_task_seed s JOIN ai_conversation c ON c.owner_id=1 AND BINARY c.title=BINARY s.title
JOIN ai_conversation_message m ON m.conversation_id=c.conversation_id AND m.role='ASSISTANT'
WHERE NOT EXISTS (SELECT 1 FROM ai_workflow_run_step x WHERE x.message_id=m.message_id AND x.step_code='CITATION_VALIDATE');

INSERT INTO ai_conversation (owner_id,title,retrieval_mode,workflow_version_id,created_at,updated_at)
SELECT 1,s.title,s.mode,v.workflow_version_id,NOW(),NOW()
FROM (
  SELECT '演示独立对话 · 公共资料问答' title,'RAG' mode UNION ALL
  SELECT '演示独立对话 · 图谱关系核对','GRAPHRAG' UNION ALL
  SELECT '演示独立对话 · 综合流程说明','FUSED' UNION ALL
  SELECT '演示独立对话 · 无依据拒答','RAG'
) s JOIN ai_workflow_version v ON BINARY v.retrieval_mode=BINARY s.mode AND v.status='PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM ai_conversation c WHERE c.owner_id=1 AND BINARY c.title=BINARY s.title);

INSERT INTO ai_conversation_message (conversation_id,owner_id,role,content,retrieval_mode,workflow_version_id,status,created_at)
SELECT c.conversation_id,1,'USER',s.question,s.mode,c.workflow_version_id,'COMPLETED',NOW()
FROM ai_conversation c JOIN (
  SELECT '演示独立对话 · 公共资料问答' title,'RAG' mode,'知识资料中的工单和工序状态如何区分？' question UNION ALL
  SELECT '演示独立对话 · 图谱关系核对','GRAPHRAG','如何查看图谱关系对应的来源证据？' UNION ALL
  SELECT '演示独立对话 · 综合流程说明','FUSED','请概括从发现质量问题到复检关闭的流程。' UNION ALL
  SELECT '演示独立对话 · 无依据拒答','RAG','给出今天真实生产线的实时产量。'
) s ON BINARY c.title=BINARY s.title AND c.owner_id=1
WHERE NOT EXISTS (SELECT 1 FROM ai_conversation_message m WHERE m.conversation_id=c.conversation_id AND m.role='USER');

INSERT INTO ai_conversation_message (conversation_id,owner_id,role,content,retrieval_mode,workflow_version_id,status,reply_to_message_id,sources_json,graph_json,created_at)
SELECT c.conversation_id,1,'ASSISTANT',s.answer,s.mode,c.workflow_version_id,s.status,
       (SELECT m.message_id FROM ai_conversation_message m WHERE m.conversation_id=c.conversation_id AND m.role='USER' ORDER BY m.message_id LIMIT 1),
       IF(s.source_name='',JSON_ARRAY(),JSON_ARRAY(s.source_name)),JSON_OBJECT('nodes',JSON_ARRAY(),'edges',JSON_ARRAY()),NOW()
FROM ai_conversation c JOIN (
  SELECT '演示独立对话 · 公共资料问答' title,'RAG' mode,'演示样例（虚构数据）。工单用于汇总生产任务，工序表示其中的具体加工步骤；实际状态请以系统页面和已索引资料为准。' answer,'COMPLETED' status,'docs/老师要求-功能对照与验收.md' source_name UNION ALL
  SELECT '演示独立对话 · 图谱关系核对','GRAPHRAG','演示样例（虚构数据）。在图谱结果中核对关系状态、来源文件和证据文本；未审核或无来源关系不应作为确定事实。','COMPLETED','docs/老师要求-功能对照与验收.md' UNION ALL
  SELECT '演示独立对话 · 综合流程说明','FUSED','演示样例（虚构数据）。发现问题后登记缺陷，按流程返工并提交复检；结果通过后再关闭记录。具体状态以已索引作业资料为准。','COMPLETED','docs/ai-workspace-tasks.md' UNION ALL
  SELECT '演示独立对话 · 无依据拒答','RAG','当前没有可核实的实时产量数据来源，因此不能提供今天真实生产线的产量。请查询有权限的实时生产报表。','NO_EVIDENCE',''
) s ON BINARY c.title=BINARY s.title AND c.owner_id=1
WHERE NOT EXISTS (SELECT 1 FROM ai_conversation_message m WHERE m.conversation_id=c.conversation_id AND m.role='ASSISTANT');

INSERT INTO ai_workflow_version (name,retrieval_mode,version,status,definition_json,created_by,created_at,published_at)
SELECT v.name,v.retrieval_mode,3,'DRAFT',v.definition_json,1,NOW(),NULL
FROM ai_workflow_version v
WHERE v.status='PUBLISHED' AND v.version=2
  AND v.name IN ('MES 文档问答','MES 图谱问答','MES 融合问答')
  AND NOT EXISTS (SELECT 1 FROM ai_workflow_version d WHERE BINARY d.retrieval_mode=BINARY v.retrieval_mode AND d.version=3);

UPDATE ai_task t JOIN ai_demo_task_seed s
  ON BINARY t.request_key=BINARY CONCAT('demo-showcase-',s.slug)
SET t.content=s.answer,
    t.result_json=JSON_SET(t.result_json,'$.sources',IF(BINARY s.source_name=BINARY '',JSON_ARRAY(),JSON_ARRAY(s.source_name))),
    t.steps_json=JSON_SET(t.steps_json,'$[1].sourceRefs',IF(BINARY s.source_name=BINARY '',JSON_ARRAY(),JSON_ARRAY(s.source_name)));

UPDATE ai_conversation_message m
JOIN ai_conversation c ON c.conversation_id=m.conversation_id AND c.owner_id=1
JOIN ai_demo_task_seed s ON BINARY c.title=BINARY s.title
SET m.sources_json=IF(BINARY s.source_name=BINARY '',JSON_ARRAY(),JSON_ARRAY(s.source_name))
WHERE m.role='ASSISTANT';

UPDATE ai_workflow_run_step x
JOIN ai_demo_task_seed s ON BINARY x.step_code=BINARY IF(BINARY s.mode=BINARY 'GRAPHRAG','GRAPHRAG_RETRIEVE','RAG_RETRIEVE')
JOIN ai_conversation c ON c.conversation_id=x.conversation_id AND c.owner_id=1 AND BINARY c.title=BINARY s.title
SET x.source_refs_json=IF(BINARY s.source_name=BINARY '',JSON_ARRAY(),JSON_ARRAY(s.source_name));

COMMIT;
DROP TEMPORARY TABLE ai_demo_task_seed;
