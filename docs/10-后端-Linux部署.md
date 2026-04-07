# 10 - 后端 Linux 部署说明

适用于在 **Linux** 上运行本仓库 **Spring Boot** 后端（与 Windows 逻辑相同，路径与进程管理换为 Linux 惯例）。

## 1. 运行方式选型

| 方式 | 适用场景 |
|------|----------|
| **`java -jar smart-qa-server.war`** | 单机快速上线、systemd 托管，使用内嵌 Tomcat，`server.port` 默认 **9091** |
| **外置 Tomcat + ROOT.war** | 与现有 Tomcat 运维体系一致；对外端口由 Tomcat `Connector` 配置，需设为 **9091**（或与 Nginx `upstream` 一致） |

以下以 **`java -jar` + systemd** 为主；Tomcat 步骤仅列差异。

## 2. 构建（可在 CI 或本机完成）

```bash
cd backend
mvn -DskipTests -Dpmd.skip=true package
```

产物：`target/smart-qa-server.war`。

## 3. 配置与密钥

- **不要**把密钥提交进 Git。生产使用 `application.yml` 中 **prod** profile（`spring.profiles.active=prod`）。
- 通过**环境变量**注入，例如：

```bash
export SPRING_PROFILES_ACTIVE=prod
export MYSQL_HOST=127.0.0.1
export MYSQL_DATABASE=smart_qa
export MYSQL_USER=smartqa
export MYSQL_PASSWORD='你的密码'
export REDIS_HOST=127.0.0.1
export REDIS_PORT=6379
export DEEPSEEK_API_KEY='sk-...'
# 可选：Cassandra、附件目录等，见 application.yml prod 段
```

- CORS：生产前端域名通过 `APP_CORS_ALLOWED_ORIGINS` 配置（逗号分隔），例如：

```bash
export APP_CORS_ALLOWED_ORIGINS='https://your.domain,https://www.your.domain'
```

## 4. systemd 示例（内嵌端口 9091）

`/etc/systemd/system/smart-qa.service`：

```ini
[Unit]
Description=Smart QA Spring Boot
After=network.target mysql.service redis.service

[Service]
User=smartqa
WorkingDirectory=/opt/smartqa
ExecStart=/usr/bin/java -jar /opt/smartqa/smart-qa-server.war --spring.profiles.active=prod
Restart=on-failure
Environment=JAVA_OPTS=-Xms512m -Xmx1024m
# 或使用 EnvironmentFile=/etc/smartqa/env

[Install]
WantedBy=multi-user.target
```

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now smart-qa.service
sudo systemctl status smart-qa.service
```

## 5. Nginx 反代（与 Windows 相同拓扑）

- 前端静态站点监听 **80/443**，`location /api/` `proxy_pass` 到 **`http://127.0.0.1:9091`**。
- SSE/流式需：`proxy_buffering off;`、`proxy_read_timeout` 足够长（示例见 [deploy/nginx.smartqa.9090.conf](../deploy/nginx.smartqa.9090.conf)，把 `listen 9090` 改为 `80`/`443` 即可按需调整）。

## 6. 外置 Tomcat（简要）

1. 安装 Tomcat 9，在 `conf/server.xml` 将 HTTP `Connector port` 设为 **9091**（或与 Nginx 上游一致）。
2. 将 `smart-qa-server.war` 复制为 `webapps/ROOT.war`。
3. 启动 `bin/catalina.sh run` 或配置为 systemd 调用 `startup.sh`。
4. 同样用 Nginx 在 80/443 终结 TLS 并反代 `/api`。

## 7. 防火墙与安全组

- 公网只开放 **80/443**（Nginx）；**9091** 仅本机或内网对 Nginx 可达。
- 定期更新 JDK、系统补丁与依赖。

## 8. 健康检查

```bash
curl -sS http://127.0.0.1:9091/api/v1/public-config
```

完整联调与端口说明见 [09-部署流程-Nginx9090-Tomcat-Windows.md](./09-部署流程-Nginx9090-Tomcat-Windows.md)（Windows 示例；Nginx 配置可直接迁移到 Linux）。
