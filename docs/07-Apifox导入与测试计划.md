# 07 - Apifox 导入与测试计划

## 1. MCP 与「插件」说明

当前 Cursor 已接入的 **Apifox 相关 MCP**（项目名称显示为「智能问答系统」）提供能力：

| 工具 | 作用 |
|------|------|
| `read_project_oas_mof7m7` | 读取 Apifox 云端项目「默认模块」的 OpenAPI 内容 |
| `refresh_project_oas_mof7m7` | 从 Apifox 服务器重新下载最新 OAS |

也就是说：MCP 主要用于 **从 Apifox 拉取** 规范到对话上下文，**不能**把本地代码里的接口自动「推送」进 Apifox。

**不需要**为导入接口额外安装 Cursor 插件。推荐做法：

1. **文件导入**：在 Apifox 中选择 **导入 → OpenAPI**，使用仓库内 **[docs/openapi/smart-qa-api.yaml](openapi/smart-qa-api.yaml)**（与本项目接口一致，便于首次建接口）。
2. **URL 导入（推荐与后端联调）**：后端启动后，使用 **springdoc** 生成的文档地址：
   - JSON：`http://127.0.0.1:9091/v3/api-docs`
   - Swagger UI：`http://127.0.0.1:9091/swagger-ui.html`  
   在 Apifox 中选择 **导入 → URL**，填写上述 `v3/api-docs` 地址即可同步路径与模型（SSE 端点以实际运行为准）。

若需在 IDE 内联动，可自选安装 **Apifox 官方客户端/IDEA 插件**（非本仓库必需）。

## 2. 将本项目导入 Apifox 的步骤（简版）

1. 打开 Apifox 目标项目（你提供的项目 ID 对应云端项目）。
2. **导入 → OpenAPI 3**，选择 `docs/openapi/smart-qa-api.yaml`，或填写 `http://127.0.0.1:9091/v3/api-docs`（需先启动后端）。
3. 在 Apifox 环境变量中配置：
   - `baseUrl`：`http://127.0.0.1:9091`（或经 Nginx 的 `http://host:9090/api` 等同域路径并按导入路径调整）。
4. 流式接口：在 Apifox 中需使用支持 **SSE** 的调试方式；若工具对 SSE 支持有限，可先用「非流式」接口 `POST .../chat` 验证链路。

## 3. 测试计划

### 3.1 前置条件

| 序号 | 条件 | 验证方式 |
|------|------|----------|
| P1 | MySQL 存在库 `smart_qa`，账号与 `application.yml` 一致 | 客户端连接或 Docker Compose |
| P2 | Redis、Cassandra 可连 | 与 `deploy/docker-compose.yml` 一致时可一键起 |
| P3 | 设置环境变量 `DEEPSEEK_API_KEY` | 问答接口返回模型内容而非业务 503 |
| P4 | 后端已编译：`mvn -DskipTests "-Dpmd.skip=true" package` | `target/*.jar` 存在 |
| P5 | 前端：`npm install && npm run dev`（需本机 Node） | 浏览器打开 Vite 地址 |

### 3.2 接口用例（Apifox / 手工）

| ID | 接口 | 步骤 | 预期 |
|----|------|------|------|
| TC-01 | `POST /api/v1/conversations` | Body 空或 `{"title":"测试"}` | `code=0`，`data.id` 非空 |
| TC-02 | `GET /api/v1/conversations` | 无参数 | `code=0`，列表含新建会话 |
| TC-03 | `GET /api/v1/conversations/{id}/messages` | 使用 TC-01 的 id | `code=0`，`data` 可为空数组 |
| TC-04 | `POST /api/v1/conversations/{id}/chat` | Body `{"message":"你好"}` | `code=0`，`data.reply` 非空（需 Key） |
| TC-05 | `POST /api/v1/conversations/{id}/chat/stream` | 同上，Accept `text/event-stream` | 连续收到 `event:token`，最后 `event:done` |
| TC-06 | 异常 | 使用不存在 id 调消息接口 | `code=404`（业务码），`message` 提示未找到 |

### 3.3 UI 端到端（浏览器）

| ID | 步骤 | 预期 |
|----|------|------|
| UI-01 | 打开前端 → 新建对话 | 左侧出现新会话 |
| UI-02 | 输入短句，关闭流式 | 助手整段回复 |
| UI-03 | 开启流式，输入长问题 | 打字机效果，无报错 |
| UI-04 | 刷新页面，点同一会话 | 历史消息仍在 |

### 3.4 回归节奏建议

- 每次后端变更后：在 Apifox 对 TC-01～TC-04 做一次快速回归；有 SSE 改动时加跑 TC-05。
- 发版前：跑完全部 TC + UI-01～UI-04，并更新 [06-浏览器自测记录.md](./06-浏览器自测记录.md) 勾选表。

## 4. 后端变更说明（springdoc）

已在 `pom.xml` 增加 **springdoc-openapi-ui**（1.7.0，兼容 Spring Boot 2.7），`application.yml` 中配置：

- OpenAPI JSON：`/v3/api-docs`
- Swagger UI：`/swagger-ui.html`

**本地编译**：若 Maven 报「无编译器」，请在当前终端设置 `JAVA_HOME` 指向 JDK（例如 `C:\Program Files\Java\jdk1.8.0_333`），再执行 `mvn package`。

**Java 源文件 BOM**：若出现 `\ufeff` 非法字符，需去掉 UTF-8 BOM（本仓库已批量处理过一次）。

## 5. 与本仓库文档关系

- 接口字段细节： [03-后端-DeepSeek与问答接口.md](./03-后端-DeepSeek与问答接口.md)
- 部署与启动： [05-部署-Nginx-Tomcat与启动命令.md](./05-部署-Nginx-Tomcat与启动命令.md)
- 浏览器自测登记： [06-浏览器自测记录.md](./06-浏览器自测记录.md)
