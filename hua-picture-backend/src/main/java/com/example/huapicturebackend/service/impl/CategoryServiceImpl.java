package com.example.huapicturebackend.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.exception.ThrowUtils;
import com.example.huapicturebackend.manager.PictureCacheManager;
import com.example.huapicturebackend.mapper.CategoryMapper;
import com.example.huapicturebackend.mapper.PictureMapper;
import com.example.huapicturebackend.model.dto.category.CategoryAddRequest;
import com.example.huapicturebackend.model.dto.category.CategoryUpdateRequest;
import com.example.huapicturebackend.model.entity.Category;
import com.example.huapicturebackend.service.CategoryService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 图片分类服务实现
 */
@Service
public class CategoryServiceImpl extends ServiceImpl<CategoryMapper, Category> implements CategoryService {

    /** 分类名称最大长度,与表字段 varchar(64) 对齐 */
    private static final int MAX_NAME_LENGTH = 64;

    @Resource
    private PictureMapper pictureMapper;

    @Resource
    private PictureCacheManager pictureCacheManager;

    @Override
    public List<Category> listAll() {
        return this.list(new QueryWrapper<Category>()
                .orderByAsc("sortOrder")
                .orderByAsc("id"));
    }

    @Override
    public List<String> listNames() {
        return listAll().stream()
                .map(Category::getName)
                .collect(Collectors.toList());
    }

    @Override
    public long addCategory(CategoryAddRequest addRequest) {
        ThrowUtils.throwIf(addRequest == null, ErrorCode.PARAMS_ERROR);
        String name = normalizeName(addRequest.getName());
        if (this.existsByName(name)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "分类「" + name + "」已存在");
        }
        Category category = new Category();
        category.setName(name);
        category.setSortOrder(addRequest.getSortOrder() != null
                ? addRequest.getSortOrder()
                : nextSortOrder());
        try {
            boolean result = this.save(category);
            ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "新增分类失败");
        } catch (DuplicateKeyException e) {
            // 并发新增同名分类时由唯一索引兜底
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "分类「" + name + "」已存在");
        }
        return category.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateCategory(CategoryUpdateRequest updateRequest) {
        ThrowUtils.throwIf(updateRequest == null || updateRequest.getId() == null || updateRequest.getId() <= 0,
                ErrorCode.PARAMS_ERROR);
        Category oldCategory = this.getById(updateRequest.getId());
        ThrowUtils.throwIf(oldCategory == null, ErrorCode.NOT_FOUND_ERROR, "分类不存在");
        String oldName = oldCategory.getName();
        String newName = StrUtil.isBlank(updateRequest.getName())
                ? oldName
                : normalizeName(updateRequest.getName());
        boolean renamed = !newName.equals(oldName);
        if (renamed && this.existsByName(newName)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "分类「" + newName + "」已存在");
        }
        Category update = new Category();
        update.setId(updateRequest.getId());
        update.setName(newName);
        if (updateRequest.getSortOrder() != null) {
            update.setSortOrder(updateRequest.getSortOrder());
        }
        boolean result;
        try {
            result = this.updateById(update);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "分类「" + newName + "」已存在");
        }
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "修改分类失败");
        if (renamed) {
            // 改名同步到所有使用该分类的图片(含回收站)
            pictureMapper.renameCategory(oldName, newName);
            pictureCacheManager.clearAll();
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteCategory(long id) {
        ThrowUtils.throwIf(id <= 0, ErrorCode.PARAMS_ERROR);
        Category category = this.getById(id);
        ThrowUtils.throwIf(category == null, ErrorCode.NOT_FOUND_ERROR, "分类不存在");
        // 先从已有图片上移除该分类,再删除分类记录
        pictureMapper.clearCategory(category.getName());
        boolean result = this.removeById(id);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "删除分类失败");
        pictureCacheManager.clearAll();
        return true;
    }

    @Override
    public boolean existsByName(String name) {
        if (StrUtil.isBlank(name)) {
            return false;
        }
        return this.lambdaQuery().eq(Category::getName, name.trim()).exists();
    }

    /**
     * 校验并规整分类名称:去首尾空白、非空、长度限制、禁止控制字符
     */
    private String normalizeName(String rawName) {
        String name = rawName == null ? "" : rawName.trim();
        ThrowUtils.throwIf(StrUtil.isBlank(name), ErrorCode.PARAMS_ERROR, "分类名称不能为空");
        ThrowUtils.throwIf(name.length() > MAX_NAME_LENGTH, ErrorCode.PARAMS_ERROR,
                "分类名称不能超过 " + MAX_NAME_LENGTH + " 个字");
        return name;
    }

    /**
     * 新分类默认排到最后:取当前最大 sortOrder + 10
     */
    private int nextSortOrder() {
        Category last = this.getOne(new QueryWrapper<Category>()
                .orderByDesc("sortOrder")
                .last("limit 1"), false);
        return last == null || last.getSortOrder() == null ? 0 : last.getSortOrder() + 10;
    }
}
