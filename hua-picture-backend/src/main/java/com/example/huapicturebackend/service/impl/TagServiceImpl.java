package com.example.huapicturebackend.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.exception.ThrowUtils;
import com.example.huapicturebackend.manager.PictureCacheManager;
import com.example.huapicturebackend.mapper.PictureMapper;
import com.example.huapicturebackend.mapper.TagMapper;
import com.example.huapicturebackend.model.dto.tag.TagAddRequest;
import com.example.huapicturebackend.model.dto.tag.TagUpdateRequest;
import com.example.huapicturebackend.model.entity.Picture;
import com.example.huapicturebackend.model.entity.Tag;
import com.example.huapicturebackend.service.TagService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 图片标签服务实现
 */
@Service
@Slf4j
public class TagServiceImpl extends ServiceImpl<TagMapper, Tag> implements TagService {

    /** 标签名称最大长度,与表字段 varchar(64) 对齐 */
    private static final int MAX_NAME_LENGTH = 64;

    @Resource
    private PictureMapper pictureMapper;

    @Resource
    private PictureCacheManager pictureCacheManager;

    @Override
    public List<Tag> listAll() {
        return this.list(new QueryWrapper<Tag>()
                .orderByAsc("sortOrder")
                .orderByAsc("id"));
    }

    @Override
    public List<String> listNames() {
        return listAll().stream()
                .map(Tag::getName)
                .collect(Collectors.toList());
    }

    @Override
    public long addTag(TagAddRequest addRequest) {
        ThrowUtils.throwIf(addRequest == null, ErrorCode.PARAMS_ERROR);
        String name = normalizeName(addRequest.getName());
        if (this.existsByName(name)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "标签「" + name + "」已存在");
        }
        Tag tag = new Tag();
        tag.setName(name);
        tag.setSortOrder(addRequest.getSortOrder() != null
                ? addRequest.getSortOrder()
                : nextSortOrder());
        try {
            boolean result = this.save(tag);
            ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "新增标签失败");
        } catch (DuplicateKeyException e) {
            // 并发新增同名标签时由唯一索引兜底
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "标签「" + name + "」已存在");
        }
        return tag.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateTag(TagUpdateRequest updateRequest) {
        ThrowUtils.throwIf(updateRequest == null || updateRequest.getId() == null || updateRequest.getId() <= 0,
                ErrorCode.PARAMS_ERROR);
        Tag oldTag = this.getById(updateRequest.getId());
        ThrowUtils.throwIf(oldTag == null, ErrorCode.NOT_FOUND_ERROR, "标签不存在");
        String oldName = oldTag.getName();
        String newName = StrUtil.isBlank(updateRequest.getName())
                ? oldName
                : normalizeName(updateRequest.getName());
        boolean renamed = !newName.equals(oldName);
        if (renamed && this.existsByName(newName)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "标签「" + newName + "」已存在");
        }
        Tag update = new Tag();
        update.setId(updateRequest.getId());
        update.setName(newName);
        if (updateRequest.getSortOrder() != null) {
            update.setSortOrder(updateRequest.getSortOrder());
        }
        boolean result;
        try {
            result = this.updateById(update);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "标签「" + newName + "」已存在");
        }
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "修改标签失败");
        if (renamed) {
            // 改名同步到所有使用该标签的图片(含回收站)
            syncPictureTags(oldName, newName);
            pictureCacheManager.clearAll();
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteTag(long id) {
        ThrowUtils.throwIf(id <= 0, ErrorCode.PARAMS_ERROR);
        Tag tag = this.getById(id);
        ThrowUtils.throwIf(tag == null, ErrorCode.NOT_FOUND_ERROR, "标签不存在");
        // 先从已有图片的 tags 数组里移除该标签,再删除标签记录
        syncPictureTags(tag.getName(), null);
        boolean result = this.removeById(id);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "删除标签失败");
        pictureCacheManager.clearAll();
        return true;
    }

    @Override
    public boolean existsByName(String name) {
        if (StrUtil.isBlank(name)) {
            return false;
        }
        return this.lambdaQuery().eq(Tag::getName, name.trim()).exists();
    }

    /**
     * 同步图片 tags JSON 数组中的标签
     * <p>
     * newName 为 null 表示删除该标签,否则表示把 oldName 改名为 newName。
     * 先用 LIKE 粗筛出包含该标签的图片(含回收站),再逐个解析 JSON 精确替换,
     * 避免「艺术」误伤「艺术家」。
     */
    private void syncPictureTags(String oldName, String newName) {
        if (StrUtil.isBlank(oldName)) {
            return;
        }
        String pattern = "%\"" + escapeLike(oldName) + "\"%";
        List<Picture> candidates = pictureMapper.listByTagsLike(pattern);
        if (CollUtil.isEmpty(candidates)) {
            return;
        }
        for (Picture picture : candidates) {
            if (StrUtil.isBlank(picture.getTags()) || !JSONUtil.isTypeJSONArray(picture.getTags())) {
                continue;
            }
            List<String> tags;
            try {
                tags = JSONUtil.toList(picture.getTags(), String.class);
            } catch (Exception e) {
                // 单条脏数据跳过,不影响其余图片的同步
                log.warn("解析图片标签失败, id = {}", picture.getId(), e);
                continue;
            }
            if (CollUtil.isEmpty(tags) || !tags.contains(oldName)) {
                continue;
            }
            List<String> updated = tags.stream()
                    .map(tag -> Objects.equals(tag, oldName) ? newName : tag)
                    .filter(Objects::nonNull)
                    .distinct()
                    .collect(Collectors.toList());
            pictureMapper.updateTagsRaw(picture.getId(), JSONUtil.toJsonStr(updated));
        }
    }

    /**
     * 校验并规整标签名称:去首尾空白、非空、长度限制
     */
    private String normalizeName(String rawName) {
        String name = rawName == null ? "" : rawName.trim();
        ThrowUtils.throwIf(StrUtil.isBlank(name), ErrorCode.PARAMS_ERROR, "标签名称不能为空");
        ThrowUtils.throwIf(name.length() > MAX_NAME_LENGTH, ErrorCode.PARAMS_ERROR,
                "标签名称不能超过 " + MAX_NAME_LENGTH + " 个字");
        return name;
    }

    /**
     * 新标签默认排到最后:取当前最大 sortOrder + 10
     */
    private int nextSortOrder() {
        Tag last = this.getOne(new QueryWrapper<Tag>()
                .orderByDesc("sortOrder")
                .last("limit 1"), false);
        return last == null || last.getSortOrder() == null ? 0 : last.getSortOrder() + 10;
    }

    /**
     * 转义 LIKE 通配符(MySQL 默认以 \ 作为 LIKE 转义符)
     */
    private static String escapeLike(String text) {
        return text.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
