package edu.peerreview.ai;

import edu.peerreview.model.Assignment;
import edu.peerreview.model.RubricItem;
import edu.peerreview.model.Submission;

/**
 * 离线模拟客户端：未配置 API Key 时使用，根据字数 / 维度生成模板化参考意见。
 * 目的是让“AI 辅助”界面与流程在没有网络的机房也能演示；输出会明确标注为模拟。
 */
public final class MockAiClient implements AiClient {

    @Override
    public String name() { return "离线模拟（未配置 API Key）"; }

    @Override
    public String complete(String systemPrompt, String userPrompt) {
        return "【离线模拟 AI 意见 —— 未配置 ai.api-key，以下为基于规则生成的占位文本，仅供熟悉流程】\n\n"
                + "1. 完整性：请对照评分细则检查作业是否覆盖全部要求环节；\n"
                + "2. 规范性：关注结构、命名、注释与文档格式是否统一；\n"
                + "3. 创新性：指出你认为有独立思考或改进之处的内容，并给出可操作的建议。\n\n"
                + "提示：AI 意见只供参考，分数与评语必须由你本人给出。";
    }

    /** 供单元测试：根据作业文本长度给出简要描述。 */
    static String describe(Assignment a, Submission s) {
        StringBuilder sb = new StringBuilder("作业《").append(a.title()).append("》共 ")
                .append(s.content() == null ? 0 : s.content().length()).append(" 字；评分维度：");
        for (RubricItem r : a.rubricItems()) sb.append(r.name()).append('(').append(r.weight()).append("%) ");
        return sb.toString().trim();
    }
}
