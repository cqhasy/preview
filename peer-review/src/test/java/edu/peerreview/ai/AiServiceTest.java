package edu.peerreview.ai;

import edu.peerreview.AiException;
import edu.peerreview.config.AppConfig;
import edu.peerreview.model.Assignment;
import edu.peerreview.model.RubricItem;
import edu.peerreview.model.Submission;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** AI 辅助模块测试：提示词组装、响应解析、无 Key 时退化为离线模拟。 */
class AiServiceTest {

    @TempDir
    Path dir;

    private final Assignment assignment = new Assignment(1, 1, "软件构造", "课程设计", "完成全部环节", true, 2, null, null,
            null, null, List.of(new RubricItem(11, 1, 1, "完整性", "覆盖全部环节", 40, 0, 100),
            new RubricItem(12, 1, 2, "规范性", "格式规范", 60, 0, 5)));
    private final Submission submission = new Submission(7, 1, "课程设计", 3, "张三", "这是我的作业内容", null, null);

    @Test
    void promptContainsRubricWeightsAndContent() {
        String p = AiService.buildPrompt(assignment, submission);
        assertTrue(p.contains("课程设计"));
        assertTrue(p.contains("完整性"));
        assertTrue(p.contains("40%"));
        assertTrue(p.contains("0~100"));
        assertTrue(p.contains("规范性"));
        assertTrue(p.contains("0~5"));
        assertTrue(p.contains("这是我的作业内容"));
        assertTrue(p.contains("不要打分"));
    }

    @Test
    void systemPromptForbidsScoring() {
        assertTrue(AiService.SYSTEM_PROMPT.contains("不要给出任何分数"));
        assertTrue(AiService.SYSTEM_PROMPT.contains("参考"));
    }

    @Test
    void mockClientUsedWhenNoKey() throws Exception {
        Path f = dir.resolve("app.properties");
        Files.writeString(f, "ai.enabled=true\nai.api-key=\n");
        AiService svc = AiService.fromConfig(AppConfig.load(f));
        assertTrue(svc.client() instanceof MockAiClient);
        String out = svc.referenceOpinion(assignment, submission);
        assertTrue(out.contains("离线模拟"));
    }

    @Test
    void realClientUsedWhenKeyPresent() throws Exception {
        Path f = dir.resolve("app.properties");
        Files.writeString(f, "ai.enabled=true\nai.api-key=sk-test\nai.model=demo\n");
        AiService svc = AiService.fromConfig(AppConfig.load(f));
        assertTrue(svc.client() instanceof OpenAiCompatibleClient);
        assertTrue(svc.client().name().contains("demo"));
    }

    @Test
    void disabledFlagForcesMock() throws Exception {
        Path f = dir.resolve("app.properties");
        Files.writeString(f, "ai.enabled=false\nai.api-key=sk-test\n");
        assertTrue(AiService.fromConfig(AppConfig.load(f)).client() instanceof MockAiClient);
    }

    @Test
    void extractContentParsesOpenAiResponse() throws AiException {
        String json = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"  参考意见 \"}}]}";
        assertEquals("参考意见", OpenAiCompatibleClient.extractContent(json));
    }

    @Test
    void extractContentRejectsMalformedResponse() {
        assertThrows(AiException.class, () -> OpenAiCompatibleClient.extractContent("{\"choices\":[]}"));
        assertThrows(AiException.class, () -> OpenAiCompatibleClient.extractContent("not json"));
        assertThrows(AiException.class, () -> OpenAiCompatibleClient.extractContent("{\"choices\":[{\"message\":{\"content\":null}}]}"));
    }
}
