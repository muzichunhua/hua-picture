package com.example.huapicturebackend.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.huapicturebackend.model.dto.user.UserQueryRequest;
import com.example.huapicturebackend.model.entity.User;
import com.baomidou.mybatisplus.extension.service.IService;
import com.example.huapicturebackend.model.vo.LoginUserVO;
import com.example.huapicturebackend.model.vo.UserVO;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;

/**
* @author TR
* @description 针对表【user(用户)】的数据库操作Service
* @createDate 2026-10-19 14:29:18
*/
public interface UserService extends IService<User> {

    /**
     * 用户注册(需先通过邮箱验证码校验,防暴力注册)
     * @param userAccount 用户账号
     * @param userPassword 用户密码
     * @param checkPassword 确认密码
     * @param email 邮箱
     * @param code 邮箱验证码
     * @param userIp 用户 IP(用于注册频率限制)
     * @return 注册结果，0：失败，1：成功
     */
    long userRegister(String userAccount, String userPassword, String checkPassword,
                      String email, String code, String userIp);
    /**
     * 获取登录用户
     * @param request 请求
     * @return
     */
    User getLoginUser(HttpServletRequest request);
    /**
     * 用户注销
     * @param request 请求
     * @return
     */
    boolean userLogout(HttpServletRequest request);
    /**
     * 用户登录(失败次数限制 + 图形验证码防暴破)
     * @param userAccount 用户账号
     * @param userPassword 用户密码
     * @param captchaId 图形验证码 id(连续失败达到阈值后必填)
     * @param captchaCode 图形验证码(连续失败达到阈值后必填)
     * @param request 请求
     * @return 登录结果
     */
    LoginUserVO userLogin(String userAccount, String userPassword,
                          String captchaId, String captchaCode, HttpServletRequest request);
    /**
     * 加密用户密码
     * @param userPassword 用户密码
     * @return 加密后的密码
     */
    String getEncryptPassword(String userPassword);

    /**
     * 获取登录用户VO
     * @param user 用户
     * @return 登录用户VO
     */
    LoginUserVO getLoginUserVO(User user);

    /**
     * 获取用户VO(仅公开展示字段,用于匿名/普通浏览场景)
     * @param user 用户
     * @return 用户VO
     */
    UserVO getPublicUserVO(User user);

    /**
     * 获取用户VO
     * @param user 用户
     * @return 用户VO
     */
    UserVO getUserVO(User user);

    /**
     * 获取用户VO列表
     * @param users 用户列表
     * @return 用户VO列表
     */
    List<UserVO> getUserVOList(List<User> users);

    /**
     * 获取查询条件
     * @param userQueryRequest 查询查询参数
     * @return 查询条件
     */
    QueryWrapper<User> getQueryWrapper(UserQueryRequest userQueryRequest);


    /**
     * 是否为管理员
     *
     * @param user
     * @return
     */
    boolean isAdmin(User user);



}
