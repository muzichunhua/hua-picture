package cn.dev33.satoken.dao;

import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.session.SaTerminalInfo;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Sa-Token 1.39.x 版本 sa-token-redis-jackson 写入 Redis 的 Session 类型别名。
 * <p>
 * 1.41+ 起 Sa-Token 重构了序列化模块, 该类已从官方 jar 移除, 但 Redis 里之前登录用户的
 * Session JSON 中仍带着 "@class":"cn.dev33.satoken.dao.SaSessionForJacksonCustomized",
 * 导致 1.44.0 反序列化时报 InvalidTypeIdException。
 * <p>
 * 这个空子类只用于兼容读取旧 Session 数据, 不参与新数据写入(新写入是 SaSession 本身)。
 * 等旧 token 自然过期(当前配置 30 天)或手动清理 Redis 里的 satoken:* 之后即可删除。
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class SaSessionForJacksonCustomized extends SaSession {

    private static final long serialVersionUID = -7852311037327718900L;

    public SaSessionForJacksonCustomized() {
        super();
    }

    public SaSessionForJacksonCustomized(String id) {
        super(id);
    }

    /**
     * 兼容 1.39.x 的旧字段 tokenSignList: 旧 Session 里没有新版的 terminalList,
     * 反序列化时 terminalList 为 null, 1.44 的 addTerminal/terminalListCopy 会 NPE。
     */
    public List<SaTerminalInfo> getTerminalList() {
        List<SaTerminalInfo> list = super.getTerminalList();
        if (list == null) {
            list = new ArrayList<>();
            super.setTerminalList(list);
        }
        return list;
    }
}
