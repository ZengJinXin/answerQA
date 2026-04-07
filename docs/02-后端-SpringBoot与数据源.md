# 02 - 后端 Spring Boot 与数据源

## 技术栈

- Spring Boot **2.7.18**，JDK **8**
- MySQL：会话元数据表 `conversation`（JPA + `ddl-auto: update` 开发环境）
- Redis：由 `spring-boot-starter-data-redis` 引入，默认连接 `localhost:6379`（可与后续限流/缓存扩展配合）
- Cassandra（**生产 / prod**）：消息表 `chat_message`，分区键 `conversation_id`，聚簇列 `created_at`
- MySQL（**本地 dev 默认**）：消息表 `chat_line`，用于在 Cassandra 未启动时仍能联调（`smartqa.message-storage: mysql`，并排除 Cassandra 自动配置）

## 阿里 P3C

- [backend/pom.xml](backend/pom.xml) 在 `verify` 阶段绑定 `maven-pmd-plugin`，规则集来自 `com.alibaba.p3c:p3c-pmd`
- 日常打包跳过 PMD：`mvn -DskipTests "-Dpmd.skip=true" package`
- 提交前规范检查：`mvn verify`

## MySQL 建库

执行 [deploy/mysql-init.sql](deploy/mysql-init.sql)，或使用 Docker Compose 中已配置的 `MYSQL_DATABASE=smart_qa`。

## Cassandra 建表

1. 启动 Cassandra（见 [deploy/docker-compose.yml](deploy/docker-compose.yml)）
2. 等待节点就绪后执行：

```bash
docker exec -i <cassandra_container> cqlsh < deploy/cassandra-init.cql
```

应用配置 `spring.data.cassandra.schema-action: CREATE_IF_NOT_EXISTS`（dev）可在 keyspace 已存在时创建表结构；若与手工 CQL 冲突，以实际环境为准。

## 配置说明

- 主配置：[backend/src/main/resources/application.yml](backend/src/main/resources/application.yml)
- DeepSeek：`deepseek.api-key` 优先读环境变量 **`DEEPSEEK_API_KEY`**；本地可在 `dev` 下通过 **`spring.config.import`** 加载 **`application-local.yml`**（已加入 `.gitignore`，可参考 [application-local.yml.example](../backend/src/main/resources/application-local.yml.example) 复制改名填写）
- Cassandra（dev 默认）：用户 `cassandra`、密码 `123456`、`local-datacenter` 为 `dc1`（与常见单机 `cassandra-rackdc.properties` 中 `dc=dc1` 一致）；可用环境变量 `CASSANDRA_USER`、`CASSANDRA_PASSWORD`、`CASSANDRA_DC` 覆盖

## 编译要求

本机需安装 **JDK 8+（JDK，非仅 JRE）** 并配置 `JAVA_HOME`，否则 Maven 会报 “No compiler is provided”。

## 下一步

参见 [03-后端-DeepSeek与问答接口.md](./03-后端-DeepSeek与问答接口.md)。
