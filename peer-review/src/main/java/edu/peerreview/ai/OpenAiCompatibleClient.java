package edu.peerreview.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import edu.peerreview.AiException;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

import java.io.IOException;
import java.time.Duration;

/**
 * OpenAI 兼容的 chat/completions 客户端（第 9 章：复用第三方程序库 OkHttp + Gson）。
 * 任何兼容该协议的公开文本大模型 API 均可通过配置 ai.base-url / ai.model / ai.api-key 接入。
 */
public final class OpenAiCompatibleClient implements AiClient {

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private final OkHttpClient http;
    private final String endpoint;
    private final String apiKey;
    private final String model;

    public OpenAiCompatibleClient(String baseUrl, String apiKey, String model, int timeoutSeconds) {
        this.endpoint = baseUrl.replaceAll("/+$", "") + "/chat/completions";
        this.apiKey = apiKey;
        this.model = model;
        this.http = new OkHttpClient.Builder()
                .connectTimeout(Duration.ofSeconds(10))
                .readTimeout(Duration.ofSeconds(timeoutSeconds))
                .build();
    }

    @Override
    public String name() { return "大模型 " + model; }

    @Override
    public String complete(String systemPrompt, String userPrompt) throws AiException {
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("temperature", 0.3);
        JsonArray messages = new JsonArray();
        messages.add(message("system", systemPrompt));
        messages.add(message("user", userPrompt));
        body.add("messages", messages);

        Request request = new Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .post(RequestBody.create(body.toString(), JSON))
                .build();

        try (Response response = http.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new AiException("AI 接口返回 HTTP " + response.code() + "：" + peek(response.body()), null);
            }
            return extractContent(peek(response.body()));
        } catch (IOException e) {
            throw new AiException("调用 AI 接口失败：" + e.getMessage(), e);
        }
    }

    /** 解析 choices[0].message.content。 */
    static String extractContent(String json) throws AiException {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            JsonElement content = root.getAsJsonArray("choices").get(0).getAsJsonObject()
                    .getAsJsonObject("message").get("content");
            if (content == null || content.isJsonNull()) throw new IllegalStateException("响应缺少 content");
            return content.getAsString().trim();
        } catch (RuntimeException e) {
            throw new AiException("AI 接口响应格式无法解析：" + e.getMessage(), e);
        }
    }

    private static JsonObject message(String role, String text) {
        JsonObject m = new JsonObject();
        m.addProperty("role", role);
        m.addProperty("content", text);
        return m;
    }

    private static String peek(ResponseBody body) throws IOException {
        return body == null ? "" : body.string();
    }
}
