-- ============================================================
-- AI 打标功能增量脚本
-- 适用: 已执行过 create_table.sql 的库
-- ============================================================
use hua_picture;

-- 1. picture 表补充 AI 字段
--    设计原则: AI 结果与用户输入分栏存储。
--    ai* 字段是「建议稿」, tags/category/introduction 是「用户已确认的定稿」,
--    采纳时才把 ai* 合并进正式字段, 这样既能回滚也能评估 AI 准确率。
ALTER TABLE picture
    ADD COLUMN aiCaption     VARCHAR(1024) NULL COMMENT 'AI 生成的图片描述',
    ADD COLUMN aiTags        VARCHAR(512)  NULL COMMENT 'AI 建议标签(JSON 数组)',
    ADD COLUMN aiCategory    VARCHAR(64)   NULL COMMENT 'AI 建议分类',
    ADD COLUMN aiName        VARCHAR(128)  NULL COMMENT 'AI 建议名称',
    ADD COLUMN aiStatus      TINYINT DEFAULT 0 NOT NULL COMMENT 'AI 处理状态：0-待处理 1-成功 2-失败 3-已采纳 4-已驳回';

-- aiStatus 索引: 定时任务/补跑时需要快速找出「待处理」「失败」的图
CREATE INDEX idx_aiStatus ON picture (aiStatus);

-- 2. AI 任务表
--    所有 AI 能力(TAG/REVIEW/EMBEDDING)共用一张任务表,
--    便于统一重试、限流、观测; 后期量大了这张表就是迁 MQ 的现成消息记录。
CREATE TABLE IF NOT EXISTS picture_ai_task
(
    id         bigint auto_increment comment 'id' primary key,
    pictureId  bigint                             not null comment '图片 id',
    taskType   varchar(32)                        not null comment '任务类型：TAG/REVIEW/EMBEDDING',
    status     tinyint  default 0                 not null comment '状态：0-待执行 1-执行中 2-成功 3-失败',
    retryCount tinyint  default 0                 not null comment '已重试次数',
    errorMsg   varchar(512)                       null comment '失败原因',
    model      varchar(64)                        null comment '实际使用的模型',
    costMs     int                                null comment '本次调用耗时(毫秒)',
    createTime datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    -- 同一张图同一类任务只保留一条,重复上传/重复触发时做幂等更新
    UNIQUE KEY uk_picture_type (pictureId, taskType),
    INDEX idx_status (status),
    INDEX idx_createTime (createTime)
) comment 'AI 任务表' collate = utf8mb4_unicode_ci;
