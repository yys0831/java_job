-- ============================================================
--  08_job_cover.sql —— 岗位配图：公司 Logo 与存量岗位封面回填
-- ============================================================
--  背景：岗位封面的后端链路本来就有（b_thing.cover + /thing/create 的
--        imageFile 上传 + /staticfiles/** 静态映射），但早期只有 18 条
--        种子岗位带图，后补的 192 条封面为空，列表观感很空。
--
--  策略（与前端「岗位图片」控件一致）：
--        · 自定义优先 —— 岗位自己传了图就用自己那张；
--        · Logo 兜底   —— 没传图的岗位，显示所属公司的 Logo；
--        · 不显示      —— 岗位 cover 存哨兵值 'none'（前端据此只渲染默认占位）。
--
--  封面文件名约定：统一存"文件名"，前端拼 {BASE_URL}/api/staticfiles/image/<cover>。
--        因此岗位要用的图必须同时存在于 server/upload/image/ 下；
--        公司 Logo 归 server/upload/company/。
--        本次由 gen_logos.py 生成的 company-logo-N.png 已同时放入这两个目录。
--
--  前置：server/upload/company/ 与 server/upload/image/ 下存在
--        company-logo-1.png ~ company-logo-13.png
--  幂等：重复执行结果一致（第二次执行时 where 条件已不匹配）。
-- ============================================================

USE `java_job`;

-- 1) 13 家公司的 Logo（按公司 id 对应的统一风格品牌图）
UPDATE `b_company`
SET `cover` = CONCAT('company-logo-', `id`, '.png')
WHERE `id` BETWEEN 1 AND 13;

-- 2) 存量岗位回填：没有自定义封面的岗位，套用所属公司的 Logo。
--    最早的 18 条种子岗位自带封面，条件不匹配 ⇒ 保持原图，体现"自定义优先"。
--    b_thing.company_id 是 varchar、b_company.id 是 int，需显式转换后关联。
UPDATE `b_thing` t
JOIN `b_company` c ON c.id = CAST(t.`company_id` AS UNSIGNED)
SET t.`cover` = c.`cover`
WHERE (t.`cover` IS NULL OR t.`cover` = '')
  AND c.`cover` IS NOT NULL AND c.`cover` <> '';

-- ---------------- 自检 ----------------
-- 3) 各公司 Logo 就位情况（应 13 行、cover 均非空）
SELECT id, title, cover FROM `b_company` ORDER BY id;

-- 4) 无封面岗位数（应 0 行；若不为 0，说明有岗位的 company_id 关联不上公司）
SELECT t.id, t.title, t.company_id
FROM `b_thing` t
WHERE t.`cover` IS NULL OR t.`cover` = '';

-- 5) 封面分布总览：自定义图 vs 公司 Logo 兜底
SELECT
  SUM(CASE WHEN t.cover LIKE 'company-logo-%' THEN 1 ELSE 0 END) AS logo_fallback,
  SUM(CASE WHEN t.cover IS NOT NULL AND t.cover <> '' AND t.cover NOT LIKE 'company-logo-%' THEN 1 ELSE 0 END) AS custom_cover,
  SUM(CASE WHEN t.cover IS NULL OR t.cover = '' THEN 1 ELSE 0 END) AS no_cover,
  COUNT(*) AS total
FROM `b_thing` t;
