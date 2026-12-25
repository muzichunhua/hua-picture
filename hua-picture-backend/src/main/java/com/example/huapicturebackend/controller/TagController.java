package com.example.huapicturebackend.controller;

import com.example.huapicturebackend.annotation.AuthCheck;
import com.example.huapicturebackend.common.BaseResponse;
import com.example.huapicturebackend.common.DeleteRequest;
import com.example.huapicturebackend.common.ResultUtils;
import com.example.huapicturebackend.constant.UserConstant;
import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.model.dto.tag.TagAddRequest;
import com.example.huapicturebackend.model.dto.tag.TagUpdateRequest;
import com.example.huapicturebackend.model.entity.Tag;
import com.example.huapicturebackend.service.TagService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 图片标签接口
 * <p>
 * 标签由管理员在后台自定义配置,普通用户上传/编辑图片时只能从列表中选择。
 */
@RestController
@RequestMapping("/tag")
public class TagController {

    @Resource
    private TagService tagService;

    /**
     * 列出全部标签(按排序值升序,公开接口,供上传/编辑/筛选选项使用)
     */
    @GetMapping("/list")
    public BaseResponse<List<Tag>> listTag() {
        return ResultUtils.success(tagService.listAll());
    }

    /**
     * 新增标签(仅管理员)
     */
    @PostMapping("/add")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Long> addTag(@RequestBody TagAddRequest addRequest) {
        if (addRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        return ResultUtils.success(tagService.addTag(addRequest));
    }

    /**
     * 修改标签(仅管理员);改名会自动同步到已有图片
     */
    @PostMapping("/update")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> updateTag(@RequestBody TagUpdateRequest updateRequest) {
        if (updateRequest == null || updateRequest.getId() == null || updateRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        return ResultUtils.success(tagService.updateTag(updateRequest));
    }

    /**
     * 删除标签(仅管理员);已有图片上的该标签会被移除
     */
    @PostMapping("/delete")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> deleteTag(@RequestBody DeleteRequest deleteRequest) {
        if (deleteRequest == null || deleteRequest.getId() == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        return ResultUtils.success(tagService.deleteTag(deleteRequest.getId()));
    }
}
