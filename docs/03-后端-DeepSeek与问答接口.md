# 03 - 后端 DeepSeek 与问答接口

## DeepSeek 配置

- 基址：与 [首次调用 API](https://api-docs.deepseek.com/zh-cn/) / [模型 & 价格](https://api-docs.deepseek.com/zh-cn/quick_start/pricing) 一致，默认 **`https://api.deepseek.com`**，请求路径 **`/chat/completions`**（完整 URL 形如 `https://api.deepseek.com/chat/completions`）。亦可设为 `https://api.deepseek.com/v1` 做 OpenAI 兼容（文档注明 `v1` 与模型版本无关）。
- 模型：官方当前为 **DeepSeek-V3.2（128K）**，API 名为 **`deepseek-chat`**（非思考）与 **`deepseek-reasoner`**（思考）。本项目默认 **`deepseek-reasoner`**；生产可用 **`DEEPSEEK_MODEL`** 改回 `deepseek-chat` 等。
- 密钥：环境变量 **`DEEPSEEK_API_KEY`**，或 `application.yml` 中 `deepseek.api-key`（勿提交真实密钥）
- **`system-prompt`**：非空时在每条请求消息列表**最前**插入一条 `system`；若历史里已有 `system` 角色则跳过（避免重复）。生产可用环境变量 **`DEEPSEEK_SYSTEM_PROMPT`**（见 `application.yml` prod 段）。
- **`temperature` / `max-tokens`**：可选；未配置则不写入请求体。`deepseek-reasoner` 对部分参数会忽略但不报错（以官方文档为准）。

### 思考模式（官方有）

按 [思考模式](https://api-docs.deepseek.com/zh-cn/guides/thinking_mode)：

- 方式一：`model` 设为 **`deepseek-reasoner`**（推理模型说明见 [推理模型](https://api-docs.deepseek.com/zh-cn/guides/reasoning_model)），输出里会有 **`reasoning_content`**（思维链）与 **`content`**（最终回答）；**多轮时不要把历史里的 `reasoning_content` 再传回去**，否则会 **400**（与当前仓库「只持久化 content」的做法一致）。
- 方式二：仍用 **`deepseek-chat`**，在请求体增加 **`thinking: {"type": "enabled"}`**（OpenAI 兼容 SDK 里常放在 `extra_body`）。本仓库若未传该字段，则仅为非思考模式。

另：[推理模型](https://api-docs.deepseek.com/zh-cn/guides/reasoning_model) 写明 **`deepseek-reasoner` 不支持 Function Calling**；若要做「思考 + 工具调用」，官方示例在 [思考模式 · 工具调用](https://api-docs.deepseek.com/zh-cn/guides/thinking_mode) 中使用 **`deepseek-chat` + `thinking` + `tools`**，且工具调用循环中需按文档回传 **`reasoning_content`**。

### 联网搜索（`search` 参数）

- 配置 **`deepseek.web-search: true`**（默认开启）时，本服务在调用 **`POST /chat/completions`** 的 JSON 体**顶层**增加 **`"search": true`**（阻塞与流式均生效）。生产可用环境变量 **`DEEPSEEK_WEB_SEARCH`**（`true` / `false`）覆盖。
- 当前线上 [对话补全](https://api-docs.deepseek.com/zh-cn/api/create-chat-completion) 的公开 Schema **未列出** `search` 字段；[Change Log](https://api-docs.deepseek.com/updates) 与 [V3.2 发布说明](https://api-docs.deepseek.com/news/news251201) 侧重模型与 Agent/工具能力。**是否计费、是否实际触发联网** 以开放平台与账单为准；若某密钥返回 **400 / 未知参数**，请将 **`web-search: false`**。
- 后端日志中会打印 **`webSearch=true|false`**，便于确认本次请求是否携带联网标志。

### 自建「联网」（Tool Calls）

若不使用平台 `search`，仍可通过 **Tool Calls** 在应用侧接搜索 API，见 [Tool Calls](https://api-docs.deepseek.com/zh-cn/guides/tool_calls)：由**你的服务**执行工具，再以 `role: tool` 回传结果。

实现类：[backend/src/main/java/com/smartqa/server/client/DeepSeekClient.java](backend/src/main/java/com/smartqa/server/client/DeepSeekClient.java)（`WebClient` 流式解析 SSE 行）。

### 是否真的会请求 DeepSeek？

会。**没有**本地“假模型”分支：`DeepSeekClient` 使用 `WebClient` 对 **`{baseUrl}/chat/completions`** 发起真实 **HTTP POST**，请求体为 OpenAI 兼容的 `model` + `messages`，阻塞与流式均为同一接口（`stream: false/true`）。

自测时请看控制台 **INFO** 日志（已加）：

- 阻塞：`DeepSeek API 调用: POST https://api.deepseek.com/chat/completions, model=..., messagesCount=...`
- 返回后：`DeepSeek API 已返回: id=..., replyLength=...`（`id` 为 DeepSeek 响应里的请求 id，能证明远端已处理）
- 流式：`DeepSeek 流式 API 调用: ...`

若从未出现上述日志却仍有回复，才需要怀疑是否打到了别的实例或前端缓存；正常情况下有日志即表示已出站调用。

流式下发给浏览器时，SSE 的 `data` 已指定为 **`TEXT_PLAIN`**，避免被当成 JSON 再包一层引号导致前端拼字异常、看起来像“答非所问”。

**DeepSeek 流式原始分片说明（实现已兼容）**：经 `WebClient` 解码后的字符串分片可能是**不带 `data:` 前缀**的纯 JSON，且**多段 `{...}{...}` 连在一起**；客户端需按行/按花括号平衡拆分后再解析 `choices[0].delta`，否则会出现只有 `done`、无 `token` 的现象。

## HTTP API（前缀 `/api/v1`）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/conversations` | 新建会话，Body 可选 `{"title":"..."}` |
| GET | `/conversations` | 会话列表 |
| DELETE | `/conversations/{id}` | 删除会话及该会话下全部消息（MySQL `chat_line` / Cassandra 消息） |
| GET | `/conversations/{id}/messages` | 历史消息 |
| POST | `/conversations/{id}/chat` | 非流式问答 |
| POST | `/conversations/{id}/chat/stream` | **SSE** 流式，`Content-Type: application/json`，响应 `text/event-stream` |

## 统一响应体

成功示例：`{"code":0,"message":"OK","data":...}`  
业务异常：`code` 取自 [ResultCode](backend/src/main/java/com/smartqa/server/common/ResultCode.java)，HTTP 状态码多为 200（由 [GlobalExceptionHandler](backend/src/main/java/com/smartqa/server/controller/GlobalExceptionHandler.java) 处理）。

## SSE 事件

- `event:token` + `data:` 增量正文（对应流式 JSON 里的 `delta.content`）
- `event:reasoning` + `data:` 思考链片段（仅在使用 **`deepseek-reasoner`** 等模型时出现，对应 `delta.reasoning_content`）；**不会写入会话历史**，下一轮请求仍只带助手最终 `content`，避免官方文档所述「请求里带 `reasoning_content` 字段会 400」
- `event:error` + `data:` 可读错误说明（如余额不足、鉴权失败等，源自 DeepSeek 返回的 JSON）；随后连接正常结束
- 结束时 `event:done` + `data:[DONE]`

## 下一步

参见 [04-前端-Vue3与界面.md](./04-前端-Vue3与界面.md)。
