package com.example.huapicturebackend.controller;

import com.example.huapicturebackend.annotation.AuthCheck;
import com.example.huapicturebackend.common.BaseResponse;
import com.example.huapicturebackend.common.DeleteRequest;
import com.example.huapicturebackend.common.ResultUtils;
import com.example.huapicturebackend.constant.UserConstant;
import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.model.dto.category.CategoryAddRequest;
import com.example.huapicturebackend.model.dto.category.CategoryUpdateRequest;
import com.example.huapicturebackend.model.entity.Category;
import com.example.huapicturebackend.service.CategoryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 图片分类接口
 * <p>
 * 分类由管理员在后台自定义配置,普通用户上传/编辑图片时只能从列表中选择。
 */
@RestController
@RequestMapping("/category")
public class CategoryController {

    @Resource
    private CategoryService categoryService;

    /**
     * 列出全部分类(按排序值升序,公开接口,供上传/编辑/筛选选项使用)
     */
    @GetMapping("/list")
    public BaseResponse<List<Category>> listCategory() {
        return ResultUtils.success(categoryService.listAll());
    }

    /**
     * 新增分类(仅管理员)
     */
    @PostMapping("/add")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Long> addCategory(@RequestBody CategoryAddRequest addRequest) {
        if (addRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        return ResultUtils.success(categoryService.addCategory(addRequest));
    }

    /**
     * 修改分类(仅管理员);改名会自动同步到已有图片
     */
    @PostMapping("/update")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> updateCategory(@RequestBody CategoryUpdateRequest updateRequest) {
        if (updateRequest == null || updateRequest.getId() == null || updateRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        return ResultUtils.success(categoryService.updateCategory(updateRequest));
    }

    /**
     * 删除分类(仅管理员);已有图片上的该分类会被移除
     */
    @PostMapping("/delete")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> deleteCategory(@RequestBody DeleteRequest deleteRequest) {
        if (deleteRequest == null || deleteRequest.getId() == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        return ResultUtils.success(categoryService.deleteCategory(deleteRequest.getId()));
    }
}
