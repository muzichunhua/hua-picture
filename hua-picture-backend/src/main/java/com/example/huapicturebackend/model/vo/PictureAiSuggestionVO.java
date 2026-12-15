package com.example.huapicturebackend.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * AI 打标建议
 * <p>
 * 前端拿到这份数据后以「可编辑的建议」呈现,用户确认才合并进正式字段。
 */
@Data
public class PictureAiSuggestionVO implements Serializable {

    /**
     * 图片 id
     */
    private Long pictureId;

    /**
     * AI 建议名称
     */
    private String aiName;

    /**
     * AI 建议分类
     */
    private String aiCategory;

    /**
     * AI 建议标签
     */
    private List<String> aiTags;

    /**
     * AI 建议简介
     */
    private String aiCaption;

    /**
     * 处理状态:0-待处理 1-成功 2-失败 3-已采纳 4-已驳回
     */
    private Integer aiStatus;

    /**
     * 状态文案(便于前端直接展示)
     */
    private String aiStatusText;

    private static final long serialVersionUID = 1L;
}
