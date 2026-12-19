package com.example.huapicturebackend.satoken;

import cn.dev33.satoken.json.SaJsonTemplateForJackson;
import cn.dev33.satoken.session.SaSession;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证升级 Sa-Token 1.44.0 后, 仍能反序列化 1.39.x 写入 Redis 的旧 Session 数据
 * (根因: 旧数据里的 @class 为 cn.dev33.satoken.dao.SaSessionForJacksonCustomized,
 *  1.44 已删除该类, 需要兼容子类兜底)
 */
class SaTokenLegacySessionCompatibilityTest {

    @Test
    void shouldDeserializeLegacySessionJson() {
        // 1.39.x sa-token-redis-jackson 写入 Redis 的 Session JSON 形状
        String legacyJson = "{\"@class\":\"cn.dev33.satoken.dao.SaSessionForJacksonCustomized\"," +
                "\"id\":\"satoken:login:session:1\"," +
                "\"type\":\"Account-Session\"," +
                "\"loginType\":\"login\"," +
                "\"loginId\":1," +
                "\"token\":\"abc-token\"," +
                "\"createTime\":1710000000000," +
                "\"dataMap\":{\"@class\":\"java.util.concurrent.ConcurrentHashMap\",\"satoken\":\"login:token:abc-token\"}," +
                "\"tokenSignList\":[\"java.util.Vector\",[]]}";

        SaJsonTemplateForJackson template = new SaJsonTemplateForJackson();
        SaSession session = template.jsonToObject(legacyJson, SaSession.class);

        assertNotNull(session);
        assertTrue(session.getClass().getName().endsWith("SaSessionForJacksonCustomized"));
        assertEquals("satoken:login:session:1", session.getId());
        assertEquals("Account-Session", session.getType());
        assertEquals("abc-token", session.getToken());
        assertNotNull(session.getDataMap());
        assertEquals("login:token:abc-token", session.getDataMap().get("satoken"));
        // 新版本的 terminalList 在旧 JSON 中不存在, 应保持默认的空集合而不是 null
        assertNotNull(session.getTerminalList());
    }
}
