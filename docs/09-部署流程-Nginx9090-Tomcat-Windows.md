# 09 - Windows 部署流程（Nginx 9090 + 后端 9091）

推荐拓扑见 [deploy/tomcat-webapps-static-and-backend-9091.md](../deploy/tomcat-webapps-static-and-backend-9091.md)：**前端构建产物放在 Tomcat `webapps\smart-qa`（仅作目录）**，由 **Nginx `alias` 提供静态页**；**API 由 `java -jar` / `start-backend.bat` 监听 9091**；浏览器只访问 **9090**。

| 组件 | 端口 | 说明 |
|------|------|------|
| Nginx（或 Vite preview 模拟） | **9090** | `/smart-qa/` 静态（`alias` 到 `webapps\smart-qa`），`/api/` 反代到 **127.0.0.1:9091** |
| Spring Boot（`java -jar` 或 `start-backend.bat`） | **9091** | REST/SSE，前缀 `/api/v1`；读 `application.yml` 的 `server.port` |

浏览器统一访问：**`http://127.0.0.1:9090/smart-qa/`**（生产请换域名与 HTTPS）。

## 1. 环境准备

- JDK 8+、`JAVA_HOME`
- Maven 3.6+（打包）
- Node.js 18+（构建前端）
- MySQL / Redis（`dev` 与文档 `01`、`02` 一致）
- 目录：`D:\Program Files\apache-tomcat-9.0.117\webapps\smart-qa\`（与 Nginx `alias` 一致，可停止 Tomcat 服务，仅保留目录）
- Nginx（Windows 可选；未安装时可用下文「Vite preview」临时模拟 9090）

## 2. 后端端口与打包

- 默认端口：`backend/src/main/resources/application.yml` → **`server.port: 9091`**
- 工程为 **WAR**，常用启动方式：
  - **`scripts\start-backend.bat`** 或 **`java -jar target/smart-qa-server.war`**（内嵌 Tomcat，占用 **9091**）
  - 可选：部署 **ROOT.war** 到外置 Tomcat（Connector 需与 Nginx `upstream` 一致，一般为 **9091**），且**不要**与上者同时占用 9091

打包：

```bat
cd backend
mvn -DskipTests "-Dpmd.skip=true" package
```

产物：`backend/target/smart-qa-server.war`。

### 2.1 一键启动（推荐：Windows 直接起后端）

```bat
scripts\start-backend.bat
```

请先设置 `JAVA_HOME`；若尚无 WAR，脚本会尝试执行 `mvn package`。

**注意**：占用 **9091**。若外置 Tomcat 的 Connector 也监听 9091，**不要同时运行**本脚本。

### 2.2 可选：部署到外置 Tomcat（ROOT 上下文）

```bat
scripts\deploy-war-to-tomcat.bat
```

将 Tomcat HTTP 配成与 Nginx 一致（多为 **9091**），见 [deploy/tomcat-webapps-static-and-backend-9091.md](../deploy/tomcat-webapps-static-and-backend-9091.md)。默认 Tomcat 根目录：`D:\Program Files\apache-tomcat-9.0.117`。

验证（外置 Tomcat 模式）：

```text
http://127.0.0.1:9091/api/v1/public-config
```

重启：

```bat
scripts\restart-tomcat.bat
```

## 3. 前端构建与同步到 webapps

生产环境变量见 `frontend/.env.production`（`VITE_BASE_PATH=/smart-qa/`，`VITE_API_BASE` 为空表示与页面**同域**，由 Nginx 转发 `/api`）。

```bash
cd frontend
npm ci
npm run build
```

```bat
scripts\deploy-frontend-to-tomcat.bat
```

默认目标：`D:\Program Files\apache-tomcat-9.0.117\webapps\smart-qa\`（内含 `index.html` 与 `assets/`，不要多套一层 `dist`）。

## 4. Nginx（监听 9090）

- 仓库示例：[deploy/nginx.smartqa.9090.conf](../deploy/nginx.smartqa.9090.conf)
- 本机示例：`D:\Program Files\nginx\conf\smartqa_9090.conf`，并在 `nginx.conf` 的 `http { }` 内 `include smartqa_9090.conf;`

```bat
"D:\Program Files\nginx\nginx.exe" -t -p "D:\Program Files\nginx" -c "D:\Program Files\nginx\conf\nginx.conf"
"D:\Program Files\nginx\nginx.exe" -s reload -p "D:\Program Files\nginx" -c "D:\Program Files\nginx\conf\nginx.conf"
```

若 Nginx 为 Windows 服务且 reload 报 **Access is denied**，请在**管理员 PowerShell** 中：`Restart-Service -Name nginx -Force`。

## 5. 本机无 Nginx 时的验收方式

Vite 预览模拟「9090 + `/api` 反代 9091」（`frontend/vite.config.ts` 的 `preview` 段）：

```bash
cd frontend
npm run build
npx vite preview --host 127.0.0.1 --port 9090
```

访问 `http://127.0.0.1:9090/smart-qa/`。

## 6. 联调检查清单

- [x] `http://127.0.0.1:9091/api/v1/public-config` 返回 JSON（直连 Spring Boot）
- [x] `http://127.0.0.1:9090/smart-qa/` 能打开页面（Nginx 静态，来源 `webapps\smart-qa`）
- [x] `http://127.0.0.1:9090/api/v1/public-config` 经反代成功（与直连 JSON 一致）
- [ ] 浏览器新建对话、发送一条消息、流式正常（需有效 `DEEPSEEK_API_KEY` 等）

Linux 后端见 [10-后端-Linux部署.md](./10-后端-Linux部署.md)。

## 7. 与旧文档的关系

概要仍见 [05-部署-Nginx-Tomcat与启动命令.md](./05-部署-Nginx-Tomcat与启动命令.md)；**端口与联调以本文为准**。
