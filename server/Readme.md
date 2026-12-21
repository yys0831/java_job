# 后端说明（server）

基于 Spring Boot 2.5.5 的服务端，提供求职招聘业务接口与岗位智能推荐能力。

## 一、模块概览

| 包 | 职责 |
|---|---|
| `controller` | 接口层，统一返回 `Result` 结构 |
| `service` / `service.impl` | 业务层。推荐相关：`RecommendService`（在线推荐）、`RecommendEvaluator`（离线评测） |
| `mapper` | MyBatis-Plus Mapper 接口（XML 位于 `resources/mapper/`） |
| `entity` / `entity.vo` | 实体对象与视图对象 |
| `permission` | `@Access` 注解与 `AccessLevel` 权限级别定义 |
| `filter` | `TraceIdFilter`（链路号）、`XssFilter`（参数清洗）、`JwtAuthFilter`（身份识别） |
| `interceptor` | `AccessInterceptor`：读取 `@Access` 完成鉴权 |
| `websocket` | 聊天长连接：`ChatWebSocketHandler`（帧处理）、`ChatHandshakeInterceptor`（握手鉴权）、`ChatSessionRegistry`（在线连接注册表）、`ChatPusher`（推送，REST 与 WS 共用） |
| `security` | `JwtTokenProvider`、`PasswordService`（BCrypt 兼容升级）、`LoginGuard`（防爆破） |
| `handler` | `CustomExceptionHandler` 全局异常处理 |
| `config` | 数据源、跨域、拦截器注册、Swagger 等配置 |
| `utils` / `tools` / `common` | 工具类、命令行小工具、通用返回与异常定义 |

> 鉴权采用「Filter 识别身份 + Interceptor 校验权限」两段式：
> Filter 阶段把登录用户写入 `AuthContext`（`ThreadLocal`），Interceptor 阶段读取 `@Access` 决定放行或拒绝。
> `AuthContext` 必须在 `finally` 中清理，否则线程池复用会造成身份串号。

## 二、配置说明（`src/main/resources/application.yml`）

| 配置项 | 说明 |
|---|---|
| `server.port` | 服务端口，默认 **9200** |
| `server.servlet.context-path` | 统一前缀，默认 **`/api`** |
| `BASE_LOCATION` | 项目根目录的绝对路径（上传文件落盘目录基于它计算），**部署时务必修改** |
| `File.uploadPath` | 上传文件落盘目录，默认 `${BASE_LOCATION}/server/upload` |
| `spring.datasource.*` | 数据库连接与 Druid 连接池参数 |
| `app.auth.enabled` | 接口鉴权总开关。置 `false` 可整体放行（演示兜底），改完重启即生效 |
| `app.auth.single-session` | 单点登录开关。`true` 时同一账号新登录会使旧 token 失效 |
| `app.jwt.secret` / `expire-minutes` | JWT 密钥与有效期（分钟） |
| `app.login.max-fail` / `lock-minutes` | 登录失败锁定阈值与锁定时长 |
| `app.swagger.enabled` | 接口文档开关（`/api/doc.html`），生产建议关闭 |
| `app.list.max-size` | 列表接口单次返回上限 |
| `logging.level.com.gk.study.mapper` | 置为 `debug` 可打印执行的 SQL |

## 三、构建与运行

```bash
cd server
mvn clean package -DskipTests
java -jar target/study-0.0.1-SNAPSHOT.jar
```

或在 IDEA 中运行 `MySpringApplication`。
从仓库根目录构建亦可：`mvn -DskipTests clean package`（根目录为聚合 POM）。

启动成功后：接口地址 `http://localhost:9200/api`，接口文档 `http://localhost:9200/api/doc.html`。

## 四、部署要点

1. 按需修改 `application.yml` 中的端口、`BASE_LOCATION`、数据库连接。
2. 打包 `mvn clean package -DskipTests`，将 `target/study-0.0.1-SNAPSHOT.jar` 与
   `server/upload` 目录一并复制到服务器。
3. 迁移数据库（`sql/` 下脚本按序号执行）。
4. 启动：

```bash
java -Xms64m -Xmx256m -jar study-0.0.1-SNAPSHOT.jar
```

## 五、日志与排查

- 日志框架为 Logback，配置见 `src/main/resources/logback-spring.xml`（`LOG_HOME` 决定落盘目录）。
- 每个请求都会带上 `X-Trace-Id` 响应头，可与服务端日志中的 traceId 对应。
- 未预期的服务端异常会记录到表 `b_error_log`（含 traceId），便于定位。

## 六、数据库常用命令

```sql
-- 备份
mysqldump -u root -p --databases java_job > java_job_backup.sql

-- 恢复
mysql> use java_job;
mysql> source D:/path/to/java_job_backup.sql;
```

## 七、注意

- 实体字段以 `String` 类型为主（沿用既有设计，避免 MyBatis-Plus 更新时 `null` 字段被忽略带来的行为差异）；
  计数类字段（如 `b_thing.pv`）在数据库中是数值类型，依赖隐式转换。
- 新建表的主键需为数值自增列，实体侧使用 `IdType.AUTO`。
