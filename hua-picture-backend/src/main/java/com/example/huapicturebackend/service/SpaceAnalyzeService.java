package com.example.huapicturebackend.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.huapicturebackend.model.dto.space.analyze.SpaceCategoryAnalyzeRequest;
import com.example.huapicturebackend.model.dto.space.analyze.SpaceRankAnalyzeRequest;
import com.example.huapicturebackend.model.dto.space.analyze.SpaceSizeAnalyzeRequest;
import com.example.huapicturebackend.model.dto.space.analyze.SpaceTagAnalyzeRequest;
import com.example.huapicturebackend.model.dto.space.analyze.SpaceUsageAnalyzeRequest;
import com.example.huapicturebackend.model.dto.space.analyze.SpaceUserAnalyzeRequest;
import com.example.huapicturebackend.model.entity.Space;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.model.vo.space.analyze.SpaceCategoryAnalyzeResponse;
import com.example.huapicturebackend.model.vo.space.analyze.SpaceSizeAnalyzeResponse;
import com.example.huapicturebackend.model.vo.space.analyze.SpaceTagAnalyzeResponse;
import com.example.huapicturebackend.model.vo.space.analyze.SpaceUsageAnalyzeResponse;
import com.example.huapicturebackend.model.vo.space.analyze.SpaceUserAnalyzeResponse;

import java.util.List;

/**
* @author TR
* @description 空间分析Service
* @createDate 2026-11-04
*/
public interface SpaceAnalyzeService extends IService<Space> {

    /**
     * 获取空间资源使用分析
     */
    SpaceUsageAnalyzeResponse getSpaceUsageAnalyze(SpaceUsageAnalyzeRequest spaceUsageAnalyzeRequest, User loginUser);

    /**
     * 获取空间图片分类分析
     */
    List<SpaceCategoryAnalyzeResponse> getSpaceCategoryAnalyze(SpaceCategoryAnalyzeRequest spaceCategoryAnalyzeRequest, User loginUser);

    /**
     * 获取空间图片标签分析
     */
    List<SpaceTagAnalyzeResponse> getSpaceTagAnalyze(SpaceTagAnalyzeRequest spaceTagAnalyzeRequest, User loginUser);

    /**
     * 获取空间图片大小分析
     */
    List<SpaceSizeAnalyzeResponse> getSpaceSizeAnalyze(SpaceSizeAnalyzeRequest spaceSizeAnalyzeRequest, User loginUser);

    /**
     * 获取空间用户上传行为分析
     */
    List<SpaceUserAnalyzeResponse> getSpaceUserAnalyze(SpaceUserAnalyzeRequest spaceUserAnalyzeRequest, User loginUser);

    /**
     * 获取空间使用排行分析(仅管理员)
     */
    List<Space> getSpaceRankAnalyze(SpaceRankAnalyzeRequest spaceRankAnalyzeRequest, User loginUser);
}
