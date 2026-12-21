-- ============================================================
-- 06_resume.sql —— 在线简历（Boss 直聘风格）数据升级
--
-- 执行顺序：java_job.sql -> 02 -> 03 -> 04 -> 05 -> 06
--
-- 说明：
--   1) 本脚本面向"已存在的库"做增量迁移：给 b_resume 补 6 个在线简历字段、
--      新建 b_resume_section 经历段落表。
--   2) 全新安装时 java_job.sql 里的建表语句已包含这些列与表，此时本脚本的
--      DDL 会被自动跳过（见下面的判存逻辑），不会报 duplicate column。
--   3) 全脚本幂等：可反复执行，无报错，结果一致。
-- ============================================================

-- ------------------------------------------------------------
-- 1. b_resume 扩展在线简历字段（幂等：列已存在则跳过）
--
--    MySQL 8 不支持 ALTER TABLE ... ADD COLUMN IF NOT EXISTS，
--    所以先用 information_schema 算出"还缺哪几列"，再拼一条 ALTER 动态执行。
--    刻意不写 AFTER xxx：列顺序只影响 SELECT * 的展示，不影响语义，
--    而带 AFTER 的动态拼装在"部分列已存在"时会引用到当时还不存在的列。
-- ------------------------------------------------------------
SET @add_cols = (
    SELECT GROUP_CONCAT(CONCAT('ADD COLUMN `', c.col, '` ', c.def)
           ORDER BY c.ord SEPARATOR ', ')
      FROM (          SELECT 1 AS ord, 'expect_position' AS col, 'VARCHAR(64) NULL COMMENT ''期望职位'''                 AS def
            UNION ALL SELECT 2,       'expect_city',         'VARCHAR(64) NULL COMMENT ''期望城市'''
            UNION ALL SELECT 3,       'expect_salary',       'VARCHAR(32) NULL COMMENT ''期望薪资'''
            UNION ALL SELECT 4,       'work_years',          'VARCHAR(32) NULL COMMENT ''工作年限'''
            UNION ALL SELECT 5,       'advantage',           'VARCHAR(1024) NULL COMMENT ''个人优势'''
            UNION ALL SELECT 6,       'skills',              'VARCHAR(512) NULL COMMENT ''技能标签(英文逗号分隔)'''
           ) c
     WHERE NOT EXISTS (SELECT 1
                         FROM information_schema.columns ic
                        WHERE ic.table_schema = DATABASE()
                          AND ic.table_name   = 'b_resume'
                          AND ic.column_name  = c.col)
);

SET @ddl = IF(@add_cols IS NULL, 'DO 0', CONCAT('ALTER TABLE `b_resume` ', @add_cols));
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ------------------------------------------------------------
-- 2. 简历经历段落表（工作 / 项目 / 教育，一对多）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `b_resume_section` (
  `id`          BIGINT        NOT NULL AUTO_INCREMENT,
  `resume_id`   VARCHAR(32)            COMMENT '简历ID',
  `type`        VARCHAR(16)            COMMENT '段落类型：WORK 工作 / PROJECT 项目 / EDU 教育',
  `title`       VARCHAR(128)           COMMENT '公司 / 项目 / 学校名称',
  `subtitle`    VARCHAR(128)           COMMENT '职位 / 项目角色 / 专业',
  `start_date`  VARCHAR(32)            COMMENT '开始时间(如 2024-07)',
  `end_date`    VARCHAR(32)            COMMENT '结束时间(空表示至今)',
  `description` VARCHAR(1024)          COMMENT '职责与成果',
  `sort_no`     INT                    COMMENT '排序号，小的排前面',
  PRIMARY KEY (`id`),
  KEY `idx_section_resume` (`resume_id`, `type`, `sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='简历经历段落表';

-- ------------------------------------------------------------
-- 3. 补充 6 位求职者的在线简历内容
--    说明：这 6 条简历由 java_job.sql(1、2) 与 02_recommend_upgrade.sql(3、4、5)
--          以及用户自注册(id=6)产生，这里统一 UPDATE 在线简历字段，
--          不用 INSERT 是为了不破坏 b_post.resume_id 的既有引用关系。
-- ------------------------------------------------------------
UPDATE `b_resume` SET
  `expect_position` = 'Java 后端开发工程师',
  `expect_city`     = '厦门',
  `expect_salary`   = '8-12K',
  `work_years`      = '应届生',
  `skills`          = 'Java,Spring Boot,MySQL,MyBatis-Plus,Redis,Git',
  `advantage`       = '计算机科学与技术专业应届生，主修 Java 后端方向。独立完成过基于 Spring Boot 的岗位推荐招聘系统，熟悉 MVC 分层、MyBatis-Plus 与 MySQL 索引优化，了解 Redis 缓存与 JWT 鉴权；实习期间参与过企业官网后台接口开发，能快速读懂既有代码并补上测试。',
  `raw`             = 'resume-zhangsan.pdf'
WHERE `id` = 1;

UPDATE `b_resume` SET
  `expect_position` = '前端开发工程师',
  `expect_city`     = '厦门',
  `expect_salary`   = '15-20K',
  `work_years`      = '3 年',
  `skills`          = 'Vue3,TypeScript,Vite,Element Plus,Pinia,Axios,Webpack',
  `advantage`       = '三年 Vue 技术栈开发经验，主导过两个中后台系统从 0 到 1 的搭建。熟悉组件库二次封装与前端工程化（Vite 构建优化、路由懒加载、依赖分包），有基于 WebSocket 的实时消息与 ECharts 可视化大屏落地经验，能独立对接后端接口并推动联调。',
  `raw`             = 'resume-lisi.pdf'
WHERE `id` = 2;

UPDATE `b_resume` SET
  `expect_position` = 'Java 开发工程师',
  `expect_city`     = '福州',
  `expect_salary`   = '12-16K',
  `work_years`      = '2 年',
  `skills`          = 'Java,Spring Cloud,MySQL,Redis,RabbitMQ,Docker',
  `advantage`       = '两年 Java 后端开发经验，熟悉 Spring Cloud 微服务拆分与调用链路治理。做过订单与库存类业务，处理过分布式锁、消息幂等与缓存一致性等线上问题，习惯先读源码再动手定位。'
WHERE `id` = 3;

UPDATE `b_resume` SET
  `expect_position` = '前端开发工程师',
  `expect_city`     = '厦门',
  `expect_salary`   = '9-13K',
  `work_years`      = '1 年',
  `skills`          = 'Vue3,JavaScript,Element Plus,Axios,Less,Git',
  `advantage`       = '一年前端开发经验，熟悉 Vue3 组合式 API 与组件化开发。参与过管理后台与移动端页面开发，能按设计稿还原界面并完成多端适配，具备接口联调与线上问题排查经验。'
WHERE `id` = 4;

UPDATE `b_resume` SET
  `expect_position` = '数据分析师 / 算法工程师',
  `expect_city`     = '厦门',
  `expect_salary`   = '15-22K',
  `work_years`      = '应届生',
  `skills`          = 'Python,SQL,Pandas,Scikit-learn,PyTorch,Tableau',
  `advantage`       = '数据科学方向硕士应届生，具备完整的建模与实验评估能力。熟悉特征工程与推荐、分类模型调参，能用离线指标（HitRate、NDCG、AUC）量化模型效果并做消融实验，擅长把分析结论翻译成业务建议。'
WHERE `id` = 5;

UPDATE `b_resume` SET
  `expect_position` = 'Java 后端开发工程师',
  `expect_city`     = '泉州',
  `expect_salary`   = '8-12K',
  `work_years`      = '应届生',
  `skills`          = 'Java,Spring Boot,MyBatis-Plus,MySQL,Vue3,Redis',
  `advantage`       = '软件工程专业应届生，前后端全栈方向。独立完成基于 Spring Boot 与 Vue3 的岗位智能推荐招聘系统，覆盖推荐算法离线评测、原生 WebSocket 实时聊天、JWT 鉴权与越权防护，熟悉从建库建表到部署联调的完整流程。',
  `raw`             = 'resume-yanyisheng.pdf'
WHERE `id` = 6;

-- ------------------------------------------------------------
-- 4. 简历经历段落（先删后插，保证重复执行结果一致）
-- ------------------------------------------------------------
DELETE FROM `b_resume_section` WHERE `resume_id` IN ('1','2','3','4','5','6');

INSERT INTO `b_resume_section` (`resume_id`,`type`,`title`,`subtitle`,`start_date`,`end_date`,`description`,`sort_no`) VALUES
-- 张三：应届 / Java 后端
('1','WORK','云创网络科技（泉州）有限公司','Java 后端实习生','2024-07','2024-09','参与企业官网后台管理系统接口开发：用 Spring Boot + MyBatis-Plus 完成新闻、产品模块的增删改查接口 12 个；为列表接口补上分页与关键字检索，将响应时间从 800ms 降到 120ms 左右。',1),
('1','PROJECT','基于 Spring Boot 的岗位智能推荐求职招聘系统','后端开发（毕业设计）','2024-09','2025-05','独立负责后端全部模块（用户、岗位、投递、站内聊天），设计 CB+CF+HOT 三路召回推荐策略并搭建离线评测框架，HitRate@5 相对随机基线提升 3.26 倍；用原生 WebSocket 实现实时聊天。',2),
('1','EDU','泉州师范学院','计算机科学与技术（本科）','2021-09','2025-06','主修课程：数据结构、数据库原理、Java 程序设计、计算机网络；连续两年获校级二等奖学金。',3),
-- 李四：3 年 / 前端
('2','WORK','厦门智联软件有限公司','前端开发工程师','2023-06','','负责企业级 SaaS 管理后台前端开发：基于 Vue3 + TypeScript + Vite 搭建工程骨架，封装通用表格与表单组件（复用率约 70%）；主导首屏性能优化，通过路由懒加载与依赖分包把首屏加载从 3.2s 降到 1.4s。',1),
('2','WORK','厦门云脉信息技术有限公司','前端开发（实习转正）','2022-03','2023-05','参与数据可视化大屏项目，用 ECharts 完成 9 类图表；与后端约定接口规范，独立实现权限菜单的动态渲染。',2),
('2','PROJECT','企业数据可视化大屏','前端负责人','2023-09','2024-02','负责需求梳理、技术选型与核心图表开发，支持 1080P / 2K 自适应，上线后日均访问 2000+。',3),
('2','EDU','厦门理工学院','软件工程（本科）','2018-09','2022-06','主修课程：Web 前端开发、软件工程、数据库原理；获校级程序设计竞赛三等奖。',4),
-- 王五：2 年 / Java
('3','WORK','福建联创科技有限公司','Java 开发工程师','2023-07','','负责订单中心微服务：基于 Spring Cloud Alibaba（Nacos + OpenFeign）完成服务拆分；用 Redis 分布式锁 + RabbitMQ 延迟队列解决超时未支付订单回收问题，日均处理订单约 3 万单。',1),
('3','WORK','福建恒信软件有限公司','Java 开发（实习）','2022-09','2023-06','参与库存管理模块开发，编写 40+ 单元测试，将核心接口覆盖率提升到 65%。',2),
('3','PROJECT','电商订单中心重构','后端主力开发','2023-10','2024-04','将单体订单模块拆分为独立服务，引入本地消息表保证最终一致性，接口 P99 从 620ms 降至 210ms。',3),
('3','EDU','福州大学','软件工程（本科）','2019-09','2023-06','主修课程：Java 程序设计、分布式系统、数据库系统；毕业设计获院级优秀。',4),
-- 赵六：1 年 / 前端
('4','WORK','厦门星禾网络科技有限公司','前端开发工程师','2024-07','','负责公司运营管理后台的页面开发与维护，基于 Vue3 + Element Plus 完成 20+ 页面；配合后端完成接口联调，修复移动端适配问题 30 余个。',1),
('4','PROJECT','运营活动配置后台','前端开发','2024-09','2024-12','实现可视化活动配置表单（多级联动 + 实时预览），运营可自行配置活动页，人均节省配置时间约 2 小时。',2),
('4','EDU','厦门理工学院','计算机科学与技术（本科）','2020-09','2024-06','主修课程：Web 前端开发、数据结构、人机交互；担任班级学习委员。',3),
-- 孙七：硕士 / 数据分析·算法
('5','WORK','厦门某互联网公司','数据分析实习生','2024-07','2024-10','负责用户行为数据分析：用 SQL + Pandas 搭建日活、留存、漏斗看板，定位到注册流程第 3 步流失率达 42%，推动改版后整体注册转化率提升 8 个百分点。',1),
('5','PROJECT','岗位推荐算法离线评测','算法开发（硕士课题）','2024-10','2025-05','设计 CB+CF+HOT 多路召回融合方案并搭建可复现的离线评测框架，对比 6 组权重配置，HitRate@5 相比随机基线提升 3.26 倍；分析出协同过滤在稀疏交互矩阵下增益有限的原因。',2),
('5','EDU','厦门大学','计算机技术（硕士）','2022-09','2025-06','研究方向：推荐系统与数据挖掘；发表校级学术会议论文 1 篇。',3),
('5','EDU','集美大学','信息与计算科学（本科）','2018-09','2022-06','主修课程：概率论与数理统计、机器学习、数据库原理；获校级三好学生。',4),
-- 颜亦升：应届 / 全栈
('6','PROJECT','基于 SpringBoot 的岗位智能推荐求职招聘系统','全栈开发（毕业设计）','2024-09','2025-06','独立完成需求分析、库表设计、后端接口与前端页面；实现 CB+CF+HOT 三路召回的岗位推荐并用 HitRate@5 完成离线评测；使用原生 WebSocket 实现站内实时聊天（含未读角标与消息实时推送）。',1),
('6','WORK','泉州某软件开发有限公司','Java 开发实习生','2024-07','2024-09','参与企业管理系统模块开发，完成 8 个表单页面的增删改查接口与前端联调；整理接口文档并补充参数校验。',2),
('6','EDU','泉州信息工程学院','软件工程（本科）','2021-09','2025-06','主修课程：Java 程序设计、数据库原理、软件工程、Web 开发技术；毕业设计选题获院级立项。',3);
