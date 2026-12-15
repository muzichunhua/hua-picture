package com.example.huapicturebackend.constant;

/**
 * 用户常量
 */

public interface UserConstant {
     /**
      * 用户登入状态(session 键)
      */
     String IS_LOGIN = "isLogin";

     /**
      * 用户登录态键(Sa-Token 会话键)
      */
     String USER_LOGIN_STATE = "user_login";

     /**
      * 默认用户角色：user
      */
     String DEFAULT_ROLE = "user";

     /**
      * 管理员角色：admin
      */
     String ADMIN_ROLE = "admin";


}
