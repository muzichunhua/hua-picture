package com.example.huapicturebackend.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.huapicturebackend.model.entity.Picture;
import com.example.huapicturebackend.model.entity.PictureAiTask;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.model.vo.PictureAiSuggestionVO;

import java.util.List;

/**
 * 图片 AI 服务:打标任务的编排与生命周期
 */
public interface PictureAiService extends IService<PictureAiTask> {

    /**
     * 提交打标任务(异步执行,立即返回)
     * <p>
     * 幂等:同一张图重复提交只会更新任务状态,不会重复计费。
     *
     * @param pictureId 图片 id
     */
    void submitTagTask(Long pictureId);

    /**
     * 真正执行打标(由异步线程调用,也可在测试中直接调)
     *
     * @param pictureId 图片 id
     */
    void executeTagTask(Long pictureId);

    /**
     * 查询某张图片的 AI 建议
     */
    PictureAiSuggestionVO getSuggestion(Long pictureId);

    /**
     * 采纳 AI 建议:把 ai* 合并进正式字段
     * <p>
     * 规则:只填补用户留空的字段,不覆盖用户已填内容。
     *
     * @param pictureId  图片 id
     * @param loginUser  当前用户(仅用于权限判断)
     * @param fields     要采纳的字段,为空表示全部采纳
     * @param pickedTags 用户点选的标签;非空时只采纳这些,忽略 AI 给的其余标签
     */
    void acceptSuggestion(Long pictureId, User loginUser, List<String> fields, List<String> pickedTags);

    /**
     * 驳回 AI 建议:标记为已驳回,不再提示
     */
    void rejectSuggestion(Long pictureId, com.example.huapicturebackend.model.entity.User loginUser);

    /**
     * 重置为待处理,用于「重新生成」
     */
    void resetToPending(Long pictureId, com.example.huapicturebackend.model.entity.User loginUser);

    /**
     * 补跑:找出所有「待处理」或「失败」的图片,重新排队
     *
     * @return 本次提交的任务数
     */
    int retryPendingTasks();
}
