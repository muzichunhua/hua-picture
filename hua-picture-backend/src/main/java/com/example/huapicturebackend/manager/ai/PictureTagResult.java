package com.example.huapicturebackend.manager.ai;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * AI 打标结果
 * <p>
 * 这是模型返回的结构化产物,只承载「建议」,不直接落库到正式字段。
 */
@Data
public class PictureTagResult {

    /**
     * 建议名称
     */
    private String name;

    /**
     * 建议分类(应在给定的候选分类内)
     */
    private String category;

    /**
     * 建议标签
     */
    private List<String> tags = new ArrayList<>();

    /**
     * 建议简介
     */
    private String introduction;

    /**
     * 实际使用的模型
     */
    private String model;
}
