-- Existing-database upgrade for multi-file resume attachments. Safe to run more than once.
CREATE TABLE IF NOT EXISTS `b_resume_attachment` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT,
  `resume_id`     BIGINT       NOT NULL COMMENT '简历ID',
  `stored_name`   VARCHAR(255) NOT NULL COMMENT '服务器随机文件名',
  `original_name` VARCHAR(255) NOT NULL COMMENT '用户上传时的文件名',
  `sort_no`       INT          NOT NULL DEFAULT 0 COMMENT '附件顺序',
  PRIMARY KEY (`id`),
  KEY `idx_resume_attachment_resume` (`resume_id`, `sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='简历附件表';

-- Older releases only stored a generated file name in b_resume.raw. Preserve that file.
INSERT INTO `b_resume_attachment` (`resume_id`, `stored_name`, `original_name`, `sort_no`)
SELECT r.`id`, r.`raw`, r.`raw`, 0
FROM `b_resume` r
WHERE r.`raw` IS NOT NULL AND r.`raw` <> ''
  AND NOT EXISTS (
    SELECT 1 FROM `b_resume_attachment` a
    WHERE a.`resume_id` = r.`id` AND a.`stored_name` = r.`raw`
  );
