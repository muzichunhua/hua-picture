package com.example.huapicturebackend.manager;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 图片列表 / 搜索缓存管理(本地 Caffeine + Redis)
 * <p>
 * 从 PictureController 抽出来,方便分类 / 标签等会批量改动图片数据的写操作统一清缓存。
 */
@Component
public class PictureCacheManager {

    /** 列表缓存 Redis key 前缀 */
    public static final String LIST_CACHE_PREFIX = "listPictureVOByPage:";

    /** 搜索结果缓存 key 前缀 */
    public static final String SEARCH_CACHE_PREFIX = "searchPictureVOByPage:";

    /** 搜索总数缓存 key 前缀 */
    public static final String SEARCH_TOTAL_PREFIX = "searchPictureTotal:";

    /** 搜索缓存 TTL(秒) */
    public static final long SEARCH_CACHE_SECONDS = 30;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 列表本地缓存(Caffeine)
     */
    private final Cache<String, String> LOCAL_CACHE =
            Caffeine.newBuilder().initialCapacity(1024)
                    .maximumSize(10000L)
                    // 缓存 5 分钟移除
                    .expireAfterWrite(java.time.Duration.ofMinutes(5))
                    .build();

    /**
     * 搜索结果本地缓存
     * <p>
     * 与列表缓存分开:搜索词组合近乎无限,若沿用 5 分钟 + 1 万条的上限会挤掉正常列表缓存。
     * 这里用更小的容量和更短的 TTL(30 秒),只吃掉"同一热词被反复搜"的重复流量,
     * 不追求长尾命中。
     */
    private final Cache<String, String> SEARCH_CACHE =
            Caffeine.newBuilder().initialCapacity(256)
                    .maximumSize(2000L)
                    .expireAfterWrite(java.time.Duration.ofSeconds(SEARCH_CACHE_SECONDS))
                    .build();

    public String getLocal(String key) {
        return LOCAL_CACHE.getIfPresent(key);
    }

    public void putLocal(String key, String value) {
        LOCAL_CACHE.put(key, value);
    }

    public String getSearch(String key) {
        return SEARCH_CACHE.getIfPresent(key);
    }

    public void putSearch(String key, String value) {
        SEARCH_CACHE.put(key, value);
    }

    /**
     * 清空图片列表缓存(本地 Caffeine + Redis)
     * <p>
     * 写操作(上传/编辑/更新/删除/审核)后调用,保证公开列表立即可见最新数据;
     * 缓存 key 前缀为 listPictureVOByPage:,用 SCAN 游标分批删除,
     * 避免 KEYS 命令在大 key 空间下阻塞 Redis。
     */
    public void clearListCache() {
        LOCAL_CACHE.invalidateAll();
        deleteByPattern(LIST_CACHE_PREFIX + "*");
    }

    /**
     * 清空搜索结果缓存(本地 Caffeine + Redis)
     */
    public void clearSearchCache() {
        SEARCH_CACHE.invalidateAll();
        deleteByPattern(SEARCH_CACHE_PREFIX + "*");
        deleteByPattern(SEARCH_TOTAL_PREFIX + "*");
    }

    /**
     * 清空全部图片缓存(分类/标签改名或删除导致批量图片数据变更时调用)
     */
    public void clearAll() {
        clearListCache();
        clearSearchCache();
    }

    private void deleteByPattern(String pattern) {
        Set<String> keys = scanKeys(pattern);
        if (!keys.isEmpty()) {
            stringRedisTemplate.delete(keys);
        }
    }

    /**
     * 用 SCAN 游标安全地扫描匹配的 key,避免 KEYS 的 O(N) 阻塞
     */
    private Set<String> scanKeys(String pattern) {
        Set<String> keys = new HashSet<>();
        try {
            ScanOptions options = ScanOptions.scanOptions().match(pattern).count(200).build();
            try (Cursor<String> cursor = stringRedisTemplate.scan(options)) {
                while (cursor.hasNext()) {
                    keys.add(cursor.next());
                }
            }
        } catch (Exception e) {
            // 扫描异常不影响业务(缓存最多多留一会儿,到 TTL 自动失效)
        }
        return keys;
    }
}
