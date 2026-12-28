package com.example.huapicturebackend.service.impl;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.exception.ThrowUtils;
import com.example.huapicturebackend.mapper.PictureInteractMapper;
import com.example.huapicturebackend.model.entity.PictureInteract;
import com.example.huapicturebackend.service.PictureInteractService;
import jakarta.annotation.Resource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 图片互动(点赞 / 收藏)服务实现
 */
@Service
public class PictureInteractServiceImpl implements PictureInteractService {

    @Resource
    private PictureInteractMapper pictureInteractMapper;

    @Override
    public InteractiveState toggle(long pictureId, int type, long userId) {
        ThrowUtils.throwIf(pictureId <= 0, ErrorCode.PARAMS_ERROR);
        ThrowUtils.throwIf(type != PictureInteract.TYPE_LIKE && type != PictureInteract.TYPE_FAVORITE,
                ErrorCode.PARAMS_ERROR, "互动类型错误");
        // 查询是否已互动
        PictureInteract existing = pictureInteractMapper.selectOne(new QueryWrapper<PictureInteract>()
                .eq("pictureId", pictureId)
                .eq("userId", userId)
                .eq("type", type));
        boolean active;
        if (existing != null) {
            pictureInteractMapper.deleteById(existing.getId());
            active = false;
        } else {
            PictureInteract record = new PictureInteract();
            record.setPictureId(pictureId);
            record.setUserId(userId);
            record.setType(type);
            record.setCreateTime(new Date());
            try {
                pictureInteractMapper.insert(record);
                active = true;
            } catch (DuplicateKeyException e) {
                // 并发双击:唯一索引兜底,视为已互动
                active = true;
            }
        }
        return new InteractiveState(active, countByPicture(pictureId, type));
    }

    @Override
    public long countByPicture(long pictureId, int type) {
        Long count = pictureInteractMapper.selectCount(new QueryWrapper<PictureInteract>()
                .eq("pictureId", pictureId)
                .eq("type", type));
        return count == null ? 0L : count;
    }

    @Override
    public Map<Long, Long> countByPictures(Collection<Long> pictureIds, int type) {
        if (CollUtil.isEmpty(pictureIds)) {
            return Collections.emptyMap();
        }
        List<Map<String, Object>> rows = pictureInteractMapper.selectMaps(new QueryWrapper<PictureInteract>()
                .select("pictureId AS pictureId, COUNT(*) AS cnt")
                .in("pictureId", pictureIds)
                .eq("type", type)
                .groupBy("pictureId"));
        Map<Long, Long> result = new HashMap<>();
        for (Map<String, Object> row : rows) {
            Object idObj = row.get("pictureId");
            Object cntObj = row.get("cnt");
            if (idObj != null && cntObj != null) {
                result.put(Long.valueOf(String.valueOf(idObj)), Long.valueOf(String.valueOf(cntObj)));
            }
        }
        return result;
    }

    @Override
    public Set<Long> listInteractedPictureIds(long userId, int type, Collection<Long> pictureIds) {
        if (CollUtil.isEmpty(pictureIds)) {
            return Collections.emptySet();
        }
        return pictureInteractMapper.selectList(new QueryWrapper<PictureInteract>()
                        .select("pictureId")
                        .eq("userId", userId)
                        .eq("type", type)
                        .in("pictureId", pictureIds))
                .stream()
                .map(PictureInteract::getPictureId)
                .collect(Collectors.toSet());
    }

    @Override
    public com.baomidou.mybatisplus.extension.plugins.pagination.Page<PictureInteract> pageByUser(
            long userId, int type, long pageNum, long pageSize) {
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<PictureInteract> page =
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(pageNum, pageSize);
        return pictureInteractMapper.selectPage(page, new QueryWrapper<PictureInteract>()
                .eq("userId", userId)
                .eq("type", type)
                .orderByDesc("createTime"));
    }

    @Override
    public void deleteByPictureIds(Collection<Long> pictureIds) {
        if (CollUtil.isEmpty(pictureIds)) {
            return;
        }
        pictureInteractMapper.deleteByPictureIds(pictureIds);
    }
}
