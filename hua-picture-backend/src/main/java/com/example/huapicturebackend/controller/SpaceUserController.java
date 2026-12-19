package com.example.huapicturebackend.controller;

import cn.hutool.core.util.ObjectUtil;
import com.example.huapicturebackend.common.BaseResponse;
import com.example.huapicturebackend.common.DeleteRequest;
import com.example.huapicturebackend.common.ResultUtils;
import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.exception.ThrowUtils;
import com.example.huapicturebackend.manager.auth.SpaceUserAuthManager;
import com.example.huapicturebackend.manager.auth.model.SpaceUserPermissionConstant;
import com.example.huapicturebackend.model.dto.spaceuser.SpaceUserAddRequest;
import com.example.huapicturebackend.model.dto.spaceuser.SpaceUserEditRequest;
import com.example.huapicturebackend.model.dto.spaceuser.SpaceUserQueryRequest;
import com.example.huapicturebackend.model.entity.Space;
import com.example.huapicturebackend.model.entity.SpaceUser;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.model.enums.SpaceRoleEnum;
import com.example.huapicturebackend.model.vo.SpaceUserVO;
import com.example.huapicturebackend.service.SpaceService;
import com.example.huapicturebackend.service.SpaceUserService;
import com.example.huapicturebackend.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 空间成员管理
 * <p>
 * 安全说明: 所有接口都在服务端根据真实数据库记录校验当前用户是否为该空间的团队管理员,
 * 不依赖任何可被请求体污染的注解上下文。
 */
@RestController
@RequestMapping("/spaceUser")
@Slf4j
public class SpaceUserController {

    @Resource
    private SpaceUserService spaceUserService;

    @Resource
    private UserService userService;

    @Resource
    private SpaceService spaceService;

    @Resource
    private SpaceUserAuthManager spaceUserAuthManager;

    /**
     * 校验当前用户是否为指定空间的管理员(拥有 spaceUser:manage 权限)
     */
    private void checkSpaceManagePermission(Long spaceId, User loginUser) {
        ThrowUtils.throwIf(spaceId == null || spaceId <= 0, ErrorCode.PARAMS_ERROR, "空间 id 不合法");
        Space space = spaceService.getById(spaceId);
        ThrowUtils.throwIf(space == null, ErrorCode.NOT_FOUND_ERROR, "空间不存在");
        List<String> permissionList = spaceUserAuthManager.getPermissionList(space, loginUser);
        ThrowUtils.throwIf(!permissionList.contains(SpaceUserPermissionConstant.SPACE_USER_MANAGE),
                ErrorCode.NO_AUTH_ERROR, "无权限管理该空间成员");
    }

    /**
     * 添加成员到空间
     */
    @PostMapping("/add")
    public BaseResponse<Long> addSpaceUser(@RequestBody SpaceUserAddRequest spaceUserAddRequest, HttpServletRequest request) {
        if (spaceUserAddRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        ThrowUtils.throwIf(spaceUserAddRequest.getSpaceId() == null || spaceUserAddRequest.getSpaceId() <= 0,
                ErrorCode.PARAMS_ERROR, "空间 id 不合法");
        User loginUser = userService.getLoginUser(request);
        checkSpaceManagePermission(spaceUserAddRequest.getSpaceId(), loginUser);
        long id = spaceUserService.addSpaceUser(spaceUserAddRequest);
        return ResultUtils.success(id);
    }

    /**
     * 从空间移除成员
     */
    @PostMapping("/delete")
    public BaseResponse<Boolean> deleteSpaceUser(@RequestBody DeleteRequest deleteRequest,
                                                 HttpServletRequest request) {
        if (deleteRequest == null || deleteRequest.getId() == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        long id = deleteRequest.getId();
        // 判断是否存在
        SpaceUser oldSpaceUser = spaceUserService.getById(id);
        ThrowUtils.throwIf(oldSpaceUser == null, ErrorCode.NOT_FOUND_ERROR);
        // 校验当前用户是否为该空间管理员
        User loginUser = userService.getLoginUser(request);
        checkSpaceManagePermission(oldSpaceUser.getSpaceId(), loginUser);
        // 操作数据库
        boolean result = spaceUserService.removeById(id);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(true);
    }

    /**
     * 查询某个成员在某个空间的信息
     */
    @PostMapping("/get")
    public BaseResponse<SpaceUser> getSpaceUser(@RequestBody SpaceUserQueryRequest spaceUserQueryRequest,
                                                HttpServletRequest request) {
        // 参数校验
        ThrowUtils.throwIf(spaceUserQueryRequest == null, ErrorCode.PARAMS_ERROR);
        Long spaceId = spaceUserQueryRequest.getSpaceId();
        Long userId = spaceUserQueryRequest.getUserId();
        ThrowUtils.throwIf(ObjectUtil.hasEmpty(spaceId, userId), ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        checkSpaceManagePermission(spaceId, loginUser);
        // 查询数据库
        SpaceUser spaceUser = spaceUserService.getOne(spaceUserService.getQueryWrapper(spaceUserQueryRequest));
        ThrowUtils.throwIf(spaceUser == null, ErrorCode.NOT_FOUND_ERROR);
        return ResultUtils.success(spaceUser);
    }

    /**
     * 根据空间 id 查询空间成员列表(仅该空间管理员可查询)
     */
    @PostMapping("/list")
    public BaseResponse<List<SpaceUserVO>> listSpaceUser(@RequestBody SpaceUserQueryRequest spaceUserQueryRequest,
                                                         HttpServletRequest request) {
        ThrowUtils.throwIf(spaceUserQueryRequest == null, ErrorCode.PARAMS_ERROR);
        Long spaceId = spaceUserQueryRequest.getSpaceId();
        ThrowUtils.throwIf(spaceId == null || spaceId <= 0, ErrorCode.PARAMS_ERROR, "空间 id 不合法");
        User loginUser = userService.getLoginUser(request);
        checkSpaceManagePermission(spaceId, loginUser);
        List<SpaceUser> spaceUserList = spaceUserService.list(
                spaceUserService.getQueryWrapper(spaceUserQueryRequest)
        );
        return ResultUtils.success(spaceUserService.getSpaceUserVOList(spaceUserList));
    }

    /**
     * 编辑成员信息(设置权限)
     */
    @PostMapping("/edit")
    public BaseResponse<Boolean> editSpaceUser(@RequestBody SpaceUserEditRequest spaceUserEditRequest,
                                               HttpServletRequest request) {
        if (spaceUserEditRequest == null || spaceUserEditRequest.getId() == null || spaceUserEditRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        // 将实体类和 DTO 进行转换
        SpaceUser spaceUser = new SpaceUser();
        BeanUtils.copyProperties(spaceUserEditRequest, spaceUser);
        // 数据校验
        spaceUserService.validSpaceUser(spaceUser, false);
        // 判断是否存在
        long id = spaceUserEditRequest.getId();
        SpaceUser oldSpaceUser = spaceUserService.getById(id);
        ThrowUtils.throwIf(oldSpaceUser == null, ErrorCode.NOT_FOUND_ERROR);
        // 校验当前用户是否为该空间管理员
        User loginUser = userService.getLoginUser(request);
        checkSpaceManagePermission(oldSpaceUser.getSpaceId(), loginUser);
        // 不能修改自己的角色,防止管理员把自己降级后团队空间无人管理
        if (oldSpaceUser.getUserId().equals(loginUser.getId())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "不能修改自己的角色");
        }
        // 不能修改其他管理员的角色,管理员之间平级,防止互相修改权限
        if (SpaceRoleEnum.ADMIN.getValue().equals(oldSpaceUser.getSpaceRole())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "不能修改其他管理员的角色");
        }
        // 操作数据库
        boolean result = spaceUserService.updateById(spaceUser);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(true);
    }

    /**
     * 查询我加入的团队空间列表
     */
    @PostMapping("/list/my")
    public BaseResponse<List<SpaceUserVO>> listMyTeamSpace(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        SpaceUserQueryRequest spaceUserQueryRequest = new SpaceUserQueryRequest();
        spaceUserQueryRequest.setUserId(loginUser.getId());
        List<SpaceUser> spaceUserList = spaceUserService.list(
                spaceUserService.getQueryWrapper(spaceUserQueryRequest)
        );
        return ResultUtils.success(spaceUserService.getSpaceUserVOList(spaceUserList));
    }
}
