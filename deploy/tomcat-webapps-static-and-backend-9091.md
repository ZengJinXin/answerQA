# 静态在 webapps + Windows 直接启动后端 9091（推荐与 Nginx 9090 联调）

## 拓扑

| 组件 | 端口 | 说明 |
|------|------|------|
| **Nginx** | **9090** | 唯一浏览器入口：`/smart-qa/` 静态、`/api/` 反代后端 |
| **Spring Boot** | **9091** | `scripts\start-backend.bat` 或 `java -jar target/smart-qa-server.war`，读 `application.yml` 的 `server.port` |
| **Tomcat `webapps\smart-qa`** | （无对外要求） | 仅存放构建后的前端文件；由 Nginx `alias` 读盘提供，**不必**经 Tomcat HTTP 访问 |

## 外置 Tomcat 服务要不要开？

- **只**把 `webapps\smart-qa` 当静态目录、API 用 `java -jar`：**可停止 Tomcat 服务**，省资源。
- 若仍运行 Tomcat：请保证其 HTTP **不要**占用 **9091**（默认可用 **8080**），否则与 `java -jar` 冲突。
- 若用 **ROOT.war 外置 Tomcat** 跑后端：Tomcat Connector 应与 Nginx `upstream` 一致（多为 **9091**），且**不要**再跑 `start-backend.bat`。

## 验证

- 直连后端：`http://127.0.0.1:9091/api/v1/public-config`
- 经 Nginx：`http://127.0.0.1:9090/api/v1/public-config`（应与上者 JSON 一致）
- 页面：`http://127.0.0.1:9090/smart-qa/`
