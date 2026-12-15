package com.example.huapicturebackend.controller;

import com.example.huapicturebackend.annotation.AuthCheck;
import com.example.huapicturebackend.common.BaseResponse;
import com.example.huapicturebackend.common.ResultUtils;
import com.example.huapicturebackend.constant.UserConstant;
import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.exception.ThrowUtils;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.model.vo.PictureAiSuggestionVO;
import com.example.huapicturebackend.service.PictureAiService;
import com.example.huapicturebackend.service.UserService;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 图片 AI 相关接口
 */
@RestController
@RequestMapping("/picture/ai")
@Slf4j
public class PictureAiController {

    @Resource
    private PictureAiService pictureAiService;

    @Resource
    private UserService userService;

    /**
     * 查询某张图片的 AI 建议
     * <p>
     * 前端上传成功后轮询这个接口,拿到建议再渲染 chips
     */
    @GetMapping("/suggestion")
    public BaseResponse<PictureAiSuggestionVO> getSuggestion(long pictureId) {
        ThrowUtils.throwIf(pictureId <= 0, ErrorCode.PARAMS_ERROR);
        return ResultUtils.success(pictureAiService.getSuggestion(pictureId));
    }

    /**
     * 采纳 AI 建议
     */
    @PostMapping("/accept")
    public BaseResponse<Boolean> acceptSuggestion(@RequestBody AiAcceptRequest request, HttpServletRequest httpRequest) {
        ThrowUtils.throwIf(request == null || request.getPictureId() == null || request.getPictureId() <= 0,
                ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(httpRequest);
        pictureAiService.acceptSuggestion(request.getPictureId(), loginUser,
                request.getFields(), request.getTags());
        return ResultUtils.success(true);
    }

    /**
     * 驳回 AI 建议
     */
    @PostMapping("/reject")
    public BaseResponse<Boolean> rejectSuggestion(@RequestBody AiAcceptRequest request, HttpServletRequest httpRequest) {
        ThrowUtils.throwIf(request == null || request.getPictureId() == null || request.getPictureId() <= 0,
                ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(httpRequest);
        pictureAiService.rejectSuggestion(request.getPictureId(), loginUser);
        return ResultUtils.success(true);
    }

    /**
     * 重新生成建议(仅图片本人)
     */
    @PostMapping("/retag")
    public BaseResponse<Boolean> retag(@RequestBody AiAcceptRequest request, HttpServletRequest httpRequest) {
        ThrowUtils.throwIf(request == null || request.getPictureId() == null || request.getPictureId() <= 0,
                ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(httpRequest);
        // 置回待处理后再提交,复用同一套幂等逻辑
        pictureAiService.resetToPending(request.getPictureId(), loginUser);
        pictureAiService.submitTagTask(request.getPictureId());
        return ResultUtils.success(true);
    }

    /**
     * 补跑所有待处理/失败的打标任务(仅管理员)
     */
    @PostMapping("/retryPending")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Integer> retryPending() {
        return ResultUtils.success(pictureAiService.retryPendingTasks());
    }

    /**
     * 采纳请求体
     */
    @Data
    public static class AiAcceptRequest {
        /**
         * 图片 id
         */
        private Long pictureId;

        /**
         * 要采纳的字段,name/category/tags/introduction;为空表示全部
         */
        private List<String> fields;

        /**
         * 用户点选的标签;非空时只采纳这些标签,而不是 AI 给的全部
         */
        private List<String> tags;
    }
}
