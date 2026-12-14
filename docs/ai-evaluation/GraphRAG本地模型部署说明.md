# GraphRAG 本地模型部署说明

私有知识文件和包含私有资料的问答上下文只发往配置的本地聊天模型。后端会拒绝不在本机白名单内的地址；不要把私有知识库的本地聊天地址配置成公网 API。

## 配置本地聊天服务

启动兼容 OpenAI Chat Completions API 的本地聊天服务，并按服务端提供的模型标识填写 `.env`：

```dotenv
AI_LOCAL_CHAT_ENABLED=true
AI_LOCAL_CHAT_BASE_URL=http://ollama:11434/v1
AI_LOCAL_CHAT_API_KEY=
AI_LOCAL_CHAT_MODEL=qwen3.5:4b
OLLAMA_MODELS_PATH_HOST=D:/Ollama/models
```

在 `.env` 中设置 `COMPOSE_FILE=docker-compose.yml;docker-compose.local-ollama.yml` 后，执行 `docker compose up -d` 会启动 Ollama、确认模型可用，再启动 MES 后端。现有的 D 盘模型目录会直接挂载进容器；已存在的模型不会重复下载。首次启动其他模型时会从 Ollama 仓库下载。支持的本地地址白名单由 `AiLocalEndpointValidator` 控制。

## 启动图谱与向量服务

确认 `.env` 配置了 Neo4j 和 PGVector 凭据、`AI_NEO4J_ENABLED=true`、`AI_PGVECTOR_ENABLED=true`，然后在项目根目录执行：

```powershell
docker compose --profile pgvector --profile graphrag up -d
```

还需按现有 Embedding 部署方式启动本地 BGE-M3 服务，并确保后端的 `AI_EMBEDDING_BASE_URL` 可访问。修改本地 `.env` 后重建后端容器，使环境变量生效：

```powershell
docker compose up -d --no-deps --force-recreate backend
```

AI 管理页的 GraphRAG 状态需显示 Neo4j 已连接及私有图谱抽取可用。文档上传或替换时会同步抽取并写入图谱；抽取关系先进入审核队列，通过审核的关系才参与问答。删除文件会清理其向量和图谱来源记录。

## 验收步骤

1. 使用普通账号上传一份包含明确工序、物料和关联描述的私有 TXT 或 DOCX 文件。
2. 确认文件显示 `INDEXED`，且 GraphRAG 页面待审核队列出现来源为该文件的关系。
3. 检查关系证据是原文摘录，审核一条关系。
4. 在 AI 助手选择 GraphRAG 和本地模型，提问该关系；确认答案带有文件来源和图谱关系。
5. 替换文件后确认旧关系不再出现；删除文件后确认对应来源、节点/关系和向量不再参与检索。
6. 使用另一账号搜索同一私有实体，确认无结果；检查请求日志不得记录文件正文或模型密钥。

如果本地聊天服务未配置，私有文件仍可上传并进行向量检索，但图谱抽取会标为未就绪，问答只使用规则摘要。GraphRAG 的运行状态不会把“未部署”伪报为“无匹配关系”。
