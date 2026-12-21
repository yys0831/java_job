-- =============================================================================
--  03_security_and_data_fix.sql
--  安全加固与数据修正脚本
--
--  执行顺序：sql/java_job.sql  ->  sql/02_recommend_upgrade.sql  ->  本脚本
--  本脚本可重复执行（幂等）：ALTER 语句本身幂等，建索引用存储过程做了存在性判断。
--
--  在 DataGrip 里的执行方式：
--    File -> Open -> 选中本文件 -> 右上角选中 java_job 数据源 -> 全选后 Ctrl+Enter
--  或用命令行：
--    mysql -uroot -p123456 --default-character-set=utf8mb4 < 03_security_and_data_fix.sql
-- =============================================================================

USE java_job;

-- -----------------------------------------------------------------------------
-- 一、密码列扩容：varchar(64) -> varchar(128)
--
--  BCrypt 密文固定 60 个字符（$2a$10$ + 22 位盐 + 31 位摘要），
--  原来的 varchar(64) 只留了 4 个字符余量。将来若把 cost 因子调高、
--  或换成 Argon2（密文接近 100 字符），立刻就会 Data too long。
-- -----------------------------------------------------------------------------
ALTER TABLE b_user
    MODIFY COLUMN password VARCHAR(128) NULL COMMENT '密码密文（BCrypt，$2a$ 开头）';

-- -----------------------------------------------------------------------------
-- 二、token 列扩容：varchar(64) -> varchar(512)   ★ 换成 JWT 必须做这一步
--
--  JWT 是「头部.载荷.签名」三段 Base64Url：
--    eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxIiwidW5hbWUiOiJhZG1pbiIs...（约 200 字符）
--  原 varchar(64) 完全装不下，登录时写库会报 Data too long for column 'token'。
-- -----------------------------------------------------------------------------
ALTER TABLE b_user
    MODIFY COLUMN token VARCHAR(512) NULL COMMENT '当前有效的 JWT（单点登录时用于比对）';

-- -----------------------------------------------------------------------------
-- 三、计数列 varchar -> int
--
--  这几列原来都是 varchar，导致 ORDER BY pv DESC 走的是【字符串排序】：
--  字符串比较下 "9" > "10"、"100" < "99"，"最热岗位"和推荐算法里的
--  热度因子全部算错。同时 int 列还能建索引，排序直接走索引不用 filesort。
-- -----------------------------------------------------------------------------

-- 3.1 先把 varchar 时代的脏值（NULL / 空串 / 非数字）清洗成 '0'。
--     必须在改类型【之前】做：MySQL 严格模式下，把非法字符串转成 int 会直接报错中断。
UPDATE b_thing   SET pv            = '0' WHERE pv            IS NULL OR pv            = '' OR pv            NOT REGEXP '^[0-9]+$';
UPDATE b_thing   SET wish_count    = '0' WHERE wish_count    IS NULL OR wish_count    = '' OR wish_count    NOT REGEXP '^[0-9]+$';
UPDATE b_thing   SET collect_count = '0' WHERE collect_count IS NULL OR collect_count = '' OR collect_count NOT REGEXP '^[0-9]+$';
UPDATE b_comment SET like_count    = '0' WHERE like_count    IS NULL OR like_count    = '' OR like_count    NOT REGEXP '^[0-9]+$';

-- 3.2 再改类型
ALTER TABLE b_thing
    MODIFY COLUMN pv INT NOT NULL DEFAULT 0 COMMENT '浏览量',
    MODIFY COLUMN wish_count INT NOT NULL DEFAULT 0 COMMENT '心愿单数',
    MODIFY COLUMN collect_count INT NOT NULL DEFAULT 0 COMMENT '收藏数';

ALTER TABLE b_comment
    MODIFY COLUMN like_count INT NOT NULL DEFAULT 0 COMMENT '点赞数';

-- -----------------------------------------------------------------------------
-- 四、补齐索引
--
--  推荐算法里的 Item-CF 要按 thing_id 做共现统计，订单/收藏/心愿三张表
--  原来只有 user_id 索引，按 thing_id 聚合只能全表扫。
--  b_thing 缺 pv / create_time 索引，"最热""最新"两个排序都是 filesort。
-- -----------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS add_index_if_absent;

DELIMITER $$
CREATE PROCEDURE add_index_if_absent(IN p_table VARCHAR(64),
                                     IN p_index VARCHAR(64),
                                     IN p_cols  VARCHAR(255))
BEGIN
    IF NOT EXISTS (SELECT 1
                     FROM information_schema.statistics
                    WHERE table_schema = DATABASE()
                      AND table_name   = p_table
                      AND index_name   = p_index) THEN
        SET @ddl = CONCAT('CREATE INDEX ', p_index, ' ON ', p_table, ' (', p_cols, ')');
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

CALL add_index_if_absent('b_thing',          'idx_thing_pv',          'pv');
CALL add_index_if_absent('b_thing',          'idx_thing_create_time', 'create_time');
CALL add_index_if_absent('b_thing_collect',  'idx_collect_thing',     'thing_id');
CALL add_index_if_absent('b_thing_wish',     'idx_wish_thing',        'thing_id');
CALL add_index_if_absent('b_post',           'idx_post_thing',        'thing_id');
CALL add_index_if_absent('b_user',           'idx_user_token',        'token');

DROP PROCEDURE IF EXISTS add_index_if_absent;

-- -----------------------------------------------------------------------------
-- 五、清空历史 token
--
--  旧 token 是 MD5(用户名+盐) 这种不透明串，既没有过期时间也无法验证签名。
--  改成 JWT 后这些值一律作废，清空可强制所有人重新登录，拿到带有效期的 JWT。
--  服务端对「不是 JWT 形态」的历史 token 仍保留了查库兜底（见 UserServiceImpl.resolveByToken），
--  所以即使不清空也不会立刻踢人 —— 但清掉更干净。
-- -----------------------------------------------------------------------------
UPDATE b_user SET token = NULL;

-- -----------------------------------------------------------------------------
-- 六、演示账号的密码密文
--
--  演示库**所有账号的口令统一为 123456**，并且刻意**一律保留旧版 MD5 密文**
--  （MD5(明文 + abcd1234) = 651cba8ec21a5031306da0e28b74a164，种子见 java_job.sql）。
--
--  为什么不在这里预先升级成 BCrypt？
--  因为留着 MD5 正好能演示「存量密码平滑迁移」：用**任意账号** + 123456 登录一次，
--  控制台会打印
--    「账号 xxx 的密码哈希已由 MD5 自动升级为 BCrypt」
--  再查库就会发现该账号的 password 已变成 $2a$10$ 开头的 BCrypt 密文，而登录全程无感。
--  全部账号都可演示，比只保留一部分账号更有说服力 —— 这正是论文里
--  "存量数据兼容升级"的实证。
--
--  账号清单（明文均为 123456）：
--    admin123                                   管理员
--    hr_nanwei / hr_tencent / hr_alibaba        招聘方（南威 / 腾讯 / 阿里 · IT 行业）
--    hr_yunqi / hr_nuanyang / hr_kangning / hr_huakang / hr_hengxin
--    hr_qiyuan / hr_liheng / hr_haituo / hr_jinhe / hr_xingyao
--                                               招聘方（云栖酒店 / 暖阳家政 / 康宁医院 /
--                                               华康医械 / 恒信会计 / 启元财税 /
--                                               力恒机械 / 海拓重工 / 锦禾贸易 / 星耀营销
--                                               · 见 07_more_industries.sql）
--    zhangsan / lisi / wangwu / zhaoliu / sunqi 求职者
--
--  下面这条 UPDATE 是幂等的「口令复位」：忘了密码或演示把哈希升级掉之后，
--  重跑它就能把上述种子账号的口令重新拉回 123456。不会影响用户自助注册的账号。
-- -----------------------------------------------------------------------------
UPDATE b_user SET password = '651cba8ec21a5031306da0e28b74a164'
 WHERE username IN ('admin123', 'hr_nanwei', 'hr_tencent', 'hr_alibaba',
                    'hr_yunqi', 'hr_nuanyang', 'hr_kangning', 'hr_huakang',
                    'hr_hengxin', 'hr_qiyuan', 'hr_liheng', 'hr_haituo',
                    'hr_jinhe', 'hr_xingyao',
                    'zhangsan', 'lisi', 'wangwu', 'zhaoliu', 'sunqi');

-- 若要把它们一次性转成 BCrypt（答辩前可选），BCrypt 密文不能手写（盐随机），
-- 必须用与线上校验同一份实现的工具生成：
--   cd server
--   java -cp "target\classes;<依赖>" com.gk.study.tools.PasswordTool 123456
-- 再把输出的 $2a$10$... 填进下面的语句执行：
--   UPDATE b_user SET password = '<上一步输出的密文>'
--    WHERE username IN ('admin123', 'hr_nanwei', 'hr_tencent', 'hr_alibaba',
--                       'hr_yunqi', 'hr_nuanyang', 'hr_kangning', 'hr_huakang',
--                       'hr_hengxin', 'hr_qiyuan', 'hr_liheng', 'hr_haituo',
--                       'hr_jinhe', 'hr_xingyao',
--                       'zhangsan', 'lisi', 'wangwu', 'zhaoliu', 'sunqi');

-- -----------------------------------------------------------------------------
-- 七、执行结果自检
-- -----------------------------------------------------------------------------
SELECT '=== 列类型检查 ===' AS step;
SELECT table_name, column_name, column_type
  FROM information_schema.columns
 WHERE table_schema = 'java_job'
   AND ((table_name = 'b_user'  AND column_name IN ('password', 'token'))
     OR (table_name = 'b_thing' AND column_name IN ('pv', 'wish_count', 'collect_count'))
     OR (table_name = 'b_comment' AND column_name = 'like_count'))
 ORDER BY table_name, column_name;

SELECT '=== 账号密文类型（$2a$ 表示 BCrypt，其余为待升级的旧 MD5） ===' AS step;
SELECT id, username, role,
       CASE WHEN password LIKE '$2a$%' THEN 'BCrypt' ELSE '旧 MD5（登录后自动升级）' END AS hash_type
  FROM b_user
 ORDER BY id;

SELECT '=== 索引检查 ===' AS step;
SELECT table_name, index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
  FROM information_schema.statistics
 WHERE table_schema = 'java_job'
   AND index_name IN ('idx_thing_pv', 'idx_thing_create_time', 'idx_collect_thing',
                      'idx_wish_thing', 'idx_post_thing', 'idx_user_token')
 GROUP BY table_name, index_name
 ORDER BY table_name;
