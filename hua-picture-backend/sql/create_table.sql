-- ============================================================
-- 华图图库 全量建表脚本(一次执行即可建出完整结构)
-- 适用:MySQL 8.0(需支持 ngram 全文解析器,MySQL 5.7+ 均自带)
-- 用法:先在本机执行本脚本验证,再导出/同步到远程生产库
-- 注意:脚本可重复执行(IF NOT EXISTS),但不会修改已存在的旧表结构
-- ============================================================

# 创建数据库
create database if not exists hua_picture
    default character set utf8mb4
    collate utf8mb4_unicode_ci;
# 切换到数据库
use hua_picture;

-- ============================================================
-- 用户表
-- ============================================================
create table if not exists `user`
(
    id            bigint auto_increment comment 'id' primary key,
    userAccount   varchar(256)                    not null comment '账号',
    phone         varchar(16)                     null comment '手机号',
    email         varchar(128)                    null comment '邮箱',
    userPassword  varchar(512)                    not null comment '密码',
    userName      varchar(256)                    null comment '用户昵称',
    userAvatar    varchar(1024)                   null comment '用户头像',
    userProfile   varchar(512)                    null comment '用户简介',
    userRole      varchar(256) default 'user'     not null comment '用户角色：user/admin',
    editTime      datetime     default CURRENT_TIMESTAMP not null comment '编辑时间',
    createTime    datetime     default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime    datetime     default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    isDelete      tinyint      default 0          not null comment '是否删除',
    UNIQUE KEY uk_userAccount (userAccount),
    UNIQUE KEY uk_phone (phone),
    UNIQUE KEY uk_email (email),
    INDEX idx_userName (userName),
    -- 用户搜索(名称/账号)走倒排索引,与 PictureServiceImpl 中搜索发布者的 MATCH 列顺序一致
    FULLTEXT INDEX ft_user_search (userName, userAccount) WITH PARSER ngram
) comment '用户' collate = utf8mb4_unicode_ci;

-- ============================================================
-- 图片表
-- ============================================================
create table if not exists picture
(
    id            bigint auto_increment comment 'id' primary key,
    url           varchar(512)   not null comment '图片 url',
    name          varchar(128)   not null comment '图片名称',
    introduction  varchar(512)   null comment '简介',
    category      varchar(64)    null comment '分类',
    tags          varchar(512)   null comment '标签（JSON 数组）',
    picSize       bigint         null comment '图片体积',
    picWidth      int            null comment '图片宽度',
    picHeight     int            null comment '图片高度',
    picScale      double         null comment '图片宽高比例',
    picFormat     varchar(32)    null comment '图片格式',
    userId        bigint         not null comment '创建用户 id',
    createTime    datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    editTime      datetime default CURRENT_TIMESTAMP not null comment '编辑时间',
    updateTime    datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    isDelete      tinyint default 0 not null comment '是否删除',
    -- 审核相关字段
    reviewStatus  int      default 0     not null comment '审核状态：0-待审核；1-通过；2-拒绝',
    reviewMessage varchar(512)           null comment '审核信息',
    reviewerId    bigint                 null comment '审核人ID',
    reviewTime    datetime               null comment '审核时间',
    -- 空间 id（为空表示公共空间）
    spaceId       bigint                 null comment '空间 id（为空表示公共空间）',
    INDEX idx_name (name),                      -- 提升基于图片名称的查询性能
    INDEX idx_introduction (introduction),      -- 用于模糊搜索图片简介
    INDEX idx_category (category),              -- 提升基于分类的查询性能
    INDEX idx_tags (tags),                      -- 提升基于标签的查询性能
    INDEX idx_userId (userId),                  -- 提升基于用户 ID 的查询性能
    INDEX idx_reviewStatus (reviewStatus),      -- 提升审核状态查询性能
    INDEX idx_spaceId (spaceId),                -- 提升空间维度查询性能
    -- 复合索引:公开图库列表/搜索主路径 WHERE reviewStatus=? AND spaceId IS NULL ORDER BY createTime DESC
    -- 消除 ORDER BY createTime 的 filesort
    INDEX idx_status_space_time (reviewStatus, spaceId, createTime),
    -- ngram 全文索引:综合搜索走倒排索引,避免 LIKE '%词%' 全表扫描
    -- 注意:列顺序必须与 PictureServiceImpl 中 MATCH(...) 的顺序一致
    FULLTEXT INDEX ft_picture_search (name, introduction, category) WITH PARSER ngram
) comment '图片' collate = utf8mb4_unicode_ci;

-- ============================================================
-- 图片互动表(点赞 / 收藏)
-- type: 1-点赞, 2-收藏; 同一用户对同一图片同一类型只保留一条
-- ============================================================
create table if not exists picture_interact
(
    id         bigint auto_increment comment 'id' primary key,
    pictureId  bigint                              not null comment '图片 id',
    userId     bigint                              not null comment '用户 id',
    type       tinyint                             not null comment '互动类型：1-点赞 2-收藏',
    createTime datetime default CURRENT_TIMESTAMP  not null comment '创建时间',
    UNIQUE KEY uk_picture_user_type (pictureId, userId, type),
    INDEX idx_pictureId_type (pictureId, type),
    INDEX idx_userId_type_time (userId, type, createTime)
) comment '图片互动（点赞/收藏）' collate = utf8mb4_unicode_ci;

-- ============================================================
-- 空间表
-- ============================================================
create table if not exists space
(
    id         bigint auto_increment comment 'id' primary key,
    spaceName  varchar(128)                       null comment '空间名称',
    spaceLevel int      default 0                 null comment '空间级别：0-普通版 1-专业版 2-旗舰版',
    maxSize    bigint   default 0                 null comment '空间图片的最大总大小',
    maxCount   bigint   default 0                 null comment '空间图片的最大数量',
    totalSize  bigint   default 0                 null comment '当前空间下图片的总大小',
    totalCount bigint   default 0                 null comment '当前空间下的图片数量',
    userId     bigint                             not null comment '创建用户 id',
    createTime datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    editTime   datetime default CURRENT_TIMESTAMP not null comment '编辑时间',
    updateTime datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    isDelete   tinyint  default 0                 not null comment '是否删除',
    spaceType  int      default 0                 not null comment '空间类型：0-私有 1-团队',
    -- 未删除标记:isDelete=0 时为 1,已删除为 NULL
    -- MySQL 唯一索引允许多个 NULL,因此软删除的空间不占用唯一约束,删除后可以重新创建同类型空间
    activeFlag tinyint  generated always as (if(isDelete = 0, 1, null)) virtual comment '未删除=1,已删除=NULL',
    -- 索引设计
    INDEX idx_userId (userId),        -- 提升基于用户的查询效率
    INDEX idx_spaceName (spaceName),  -- 提升基于空间名称的查询效率
    INDEX idx_spaceLevel (spaceLevel),-- 提升按空间级别查询的效率
    INDEX idx_spaceType (spaceType),  -- 提升按空间类型查询的效率
    -- 每用户每类空间唯一:并发创建时由数据库兜底(业务规则:一个私有空间 + 一个团队空间),仅约束未删除的空间
    UNIQUE KEY uk_userId_spaceType_active (userId, spaceType, activeFlag)
) comment '空间' collate = utf8mb4_unicode_ci;

-- ============================================================
-- 空间成员表
-- ============================================================
create table if not exists space_user
(
    id         bigint auto_increment comment 'id' primary key,
    spaceId    bigint                                 not null comment '空间 id',
    userId     bigint                                 not null comment '用户 id',
    spaceRole  varchar(128) default 'viewer'          null comment '空间角色：viewer/editor/admin',
    createTime datetime     default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime datetime     default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    -- 索引设计
    UNIQUE KEY uk_spaceId_userId (spaceId, userId), -- 唯一索引，用户在一个空间中只能有一个角色
    INDEX idx_spaceId (spaceId),                    -- 提升按空间查询的性能
    INDEX idx_userId (userId)                       -- 提升按用户查询的性能
) comment '空间用户关联' collate = utf8mb4_unicode_ci;

-- ============================================================
-- 图片分类表(管理员在后台自定义配置)
-- ============================================================
create table if not exists `category`
(
    id         bigint auto_increment comment 'id' primary key,
    name       varchar(64)                        not null comment '分类名称',
    sortOrder  int      default 0                 not null comment '排序值（越小越靠前）',
    createTime datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    UNIQUE KEY uk_name (name)
) comment '图片分类' collate = utf8mb4_unicode_ci;

-- ============================================================
-- 图片标签表(管理员在后台自定义配置)
-- ============================================================
create table if not exists `tag`
(
    id         bigint auto_increment comment 'id' primary key,
    name       varchar(64)                        not null comment '标签名称',
    sortOrder  int      default 0                 not null comment '排序值（越小越靠前）',
    createTime datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    UNIQUE KEY uk_name (name)
) comment '图片标签' collate = utf8mb4_unicode_ci;

-- ------------------------------------------------------------
-- 默认分类 / 标签种子数据(可重复执行,已有同名记录自动跳过)
-- 之后可在「管理后台 -> 分类标签」中自由增删改
-- ------------------------------------------------------------
INSERT IGNORE INTO `category` (name, sortOrder) VALUES
    ('模板', 10), ('电商', 20), ('表情包', 30), ('素材', 40), ('海报', 50);

INSERT IGNORE INTO `tag` (name, sortOrder) VALUES
    ('热门', 10), ('搞笑', 20), ('生活', 30), ('高清', 40), ('艺术', 50),
    ('校园', 60), ('背景', 70), ('简历', 80), ('创意', 90);
