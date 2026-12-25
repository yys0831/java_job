-- =============================================================================
--  10_quick_reply.sql
--  聊天常用语表
--
--  每个登录用户维护自己的快捷话术，聊天页点「常用语」即可一键填入输入框。
--  可重复执行（幂等）。
-- =============================================================================

USE java_job;

CREATE TABLE IF NOT EXISTS `b_quick_reply` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id`     VARCHAR(32)  NOT NULL COMMENT '所属用户ID',
  `content`     VARCHAR(500) NOT NULL COMMENT '常用语内容',
  `sort_order`  INT          NOT NULL DEFAULT 0 COMMENT '排序值，越小越靠前',
  `create_time` VARCHAR(32)  NOT NULL DEFAULT '' COMMENT '创建时间(毫秒时间戳)',
  PRIMARY KEY (`id`),
  KEY `idx_quick_reply_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聊天常用语表';
