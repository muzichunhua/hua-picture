package com.example.huapicturebackend.model.vo;

import cn.hutool.json.JSONUtil;
import com.example.huapicturebackend.model.entity.Picture;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Data
public class PictureVO implements Serializable {

    /**
     * id
     */
    private Long id;

    /**
     * 图片 url
     */
    private String url;

    /**
     * 列表缩略图 url(上传时由数据万象生成,老图可能无变体,前端需回退 url)
     */
    private String thumbUrl;

    /**
     * 图片名称
     */
    private String name;

    /**
     * 简介
     */
    private String introduction;

    /**
     * 标签
     */
    private List<String> tags;

    /**
     * 分类
     */
    private String category;

    /**
     * 文件体积
     */
    private Long picSize;

    /**
     * 图片宽度
     */
    private Integer picWidth;

    /**
     * 图片高度
     */
    private Integer picHeight;

    /**
     * 图片比例
     */
    private Double picScale;

    /**
     * 图片格式
     */
    private String picFormat;

    /**
     * 用户 id
     */
    private Long userId;

    /**
     * 空间 id(为空表示公共空间)
     */
    private Long spaceId;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 编辑时间
     */
    private Date editTime;

    /**
     * 更新时间
     */
    private Date updateTime;

    /**
     * 审核状态:0-待审核; 1-通过; 2-拒绝
     */
    private Integer reviewStatus;

    /**
     * 审核信息
     */
    private String reviewMessage;

    /**
     * 点赞数
     */
    private Long likeCount;

    /**
     * 收藏数
     */
    private Long favoriteCount;

    /**
     * 当前登录用户是否已点赞
     */
    private Boolean liked;

    /**
     * 当前登录用户是否已收藏
     */
    private Boolean favorited;

    /**
     * 创建用户信息
     */
    private UserVO user;

    /**
     * 当前用户对该图片的权限列表
     */
    private List<String> permissionList = new ArrayList<>();

    private static final long serialVersionUID = 1L;

    /**
     * 封装类转对象
     */
    public static Picture voToObj(PictureVO pictureVO) {
        if (pictureVO == null) {
            return null;
        }
        Picture picture = new Picture();
        BeanUtils.copyProperties(pictureVO, picture);
        // 类型不同，需要转换
        picture.setTags(JSONUtil.toJsonStr(pictureVO.getTags()));
        return picture;
    }

    /**
     * 对象转封装类
     */
    public static PictureVO objToVo(Picture picture) {
        if (picture == null) {
            return null;
        }
        PictureVO pictureVO = new PictureVO();
        BeanUtils.copyProperties(picture, pictureVO);
        // 类型不同，需要转换
        pictureVO.setTags(JSONUtil.toList(picture.getTags(), String.class));
        // 列表缩略图:与上传时数据万象生成的 _thumb.webp 规则一致(老图无变体由前端回退)
        pictureVO.setThumbUrl(buildThumbUrl(picture.getUrl()));
        pictureVO.setLikeCount(0L);
        pictureVO.setFavoriteCount(0L);
        pictureVO.setLiked(false);
        pictureVO.setFavorited(false);
        return pictureVO;
    }

    /**
     * 根据原图 url 推导缩略图 url:同路径,扩展名换成 _thumb.webp
     */
    public static String buildThumbUrl(String url) {
        if (url == null || url.isEmpty()) {
            return url;
        }
        int dotIndex = url.lastIndexOf('.');
        int slashIndex = url.lastIndexOf('/');
        if (dotIndex < 0 || dotIndex < slashIndex) {
            return url;
        }
        return url.substring(0, dotIndex) + "_thumb.webp";
    }
}
