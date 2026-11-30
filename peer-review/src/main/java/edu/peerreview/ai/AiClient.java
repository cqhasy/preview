package edu.peerreview.ai;

import edu.peerreview.AiException;

/** 文本大模型客户端抽象：输入提示词，返回文本。便于在真实接口与离线模拟之间切换。 */
public interface AiClient {

    /**
     * 发送对话请求并返回模型文本。
     * @param systemPrompt 系统提示（角色约束）
     * @param userPrompt   用户提示（作业 + 评分细则）
     */
    String complete(String systemPrompt, String userPrompt) throws AiException;

    /** 客户端名称（界面展示来源）。 */
    String name();
}
