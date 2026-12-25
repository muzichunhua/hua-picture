package com.example.huapicturebackend.common;

import lombok.Data;

/**
 * 分页请求
 */
@Data
public class PageRequest {

    /**
     * 每页条数上限,防止前端传入超大 pageSize 拖垮数据库
     */
    public static final int MAX_PAGE_SIZE = 50;

    /**
     * 当前页码
     */
    private int pageNum = 1;

    /**
     * 页面大小
     */
    private int pageSize = 10;

    /**
     * 排序字段
     */
    private String sortField;

    /**
     * 排序方向(默认升序)
     */
    private String sortOrder = "asc";

    /**
     * 归一化分页参数:pageNum >= 1,pageSize 限制在 1~MAX_PAGE_SIZE 之间。
     * 各 Service 构造 Page 前统一调用,避免非法分页参数打穿数据库。
     */
    public void normalizePageParams() {
        if (pageNum < 1) {
            pageNum = 1;
        }
        if (pageSize < 1) {
            pageSize = 1;
        }
        if (pageSize > MAX_PAGE_SIZE) {
            pageSize = MAX_PAGE_SIZE;
        }
    }
}
