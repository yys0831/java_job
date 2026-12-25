-- =============================================================================
--  09_interview.sql
--  面试流程升级：投递状态闭环 + 面试邀请信息 + 面试邀请消息
--
--  执行顺序：
--    sql/java_job.sql -> 02 -> 03 -> 04 -> 05 -> 06 -> 07 -> 08 -> 本脚本
--
--  本脚本可重复执行（幂等）：加列前先查 information_schema，已存在则跳过。
--
--  流程说明：
--    PENDING(待处理) -> INVITED(待确认) -> INTERVIEWING(面试中) -> HIRED(录用) / REJECTED(未通过)
--    求职者拒绝面试邀请 -> INVITE_REJECTED(已拒绝面试)，HR 可重新发送邀请
-- =============================================================================

USE java_job;

DROP PROCEDURE IF EXISTS add_column_if_absent;

DELIMITER $$
CREATE PROCEDURE add_column_if_absent(IN p_table VARCHAR(64),
                                      IN p_column VARCHAR(64),
                                      IN p_definition TEXT)
BEGIN
    IF NOT EXISTS (SELECT 1
                     FROM information_schema.columns
                    WHERE table_schema = DATABASE()
                      AND table_name   = p_table
                      AND column_name  = p_column) THEN
        SET @ddl = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_column, '` ', p_definition);
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

-- -----------------------------------------------------------------------------
-- 一、b_post：投递状态与面试安排
-- -----------------------------------------------------------------------------
CALL add_column_if_absent('b_post', 'status',
    "VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '投递状态：PENDING待处理/VIEWED已查看/INVITED待确认/INTERVIEWING面试中/HIRED录用/REJECTED未通过/INVITE_REJECTED已拒绝面试'");
CALL add_column_if_absent('b_post', 'interview_time',
    "VARCHAR(32) COMMENT '面试时间'");
CALL add_column_if_absent('b_post', 'interview_mode',
    "VARCHAR(16) COMMENT '面试方式：ONLINE线上/OFFLINE线下'");
CALL add_column_if_absent('b_post', 'interview_place',
    "VARCHAR(255) COMMENT '面试地点或线上会议链接'");
CALL add_column_if_absent('b_post', 'interview_remark',
    "VARCHAR(500) COMMENT '面试补充说明'");

-- -----------------------------------------------------------------------------
-- 二、b_message：面试邀请消息关联的投递记录ID
-- -----------------------------------------------------------------------------
CALL add_column_if_absent('b_message', 'post_id',
    "VARCHAR(32) COMMENT '关联投递记录ID（面试邀请消息使用）'");

DROP PROCEDURE IF EXISTS add_column_if_absent;

-- -----------------------------------------------------------------------------
-- 三、结果核对
-- -----------------------------------------------------------------------------
SELECT '=== b_post 面试相关列 ===' AS step;
SELECT column_name, column_type, column_default, column_comment
  FROM information_schema.columns
 WHERE table_schema = DATABASE()
   AND table_name = 'b_post'
   AND column_name IN ('status', 'interview_time', 'interview_mode', 'interview_place', 'interview_remark')
 ORDER BY ordinal_position;

SELECT '=== b_message.post_id 列 ===' AS step;
SELECT column_name, column_type, column_comment
  FROM information_schema.columns
 WHERE table_schema = DATABASE()
   AND table_name = 'b_message'
   AND column_name = 'post_id';
