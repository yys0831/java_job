-- ============================================================
--  基于 SpringBoot 的岗位智能推荐求职招聘系统 —— 数据库初始化脚本
--  数据库：java_job     字符集：utf8mb4     版本：MySQL 8.0+ / 9.x
--  说明：原项目未随源码提供 .sql，本脚本按实体类(@TableName/@TableField)
--        与 Mapper XML 中的真实字段反向生成，并附带演示种子数据。
--  执行方式：DataGrip 中打开本文件 → 选中整段 → Ctrl+Enter 执行
-- ============================================================

DROP DATABASE IF EXISTS `java_job`;
CREATE DATABASE `java_job` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `java_job`;

-- ------------------------------------------------------------
-- 1. 用户表
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `b_user`;
CREATE TABLE `b_user` (
  `id`          INT          NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username`    VARCHAR(64)  NOT NULL COMMENT '登录名',
  `password`    VARCHAR(64)           COMMENT '密码(BCrypt 密文)',
  `nickname`    VARCHAR(64)           COMMENT '昵称',
  `mobile`      VARCHAR(32)           COMMENT '手机号',
  `email`       VARCHAR(128)          COMMENT '邮箱',
  `description` VARCHAR(512)          COMMENT '个人简介',
  `role`        VARCHAR(8)            COMMENT '角色 1普通用户 2演示 3管理员',
  `status`      VARCHAR(8)            COMMENT '状态 0正常 1禁用',
  `score`       VARCHAR(16)           COMMENT '积分',
  `avatar`      VARCHAR(255)          COMMENT '头像文件名',
  `token`       VARCHAR(64)           COMMENT '登录令牌(MD5(username+salt))',
  `create_time` VARCHAR(32)           COMMENT '创建时间(毫秒时间戳)',
  `push_email`  VARCHAR(128)          COMMENT '推送邮箱',
  `push_switch` VARCHAR(8)            COMMENT '推送开关 0关 1开',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- ------------------------------------------------------------
-- 2. 岗位表（原项目命名 b_thing，业务上即"职位/岗位"）
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `b_thing`;
CREATE TABLE `b_thing` (
  `id`                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `title`             VARCHAR(128)          COMMENT '岗位名称',
  `cover`             VARCHAR(255)          COMMENT '封面图文件名',
  `description`       TEXT                  COMMENT '岗位描述/任职要求',
  `education`         VARCHAR(32)           COMMENT '学历要求',
  `status`            VARCHAR(8)            COMMENT '状态 0下架 1上架',
  `audit_status`      VARCHAR(16) NOT NULL DEFAULT 'APPROVED' COMMENT '审核状态：PENDING待审核/APPROVED已通过/REJECTED已驳回',
  `create_time`       VARCHAR(32)           COMMENT '发布时间(毫秒时间戳)',
  `location`          VARCHAR(64)           COMMENT '工作城市',
  `salary`            VARCHAR(32)           COMMENT '薪资范围',
  `work_expe`         VARCHAR(32)           COMMENT '经验要求',
  `pv`                VARCHAR(16) DEFAULT '0' COMMENT '浏览量',
  `recommend_count`   VARCHAR(16) DEFAULT '0' COMMENT '被推荐次数',
  `wish_count`        VARCHAR(16) DEFAULT '0' COMMENT '投递/意向数',
  `collect_count`     VARCHAR(16) DEFAULT '0' COMMENT '收藏数',
  `classification_id` BIGINT                COMMENT '岗位类别ID',
  `user_id`           VARCHAR(32)           COMMENT '发布者(HR)ID',
  `company_id`        VARCHAR(32)           COMMENT '所属企业ID',
  PRIMARY KEY (`id`),
  KEY `idx_thing_class` (`classification_id`),
  KEY `idx_thing_company` (`company_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='岗位表';

-- ------------------------------------------------------------
-- 3. 岗位类别 / 4. 技能标签 / 5. 岗位-标签关联
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `b_classification`;
CREATE TABLE `b_classification` (
  `id`          BIGINT      NOT NULL AUTO_INCREMENT,
  `title`       VARCHAR(64)          COMMENT '类别名称',
  `create_time` VARCHAR(32)          COMMENT '创建时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='岗位类别表';

DROP TABLE IF EXISTS `b_tag`;
CREATE TABLE `b_tag` (
  `id`          BIGINT      NOT NULL AUTO_INCREMENT,
  `title`       VARCHAR(64)          COMMENT '标签名称(技能关键词)',
  `create_time` VARCHAR(32)          COMMENT '创建时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='技能标签表';

DROP TABLE IF EXISTS `b_thing_tag`;
CREATE TABLE `b_thing_tag` (
  `id`       BIGINT NOT NULL AUTO_INCREMENT,
  `thing_id` BIGINT         COMMENT '岗位ID',
  `tag_id`   BIGINT         COMMENT '标签ID',
  PRIMARY KEY (`id`),
  KEY `idx_tt_thing` (`thing_id`),
  KEY `idx_tt_tag` (`tag_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='岗位标签关联表';

-- ------------------------------------------------------------
-- 6. 企业表 / 7. 简历表 / 8. 投递记录表
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `b_company`;
CREATE TABLE `b_company` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `cover`       VARCHAR(255)          COMMENT '企业Logo文件名',
  `title`       VARCHAR(128)          COMMENT '企业名称',
  `guimo`       VARCHAR(32)           COMMENT '企业规模',
  `hangye`      VARCHAR(64)           COMMENT '所属行业',
  `description` TEXT                  COMMENT '企业简介',
  `location`    VARCHAR(64)           COMMENT '所在城市',
  `user_id`     VARCHAR(32)           COMMENT '企业账号ID',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='企业表';

DROP TABLE IF EXISTS `b_resume_attachment`;
DROP TABLE IF EXISTS `b_resume`;
CREATE TABLE `b_resume` (
  `id`              BIGINT       NOT NULL AUTO_INCREMENT,
  `cover`           VARCHAR(255)          COMMENT '简历头像文件名',
  `name`            VARCHAR(64)           COMMENT '姓名',
  `sex`             VARCHAR(8)            COMMENT '性别',
  `birthday`        VARCHAR(32)           COMMENT '出生日期',
  `raw`             VARCHAR(255)          COMMENT '简历附件文件名(pdf/doc/docx/图片)',
  `education`       VARCHAR(32)           COMMENT '最高学历',
  `school`          VARCHAR(128)          COMMENT '毕业院校',
  `email`           VARCHAR(128)          COMMENT '邮箱',
  `mobile`          VARCHAR(32)           COMMENT '联系电话',
  `expect_position` VARCHAR(64)           COMMENT '期望职位',
  `expect_city`     VARCHAR(64)           COMMENT '期望城市',
  `expect_salary`   VARCHAR(32)           COMMENT '期望薪资',
  `work_years`      VARCHAR(32)           COMMENT '工作年限',
  `advantage`       VARCHAR(1024)         COMMENT '个人优势',
  `skills`          VARCHAR(512)          COMMENT '技能标签(英文逗号分隔)',
  `user_id`         VARCHAR(32)           COMMENT '所属用户ID',
  PRIMARY KEY (`id`),
  KEY `idx_resume_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='在线简历表';

-- 一份简历最多三份附件。原 b_resume.raw 保留为兼容字段和首份附件索引。
CREATE TABLE `b_resume_attachment` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT,
  `resume_id`     BIGINT       NOT NULL COMMENT '简历ID',
  `stored_name`   VARCHAR(255) NOT NULL COMMENT '服务器随机文件名',
  `original_name` VARCHAR(255) NOT NULL COMMENT '用户上传时的文件名',
  `sort_no`       INT          NOT NULL DEFAULT 0 COMMENT '附件顺序',
  PRIMARY KEY (`id`),
  KEY `idx_resume_attachment_resume` (`resume_id`, `sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='简历附件表';

-- 简历经历段落表：一份简历对应多条工作/项目/教育经历（一对多）。
-- 三类段落的字段高度同构（机构名称 / 角色 / 起止时间 / 描述），
-- 因此用 type 区分而非拆成三张表，省掉三表 JOIN 与三套 CRUD。
DROP TABLE IF EXISTS `b_resume_section`;
CREATE TABLE `b_resume_section` (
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

DROP TABLE IF EXISTS `b_post`;
CREATE TABLE `b_post` (
  `id`          BIGINT      NOT NULL AUTO_INCREMENT,
  `resume_id`   VARCHAR(32)          COMMENT '简历ID',
  `user_id`     VARCHAR(32)          COMMENT '投递人ID',
  `thing_id`    VARCHAR(32)          COMMENT '岗位ID',
  `company_id`  VARCHAR(32)          COMMENT '企业ID',
  `create_time` VARCHAR(32)          COMMENT '投递时间',
  `status`      VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '投递状态：PENDING待处理/VIEWED已查看/INVITED待确认/INTERVIEWING面试中/HIRED录用/REJECTED未通过/INVITE_REJECTED已拒绝面试',
  `interview_time`   VARCHAR(32)      COMMENT '面试时间',
  `interview_mode`   VARCHAR(16)      COMMENT '面试方式：ONLINE线上/OFFLINE线下',
  `interview_place`  VARCHAR(255)     COMMENT '面试地点或线上会议链接',
  `interview_remark` VARCHAR(500)     COMMENT '面试补充说明',
  PRIMARY KEY (`id`),
  KEY `idx_post_company` (`company_id`),
  KEY `idx_post_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='简历投递记录表';

-- ------------------------------------------------------------
-- 9. 收藏 / 10. 评论
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `b_thing_collect`;
CREATE TABLE `b_thing_collect` (
  `id`       BIGINT      NOT NULL AUTO_INCREMENT,
  `thing_id` VARCHAR(32)          COMMENT '岗位ID',
  `user_id`  VARCHAR(32)          COMMENT '用户ID',
  PRIMARY KEY (`id`),
  KEY `idx_collect_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='岗位收藏表';

DROP TABLE IF EXISTS `b_thing_wish`;
CREATE TABLE `b_thing_wish` (
  `id`       BIGINT      NOT NULL AUTO_INCREMENT,
  `thing_id` VARCHAR(32)          COMMENT '岗位ID',
  `user_id`  VARCHAR(32)          COMMENT '用户ID',
  PRIMARY KEY (`id`),
  KEY `idx_wish_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='岗位意向表';

DROP TABLE IF EXISTS `b_comment`;
CREATE TABLE `b_comment` (
  `id`           BIGINT      NOT NULL AUTO_INCREMENT,
  `content`      TEXT                 COMMENT '评论内容',
  `comment_time` VARCHAR(32)          COMMENT '评论时间',
  `like_count`   VARCHAR(16) DEFAULT '0' COMMENT '点赞数',
  `user_id`      VARCHAR(32)          COMMENT '评论人ID',
  `thing_id`     VARCHAR(32)          COMMENT '岗位ID',
  PRIMARY KEY (`id`),
  KEY `idx_comment_thing` (`thing_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='岗位评论表';

-- ------------------------------------------------------------
-- 11. 订单（闲置模块，保留以兼容 OrderController）
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `b_order`;
CREATE TABLE `b_order` (
  `id`               BIGINT      NOT NULL AUTO_INCREMENT,
  `status`           VARCHAR(8)           COMMENT '订单状态',
  `order_time`       VARCHAR(32)          COMMENT '下单时间',
  `pay_time`         VARCHAR(32)          COMMENT '支付时间',
  `thing_id`         VARCHAR(32)          COMMENT '关联岗位ID',
  `user_id`          VARCHAR(32)          COMMENT '用户ID',
  `count`            VARCHAR(16)          COMMENT '数量',
  `order_number`     VARCHAR(64)          COMMENT '订单编号',
  `receiver_address` VARCHAR(255)         COMMENT '收货地址',
  `receiver_name`    VARCHAR(64)          COMMENT '收货人',
  `receiver_phone`   VARCHAR(32)          COMMENT '收货电话',
  `remark`           VARCHAR(512)         COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单表(闲置)';

-- ------------------------------------------------------------
-- 12. 收货地址 / 13. 轮播图 / 14. 广告 / 15. 公告
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `b_address`;
CREATE TABLE `b_address` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `name`        VARCHAR(64)           COMMENT '联系人',
  `mobile`      VARCHAR(32)           COMMENT '联系电话',
  `description` VARCHAR(512)          COMMENT '详细地址',
  `def`         VARCHAR(8)            COMMENT '是否默认 0否 1是',
  `create_time` VARCHAR(32)           COMMENT '创建时间',
  `user_id`     VARCHAR(32)           COMMENT '所属用户ID',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='收货地址表';

DROP TABLE IF EXISTS `b_banner`;
CREATE TABLE `b_banner` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `image`       VARCHAR(255)          COMMENT '图片文件名',
  `thing_id`    BIGINT                COMMENT '跳转岗位ID',
  `create_time` VARCHAR(32)           COMMENT '创建时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='首页轮播表';

DROP TABLE IF EXISTS `b_ad`;
CREATE TABLE `b_ad` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `image`       VARCHAR(255)          COMMENT '图片文件名',
  `link`        VARCHAR(255)          COMMENT '跳转链接',
  `create_time` VARCHAR(32)           COMMENT '创建时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='广告表';

DROP TABLE IF EXISTS `b_notice`;
CREATE TABLE `b_notice` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `title`       VARCHAR(255)          COMMENT '公告标题',
  `content`     TEXT                  COMMENT '公告内容',
  `create_time` VARCHAR(32)           COMMENT '发布时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统公告表';

-- ------------------------------------------------------------
-- 16. 操作日志 / 17. 错误日志
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `b_op_log`;
CREATE TABLE `b_op_log` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `re_ip`       VARCHAR(64)           COMMENT '请求IP',
  `re_time`     VARCHAR(40)           COMMENT '请求时间',
  `re_ua`       VARCHAR(512)          COMMENT 'User-Agent',
  `re_url`      VARCHAR(512)          COMMENT '请求地址',
  `re_method`   VARCHAR(16)           COMMENT '请求方式',
  `re_content`  TEXT                  COMMENT '请求内容',
  `access_time` VARCHAR(32)           COMMENT '耗时(毫秒)',
  PRIMARY KEY (`id`),
  KEY `idx_oplog_ip` (`re_ip`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志表';

DROP TABLE IF EXISTS `b_error_log`;
CREATE TABLE `b_error_log` (
  `id`       BIGINT       NOT NULL AUTO_INCREMENT,
  `ip`       VARCHAR(64)           COMMENT '出错IP',
  `url`      VARCHAR(512)          COMMENT '出错地址',
  `method`   VARCHAR(16)           COMMENT '请求方式',
  `content`  TEXT                  COMMENT '异常堆栈',
  `log_time` VARCHAR(32)           COMMENT '记录时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='错误日志表';


-- ============================================================
--                        演示数据
-- ============================================================
-- 密码明文 -> 库中密文 对照
--   ★ 全部演示账号的口令统一为 123456，库中统一存 BCrypt 密文（$2a$10$ 开头）
--   账号：admin123（管理员）/ hr_nanwei、hr_tencent、hr_alibaba（招聘方）
--         zhangsan、lisi、wangwu、zhaoliu、sunqi（求职者）
--   BCrypt 密文由 PasswordTool 生成，同一明文每次生成的密文都不同。
-- token = MD5(username + salt)

INSERT INTO `b_user` (`id`,`username`,`password`,`nickname`,`mobile`,`email`,`description`,`role`,`status`,`score`,`avatar`,`token`,`create_time`,`push_switch`) VALUES
(1,'admin123','$2a$10$sS1zeAxUVHUQhDs1xvFd8.8Qpx.FLwXDPAeEjvv1d1/gPbTQ2nI4m','系统管理员','13800000001','admin@java-job.com','平台超级管理员','3','0','0','137b9040-b3a4-4de5-b5f2-8efc9014f28f.jpeg','f159053ec4a0e4a0e3c66cfd7c254853','1735689600000','0'),
(2,'zhangsan','$2a$10$sS1zeAxUVHUQhDs1xvFd8.8Qpx.FLwXDPAeEjvv1d1/gPbTQ2nI4m','张三','13800000002','zhangsan@163.com','应届毕业生，求职后端开发','1','0','120','4ef360ce-9fb9-4080-bf10-83a6f3c0a3f2.png','a4b6d3be5c9b4bb59be4d2b2f0dc9a4e','1735776000000','1'),
(3,'lisi','$2a$10$sS1zeAxUVHUQhDs1xvFd8.8Qpx.FLwXDPAeEjvv1d1/gPbTQ2nI4m','李四','13800000003','lisi@163.com','三年经验，前端工程师','1','0','88','b3a4fd2c-cbf4-4fad-8064-c22e09e72676.jpeg','c2b9c2ee31f04b3b8f0d5c9e6a1b7d33','1735862400000','0'),
(4,'hr_nanwei','$2a$10$sS1zeAxUVHUQhDs1xvFd8.8Qpx.FLwXDPAeEjvv1d1/gPbTQ2nI4m','南威招聘官','13800000004','hr@linewell.com','负责校园招聘','2','0','0','ec794bf4-da3c-4c69-ad67-ae17ef3803b1.jpeg','7f1e0c1a2b6f4a1e9c3d5b8a0f2e6d44','1735948800000','1'),
(5,'hr_tencent','$2a$10$sS1zeAxUVHUQhDs1xvFd8.8Qpx.FLwXDPAeEjvv1d1/gPbTQ2nI4m','腾讯招聘官','13800000005','hr@tencent.com','负责技术岗招聘','2','0','0',NULL,'','1736035200000','0'),
(10,'hr_alibaba','$2a$10$sS1zeAxUVHUQhDs1xvFd8.8Qpx.FLwXDPAeEjvv1d1/gPbTQ2nI4m','阿里招聘官','13800000010','hr@alibaba.com','负责技术岗招聘','2','0','0',NULL,'','1736121600000','0');

INSERT INTO `b_classification` (`id`,`title`,`create_time`) VALUES
(1,'后端开发','1735689600000'),
(2,'前端开发','1735689600000'),
(3,'测试与运维','1735689600000'),
(4,'产品与设计','1735689600000'),
(5,'数据分析','1735689600000'),
(6,'人工智能/算法','1735689600000');

INSERT INTO `b_tag` (`id`,`title`,`create_time`) VALUES
(1,'Java','1735689600000'),
(2,'Spring Boot','1735689600000'),
(3,'MySQL','1735689600000'),
(4,'Redis','1735689600000'),
(5,'Vue','1735689600000'),
(6,'TypeScript','1735689600000'),
(7,'Python','1735689600000'),
(8,'Docker','1735689600000'),
(9,'Linux','1735689600000'),
(10,'机器学习','1735689600000'),
(11,'沟通能力','1735689600000'),
(12,'团队协作','1735689600000');

INSERT INTO `b_company` (`id`,`cover`,`title`,`guimo`,`hangye`,`description`,`location`,`user_id`) VALUES
(1,'4077c78f-70a1-4f71-9208-7a3f62049cdc.jpeg','南威软件股份有限公司','1000-5000人','计算机软件','国内领先的数字政务与智慧城市解决方案提供商，业务覆盖全国。','泉州','4'),
(2,NULL,'腾讯科技（深圳）有限公司','10000人以上','互联网','以互联网为基础的科技与文化公司。','深圳','5'),
(3,NULL,'阿里巴巴（中国）有限公司','10000人以上','电子商务','全球领先的电子商务与云计算公司。','杭州','10');

INSERT INTO `b_thing` (`id`,`title`,`cover`,`description`,`education`,`status`,`create_time`,`location`,`salary`,`work_expe`,`pv`,`recommend_count`,`wish_count`,`collect_count`,`classification_id`,`user_id`,`company_id`) VALUES
(1,'Java后端开发工程师','02669227-c406-45b5-8656-8d0817aaaf75.jpeg','岗位职责：\n1、负责公司核心业务系统的后端设计与开发；\n2、参与需求评审、技术方案设计；\n3、持续优化系统性能与稳定性。\n\n任职要求：\n1、本科及以上学历，计算机相关专业；\n2、熟悉 Java / Spring Boot / MyBatis；\n3、熟悉 MySQL、Redis；\n4、有良好的编码习惯与团队协作能力。','本科','1','1735689600000','泉州','8-12K','1-3年','356','12','24','18','1','4','1'),
(2,'前端开发工程师（Vue）','066794d5-285c-467c-b2dc-de0b2597b758.jpeg','岗位职责：\n1、负责管理后台与移动端 H5 的开发；\n2、与后端协作完成接口联调；\n3、参与前端工程化建设。\n\n任职要求：\n1、熟练掌握 Vue3 / TypeScript；\n2、熟悉 Vite、Element-Plus / Ant Design Vue；\n3、了解前端性能优化。','本科','1','1735690000000','泉州','7-11K','1-3年','288','9','15','12','2','4','1'),
(3,'测试工程师','07dfd814-28a7-408a-ba89-368789592361.jpeg','岗位职责：\n1、负责产品的功能测试与接口测试；\n2、编写测试用例，跟踪缺陷闭环。\n\n任职要求：\n1、熟悉软件测试理论与流程；\n2、会使用 Postman / JMeter；\n3、了解 Linux 常用命令。','本科','1','1735691000000','泉州','6-9K','1-3年','176','5','8','6','3','4','1'),
(4,'运维开发工程师','09c48dc0-9e4b-4304-9798-48e8b659f5ef.jpeg','岗位职责：\n1、负责服务器与应用系统的日常运维；\n2、搭建 CI/CD 流水线。\n\n任职要求：\n1、熟悉 Linux、Docker；\n2、了解 Nginx、MySQL 主从复制；\n3、有 Shell/Python 脚本能力。','本科','1','1735692000000','福州','9-14K','3-5年','203','7','11','9','3','4','1'),
(5,'产品经理助理','1085cacc-bd97-451b-b9f0-a5a3bfa0cd13.jpeg','岗位职责：\n1、协助产品经理完成需求调研与原型设计；\n2、输出 PRD 文档并跟进落地。\n\n任职要求：\n1、逻辑清晰，沟通表达能力强；\n2、熟练使用 Axure / 墨刀。','本科','1','1735693000000','泉州','6-8K','应届','142','3','6','4','4','4','1'),
(6,'数据分析工程师','119c87c5-b59e-4936-9fbc-cd8351470dc1.jpeg','岗位职责：\n1、搭建业务指标体系与数据看板；\n2、输出专题分析报告支撑业务决策。\n\n任职要求：\n1、熟练使用 SQL / Python；\n2、了解数仓分层与常见统计方法。','本科','1','1735694000000','厦门','10-15K','1-3年','311','14','19','16','5','5','2'),
(7,'算法工程师（推荐方向）','1316bb64-a45c-4154-b333-a8cdd74e8c48.jpeg','岗位职责：\n1、负责推荐系统的召回与排序算法研发；\n2、持续优化点击率与转化率指标。\n\n任职要求：\n1、硕士及以上，计算机/数学相关专业；\n2、熟悉协同过滤、向量召回、深度学习排序；\n3、熟练使用 Python 与主流深度学习框架。','硕士','1','1735695000000','深圳','25-40K','3-5年','498','21','33','27','6','5','2'),
(8,'大模型应用开发工程师','1693fa26-ea7f-455b-86c6-3d3d73082562.jpeg','岗位职责：\n1、基于大模型构建企业级智能问答与文档理解应用；\n2、负责 Prompt 工程与 RAG 链路调优。\n\n任职要求：\n1、熟悉 Python，了解 LangChain；\n2、有向量数据库使用经验。','硕士','1','1735696000000','深圳','30-50K','3-5年','612','26','41','35','6','5','2'),
(9,'后端开发工程师（云计算）','1c3f9fe6-6680-4da3-a217-0ed37042de81.jpeg','岗位职责：\n1、负责云平台基础服务的设计与研发；\n2、保障服务的高可用与高并发。\n\n任职要求：\n1、精通 Java，熟悉 JVM 调优；\n2、熟悉分布式、微服务架构。','本科','1','1735697000000','杭州','20-35K','3-5年','455','18','28','22','1','10','3'),
(10,'初级Java开发（校招）','1de697b6-a299-4f0b-9bc0-f26518f2b6fd.jpeg','面向 2026 届应届生的培养岗，提供导师制带教。\n\n任职要求：\n1、统招本科及以上，计算机相关专业；\n2、掌握 Java 基础与常用数据结构；\n3、有课程设计或实习项目经验优先。','本科','1','1735698000000','泉州','5-8K','应届','389','16','30','21','1','4','1'),
(11,'前端开发（React）','1fbbae3b-887b-45f3-8ef9-a2904edee5b6.jpeg','岗位职责：\n1、负责中后台系统的前端开发；\n2、沉淀通用组件库。\n\n任职要求：\n1、熟悉 React / TypeScript；\n2、了解微前端方案。','本科','1','1735699000000','杭州','15-25K','3-5年','267','10','14','11','2','10','3'),
(12,'测试开发工程师','2013778b-2460-4d76-ac9c-90ec5e1d7f2f.jpeg','岗位职责：\n1、负责自动化测试框架的建设与维护；\n2、参与效能工具开发。\n\n任职要求：\n1、熟悉 Java / Python 至少一门语言；\n2、了解 Selenium / Pytest。','本科','1','1735700000000','深圳','15-22K','1-3年','198','6','9','7','3','5','2'),
(13,'UI设计师','266001d1-d4bd-41cb-9a09-8ab94991f35d.jpeg','岗位职责：\n1、负责产品的界面视觉设计；\n2、维护并迭代设计规范。\n\n任职要求：\n1、熟练使用 Figma / Sketch；\n2、有 B 端产品设计经验优先。','本科','1','1735701000000','厦门','8-13K','1-3年','154','4','7','5','4','10','3'),
(14,'数据库工程师（DBA）','2baa3f45-61ac-4cf4-a837-48c419621dde.jpeg','岗位职责：\n1、负责 MySQL 集群的运维与优化；\n2、负责慢 SQL 治理与容量规划。\n\n任职要求：\n1、精通 MySQL 体系结构与主从复制；\n2、熟悉 Linux 与 Shell 脚本。','本科','1','1735702000000','福州','12-18K','3-5年','221','8','12','10','3','4','1'),
(15,'推荐算法实习生','2c9276dc-bee4-4731-be6f-a8739eaf3531.jpeg','岗位职责：\n1、参与召回/排序策略的离线实验；\n2、协助完成特征工程与模型调优。\n\n任职要求：\n1、在读本科及以上，每周到岗 4 天以上；\n2、熟悉 Python 与机器学习基础。','本科','1','1735703000000','深圳','4-6K','应届','333','13','17','14','6','5','2'),
(16,'Java开发（政企方向）','31ab2951-96f8-4d8e-adee-5fd6c46a4e5d.jpeg','岗位职责：\n1、负责政务信息化系统的开发与实施；\n2、配合完成项目验收。\n\n任职要求：\n1、熟悉 Spring Boot + MyBatis-Plus；\n2、能适应短期出差。','本科','1','1735704000000','泉州','9-14K','1-3年','262','11','16','13','1','4','1'),
(17,'数据仓库开发工程师','36509a1c-65a9-4e53-b919-4b592c32a04d.jpeg','岗位职责：\n1、负责数仓模型设计与 ETL 开发；\n2、保障数据质量。\n\n任职要求：\n1、熟悉 Hive / Spark；\n2、熟悉维度建模理论。','本科','1','1735705000000','杭州','18-28K','3-5年','189','9','10','8','5','10','3'),
(18,'全栈开发工程师','3a24c6d2-40ab-4bb4-a744-80bf04220e39.jpeg','岗位职责：\n1、独立负责中小型项目的前后端开发；\n2、参与技术选型。\n\n任职要求：\n1、掌握 Vue + Spring Boot 全栈开发；\n2、有完整项目落地经验。','本科','1','1735706000000','泉州','10-16K','1-3年','295','12','18','15','1','4','1');

INSERT INTO `b_thing_tag` (`thing_id`,`tag_id`) VALUES
(1,1),(1,2),(1,3),(1,4),(1,12),
(2,5),(2,6),(2,12),
(3,9),(3,11),
(4,8),(4,9),(4,7),
(5,11),(5,12),
(6,7),(6,3),
(7,10),(7,7),
(8,7),(8,10),
(9,1),(9,4),(9,8),
(10,1),(10,2),(10,3),
(11,5),(11,6),
(12,1),(12,7),
(13,11),
(14,3),(14,9),
(15,7),(15,10),
(16,1),(16,2),(16,3),
(17,7),(17,3),
(18,1),(18,2),(18,5);

INSERT INTO `b_resume` (`id`,`cover`,`name`,`sex`,`birthday`,`raw`,`education`,`school`,`email`,`mobile`,`user_id`) VALUES
(1,NULL,'张三','男','2003-05-12','resume-zhangsan.pdf','本科','泉州师范学院','zhangsan@163.com','13800000002','2'),
(2,NULL,'李四','男','2000-08-20','resume-lisi.pdf','本科','厦门理工学院','lisi@163.com','13800000003','3');

INSERT INTO `b_post` (`id`,`resume_id`,`user_id`,`thing_id`,`company_id`,`create_time`) VALUES
(1,'1','2','1','1','1735710000000'),
(2,'1','2','10','1','1735710600000'),
(3,'2','3','2','1','1735711200000');

INSERT INTO `b_thing_collect` (`thing_id`,`user_id`) VALUES ('1','2'),('7','2'),('10','2'),('2','3');
INSERT INTO `b_thing_wish` (`thing_id`,`user_id`) VALUES ('7','2'),('9','2');

INSERT INTO `b_comment` (`content`,`comment_time`,`like_count`,`user_id`,`thing_id`) VALUES
('这家公司技术栈挺新的，面试体验不错。','1735712000000','6','2','1'),
('已经投递，等HR回复～','1735712600000','3','3','2'),
('请问接受应届生吗？','1735713200000','8','2','7');

INSERT INTO `b_banner` (`id`,`image`,`thing_id`,`create_time`) VALUES
(1,'3b456cbf-0fff-44c1-8adc-5e6261a6b25f.jpeg',1,'1735689600000'),
(2,'3c4b2947-aa34-4e69-8f3c-904e01a6791a.jpeg',7,'1735689600000'),
(3,'3d01f74c-20b3-47f5-8fa9-740c7cddbf07.jpeg',10,'1735689600000');

INSERT INTO `b_ad` (`id`,`image`,`link`,`create_time`) VALUES
(1,'3d5c44b6-de8b-42ac-8a15-910ec593c72a.jpeg','http://localhost:3000/','1735689600000');

INSERT INTO `b_notice` (`id`,`title`,`content`,`create_time`) VALUES
(1,'欢迎使用岗位智能推荐求职招聘系统','平台已上线岗位智能推荐功能，登录后可在"求职中心"查看为你匹配的岗位。','1735689600000'),
(2,'关于平台服务时间调整的通知','每日 02:00-04:00 为系统维护时间，期间可能短暂无法访问。','1735689700000');

INSERT INTO `b_address` (`id`,`name`,`mobile`,`description`,`def`,`create_time`,`user_id`) VALUES
(1,'张三','13800000002','福建省泉州市丰泽区某某路1号','1','1735689600000','2');

INSERT INTO `b_order` (`id`,`status`,`order_time`,`thing_id`,`user_id`,`count`,`order_number`,`receiver_name`,`receiver_phone`,`remark`) VALUES
(1,'1','1735689600000','1','2','1','NO202401010001','张三','13800000002','演示数据');

-- 完成
SELECT 'java_job 初始化完成' AS msg,
       (SELECT COUNT(*) FROM b_thing) AS 岗位数,
       (SELECT COUNT(*) FROM b_user)  AS 用户数,
       (SELECT COUNT(*) FROM b_company) AS 企业数;
