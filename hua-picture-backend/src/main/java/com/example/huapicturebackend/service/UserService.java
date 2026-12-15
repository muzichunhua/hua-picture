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
     * 用户注册
     * @param userAccount 用户账号
     * @param userPassword 用户密码
     * @param checkPassword 确认密码
     * @return 注册结果，0：失败，1：成功
     */
    long userRegister(String userAccount,String userPassword,String checkPassword);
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
     * 用户登录
     * @param userAccount 用户账号
     * @param userPassword 用户密码
     * @return 登录结果，0：失败，1：成功
     */
    LoginUserVO userLogin(String userAccount, String userPassword, HttpServletRequest request);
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
