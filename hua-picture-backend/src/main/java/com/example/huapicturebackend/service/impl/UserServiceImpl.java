package com.example.huapicturebackend.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.huapicturebackend.constant.UserConstant;
import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.exception.ThrowUtils;
import com.example.huapicturebackend.manager.auth.StpKit;
import com.example.huapicturebackend.model.dto.user.UserQueryRequest;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.model.enums.UserRoleEnum;
import com.example.huapicturebackend.model.vo.LoginUserVO;
import com.example.huapicturebackend.model.vo.UserVO;
import com.example.huapicturebackend.service.UserService;
import com.example.huapicturebackend.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
* @author TR
* @description 针对表【user(用户)】的数据库操作Service实现
* @createDate 2026-10-19 14:29:18
*/
@Service
@Slf4j
public class UserServiceImpl extends ServiceImpl<UserMapper, User>
    implements UserService{

    /**
     * 允许排序的字段白名单,防止 sortField 直接拼接进 SQL 造成注入
     */
    private static final List<String> ALLOWED_SORT_FIELDS = Arrays.asList(
            "id", "userAccount", "userName", "userAvatar", "userProfile",
            "userRole", "createTime", "editTime", "updateTime");

    /**
     * 用户注册
     * @param userAccount 用户账号
     * @param userPassword 用户密码
     * @param checkPassword 确认密码
     * @return 注册结果，0：失败，1：成功
     */
    @Override
    public long userRegister(String userAccount, String userPassword, String checkPassword) {
        // 校验参数
        if(StrUtil.hasBlank(userAccount,userPassword,checkPassword)){
            throw new BusinessException(ErrorCode.PARAMS_ERROR,"参数不能为空");
        }
        if (userAccount.length() < 1 || userAccount.length() > 16){
            throw new BusinessException(ErrorCode.PARAMS_ERROR,"账号长度必须在1-16之间");
        }
        if (userPassword.length() < 6 || userPassword.length() > 16){
            throw new BusinessException(ErrorCode.PARAMS_ERROR,"密码长度必须在6-16之间");
        }
        if (!userPassword.equals(checkPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "两次输入密码不一致");
        }
        //用户账号是否存在
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userAccount", userAccount);
        long count = baseMapper.selectCount(queryWrapper);
        if (count > 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "账号已存在");
        }

        //加密密码
        String encryptPassword = getEncryptPassword(userPassword);
        // 保存用户
        User user = new User();
        user.setUserAccount(userAccount);
        user.setUserPassword(encryptPassword);
        // 默认昵称与账号一致,用户可在个人中心修改
        user.setUserName(userAccount);
        user.setUserRole(UserRoleEnum.USER.getValue());
        boolean saveResult = this.save(user);
        if (!saveResult) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "注册失败");
        }
        return user.getId();
    }


    @Override
    public User getLoginUser(HttpServletRequest request) {
        //判断用户是否登录
        Object loginUser = request.getSession().getAttribute(UserConstant.IS_LOGIN);
        User currentUser = (User) loginUser;
        if (currentUser == null || currentUser.getId() == null || currentUser.getId() <= 0) {
            log.info("用户未登录");
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }
        Long userId = currentUser.getId();
        currentUser = this.getById(userId);
        if (currentUser == null) {
            log.info("用户不存在");
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);

        }
        return currentUser;

    }

    @Override
    public boolean userLogout(HttpServletRequest request) {
        //判断用户是否登录
        Object loginUser = request.getSession().getAttribute(UserConstant.IS_LOGIN);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR);
        }
        // 标记登录状态为false
        request.getSession().removeAttribute(UserConstant.IS_LOGIN);
        // 清除 Sa-Token 登录态
        StpKit.SPACE.logout();
        return true;
    }

    /**
     * 用户登录
     * @param userAccount 用户账号
     * @param userPassword 用户密码
     * @return 登录结果，0：失败，1：成功
     */
    @Override
    public LoginUserVO userLogin(String userAccount, String userPassword, HttpServletRequest request) {
        // 校验参数
        if(StrUtil.hasBlank(userAccount,userPassword)){
            throw new BusinessException(ErrorCode.PARAMS_ERROR,"参数不能为空");
        }
        if (userAccount.length() < 1 || userAccount.length() > 16){
            throw new BusinessException(ErrorCode.PARAMS_ERROR,"账号账号长度必须在6-16之间");
        }
        if (userPassword.length() < 6 || userPassword.length() > 16){
            throw new BusinessException(ErrorCode.PARAMS_ERROR,"密码密码长度必须在6-16之间");
        }
        //加密密码
        String encryptPassword = getEncryptPassword(userPassword);
        // 校验密码是否正确
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userAccount", userAccount);
        queryWrapper.eq("userPassword", encryptPassword);
        User user = this.baseMapper.selectOne(queryWrapper);
        if (user == null) {
            log.info("账号或密码错误");
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "账号或密码错误");
        }
        // 标记登录状态
        request.getSession().setAttribute(UserConstant.IS_LOGIN, user);
        // 记录用户登录态到 Sa-Token,便于空间鉴权时使用
        // (注意保证该用户信息与 Session 中的信息过期时间一致)
        StpKit.SPACE.login(user.getId());
        StpKit.SPACE.getSession().set(UserConstant.USER_LOGIN_STATE, user);

        return this.getLoginUserVO(user);
    }





     /**
     * 获取登录用户VO
     * @param user 用户
     * @return 登录用户VO
     */
    @Override
    public LoginUserVO getLoginUserVO(User user) {
        //校验用户是否存在
        if (user == null) {
            return null;
        }
        LoginUserVO loginUserVO = new LoginUserVO();
        BeanUtil.copyProperties(user, loginUserVO);
        return loginUserVO;
    }

    @Override
    public UserVO getUserVO(User user) {
        if (user == null) {
            return null;
        }
        UserVO userVO = new UserVO();
        BeanUtil.copyProperties(user, userVO);
        return userVO;
    }

    /**
     * 获取脱敏用户VO列表
     * @param users 用户列表
     * @return 用户VO列表
     */
    @Override
    public List<UserVO> getUserVOList(List<User> users) {
        if (CollUtil.isEmpty(users)) {
            return new ArrayList<>();
        }
        return users.stream().map(this::getUserVO).collect(Collectors.toList());
    }

    @Override
    public QueryWrapper<User> getQueryWrapper(UserQueryRequest userQueryRequest) {
        if (userQueryRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数不能为空");
        }
        Long id = userQueryRequest.getId();
        String userName = userQueryRequest.getUserName();
        String userAccount = userQueryRequest.getUserAccount();
        String userProfile = userQueryRequest.getUserProfile();
        String userRole = userQueryRequest.getUserRole();
        int pageNum = userQueryRequest.getPageNum();
        int pageSize = userQueryRequest.getPageSize();
        String sortField = userQueryRequest.getSortField();
        String sortOrder = userQueryRequest.getSortOrder();
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq(ObjUtil.isNotNull(id), "id", id);
        queryWrapper.like(StrUtil.isNotBlank(userName), "userName", userName);
        queryWrapper.like(StrUtil.isNotBlank(userAccount), "userAccount", userAccount);
        queryWrapper.like(StrUtil.isNotBlank(userProfile), "userProfile", userProfile);
        queryWrapper.eq(StrUtil.isNotBlank(userRole), "userRole", userRole);
        // 排序:仅允许白名单字段参与排序,防止 SQL 注入
        if (StrUtil.isNotBlank(sortField)) {
            ThrowUtils.throwIf(!ALLOWED_SORT_FIELDS.contains(sortField),
                    ErrorCode.PARAMS_ERROR, "不支持的排序字段: " + sortField);
            // ascend 或未传时升序,descend 降序
            queryWrapper.orderBy(true, !"descend".equals(sortOrder), sortField);
        }

        return queryWrapper;
    }

    /**
     * 加密用户密码
     * @param userPassword 用户密码
     * @return 加密后的密码
     */
    public String getEncryptPassword(String userPassword){
        //加盐
        final String salt = "lihua";
        return DigestUtils.md5DigestAsHex((userPassword + salt).getBytes());
    }


    @Override
    public boolean isAdmin(User user) {
        return user != null && UserRoleEnum.ADMIN.getValue().equals(user.getUserRole());
    }

}





