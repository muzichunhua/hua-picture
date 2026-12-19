package com.example.huapicturebackend.controller;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.servlet.JakartaServletUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.huapicturebackend.annotation.AuthCheck;
import com.example.huapicturebackend.common.BaseResponse;
import com.example.huapicturebackend.common.DeleteRequest;
import com.example.huapicturebackend.common.ResultUtils;
import com.example.huapicturebackend.constant.UserConstant;
import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.exception.ThrowUtils;
import com.example.huapicturebackend.model.dto.user.*;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.model.vo.CaptchaVO;
import com.example.huapicturebackend.model.vo.LoginUserVO;
import com.example.huapicturebackend.model.vo.UserVO;
import com.example.huapicturebackend.service.CaptchaService;
import com.example.huapicturebackend.service.EmailCodeService;
import com.example.huapicturebackend.service.UserService;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;

@RestController
@RequestMapping("/user")
public class UserController {

    @Resource
    private UserService userService;

    @Resource
    private CaptchaService captchaService;

    @Resource
    private EmailCodeService emailCodeService;

    /**
     * 获取图形验证码(注册用)
     */
    @GetMapping("/captcha")
    public BaseResponse<CaptchaVO> getCaptcha() {
        return ResultUtils.success(captchaService.getCaptcha());
    }

    /**
     * 发送邮箱验证码(注册主通道)
     * <p>内置防刷:图形验证码(人机验证) + 60 秒冷却 + 每日上限
     */
    @PostMapping("/email/code")
    public BaseResponse<Boolean> sendEmailCode(@RequestBody SendEmailCodeRequest sendEmailCodeRequest,
                                               HttpServletRequest request) {
        ThrowUtils.throwIf(sendEmailCodeRequest == null, ErrorCode.PARAMS_ERROR);
        String email = sendEmailCodeRequest.getEmail();
        // 不在发送阶段提示"邮箱已注册",避免匿名用户借此枚举已注册邮箱;
        // 已注册邮箱的拦截放在注册接口的验证码校验之后。
        String userIp = JakartaServletUtil.getClientIP(request);
        emailCodeService.sendEmailCode(email, sendEmailCodeRequest.getCaptchaId(),
                sendEmailCodeRequest.getCaptchaCode(), userIp);
        return ResultUtils.success(true);
    }

    /**
     * 注册
     */
    @PostMapping("/register")
       public BaseResponse<Long> userRegister(@RequestBody UserRegisterRequest userRegisterRequest,
                                              HttpServletRequest request) {
        ThrowUtils.throwIf(userRegisterRequest==null, ErrorCode.PARAMS_ERROR);
        String userAccount = userRegisterRequest.getUserAccount();
        String userPassword = userRegisterRequest.getUserPassword();
        String checkPassword = userRegisterRequest.getCheckPassword();
        String email = userRegisterRequest.getEmail();
        String code = userRegisterRequest.getCode();
        String userIp = JakartaServletUtil.getClientIP(request);
        long result = userService.userRegister(userAccount, userPassword, checkPassword,
                email, code, userIp);
        return ResultUtils.success(result);

    }
    /**
     * 登录
     */
    @PostMapping("/login")
    public BaseResponse<LoginUserVO> userLogin(@RequestBody UserLoginRequest userLoginRequest, HttpServletRequest request) {
        ThrowUtils.throwIf(userLoginRequest==null, ErrorCode.PARAMS_ERROR);
        String userAccount = userLoginRequest.getUserAccount();
        String userPassword = userLoginRequest.getUserPassword();
        LoginUserVO loginUserVO = userService.userLogin(userAccount, userPassword,
                userLoginRequest.getCaptchaId(), userLoginRequest.getCaptchaCode(), request);
        return ResultUtils.success(loginUserVO);
    }
    /**
     * 获取登录用户
     */
    @GetMapping("/get/login")
    public BaseResponse<LoginUserVO> getLoginUser(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(userService.getLoginUserVO(loginUser));
    }
    /**
     * 退出登录
     */
    @PostMapping("/logout")
    public BaseResponse<Boolean> userLogout(HttpServletRequest request) {
        ThrowUtils.throwIf(request==null, ErrorCode.PARAMS_ERROR);
        boolean result = userService.userLogout(request);
        return ResultUtils.success(result);
    }
    /**
     * 添加用户
     */
    @PostMapping("/add")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Long> userAdd(@RequestBody UserAddRequest userAddRequest) {
        ThrowUtils.throwIf(userAddRequest==null, ErrorCode.PARAMS_ERROR);
        User user = new User();
        BeanUtil.copyProperties(userAddRequest, user);
        // 默认密码
        final String DEFAULT_PASSWORD = "123456";
         String encryptPassword = userService.getEncryptPassword(DEFAULT_PASSWORD);
         user.setUserPassword(encryptPassword);
         // 保存用户
         boolean result = userService.save(user);
         ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(user.getId());
    }
    /**
     * 根据用户ID获取用户信息(管理员权限)
     */
    @GetMapping("/get")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<User> getUserById(@RequestParam("id") long id) {
        ThrowUtils.throwIf(id<=0, ErrorCode.PARAMS_ERROR);
        User user = userService.getById(id);
        ThrowUtils.throwIf(user==null, ErrorCode.NOT_FOUND_ERROR);
        return ResultUtils.success(user);
    }
    /**
     * 根据id获取包装类(必须登录,不对外匿名开放)
     * <p>
     * 仅返回公开展示字段,不暴露账号、角色、手机号、邮箱等敏感信息。
     */
    @GetMapping("/get/vo")
    public BaseResponse<UserVO> getUserVOById(@RequestParam("id") long id, HttpServletRequest request) {
        // 要求登录: 匿名请求直接返回未登录,避免枚举站内用户账号与角色
        userService.getLoginUser(request);
        ThrowUtils.throwIf(id <= 0, ErrorCode.PARAMS_ERROR);
        User user = userService.getById(id);
        ThrowUtils.throwIf(user == null, ErrorCode.NOT_FOUND_ERROR);
        return ResultUtils.success(userService.getPublicUserVO(user));
    }

    /**
     * 删除用户
     */
    @PostMapping("/delete")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> userDelete(@RequestBody DeleteRequest deleteRequest, HttpServletRequest request) {
        if (deleteRequest==null || deleteRequest.getId()==null || deleteRequest.getId()<=0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        long id = deleteRequest.getId();
        // 不能删除自己
        User loginUser = userService.getLoginUser(request);
        ThrowUtils.throwIf(loginUser.getId().equals(id), ErrorCode.OPERATION_ERROR, "不能删除自己");
        // 不能删除其他管理员(管理员之间平权互不干涉)
        User targetUser = userService.getById(id);
        ThrowUtils.throwIf(targetUser==null, ErrorCode.NOT_FOUND_ERROR);
        ThrowUtils.throwIf(UserConstant.ADMIN_ROLE.equals(targetUser.getUserRole()),
                ErrorCode.OPERATION_ERROR, "不能删除管理员");
        boolean result = userService.removeById(id);
        if (!result) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR);
        }
        return ResultUtils.success(true);
    }

    /**
     * 更新用户(管理员可更新任意用户,普通用户只能更新自己)
     */
    @PostMapping("/update")
    public BaseResponse<Boolean> userUpdate(@RequestBody UserUpdateRequest userUpdateRequest, HttpServletRequest request) {
        if (userUpdateRequest==null || userUpdateRequest.getId()==null || userUpdateRequest.getId()<=0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User loginUser = userService.getLoginUser(request);
        User targetUser = userService.getById(userUpdateRequest.getId());
        ThrowUtils.throwIf(targetUser==null, ErrorCode.NOT_FOUND_ERROR);
        boolean isAdmin = UserConstant.ADMIN_ROLE.equals(loginUser.getUserRole());
        // 权限:管理员可更新任意用户;普通用户只能更新自己
        ThrowUtils.throwIf(!isAdmin && !targetUser.getId().equals(loginUser.getId()),
                ErrorCode.NO_AUTH_ERROR);
        // 管理员之间完全互不干涉:不能修改其他管理员(自己除外)
        ThrowUtils.throwIf(isAdmin && UserConstant.ADMIN_ROLE.equals(targetUser.getUserRole())
                        && !targetUser.getId().equals(loginUser.getId()),
                ErrorCode.OPERATION_ERROR, "不能修改其他管理员");
        // 角色保护:管理员角色(含自己)不可改;普通用户不可改任何角色(防止提权)、不可改账号
        if (UserConstant.ADMIN_ROLE.equals(targetUser.getUserRole())) {
            String newRole = userUpdateRequest.getUserRole();
            ThrowUtils.throwIf(newRole != null && !newRole.equals(targetUser.getUserRole()),
                    ErrorCode.OPERATION_ERROR, "不能修改管理员的角色");
            userUpdateRequest.setUserRole(targetUser.getUserRole());
        } else if (!isAdmin) {
            ThrowUtils.throwIf(userUpdateRequest.getUserRole() != null
                            && !userUpdateRequest.getUserRole().equals(targetUser.getUserRole()),
                    ErrorCode.OPERATION_ERROR, "不能修改角色");
            userUpdateRequest.setUserRole(targetUser.getUserRole());
            userUpdateRequest.setUserAccount(targetUser.getUserAccount());
        } else if (userUpdateRequest.getUserRole() == null) {
            // 管理员修改普通用户:未传角色时保持原角色
            userUpdateRequest.setUserRole(targetUser.getUserRole());
        }
        User user = new User();
        BeanUtil.copyProperties(userUpdateRequest, user);
        boolean result = userService.updateById(user);
        if (!result) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR);
        }
        return ResultUtils.success(true);
    }

    /**
     * 分页查询用户
     */
    @PostMapping("/list/page/vo")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Page<UserVO>> ListUserVOByPage(@RequestBody UserQueryRequest userQueryRequest) {
       ThrowUtils.throwIf(userQueryRequest==null, ErrorCode.PARAMS_ERROR);
       long pageNum = userQueryRequest.getPageNum();
       long pageSize = userQueryRequest.getPageSize();
        Page<User> userPage = userService.page(new Page<>(pageNum, pageSize),userService.getQueryWrapper(userQueryRequest));
        Page<UserVO> userVOPage = new Page<>(pageNum, pageSize,userPage.getTotal());
        List<UserVO> userVOList = userService.getUserVOList(userPage.getRecords());
        userVOPage.setRecords(userVOList);
        return ResultUtils.success(userVOPage);
    }
}

