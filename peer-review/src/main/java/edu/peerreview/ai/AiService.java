package edu.peerreview.ai;

import edu.peerreview.AiException;
import edu.peerreview.config.AppConfig;
import edu.peerreview.model.Assignment;
import edu.peerreview.model.RubricItem;
import edu.peerreview.model.Submission;
import edu.peerreview.util.AppLogger;

/**
 * AI 辅助评审（参考意见，不替代人工打分）。
 * <p>
 * 设计约束：
 * <ul>
 *   <li>本类没有任何 DAO 依赖，AI 输出不可能被写入数据库；</li>
 *   <li>提示词明确要求模型“不打分、不替学生写评语”；</li>
 *   <li>调用失败抛 AiException，由界面提示，不影响人工互评流程。</li>
 * </ul>
 */
public final class AiService {

    static final String SYSTEM_PROMPT =
            "你是一名课堂同伴互评助手。你的意见仅供学生评审人参考，最终打分权与评语由学生本人掌握。"
            + "请严格依据给定的评分细则，对作业文本给出具体的优点、不足与改进建议。"
            + "不要给出任何分数，不要替学生撰写最终评语，不要捏造作业中不存在的内容。";

    private final AiClient client;

    private AiService(AiClient client) {
        this.client = client;
    }

    /** 根据配置创建：启用且配置了 key 用真实接口，否则离线模拟。 */
    public static AiService fromConfig(AppConfig cfg) {
        boolean enabled = cfg.getBoolean("ai.enabled", false);
        String key = cfg.get("ai.api-key", "");
        if (enabled && !key.isBlank()) {
            return new AiService(new OpenAiCompatibleClient(cfg.get("ai.base-url", "https://api.openai.com/v1"),
                    key, cfg.get("ai.model", "gpt-4o-mini"), cfg.getInt("ai.timeout-seconds", 30)));
        }
        return new AiService(new MockAiClient());
    }

    public AiClient client() { return client; }

    /** 生成参考意见（网络调用，应在后台线程执行）。 */
    public String referenceOpinion(Assignment a, Submission s) throws AiException {
        String prompt = buildPrompt(a, s);
        AppLogger.getInstance().info("请求 AI 参考意见：作业=" + a.title() + " 提交#" + s.id() + " 客户端=" + client.name());
        String out = client.complete(SYSTEM_PROMPT, prompt);
        AppLogger.getInstance().info("AI 参考意见已返回：" + out.length() + " 字");
        return out;
    }

    /** 组装提示词（纯函数，便于测试）。 */
    static String buildPrompt(Assignment a, Submission s) {
        StringBuilder sb = new StringBuilder();
        sb.append("作业名称：").append(a.title()).append('\n');
        if (a.description() != null && !a.description().isBlank()) sb.append("作业要求：").append(a.description()).append('\n');
        sb.append("评分细则（学生将按这些维度打分，你只需逐条给出参考意见）：\n");
        int i = 1;
        for (RubricItem r : a.rubricItems()) {
            sb.append(i++).append(". ").append(r.name())
              .append("（权重 ").append(trim(r.weight())).append("%，分值区间 ").append(trim(r.minScore())).append('~').append(trim(r.maxScore()));
            if (r.description() != null && !r.description().isBlank()) sb.append("；").append(r.description());
            sb.append("）\n");
        }
        sb.append("\n作业内容：\n<<<\n").append(s.content()).append("\n>>>\n\n");
        sb.append("请按评分细则逐条给出参考意见（每条 2~4 句，先说优点再说不足与改进建议），最后给一段总体建议。不要打分。");
        return sb.toString();
    }

    private static String trim(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }
}
