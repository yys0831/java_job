# 基于 SpringBoot 的岗位智能推荐求职招聘系统设计与实现

> 本科毕业设计 · 作者：颜亦升

一套 B/S 架构的求职招聘平台，面向**求职者**与**招聘方**两类用户，包含前台业务与后台管理。
在岗位发布、简历投递、收藏关注等常规功能之上，本课题的核心研究方向是 **岗位智能推荐**：
设计了「内容召回 + 协同过滤 + 热度」三路召回融合的推荐策略，并结合不同求职者的实际推荐结果
对比按时间排序与随机排序，说明推荐效果更贴近求职意向。

---

## 一、技术栈

| 层次 | 选型 |
|---|---|
| 后端框架 | Spring Boot 2.5.5 |
| 持久层 | MyBatis-Plus 3.5.2 + Druid 连接池 |
| 数据库 | MySQL 8（18 张表，统一 `b_` 前缀） |
| 接口文档 | Knife4j / Swagger 3（`/api/doc.html`） |
| 安全 | BCrypt 密码哈希 + JWT（HS256）会话凭证 |
| 前端框架 | Vue 3 + TypeScript 4.9 |
| 前端生态 | Vite 4 + Pinia + Ant Design Vue 3 |
| 运行环境 | JDK 1.8 / Node 16+ / MySQL 8.x |

## 二、功能模块

### 前台业务

| 模块 | 说明 |
|---|---|
| 首页 | 个性化岗位推荐、热门岗位、分类与标签导航 |
| 岗位详情 | 岗位信息、标签、**相似职位推荐**、收藏 / 投递简历 |
| 求职中心 | 按分类、标签、关键词组合筛选岗位 |
| 招聘中心 | 招聘方发布与维护岗位，**岗位配图可选**（用公司 Logo / 自定义上传 / 不显示） |
| 用户中心 | 个人资料、头像上传、简历管理、修改密码 |
| 我的 | 我的收藏、我的心愿单、我的投递记录 |
| **站内聊天** | 求职者与招聘方一对一实时沟通（WebSocket），未读角标、会话关联岗位、投递自动同步 |

### 后台管理

岗位管理、简历管理、分类管理、标签管理、评论管理、用户管理、
运营管理（轮播图）、操作日志、错误日志、数据统计。

## 三、核心特色：岗位智能推荐

### 3.1 三路召回融合

推荐分由三路召回加权融合得到，以内容召回为主、协同过滤为辅，热度不参与个性化排序：

```
score = 0.90 × CB + 0.10 × CF + 0.00 × HOT
```

| 召回通道 | 实现 |
|---|---|
| **CB** 内容召回 | 技能标签余弦 × 0.35 ＋ TF-IDF 文本相似度 × 0.15 ＋ 岗位类别 × 0.10 ＋ 期望城市 × 0.30 ＋ 期望薪资 × 0.10 |
| **CF** 协同过滤 | Item-Based CF，基于「投递 / 收藏 / 心愿」三张行为表构造 item-item 共现相似度 |
| **HOT** 热度 | `pv×0.4 + 心愿×1.2 + 收藏×1.5 + 推荐×0.8`，仅用于冷启动与并列兜底 |

对未登录或行为稀疏的用户，自动降级为「热度 + 新鲜度」冷启动策略，保证推荐位不空。

用户画像同时读取用户技能标签、在线简历中的期望职位/技能/个人优势/期望城市/期望薪资，
以及投递、收藏、心愿三类行为。这样新用户只填写简历也能获得基于内容的推荐，不必先产生行为数据。

推荐结果附带三个可解释字段：`matchScore`（融合得分）、`matchPercent`（归一化匹配度）、
`reason`（本次推荐理由，如「技能标签匹配：Java、Spring Boot」）。

### 3.2 推荐效果说明

选取三类典型求职者，分别观察系统实际运行结果，并与按发布时间排序、随机抽取的岗位列表做对比：

| 用户类型 | 观察点 |
|---|---|
| 有明确意向（期望岗位、城市、薪资、技能标签完整） | 推荐列表是否优先出现意向匹配的岗位，推荐理由是否与求职意向一致 |
| 有较多行为记录（浏览、收藏、投递） | 推荐结果是否偏向与历史行为相似的岗位 |
| 刚注册、无任何行为记录 | 是否自动走冷启动，按热度与新鲜度展示岗位，不出现空白推荐位 |

每条推荐结果附带 `reason` 说明（如「技能标签匹配：Java、MySQL」），可直接对照求职意向验证推荐是否合理。

### 3.3 推荐相关接口

| 接口 | 说明 |
|---|---|
| `GET /api/recommend/list` | 个性化推荐列表（登录用户） |
| `GET /api/recommend/similar?thingId=` | 相似职位推荐 |
| `GET /api/recommend/hot` | 热门岗位榜 |

### 3.4 站内实时聊天

求职者与招聘方围绕岗位进行一对一实时沟通，解决"投递完即断联"的闭环缺口。

- **通信方案**：Spring 原生 WebSocket（`@EnableWebSocket` + `TextWebSocketHandler`），
  前端使用浏览器原生 `new WebSocket()`，无任何长连接 SDK 依赖。
- **握手鉴权**：浏览器原生 WebSocket 不允许自定义请求头，token 只能走查询串
  `?token=...`；握手拦截器解析后把身份写入 `WebSocketSession` 属性
  （`AuthContext` 是 ThreadLocal，长连接的另一条线程读不到），后续每一帧只认这份身份。
- **通道一致**：连接注册表与推送逻辑抽为独立组件，HTTP 通道与 WebSocket 通道
  共用同一套落库与推送规则；长连接不可用时前端自动降级走 HTTP，消息不丢。
- **越权防护**：身份只取登录态、不认消息体；每个会话操作都先校验"我是不是参与者"。
- **未读提醒**：会话表冗余双方未读计数（SQL 原子自增），顶栏与会话列表一致展示。
- **与投递联动**：投递成功后后端自动向该岗位会话补一条「我已投递《岗位名》的简历」，
  招聘方未读 +1；首次点「立即沟通」进入空会话时也会自动补一句开场白。详见设计说明 3.4 节。

| 接口 | 说明 |
|---|---|
| `GET /api/chat/conversations` | 我的会话列表（含对方信息与我的未读数） |
| `POST /api/chat/open` | 打开（不存在则创建）与某人的会话；空会话自动补开场白 |
| `GET /api/chat/messages?conversationId=` | 会话详情 + 历史消息 |
| `POST /api/chat/send` | 发消息（长连接不可用时的降级通道） |
| `POST /api/chat/read` | 标记会话已读 |
| `GET /api/chat/unread` | 我的未读总数 |

长连接地址 `ws://<host>:9200/api/ws/chat?token=<JWT>`，帧协议与设计细节见
[`doc/聊天功能设计说明.md`](doc/聊天功能设计说明.md)。

### 3.5 在线简历

招聘方在「投递管理」里点开投递者的在线简历，无需离开列表即可浏览完整简历。

- **弹窗式预览**：左侧基本信息（头像 / 姓名 / 求职意向 / 联系方式 / 技能标签），
  右侧正文（个人优势 + 工作经历 / 项目经历 / 教育经历时间轴），版式参考 Boss 直聘。
- **结构化数据**：`b_resume` 扩展期望职位/城市/薪资、工作年限、个人优势、技能标签六列；
  新增 `b_resume_section` 表承载工作/项目/教育三类经历（同构字段用 `type` 区分，不拆三张表）。
- **附件简历**：修复了原实现只保存头像、`rawFile` 从未落盘的缺陷；附件按扩展名白名单
  落盘到 `upload/resume/`，前端可直接预览 PDF / 图片；非白名单格式（如 `.exe`）被拒绝。
- **越权防护**：简历含手机号与邮箱，因此 HR 查看单独走 `GET /resume/view`，
  放行条件是「本人」或「该简历确实投递过我发布的岗位」；否则返回「无权查看该简历」并记 WARN 日志。

| 接口 | 说明 |
|---|---|
| `GET /api/resume/detail?userId=` | 我的简历详情（含经历段落，需登录） |
| `GET /api/resume/view?resumeId=` | HR 查看投递者在线简历（校验投递关系） |
| `POST /api/resume/create` · `/api/resume/update` | 新建 / 修改本人简历，含头像与附件上传 |
| `GET /api/resume/list` · `POST /api/resume/delete` | 后台简历列表 / 批量删除（管理员） |

设计细节、越权判定 SQL 与验证方式见 [`doc/在线简历功能设计说明.md`](doc/在线简历功能设计说明.md)。

### 3.6 全链路日志与链路追踪

系统前后端各有一层日志基建，保证「页面出问题」时能一路查到数据库：

- **前端统一日志工具**（`web/src/utils/logger.ts`）：日志分 `debug / info / warn / error` 四级，
  每条自动带**模块前缀**（`[router]` `[chat]` `[http]` `[detail]` …）与毫秒时间戳；
  级别默认开发 `debug`、生产 `info`，且可在浏览器控制台用
  `localStorage.setItem('app.log.level','debug')` **运行时打开，无需重新打包**。
- **接口全过程打点**：axios 拦截器对每个请求记录「发出（含脱敏后的参数）→ 返回（含状态码与耗时）→ 失败（含后端 msg 与 traceId）」。
- **后端接口访问日志**：`AccessInterceptor` 在请求结束时记录
  `方法 路径?查询 · userId · 状态码 · 耗时 · traceId`；4xx 记 WARN、5xx/异常记 ERROR、耗时超 1s 额外告警。
  该开关（`app.log.access-log-enabled`）与业务操作日志落库（`app.log.op-log-enabled`）**互相独立**，
  关掉落库也不影响排查能力。
- **链路对齐**：`TraceIdFilter` 生成的 traceId 同时进入 MDC、响应头 `X-Trace-Id` 与各类日志，
  于是一次请求的前端报错与后端异常可以用同一个值串起来。

设计细节、字段格式与排查速查表见 [`doc/日志与链路追踪设计说明.md`](doc/日志与链路追踪设计说明.md)。

## 四、目录结构

```
java_job/
├── pom.xml                      # 聚合 POM（IDEA 从根目录即可识别为 Maven 工程）
├── 一键启动.bat / start-backend.bat / start-frontend.bat
├── 打包提交.bat                 # 生成不含本地临时文件的交付包（见 5.6）
├── server/                      # 后端
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/gk/study/
│       │   ├── MySpringApplication.java
│       │   ├── controller/      # 接口层
│       │   ├── service/         # 业务层（含 RecommendService / RecommendEvaluator / ChatService / ResumeService）
│       │   ├── mapper/          # MyBatis-Plus Mapper
│       │   ├── entity/          # 实体与 VO
│       │   ├── permission/      # @Access 注解与权限级别定义
│       │   ├── filter/          # TraceIdFilter / XssFilter / JwtAuthFilter
│       │   ├── interceptor/     # AccessInterceptor（鉴权 + 接口访问日志）
│       │   ├── websocket/       # 聊天长连接：握手鉴权 / 帧处理 / 连接注册表 / 推送
│       │   ├── security/        # JwtTokenProvider / PasswordService / LoginGuard
│       │   ├── config/          # 配置类
│       │   ├── handler/         # 全局异常处理
│       │   └── common · utils · tools
│       └── resources/
│           ├── application.yml
│           ├── logback-spring.xml
│           └── mapper/          # MyBatis XML
├── web/                         # 前端（Vue 3 + Vite）
│   └── src/{views, components, store, router, styles, api, utils, core}
│       └── utils/logger.ts      # 统一日志工具（分级 / 模块前缀 / 运行时开关）
├── sql/                         # 数据库脚本（按序号执行）
└── doc/                         # 设计文档与界面截图
```

## 五、快速开始

### 5.1 环境要求

- JDK 1.8
- Maven 3.6+
- Node 16+（建议 16.14）
- MySQL 8.x

### 5.2 初始化数据库

新建数据库 `java_job`（`DEFAULT CHARSET utf8mb4`），然后按顺序执行 `sql/` 下的脚本：

```sql
source sql/java_job.sql;                  -- 建表 + 基础演示数据
source sql/02_recommend_upgrade.sql;      -- 推荐模块（用户技能标签等）
source sql/03_security_and_data_fix.sql;  -- 安全加固（列扩容、索引、类型修正）
source sql/04_more_jobs.sql;              -- 岗位数据集扩容至 60 条
source sql/05_chat.sql;                   -- 站内聊天（会话表 / 消息表 + 演示数据）
source sql/06_resume.sql;                 -- 在线简历（简历字段扩展 + 经历段落表 + 演示数据）
source sql/07_more_industries.sql;        -- 跨行业岗位扩充至 210 条（服务业/医疗/财务/机械/销售）
source sql/08_job_cover.sql;              -- 岗位配图：13 家企业 Logo + 存量岗位封面回填
```

> 脚本全部幂等，重复执行不会报错、结果一致。
> `08_job_cover.sql` 依赖 `server/upload/` 下已随项目提供的 `company-logo-1.png ~ company-logo-13.png`
> （已同时放入 `company/` 与 `image/` 两个目录），缺图时只会导致图片 404，不影响数据。

岗位数据的最终规模：**210 个岗位 / 11 个类别 / 13 家企业 / 13 个招聘官账号 / 78 个技能标签**。
`04_more_jobs.sql` 把岗位从 18 条扩到 60 条（均为 IT 互联网），
`07_more_industries.sql` 再补 5 个行业各 30 条（id 61~210），使岗位库覆盖多行业 ——
一个招聘平台不该只有程序员岗位，多行业数据也便于演示推荐对不同求职意向的匹配效果。

### 5.3 启动后端

1. 在启动后端前设置数据库连接环境变量 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`，以及用于签发 JWT 的 `JWT_SECRET`。
   `DB_URL` 默认连接本机的 `java_job` 数据库，用户名默认 `root`，密码默认留空。
   本机开发也可以在 `server/application-local.yml` 中填写这些配置，该文件已加入忽略规则，不会上传到仓库。
   `BASE_LOCATION` 默认使用当前工作目录，启动时请从项目根目录运行命令。
2. 构建并启动：

```bash
mvn -DskipTests clean package
java -jar server/target/study-0.0.1-SNAPSHOT.jar
```

也可以直接在 IDEA 中运行 `MySpringApplication`。服务端口 **9200**，上下文路径 **`/api`**。

> 从仓库根目录构建亦可（根目录是聚合 POM）：`mvn -DskipTests clean package`。

### 5.4 启动前端

```bash
cd web
npm install
npm run dev
```

- 前台：`http://localhost:3000`
- 后台：`http://localhost:3000/index/admin`

前端请求地址在 `web/src/store/constants.ts` 的 `BASE_URL` 中配置（默认 `http://127.0.0.1:9200`）。

### 5.5 接口文档

后端启动后访问 Knife4j 文档：`http://localhost:9200/api/doc.html`

### 5.6 生成交付包

双击根目录 `打包提交.bat`，会在**项目同级**生成一份干净的交付包 `java_job_提交版`，
自动排除 IDE 配置、依赖目录、构建产物与本地日志，只保留项目本体。
生成后进入该目录全选压缩即可。

> 每次修改代码后需重新运行一次，否则交付包会是旧的。

## 六、演示账号

> **所有演示账号的口令统一为 `123456`。** 库中统一存 BCrypt 密文，
> 由 `PasswordService` 使用 BCrypt 校验（详见「安全加固」章节）。

| 角色 | 账号 | 密码 | 说明 |
|---|---|---|---|
| 管理员 | `admin123` | `123456` | 后台管理入口 |
| 招聘方（南威软件） | `hr_nanwei` | `123456` | 名下 25 个岗位 |
| 招聘方（腾讯科技） | `hr_tencent` | `123456` | 名下 19 个岗位 |
| 招聘方（阿里巴巴） | `hr_alibaba` | `123456` | 名下 16 个岗位 |
| 招聘方（云栖酒店） | `hr_yunqi` | `123456` | 服务业 · 名下 15 个岗位 |
| 招聘方（暖阳家政） | `hr_nuanyang` | `123456` | 服务业 · 名下 15 个岗位 |
| 招聘方（康宁医院） | `hr_kangning` | `123456` | 医疗健康 · 名下 15 个岗位 |
| 招聘方（华康医械） | `hr_huakang` | `123456` | 医疗健康 · 名下 15 个岗位 |
| 招聘方（恒信会计） | `hr_hengxin` | `123456` | 财务会计 · 名下 15 个岗位 |
| 招聘方（启元财税） | `hr_qiyuan` | `123456` | 财务会计 · 名下 15 个岗位 |
| 招聘方（力恒机械） | `hr_liheng` | `123456` | 机械制造 · 名下 15 个岗位 |
| 招聘方（海拓重工） | `hr_haituo` | `123456` | 机械制造 · 名下 15 个岗位 |
| 招聘方（锦禾贸易） | `hr_jinhe` | `123456` | 销售与市场 · 名下 15 个岗位 |
| 招聘方（星耀营销） | `hr_xingyao` | `123456` | 销售与市场 · 名下 15 个岗位 |
| 求职者 | `zhangsan` | `123456` | |
| 求职者 | `lisi`、`wangwu`、`zhaoliu`、`sunqi` | `123456` | 不同求职意向，便于演示推荐效果对比 |

> 13 家企业各对应一个招聘账号（`b_company.user_id` ↔ `b_user.id` 一对一），
> 岗位通过 `b_thing.company_id` 归属企业、`b_thing.user_id` 指向发布者，
> 两者的值始终一致。因此求职者在任一岗位页点击「立即沟通」，
> 会话的对端就是该岗位所属企业的招聘账号。

## 七、工程实践

除推荐算法外，项目在工程层面完成了以下工作：

- **鉴权职责分层**：Filter 只做身份识别（解析 token 写入 `ThreadLocal`），
  Interceptor 只做鉴权（读取 `@Access` 注解）。`AuthContext` 在 `finally` 中清理，
  避免 Tomcat 线程池复用导致身份串号。
- **密码存储**：BCrypt 加盐哈希；对历史数据做兼容，旧格式密码在用户首次登录成功时自动升级为 BCrypt。
- **会话凭证**：JWT（HS256）签发，有效期可配置，支持可选的单点登录（新登录踢掉旧会话）。
- **登录防爆破**：按「用户名 + 客户端 IP」计数，连续失败 5 次锁定 15 分钟。
- **统一异常处理**：业务异常原样返回友好提示；未预期异常只回「服务器内部错误 + traceId」，
  紧凑堆栈落库 `b_error_log`，避免向前端泄露实现细节。
- **越权防护**：评论 / 收藏 / 心愿 / 投递的 `userId` 一律取登录态而非表单值；
  投递简历时校验「仅可使用本人简历」，并对同一岗位重复投递做拦截。
- **全链路追踪**：`TraceIdFilter` 为每个请求生成 traceId，写入 MDC 与响应头 `X-Trace-Id`；
  接口访问日志、业务日志与异常日志共用同一个 traceId，前端报错可直接拿它到后端日志里搜索。
- **可观测性**：前端统一 `logger`（分级 / 模块前缀 / 运行时开关）+ 后端 `AccessInterceptor`
  接口访问日志（脱敏、耗时、状态码分级），详见 `doc/日志与链路追踪设计说明.md`。
- **参数安全**：`XssFilter` 清洗请求参数中的脚本注入片段（上传类请求与静态资源除外）。
- **长连接鉴权**：WebSocket 每帧不再经过 Filter/Interceptor，故在握手阶段完成身份解析并
  绑定到会话属性；帧处理只认该属性，不认消息体中的用户字段。

## 八、文档索引

| 文档 | 内容 |
|---|---|
| `doc/IDEA运行配置说明.md` | IDEA 导入、运行配置与常见问题对照表 |
| `doc/聊天功能设计说明.md` | 站内实时聊天的握手鉴权、推送解耦、未读双视角与业务联动 |
| `doc/在线简历功能设计说明.md` | 在线简历的数据结构、越权校验、附件落盘与验证方式 |
| `doc/日志与链路追踪设计说明.md` | 前端日志分级与模块前缀、后端接口访问日志、traceId 链路对齐与排查速查表 |
| `doc/岗位配图说明.md` | 岗位封面的三条来源（公司 Logo / 自定义上传 / 不显示）、`none` 哨兵约定与存量岗位回填 |
| `doc/screenshots/` | 系统界面截图 |

---

本项目为个人毕业设计作品，仅用于学习与教学演示。
