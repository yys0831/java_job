-- =============================================================================
--  11_job_audit.sql
--  岗位审核状态字段
--
--  HR 新发布或修改的岗位进入「待审核」，管理员审核通过后才在前台公开展示。
--  历史岗位统一回填为「已通过」，保证原有数据不受影响。
-- =============================================================================

USE java_job;

ALTER TABLE `b_thing`
  ADD COLUMN `audit_status` VARCHAR(16) NOT NULL DEFAULT 'APPROVED'
  COMMENT '审核状态：PENDING待审核/APPROVED已通过/REJECTED已驳回' AFTER `status`;

UPDATE `b_thing` SET `audit_status` = 'APPROVED' WHERE `audit_status` IS NULL OR `audit_status` = '';
