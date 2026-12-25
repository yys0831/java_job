-- =============================================================================
--  05_chat.sql
--  站内实时聊天（求职者 <-> 招聘方）建表与演示数据脚本
--
--  执行顺序：
--    sql/java_job.sql
--      -> sql/02_recommend_upgrade.sql
--      -> sql/03_security_and_data_fix.sql
--      -> sql/04_more_jobs.sql
--      -> 本脚本
--
--  本脚本可重复执行（幂等）：建表用 IF NOT EXISTS，种子数据用 INSERT IGNORE
--  并显式指定主键，重复执行不会产生重复行。
--
--  在 DataGrip 里的执行方式：
--    File -> Open -> 选中本文件 -> 右上角选中 java_job 数据源 -> 全选后 Ctrl+Enter
--  或用命令行：
--    mysql -uroot -p123456 --default-character-set=utf8mb4 < 05_chat.sql
-- =============================================================================

USE java_job;

-- -----------------------------------------------------------------------------
--  一、会话表 b_conversation
--
--  设计要点（这几条是论文里"数据库设计"一节可以直接展开讲的）：
--
--  1. 会话的唯一标识是「求职者 + 招聘方 + 岗位」三元组，用 uk_conv_pair 唯一键约束。
--     这样求职者在同一岗位重复点「立即沟通」不会刷出一堆重复会话，
--     消息天然按岗位归档，HR 打开会话时清楚知道对方是冲着哪个岗位来的。
--
--  2. thing_id 刻意设为 NOT NULL DEFAULT '0'。MySQL 的唯一索引里 NULL 互不相等
--     （NULL != NULL），若允许 thing_id 为 NULL，「不关联岗位的私聊」就能被无限
--     重复插入，唯一键等于失效。用 '0' 作为"无岗位"的哨兵值避开这个陷阱。
--
--  3. 未读数用两个冗余计数列（user_unread / hr_unread）而不是实时
--     COUNT(b_message)。会话列表要展示未读数，若每次都去聚合消息表，
--     N 条会话就是 N 次 count 查询；冗余计数后列表接口只需一次单表查询。
--     代价是写入方必须用一条 UPDATE 同时"写消息摘要 + 未读+1"，靠事务保证一致。
--
--  4. create_time / last_time 存毫秒时间戳字符串，与项目其余表
--     （b_thing.create_time、b_user.create_time）保持同一种风格。
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `b_conversation` (
  `id`           BIGINT       NOT NULL AUTO_INCREMENT,
  `user_id`      VARCHAR(32)           COMMENT '求职者用户ID',
  `hr_id`        VARCHAR(32)           COMMENT '招聘方(HR)用户ID',
  `thing_id`     VARCHAR(32)  NOT NULL DEFAULT '0' COMMENT '关联岗位ID，0 表示不关联具体岗位',
  `last_content` VARCHAR(255)          COMMENT '最后一条消息摘要，会话列表直接展示',
  `last_time`    VARCHAR(32)           COMMENT '最后消息时间(毫秒时间戳)',
  `user_unread`  INT          DEFAULT 0 COMMENT '求职者一侧未读数',
  `hr_unread`    INT          DEFAULT 0 COMMENT '招聘方一侧未读数',
  `create_time`  VARCHAR(32)           COMMENT '会话创建时间(毫秒时间戳)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_conv_pair` (`user_id`, `hr_id`, `thing_id`),
  KEY `idx_conv_user` (`user_id`),
  KEY `idx_conv_hr` (`hr_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聊天会话表';

-- -----------------------------------------------------------------------------
--  二、消息表 b_message
--
--  is_read 用 '0'/'1' 字符串而不是 tinyint：与项目里其它状态列
--  （b_user.status、b_thing.status）保持同一种风格，MyBatis-Plus 映射到
--  String 字段时不会踩类型转换的坑。
--
--  content 用 TEXT 而不是 VARCHAR(512)：聊天内容长度不可控，
--  用 VARCHAR 一旦超长就是 "Data too long" 直接 500，TEXT 从根上避免这类故障。
--
--  idx_msg_to_read (to_user_id, is_read) 是给「未读总数」和「标记已读」用的：
--  这两个操作都以"接收者 + 是否已读"为条件，联合索引可以让它们走索引而不是全表扫。
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `b_message` (
  `id`              BIGINT      NOT NULL AUTO_INCREMENT,
  `conversation_id` VARCHAR(32)          COMMENT '所属会话ID',
  `from_user_id`    VARCHAR(32)          COMMENT '发送者用户ID',
  `to_user_id`      VARCHAR(32)          COMMENT '接收者用户ID',
  `content`         TEXT                 COMMENT '消息正文',
  `message_type`    VARCHAR(32) NOT NULL DEFAULT 'text' COMMENT '消息类型：text / resume_attachment / interview_invite',
  `post_id`         VARCHAR(32)          COMMENT '关联投递记录ID（面试邀请消息使用）',
  `resume_id`       VARCHAR(32)          COMMENT '附件所属简历ID',
  `attachment_id`   VARCHAR(32)          COMMENT '简历附件ID',
  `attachment_name` VARCHAR(255)         COMMENT '分享时的原始文件名',
  `attachment_stored_name` VARCHAR(255)  COMMENT '分享附件的独立文件副本名',
  `is_read`         VARCHAR(4) DEFAULT '0' COMMENT '是否已读 0未读 1已读',
  `create_time`     VARCHAR(32)          COMMENT '发送时间(毫秒时间戳)',
  PRIMARY KEY (`id`),
  KEY `idx_msg_conv` (`conversation_id`),
  KEY `idx_msg_to_read` (`to_user_id`, `is_read`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聊天消息表';

-- -----------------------------------------------------------------------------
--  三、常用语表 b_quick_reply
--  每个用户维护自己的快捷话术，聊天页点「常用语」即可填入输入框。
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `b_quick_reply` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `user_id`     VARCHAR(32)  NOT NULL COMMENT '所属用户ID',
  `content`     VARCHAR(500) NOT NULL COMMENT '常用语内容',
  `sort_order`  INT          NOT NULL DEFAULT 0 COMMENT '排序值，越小越靠前',
  `create_time` VARCHAR(32)  NOT NULL DEFAULT '' COMMENT '创建时间(毫秒时间戳)',
  PRIMARY KEY (`id`),
  KEY `idx_quick_reply_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聊天常用语表';

-- -----------------------------------------------------------------------------
--  三、演示数据
--
--  演示账号（见 sql/java_job.sql）：
--    id=2 zhangsan   求职者       密码 123456
--    id=3 lisi       求职者       密码 123456
--    id=4 hr_nanwei  招聘方(HR)   密码 123456
--  演示岗位：
--    id=1 Java后端开发工程师 —— 发布者 user_id='4'（hr_nanwei），所属企业 company_id='1'（南威软件）
--
--  两条会话刻意造成"一侧有未读、一侧没有"的状态，方便答辩时演示：
--    - 会话 1：求职者 zhangsan 与 HR 南威招聘官关于「Java后端开发工程师」的沟通，
--             最后一条是 HR 发的，因此求职者侧未读 = 1（顶栏会出现红色角标）
--    - 会话 2：求职者 lisi 单方面打招呼，HR 侧未读 = 1
-- -----------------------------------------------------------------------------
INSERT IGNORE INTO `b_conversation`
  (`id`, `user_id`, `hr_id`, `thing_id`, `last_content`, `last_time`, `user_unread`, `hr_unread`, `create_time`) VALUES
(1, '2', '4', '1',
 '收到，你的简历我们已经看到了，会在一周内安排技术面试，请留意站内消息。',
 '1770003600000', 1, 0, '1770000000000'),
(2, '3', '4', '19',
 '您好，请问贵公司的 Go 后端开发工程师岗位目前还在招聘吗？',
 '1770007200000', 0, 1, '1770007000000');

INSERT IGNORE INTO `b_message`
  (`id`, `conversation_id`, `from_user_id`, `to_user_id`, `content`, `is_read`, `create_time`) VALUES
(1, '1', '2', '4', '您好，我是应届毕业生张三，看到贵公司的「Java后端开发工程师」岗位，非常希望能有机会参与面试。', '1', '1770000000000'),
(2, '1', '4', '2', '你好，感谢关注南威软件。方便先发一份简历给我吗？我这边先做个初步评估。', '1', '1770001200000'),
(3, '1', '2', '4', '好的，我已经通过系统投递了简历，麻烦您查收。', '1', '1770002400000'),
(4, '1', '4', '2', '收到，你的简历我们已经看到了，会在一周内安排技术面试，请留意站内消息。', '0', '1770003600000'),
(5, '2', '3', '4', '您好，请问贵公司的 Go 后端开发工程师岗位目前还在招聘吗？', '0', '1770007200000');
