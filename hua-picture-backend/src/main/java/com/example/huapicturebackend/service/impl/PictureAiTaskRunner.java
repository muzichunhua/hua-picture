package com.example.huapicturebackend.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.huapicturebackend.config.AiConfig;
import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.exception.ThrowUtils;
import com.example.huapicturebackend.manager.ai.AiManager;
import com.example.huapicturebackend.manager.ai.PictureTagResult;
import com.example.huapicturebackend.mapper.PictureAiTaskMapper;
import com.example.huapicturebackend.mapper.PictureMapper;
import com.example.huapicturebackend.model.entity.Picture;
import com.example.huapicturebackend.model.entity.PictureAiTask;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.model.enums.PictureAiStatusEnum;
import com.example.huapicturebackend.model.vo.PictureAiSuggestionVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * AI 打标执行器(纯执行,不进 @Async 边界)
 * <p>
 * 分层原因:
 * {@link PictureAiServiceImpl} 负责编排(提交/查询/采纳),本类负责「真正干活」。
 * 两者分开,依赖关系才是单向的 Service → Executor → Runner,
 * 不会出现 Service 与 Executor 互相依赖的循环。
 * <p>
 * 职责:
 * 1. 抢占任务(原子更新,防止并发重复计费);
 * 2. 调模型;
 * 3. 只写 ai* 字段,绝不碰用户定稿的 tags/category/introduction/name;
 * 4. 记录任务状态、耗时、失败原因。
 */
@Component
@Slf4j
public class PictureAiTaskRunner {

    /**
     * 任务类型
     */
    public static final String TASK_TYPE_TAG = "TAG";

    /**
     * 候选分类:约束模型选择范围,避免分类越用越多
     */
    private static final List<String> CANDIDATE_CATEGORIES =
            Arrays.asList("模板", "电商", "表情包", "素材", "海报");

    /**
     * 候选标签:给模型参考,同义词优先复用
     */
    private static final List<String> CANDIDATE_TAGS =
            Arrays.asList("热门", "搞笑", "生活", "高清", "艺术", "校园", "背景", "简历", "创意");

    @Resource
    private AiManager aiManager;

    @Resource
    private AiConfig aiConfig;

    @Resource
    private PictureMapper pictureMapper;

    @Resource
    private PictureAiTaskMapper taskMapper;

    /**
     * 执行一次打标
     */
    public void run(Long pictureId) {
        Picture picture = pictureMapper.selectById(pictureId);
        if (picture == null) {
            log.warn("打标跳过:图片不存在或已删除 pictureId={}", pictureId);
            return;
        }
        if (!lockTask(pictureId)) {
            log.info("打标跳过:任务已在执行中或已完成 pictureId={}", pictureId);
            return;
        }
        long start = System.currentTimeMillis();
        try {
            PictureTagResult result = aiManager.tagPicture(
                    picture.getUrl(), CANDIDATE_CATEGORIES, CANDIDATE_TAGS);
            saveTagResult(pictureId, result);
            int cost = (int) (System.currentTimeMillis() - start);
            markTaskSuccess(pictureId, result.getModel(), cost);
            log.info("AI 打标成功 pictureId={}, 耗时={}ms, 建议名称={}", pictureId, cost, result.getName());
        } catch (Exception e) {
            int cost = (int) (System.currentTimeMillis() - start);
            log.warn("AI 打标失败 pictureId={}, 耗时={}ms, 原因={}", pictureId, cost, e.getMessage());
            markPictureStatus(pictureId, PictureAiStatusEnum.FAILED);
            markTaskFailed(pictureId, StrUtil.sub(String.valueOf(e.getMessage()), 0, 500));
        }
    }

    /**
     * 建/更新任务记录(同一张图同一类型只保留一条,唯一索引保证幂等)
     */
    public void upsertTask(Long pictureId) {
        PictureAiTask existing = getTask(pictureId);
        if (existing == null) {
            PictureAiTask task = new PictureAiTask();
            task.setPictureId(pictureId);
            task.setTaskType(TASK_TYPE_TAG);
            task.setStatus(0);
            task.setRetryCount(0);
            task.setCreateTime(new Date());
            try {
                taskMapper.insert(task);
            } catch (Exception e) {
                // 并发下唯一索引冲突:说明别的线程已建好,忽略
                log.debug("任务记录已存在 pictureId={}", pictureId);
            }
        } else {
            PictureAiTask update = new PictureAiTask();
            update.setId(existing.getId());
            update.setStatus(0);
            update.setErrorMsg(null);
            taskMapper.updateById(update);
        }
    }

    /**
     * 抢占任务:仅当状态为「待执行/失败」时才置为「执行中」
     * 用 update 的 where 条件保证原子性,避免同一张图被并发重复执行、重复计费
     */
    private boolean lockTask(Long pictureId) {
        PictureAiTask task = getTask(pictureId);
        if (task == null) {
            upsertTask(pictureId);
            task = getTask(pictureId);
            if (task == null) {
                return false;
            }
        }
        int current = task.getStatus() == null ? 0 : task.getStatus();
        // 已在执行中,直接放弃
        if (current == 1) {
            return false;
        }
        PictureAiTask update = new PictureAiTask();
        update.setStatus(1);
        update.setRetryCount(task.getRetryCount() == null ? 1 : task.getRetryCount() + 1);
        update.setUpdateTime(new Date());
        return taskMapper.update(update, new LambdaQueryWrapper<PictureAiTask>()
                .eq(PictureAiTask::getId, task.getId())
                .eq(PictureAiTask::getStatus, current)) > 0;
    }

    /**
     * 写回打标结果:只写 ai* 字段
     */
    private void saveTagResult(Long pictureId, PictureTagResult result) {
        if (result == null) {
            return;
        }
        Picture update = new Picture();
        update.setId(pictureId);
        update.setAiName(result.getName());
        update.setAiCategory(result.getCategory());
        update.setAiCaption(result.getIntroduction());
        if (CollUtil.isNotEmpty(result.getTags())) {
            update.setAiTags(JSONUtil.toJsonStr(result.getTags()));
        }
        update.setAiStatus(PictureAiStatusEnum.SUCCESS.getValue());
        pictureMapper.updateById(update);
    }

    private PictureAiTask getTask(Long pictureId) {
        LambdaQueryWrapper<PictureAiTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PictureAiTask::getPictureId, pictureId)
                .eq(PictureAiTask::getTaskType, TASK_TYPE_TAG);
        return taskMapper.selectOne(wrapper);
    }

    private void markTaskSuccess(Long pictureId, String model, int costMs) {
        updateTask(pictureId, 2, null, model, costMs);
    }

    private void markTaskFailed(Long pictureId, String errorMsg) {
        updateTask(pictureId, 3, errorMsg, null, null);
    }

    private void updateTask(Long pictureId, int status, String errorMsg, String model, Integer costMs) {
        PictureAiTask task = getTask(pictureId);
        if (task == null) {
            return;
        }
        PictureAiTask update = new PictureAiTask();
        update.setId(task.getId());
        update.setStatus(status);
        update.setErrorMsg(errorMsg);
        if (model != null) {
            update.setModel(model);
        }
        if (costMs != null) {
            update.setCostMs(costMs);
        }
        taskMapper.updateById(update);
    }

    private void markPictureStatus(Long pictureId, PictureAiStatusEnum status) {
        Picture update = new Picture();
        update.setId(pictureId);
        update.setAiStatus(status.getValue());
        pictureMapper.updateById(update);
    }
}
