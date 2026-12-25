package com.example.huapicturebackend.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.huapicturebackend.model.dto.category.CategoryAddRequest;
import com.example.huapicturebackend.model.dto.category.CategoryUpdateRequest;
import com.example.huapicturebackend.model.entity.Category;

import java.util.List;

/**
 * 图片分类服务(管理员自定义配置)
 */
public interface CategoryService extends IService<Category> {

    /**
     * 按排序值升序列出全部分类
     */
    List<Category> listAll();

    /**
     * 按排序值升序列出全部分类名称(供前端选项使用)
     */
    List<String> listNames();

    /**
     * 新增分类
     *
     * @return 新分类 id
     */
    long addCategory(CategoryAddRequest addRequest);

    /**
     * 修改分类;改名时同步更新已有图片的 category
     */
    boolean updateCategory(CategoryUpdateRequest updateRequest);

    /**
     * 删除分类;同时把已有图片的 category 置空
     */
    boolean deleteCategory(long id);

    /**
     * 分类名称是否已存在
     */
    boolean existsByName(String name);
}
