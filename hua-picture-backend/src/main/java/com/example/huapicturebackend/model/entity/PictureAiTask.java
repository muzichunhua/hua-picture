package com.example.huapicturebackend.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * AI 任务
 * <p>
 * 所有 AI 能力(打标/审核/向量化)共用一张任务表,
 * 统一重试与观测;后期量大了可直接迁到消息队列。
 */
@TableName(value = "picture_ai_task")
@Data
public class PictureAiTask implements Serializable {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 图片 id
     */
    private Long pictureId;

    /**
     * 任务类型:TAG / REVIEW / EMBEDDING
     */
    private String taskType;

    /**
     * 状态:0-待执行 1-执行中 2-成功 3-失败
     */
    private Integer status;

    /**
     * 已重试次数
     */
    private Integer retryCount;

    /**
     * 失败原因
     */
    private String errorMsg;

    /**
     * 实际使用的模型
     */
    private String model;

    /**
     * 本次调用耗时(毫秒)
     */
    private Integer costMs;

    private Date createTime;

    private Date updateTime;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}
