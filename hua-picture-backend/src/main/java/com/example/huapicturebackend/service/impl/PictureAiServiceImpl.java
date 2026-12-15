package com.example.huapicturebackend.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.huapicturebackend.config.AiConfig;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.exception.ThrowUtils;
import com.example.huapicturebackend.mapper.PictureAiTaskMapper;
import com.example.huapicturebackend.mapper.PictureMapper;
import com.example.huapicturebackend.model.entity.Picture;
import com.example.huapicturebackend.model.entity.PictureAiTask;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.model.enums.PictureAiStatusEnum;
import com.example.huapicturebackend.model.vo.PictureAiSuggestionVO;
import com.example.huapicturebackend.service.PictureAiService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.Collections;
import java.util.List;

/**
 * 图片 AI 服务:编排层
 * <p>
 * 只负责「提交 / 查询 / 采纳 / 驳回」这些业务编排,
 * 真正的模型调用与落库在 {@link PictureAiTaskRunner} 里完成。
 * 这样依赖方向单向(Service → Executor → Runner),不会形成循环。
 * <p>
 * 最重要的产品约束:AI 的产出只是「建议」,永远不会静默覆盖用户已填内容。
 */
@Service
@Slf4j
public class PictureAiServiceImpl extends ServiceImpl<PictureAiTaskMapper, PictureAiTask>
        implements PictureAiService {

    @Resource
    private AiConfig aiConfig;

    @Resource
    private PictureMapper pictureMapper;

    @Resource
    private PictureAiTaskRunner pictureAiTaskRunner;

    @Resource
    private PictureAiTaskExecutor pictureAiTaskExecutor;

    /**
     * 提交打标任务(幂等 + 异步)
     */
    @Override
    public void submitTagTask(Long pictureId) {
        if (pictureId == null || pictureId <= 0) {
            return;
        }
        if (!aiConfig.isEnabled() || !aiConfig.isTaggingEnabled()) {
            log.debug("AI 打标未启用,跳过 pictureId={}", pictureId);
            return;
        }
        Picture picture = pictureMapper.selectById(pictureId);
        if (picture == null) {
            return;
        }
        // 只有「待处理」或「失败」才重新跑,已成功/已采纳/已驳回的不重复花额度
        Integer aiStatus = picture.getAiStatus();
        if (aiStatus != null
                && aiStatus != PictureAiStatusEnum.PENDING.getValue()
                && aiStatus != PictureAiStatusEnum.FAILED.getValue()) {
            return;
        }
        pictureAiTaskRunner.upsertTask(pictureId);
        // 经过代理调用,异步才生效;本方法立即返回,上传接口不会因 AI 变慢
        pictureAiTaskExecutor.executeTagTask(pictureId);
    }

    /**
     * 同步执行打标(供测试或手动触发使用)
     */
    @Override
    public void executeTagTask(Long pictureId) {
        pictureAiTaskRunner.run(pictureId);
    }

    /**
     * 查询 AI 建议
     */
    @Override
    public PictureAiSuggestionVO getSuggestion(Long pictureId) {
        ThrowUtils.throwIf(pictureId == null || pictureId <= 0, ErrorCode.PARAMS_ERROR);
        Picture picture = pictureMapper.selectById(pictureId);
        ThrowUtils.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR, "图片不存在");
        PictureAiSuggestionVO vo = new PictureAiSuggestionVO();
        vo.setPictureId(pictureId);
        vo.setAiName(picture.getAiName());
        vo.setAiCategory(picture.getAiCategory());
        vo.setAiCaption(picture.getAiCaption());
        vo.setAiTags(StrUtil.isBlank(picture.getAiTags())
                ? Collections.emptyList()
                : JSONUtil.toList(picture.getAiTags(), String.class));
        vo.setAiStatus(picture.getAiStatus());
        PictureAiStatusEnum statusEnum = PictureAiStatusEnum.getEnumByValue(picture.getAiStatus());
        vo.setAiStatusText(statusEnum == null ? null : statusEnum.getText());
        return vo;
    }

    /**
     * 采纳建议:只填补用户留空的字段,已填写的一律不动
     *
     * @param fields 要采纳的字段;为空表示全部
     * @param pickedTags 用户点选的标签;非空时只采纳这些,忽略 AI 给的其余标签
     */
    @Override
    public void acceptSuggestion(Long pictureId, User loginUser, List<String> fields, List<String> pickedTags) {
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
        Picture picture = pictureMapper.selectById(pictureId);
        ThrowUtils.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR, "图片不存在");
        ThrowUtils.throwIf(!loginUser.getId().equals(picture.getUserId()),
                ErrorCode.NO_AUTH_ERROR, "只能采纳自己的图片");
        ThrowUtils.throwIf(PictureAiStatusEnum.getEnumByValue(picture.getAiStatus())
                        != PictureAiStatusEnum.SUCCESS,
                ErrorCode.OPERATION_ERROR, "当前没有可采纳的 AI 建议");

        boolean all = CollUtil.isEmpty(fields);
        Picture update = new Picture();
        update.setId(pictureId);
        if ((all || fields.contains("name"))
                && StrUtil.isBlank(picture.getName()) && StrUtil.isNotBlank(picture.getAiName())) {
            update.setName(picture.getAiName());
        }
        if ((all || fields.contains("category"))
                && StrUtil.isBlank(picture.getCategory()) && StrUtil.isNotBlank(picture.getAiCategory())) {
            update.setCategory(picture.getAiCategory());
        }
        if ((all || fields.contains("introduction"))
                && StrUtil.isBlank(picture.getIntroduction()) && StrUtil.isNotBlank(picture.getAiCaption())) {
            update.setIntroduction(picture.getAiCaption());
        }
        if ((all || fields.contains("tags"))
                && StrUtil.isBlank(picture.getTags()) && StrUtil.isNotBlank(picture.getAiTags())) {
            // 用户点选过标签就只收点选的,否则收 AI 给的全部
            update.setTags(CollUtil.isNotEmpty(pickedTags)
                    ? JSONUtil.toJsonStr(pickedTags)
                    : picture.getAiTags());
        }
        update.setAiStatus(PictureAiStatusEnum.ACCEPTED.getValue());
        pictureMapper.updateById(update);
    }

    /**
     * 驳回建议:标记后不再打扰用户
     */
    @Override
    public void rejectSuggestion(Long pictureId, User loginUser) {
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
        assertOwnPicture(pictureId, loginUser);
        markPictureStatus(pictureId, PictureAiStatusEnum.REJECTED);
    }

    /**
     * 重置为待处理,用于「重新生成」
     */
    @Override
    public void resetToPending(Long pictureId, User loginUser) {
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
        assertOwnPicture(pictureId, loginUser);
        markPictureStatus(pictureId, PictureAiStatusEnum.PENDING);
    }

    /**
     * 补跑所有待处理/失败的任务
     */
    @Override
    public int retryPendingTasks() {
        ThrowUtils.throwIf(!aiConfig.isEnabled(), ErrorCode.OPERATION_ERROR, "AI 未启用");
        List<Picture> pictures = pictureMapper.selectList(new LambdaQueryWrapper<Picture>()
                .in(Picture::getAiStatus,
                        PictureAiStatusEnum.PENDING.getValue(),
                        PictureAiStatusEnum.FAILED.getValue()));
        int count = 0;
        for (Picture picture : pictures) {
            submitTagTask(picture.getId());
            count++;
        }
        return count;
    }

    // ==================== 私有辅助 ====================

    private void assertOwnPicture(Long pictureId, User loginUser) {
        Picture picture = pictureMapper.selectById(pictureId);
        ThrowUtils.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR, "图片不存在");
        ThrowUtils.throwIf(!loginUser.getId().equals(picture.getUserId()),
                ErrorCode.NO_AUTH_ERROR, "只能操作自己的图片");
    }

    private void markPictureStatus(Long pictureId, PictureAiStatusEnum status) {
        Picture update = new Picture();
        update.setId(pictureId);
        update.setAiStatus(status.getValue());
        pictureMapper.updateById(update);
    }
}
