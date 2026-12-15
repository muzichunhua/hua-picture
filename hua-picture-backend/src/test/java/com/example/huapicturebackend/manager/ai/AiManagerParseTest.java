package com.example.huapicturebackend.manager.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AiManager 解析逻辑单元测试
 * <p>
 * 这些用例覆盖的都是真实会遇到的情况:模型输出并不可靠,
 * 会包代码块、会加寒暄、会给出奇怪的 tags 格式。
 * 不依赖网络,纯解析测试,可以随时跑。
 */
class AiManagerParseTest {

    private final AiManager aiManager = new AiManager();

    @Test
    void parse_plainJson_shouldWork() {
        String content = "{\"name\":\"霞落礁湾\",\"category\":\"生活\",\"tags\":[\"海边\",\"落日\",\"风光\"],\"introduction\":\"傍晚海面的落日余晖。\"}";
        PictureTagResult result = aiManager.parseTagResult(content);
        assertEquals("霞落礁湾", result.getName());
        assertEquals("生活", result.getCategory());
        assertEquals(3, result.getTags().size());
        assertEquals("海边", result.getTags().get(0));
        assertEquals("傍晚海面的落日余晖。", result.getIntroduction());
    }

    @Test
    void parse_markdownWrapped_shouldWork() {
        String content = "```json\n{\"name\":\"晨雾\",\"category\":\"艺术\",\"tags\":[\"雾\",\"清晨\"],\"introduction\":\"浓雾中的树林。\"}\n```";
        PictureTagResult result = aiManager.parseTagResult(content);
        assertEquals("晨雾", result.getName());
        assertEquals(2, result.getTags().size());
    }

    @Test
    void parse_withChatterAround_shouldWork() {
        String content = "好的,我观察这张图片后得到以下信息:\n{\"name\":\"山间小路\",\"category\":\"素材\",\"tags\":[\"山路\"],\"introduction\":\"一条蜿蜒的山路。\"}\n希望有帮助!";
        PictureTagResult result = aiManager.parseTagResult(content);
        assertEquals("山间小路", result.getName());
        assertEquals("一条蜿蜒的山路。", result.getIntroduction());
    }

    @Test
    void parse_tagsAsCommaString_shouldWork() {
        String content = "{\"name\":\"测试\",\"tags\":\"海边, 落日 , 风光\",\"introduction\":\"简介\"}";
        PictureTagResult result = aiManager.parseTagResult(content);
        assertEquals(3, result.getTags().size());
        assertEquals("落日", result.getTags().get(1));
    }

    @Test
    void parse_emptyName_shouldBeNull() {
        String content = "{\"name\":\"\",\"category\":\"生活\",\"tags\":[],\"introduction\":\"\"}";
        PictureTagResult result = aiManager.parseTagResult(content);
        assertNull(result.getName());
        assertNull(result.getIntroduction());
        assertTrue(result.getTags().isEmpty());
    }

    @Test
    void parse_tooManyTags_shouldCapAtFive() {
        String content = "{\"tags\":[\"a\",\"b\",\"c\",\"d\",\"e\",\"f\",\"g\"],\"name\":\"x\"}";
        PictureTagResult result = aiManager.parseTagResult(content);
        assertEquals(5, result.getTags().size());
    }

    @Test
    void parse_noJson_shouldThrow() {
        assertThrows(IllegalStateException.class, () -> aiManager.parseTagResult("抱歉,我无法识别这张图片。"));
    }
}
