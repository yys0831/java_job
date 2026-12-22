-- Add structured chat messages for explicitly shared resume attachments.
-- Run once on an existing database after deploying the code.
ALTER TABLE `b_message`
  ADD COLUMN `message_type` VARCHAR(32) NOT NULL DEFAULT 'text' COMMENT '消息类型：text / resume_attachment' AFTER `content`,
  ADD COLUMN `resume_id` VARCHAR(32) NULL COMMENT '附件所属简历ID' AFTER `message_type`,
  ADD COLUMN `attachment_id` VARCHAR(32) NULL COMMENT '简历附件ID' AFTER `resume_id`,
  ADD COLUMN `attachment_name` VARCHAR(255) NULL COMMENT '分享时的原始文件名' AFTER `attachment_id`,
  ADD COLUMN `attachment_stored_name` VARCHAR(255) NULL COMMENT '分享附件的独立文件副本名' AFTER `attachment_name`;
