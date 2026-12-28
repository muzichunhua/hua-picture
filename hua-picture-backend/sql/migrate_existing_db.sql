-- ============================================================
-- 华图图库 生产库增量迁移脚本(保留现有数据)
-- 适用:MySQL 8.0,库 hua_picture 已有数据
-- 说明:脚本只做"补列 / 补索引 / 补表",不删表不删数据,可重复执行(已存在的对象自动跳过)
-- 用法:先在本机 MySQL 执行本脚本,再在远程生产库执行同一份
-- ============================================================

use hua_picture;

-- ------------------------------------------------------------
-- 1. user 表:补 phone / email 字段 + 唯一索引 + 全文索引
-- ------------------------------------------------------------
SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `user` ADD COLUMN `phone` varchar(16) NULL COMMENT ''手机号'' AFTER `userAccount`',
    'SELECT ''user.phone 已存在,跳过''')
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = 'hua_picture' AND TABLE_NAME = 'user' AND COLUMN_NAME = 'phone');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `user` ADD COLUMN `email` varchar(128) NULL COMMENT ''邮箱'' AFTER `phone`',
    'SELECT ''user.email 已存在,跳过''')
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = 'hua_picture' AND TABLE_NAME = 'user' AND COLUMN_NAME = 'email');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `user` ADD UNIQUE KEY `uk_phone` (`phone`)',
    'SELECT ''uk_phone 已存在,跳过''')
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = 'hua_picture' AND TABLE_NAME = 'user' AND INDEX_NAME = 'uk_phone');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `user` ADD UNIQUE KEY `uk_email` (`email`)',
    'SELECT ''uk_email 已存在,跳过''')
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = 'hua_picture' AND TABLE_NAME = 'user' AND INDEX_NAME = 'uk_email');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `user` ADD FULLTEXT INDEX `ft_user_search` (`userName`, `userAccount`) WITH PARSER ngram',
    'SELECT ''ft_user_search 已存在,跳过''')
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = 'hua_picture' AND TABLE_NAME = 'user' AND INDEX_NAME = 'ft_user_search');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ------------------------------------------------------------
-- 2. picture 表:补审核字段 / 空间字段 + 搜索索引
-- ------------------------------------------------------------
SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `picture` ADD COLUMN `reviewStatus` int NOT NULL DEFAULT 0 COMMENT ''审核状态：0-待审核；1-通过；2-拒绝''',
    'SELECT ''picture.reviewStatus 已存在,跳过''')
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = 'hua_picture' AND TABLE_NAME = 'picture' AND COLUMN_NAME = 'reviewStatus');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `picture` ADD COLUMN `reviewMessage` varchar(512) NULL COMMENT ''审核信息''',
    'SELECT ''picture.reviewMessage 已存在,跳过''')
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = 'hua_picture' AND TABLE_NAME = 'picture' AND COLUMN_NAME = 'reviewMessage');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `picture` ADD COLUMN `reviewerId` bigint NULL COMMENT ''审核人ID''',
    'SELECT ''picture.reviewerId 已存在,跳过''')
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = 'hua_picture' AND TABLE_NAME = 'picture' AND COLUMN_NAME = 'reviewerId');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `picture` ADD COLUMN `reviewTime` datetime NULL COMMENT ''审核时间''',
    'SELECT ''picture.reviewTime 已存在,跳过''')
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = 'hua_picture' AND TABLE_NAME = 'picture' AND COLUMN_NAME = 'reviewTime');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `picture` ADD COLUMN `spaceId` bigint NULL COMMENT ''空间 id（为空表示公共空间）''',
    'SELECT ''picture.spaceId 已存在,跳过''')
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = 'hua_picture' AND TABLE_NAME = 'picture' AND COLUMN_NAME = 'spaceId');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `picture` ADD INDEX `idx_reviewStatus` (`reviewStatus`)',
    'SELECT ''idx_reviewStatus 已存在,跳过''')
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = 'hua_picture' AND TABLE_NAME = 'picture' AND INDEX_NAME = 'idx_reviewStatus');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `picture` ADD INDEX `idx_spaceId` (`spaceId`)',
    'SELECT ''idx_spaceId 已存在,跳过''')
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = 'hua_picture' AND TABLE_NAME = 'picture' AND INDEX_NAME = 'idx_spaceId');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `picture` ADD INDEX `idx_status_space_time` (`reviewStatus`, `spaceId`, `createTime`)',
    'SELECT ''idx_status_space_time 已存在,跳过''')
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = 'hua_picture' AND TABLE_NAME = 'picture' AND INDEX_NAME = 'idx_status_space_time');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `picture` ADD FULLTEXT INDEX `ft_picture_search` (`name`, `introduction`, `category`) WITH PARSER ngram',
    'SELECT ''ft_picture_search 已存在,跳过''')
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = 'hua_picture' AND TABLE_NAME = 'picture' AND INDEX_NAME = 'ft_picture_search');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ------------------------------------------------------------
-- 3. space 表:补 spaceType 字段 + 索引
-- ------------------------------------------------------------
SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `space` ADD COLUMN `spaceType` int NOT NULL DEFAULT 0 COMMENT ''空间类型：0-私有 1-团队''',
    'SELECT ''space.spaceType 已存在,跳过''')
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = 'hua_picture' AND TABLE_NAME = 'space' AND COLUMN_NAME = 'spaceType');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `space` ADD INDEX `idx_spaceType` (`spaceType`)',
    'SELECT ''idx_spaceType 已存在,跳过''')
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = 'hua_picture' AND TABLE_NAME = 'space' AND INDEX_NAME = 'idx_spaceType');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `space` ADD COLUMN `activeFlag` tinyint GENERATED ALWAYS AS (IF(`isDelete` = 0, 1, NULL)) VIRTUAL COMMENT ''未删除=1,已删除=NULL'' AFTER `spaceType`',
    'SELECT ''space.activeFlag 已存在,跳过''')
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = 'hua_picture' AND TABLE_NAME = 'space' AND COLUMN_NAME = 'activeFlag');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 历史重复空间去重:同一用户同一类型存在多条未删除空间时,
-- 保留图片最多的一条(并列取最新),其余标记为已删除(仅逻辑删除,不物理删数据)
DROP TEMPORARY TABLE IF EXISTS tmp_space_keep;
CREATE TEMPORARY TABLE tmp_space_keep
(
    id bigint primary key
);
INSERT INTO tmp_space_keep (id)
SELECT t.id
FROM (
    SELECT x.id,
           ROW_NUMBER() OVER (PARTITION BY x.userId, x.spaceType ORDER BY x.picCount DESC, x.id DESC) AS rn
    FROM (
        SELECT sp.id, sp.userId, sp.spaceType,
               (SELECT COUNT(*) FROM picture p WHERE p.spaceId = sp.id AND p.isDelete = 0) AS picCount
        FROM `space` sp
        WHERE sp.isDelete = 0
    ) x
) t
WHERE t.rn = 1;

UPDATE `space` s
    LEFT JOIN tmp_space_keep k ON k.id = s.id
SET s.isDelete = 1
WHERE s.isDelete = 0
  AND k.id IS NULL;
DROP TEMPORARY TABLE IF EXISTS tmp_space_keep;

-- 旧的唯一索引只约束 (userId, spaceType),会把软删除的空间也算进去,
-- 导致删除空间后无法重建;若已存在则先删掉,统一换成只约束未删除空间的新索引
SET @sql = (SELECT IF(COUNT(*) > 0,
    'ALTER TABLE `space` DROP INDEX `uk_userId_spaceType`',
    'SELECT ''uk_userId_spaceType 不存在,跳过''')
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = 'hua_picture' AND TABLE_NAME = 'space' AND INDEX_NAME = 'uk_userId_spaceType');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `space` ADD UNIQUE KEY `uk_userId_spaceType_active` (`userId`, `spaceType`, `activeFlag`)',
    'SELECT ''uk_userId_spaceType_active 已存在,跳过''')
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = 'hua_picture' AND TABLE_NAME = 'space' AND INDEX_NAME = 'uk_userId_spaceType_active');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ------------------------------------------------------------
-- 4. space_user 表(若不存在则创建,已存在跳过)
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `space_user`
(
    id         bigint auto_increment comment 'id' primary key,
    spaceId    bigint                                 not null comment '空间 id',
    userId     bigint                                 not null comment '用户 id',
    spaceRole  varchar(128) default 'viewer'          null comment '空间角色：viewer/editor/admin',
    createTime datetime     default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime datetime     default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    UNIQUE KEY uk_spaceId_userId (spaceId, userId),
    INDEX idx_spaceId (spaceId),
    INDEX idx_userId (userId)
) comment '空间用户关联' collate = utf8mb4_unicode_ci;

-- ------------------------------------------------------------
-- 5. 分类 / 标签字典表(若不存在则创建,已存在跳过)
--    管理员可在后台自由增删改,图片仍以名称字符串存储,
--    改名/删除时由后端同步更新 picture 表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `category`
(
    id         bigint auto_increment comment 'id' primary key,
    name       varchar(64)                        not null comment '分类名称',
    sortOrder  int      default 0                 not null comment '排序值（越小越靠前）',
    createTime datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    UNIQUE KEY uk_name (name)
) comment '图片分类' collate = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `tag`
(
    id         bigint auto_increment comment 'id' primary key,
    name       varchar(64)                        not null comment '标签名称',
    sortOrder  int      default 0                 not null comment '排序值（越小越靠前）',
    createTime datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    UNIQUE KEY uk_name (name)
) comment '图片标签' collate = utf8mb4_unicode_ci;

-- 种子数据:原先硬编码在 PictureController 里的默认分类 / 标签(同名跳过)
INSERT IGNORE INTO `category` (name, sortOrder) VALUES
    ('模板', 10), ('电商', 20), ('表情包', 30), ('素材', 40), ('海报', 50);

INSERT IGNORE INTO `tag` (name, sortOrder) VALUES
    ('热门', 10), ('搞笑', 20), ('生活', 30), ('高清', 40), ('艺术', 50),
    ('校园', 60), ('背景', 70), ('简历', 80), ('创意', 90);

-- ------------------------------------------------------------
-- 6. 图片互动表(点赞 / 收藏,若不存在则创建)
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `picture_interact`
(
    id         bigint auto_increment comment 'id' primary key,
    pictureId  bigint                             not null comment '图片 id',
    userId     bigint                             not null comment '用户 id',
    type       tinyint                            not null comment '互动类型：1-点赞 2-收藏',
    createTime datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    UNIQUE KEY uk_picture_user_type (pictureId, userId, type),
    INDEX idx_pictureId_type (pictureId, type),
    INDEX idx_userId_type_time (userId, type, createTime)
) comment '图片互动（点赞/收藏）' collate = utf8mb4_unicode_ci;

-- 兜底:把现有图片上已经使用、但不在种子列表里的分类 / 标签补进字典表,
-- 避免历史数据在编辑时因为不在选项列表里而无法保存
INSERT IGNORE INTO `category` (name, sortOrder)
SELECT DISTINCT TRIM(category), 100
FROM picture
WHERE category IS NOT NULL
  AND TRIM(category) <> '';

INSERT IGNORE INTO `tag` (name, sortOrder)
SELECT DISTINCT jt.tag, 100
FROM picture p
         JOIN JSON_TABLE(p.tags, '$[*]' COLUMNS (tag VARCHAR(64) PATH '$')) jt
WHERE p.tags IS NOT NULL
  AND JSON_VALID(p.tags);
