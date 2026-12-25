package com.example.huapicturebackend.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.huapicturebackend.model.dto.tag.TagAddRequest;
import com.example.huapicturebackend.model.dto.tag.TagUpdateRequest;
import com.example.huapicturebackend.model.entity.Tag;

import java.util.List;

/**
 * 图片标签服务(管理员自定义配置)
 */
public interface TagService extends IService<Tag> {

    /**
     * 按排序值升序列出全部标签
     */
    List<Tag> listAll();

    /**
     * 按排序值升序列出全部标签名称(供前端选项使用)
     */
    List<String> listNames();

    /**
     * 新增标签
     *
     * @return 新标签 id
     */
    long addTag(TagAddRequest addRequest);

    /**
     * 修改标签;改名时同步更新已有图片 tags JSON 数组里的旧名称
     */
    boolean updateTag(TagUpdateRequest updateRequest);

    /**
     * 删除标签;同时从已有图片 tags JSON 数组里移除该标签
     */
    boolean deleteTag(long id);

    /**
     * 标签名称是否已存在
     */
    boolean existsByName(String name);
}
