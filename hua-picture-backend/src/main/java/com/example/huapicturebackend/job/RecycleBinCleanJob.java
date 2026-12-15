package com.example.huapicturebackend.job;

import com.example.huapicturebackend.service.PictureService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;

/**
 * 回收站定时清理任务
 * <p>
 * 每天凌晨 4 点执行,彻底清理删除超过 7 天的回收站图片(物理删除 + 清理 COS 对象)。
 */
@Component
@Slf4j
public class RecycleBinCleanJob {

    @Resource
    private PictureService pictureService;

    @Scheduled(cron = "0 0 4 * * ?")
    public void cleanRecycleBin() {
        log.info("开始执行回收站定时清理");
        try {
            pictureService.cleanExpiredRecyclePictures();
        } catch (Exception e) {
            // 任务失败不阻断,下个周期继续
            log.error("回收站定时清理失败", e);
        }
        log.info("回收站定时清理结束");
    }
}
