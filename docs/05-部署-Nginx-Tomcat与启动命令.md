# 05 - 部署：Nginx、Tomcat 与启动命令

> **端口约定（当前仓库）**：后端 **9091**（`java -jar` / `start-backend.bat`），经 Nginx 统一入口 **9090**。静态可放在 Tomcat `webapps\smart-qa` 由 Nginx `alias` 读取，见 [deploy/tomcat-webapps-static-and-backend-9091.md](../deploy/tomcat-webapps-static-and-backend-9091.md)。完整步骤见 [09-部署流程-Nginx9090-Tomcat-Windows.md](./09-部署流程-Nginx9090-Tomcat-Windows.md)；Linux 后端见 [10-后端-Linux部署.md](./10-后端-Linux部署.md)。

## 中间件一键启动

在仓库根目录：

```bash
docker compose -f deploy/docker-compose.yml up -d
```

按需执行 [deploy/mysql-init.sql](deploy/mysql-init.sql)（若未用 Compose 的 `MYSQL_DATABASE` 自动建库）与 [deploy/cassandra-init.cql](deploy/cassandra-init.cql)。

## 后端启动

```bash
cd backend
set DEEPSEEK_API_KEY=你的密钥
mvn -DskipTests "-Dpmd.skip=true" spring-boot:run
```

Windows 也可用：`scripts\start-backend.bat`（需 `JAVA_HOME`）。

或打包后运行（内嵌 Tomcat，端口见 `application.yml`，默认 9091）：

```bash
mvn -DskipTests "-Dpmd.skip=true" package
java -jar target/smart-qa-server.war --spring.profiles.active=prod
```

生产环境请配置 `MYSQL_*`、`REDIS_*`、`CASSANDRA_*` 等环境变量（见 `application.yml` prod 段）。

## 前端构建与 Tomcat

1. 设置生产环境变量：`VITE_BASE_PATH=/smart-qa/`（与 Nginx 路径一致，见 `frontend/.env.production`）
2. `npm run build`
3. 将 `dist/` 内全部文件复制到由 Nginx `alias` 指向的目录，或按旧习惯放到 `tomcat/webapps/smart-qa/`（若不用 Nginx 托管静态资源）

## Nginx

- 示例（9090）：[deploy/nginx.smartqa.9090.conf](../deploy/nginx.smartqa.9090.conf)
- 通用模板：[deploy/nginx.conf.example](deploy/nginx.conf.example)
- `location /api/` 反向代理到 Spring Boot（**127.0.0.1:9091**）
- 流式接口需 `proxy_buffering off` 与较长 `proxy_read_timeout`（示例已写）

## 下一步

联调与浏览器验证见 [06-浏览器自测记录.md](./06-浏览器自测记录.md)。
