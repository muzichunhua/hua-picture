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
