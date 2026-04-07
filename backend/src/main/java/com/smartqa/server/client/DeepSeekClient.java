package com.smartqa.server.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartqa.server.common.BusinessException;
import com.smartqa.server.common.ResultCode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

@Component
public class DeepSeekClient {

    private static final Logger log = LoggerFactory.getLogger(DeepSeekClient.class);

    private final WebClient deepSeekWebClient;
    private final DeepSeekProperties properties;
    private final ObjectMapper objectMapper;

    public DeepSeekClient(WebClient deepSeekWebClient, DeepSeekProperties properties, ObjectMapper objectMapper) {
        this.deepSeekWebClient = deepSeekWebClient;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    private void ensureApiKey() {
        if (!StringUtils.hasText(properties.getApiKey())) {
            throw new BusinessException(ResultCode.SERVICE_UNAVAILABLE, "DEEPSEEK_API_KEY is not configured");
        }
    }

    private void putTuningParams(Map<String, Object> body) {
        String m = properties.getModel();
        boolean reasoner = m != null && m.toLowerCase().contains("reasoner");
        if (!reasoner && properties.getTemperature() != null) {
            body.put("temperature", properties.getTemperature());
        }
        if (properties.getMaxTokens() != null) {
            body.put("max_tokens", properties.getMaxTokens());
        }
    }

    private void putWebSearchFlag(Map<String, Object> body) {
        if (properties.isWebSearch()) {
            body.put("search", Boolean.TRUE);
        }
    }

    /**
     * 将 DeepSeek/OpenAI 风格错误体解析为可读文案；用于接口返回与 SSE error 事件。
     */
    public String formatErrorForUser(Throwable t) {
        if (t instanceof WebClientResponseException) {
            WebClientResponseException e = (WebClientResponseException) t;
            String parsed = parseErrorMessageJson(e.getResponseBodyAsString());
            if (StringUtils.hasText(parsed)) {
                return parsed;
            }
            return "HTTP " + e.getRawStatusCode() + " " + e.getStatusText();
        }
        return StringUtils.hasText(t.getMessage()) ? t.getMessage() : "请求失败";
    }

    private String parseErrorMessageJson(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "";
        }
        try {
            JsonNode root = objectMapper.readTree(raw);
            JsonNode err = root.get("error");
            if (err != null && err.has("message")) {
                return err.get("message").asText("");
            }
        } catch (Exception ignored) {
            // 非 JSON 时退回截断原文
        }
        if (raw.length() > 400) {
            return raw.substring(0, 400) + "…";
        }
        return raw;
    }

    /**
     * 阻塞式对话；{@link BlockingResult#getReasoningContent()} 在使用 {@code deepseek-reasoner} 或思考参数时可能有内容。
     */
    public BlockingResult chatBlocking(List<Map<String, String>> messages) {
        ensureApiKey();
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("model", properties.getModel());
        body.put("messages", messages);
        body.put("stream", Boolean.FALSE);
        putTuningParams(body);
        putWebSearchFlag(body);
        log.info(
                "DeepSeek API 调用: POST {}/chat/completions, model={}, messagesCount={}, webSearch={}",
                properties.getBaseUrl(),
                properties.getModel(),
                messages.size(),
                properties.isWebSearch());
        try {
            String raw = deepSeekWebClient.post()
                    .uri("/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();
            if (raw == null) {
                return new BlockingResult("", "");
            }
            JsonNode root = objectMapper.readTree(raw);
            JsonNode choices = root.path("choices");
            String content = "";
            String reasoning = "";
            if (choices.isArray() && choices.size() > 0) {
                JsonNode message = choices.get(0).path("message");
                content = message.path("content").asText("");
                JsonNode rc = message.get("reasoning_content");
                if (rc != null && !rc.isNull()) {
                    reasoning = rc.asText("");
                }
            }
            log.info(
                    "DeepSeek API 已返回: id={}, replyLength={}, reasoningLength={}",
                    root.path("id").asText("n/a"),
                    content.length(),
                    reasoning.length());
            return new BlockingResult(content, reasoning);
        } catch (WebClientResponseException e) {
            log.warn("DeepSeek HTTP error: status={}, body={}", e.getRawStatusCode(), e.getResponseBodyAsString());
            throw new BusinessException(ResultCode.INTERNAL_ERROR, formatErrorForUser(e));
        } catch (Exception e) {
            log.error("DeepSeek call failed", e);
            throw new BusinessException(ResultCode.INTERNAL_ERROR, e.getMessage());
        }
    }

    public static final class BlockingResult {
        private final String content;
        private final String reasoningContent;

        public BlockingResult(String content, String reasoningContent) {
            this.content = content != null ? content : "";
            this.reasoningContent = reasoningContent != null ? reasoningContent : "";
        }

        public String getContent() {
            return content;
        }

        public String getReasoningContent() {
            return reasoningContent;
        }
    }

    /**
     * 流式对话（不处理 {@code deepseek-reasoner} 的 {@code reasoning_content}）。等价于
     * {@link #chatStream(List, Consumer, Consumer, Consumer, Runnable) chatStream}(..., null, ...)。
     */
    public void chatStream(
            List<Map<String, String>> messages,
            Consumer<String> onChunk,
            Consumer<Throwable> onError,
            Runnable onComplete) {
        chatStream(messages, onChunk, null, onError, onComplete);
    }

    /**
     * 流式对话。{@code onReasoningChunk} 供 {@code deepseek-reasoner} 等模型输出 CoT（{@code delta.reasoning_content}），
     * 可为 null；最终答复仍仅通过 {@code onChunk}（{@code delta.content}）回调。与官方「思考模式」说明一致：多轮请求里不要带
     * {@code reasoning_content} 字段，只把上一轮最终 {@code content} 写入历史。
     *
     * @see <a href="https://api-docs.deepseek.com/guides/reasoning_model">Reasoning Model</a>
     */
    public void chatStream(
            List<Map<String, String>> messages,
            Consumer<String> onChunk,
            Consumer<String> onReasoningChunk,
            Consumer<Throwable> onError,
            Runnable onComplete) {
        ensureApiKey();
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("model", properties.getModel());
        body.put("messages", messages);
        body.put("stream", Boolean.TRUE);
        putTuningParams(body);
        putWebSearchFlag(body);
        log.info(
                "DeepSeek 流式 API 调用: POST {}/chat/completions, model={}, messagesCount={}, webSearch={}",
                properties.getBaseUrl(),
                properties.getModel(),
                messages.size(),
                properties.isWebSearch());
        StringBuilder lineBuffer = new StringBuilder(1024);
        Runnable finish =
                () -> {
                    flushStreamLineBuffer(lineBuffer, onChunk, onReasoningChunk);
                    onComplete.run();
                };
        deepSeekWebClient.post()
                .uri("/chat/completions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getApiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(body)
                .retrieve()
                .bodyToFlux(String.class)
                .subscribe(
                        chunk -> processStreamChunk(chunk, lineBuffer, onChunk, onReasoningChunk),
                        onError,
                        finish);
    }

    /** 流结束时可能仍有未以 \\n 结尾的半行，需补处理否则不会出现 token 事件。 */
    private void flushStreamLineBuffer(
            StringBuilder lineBuffer,
            Consumer<String> onChunk,
            Consumer<String> onReasoningChunk) {
        if (lineBuffer.length() == 0) {
            return;
        }
        String rest = lineBuffer.toString();
        lineBuffer.setLength(0);
        for (String line : rest.split("\\r?\\n", -1)) {
            if (line.isEmpty()) {
                continue;
            }
            handleSseLine(line.trim(), onChunk, onReasoningChunk);
        }
    }

    private void processStreamChunk(
            String chunk,
            StringBuilder lineBuffer,
            Consumer<String> onChunk,
            Consumer<String> onReasoningChunk) {
        if (chunk == null || chunk.isEmpty()) {
            return;
        }
        lineBuffer.append(chunk);
        int idx;
        while ((idx = indexOfNewline(lineBuffer)) >= 0) {
            String line = lineBuffer.substring(0, idx).trim();
            lineBuffer.delete(0, idx + 1);
            handleSseLine(line, onChunk, onReasoningChunk);
        }
    }

    private int indexOfNewline(StringBuilder sb) {
        for (int i = 0; i < sb.length(); i++) {
            char c = sb.charAt(i);
            if (c == '\n') {
                return i;
            }
        }
        return -1;
    }

    private void handleSseLine(String line, Consumer<String> onChunk, Consumer<String> onReasoningChunk) {
        if (line.isEmpty()) {
            return;
        }
        if (line.startsWith("event:") || line.startsWith("id:")) {
            return;
        }
        String data;
        if (line.startsWith("data:")) {
            data = line.substring(5).trim();
        } else {
            data = line.trim();
        }
        if ("[DONE]".equals(data)) {
            return;
        }
        if (!data.startsWith("{")) {
            return;
        }
        consumeConcatenatedJsonObjects(data, onChunk, onReasoningChunk);
    }

    /**
     * WebClient 的 String 分片可能把多段 {@code {...}} 拼在同一行且无换行，单次 {@code readTree} 会失败。
     */
    private void consumeConcatenatedJsonObjects(
            String data, Consumer<String> onChunk, Consumer<String> onReasoningChunk) {
        int i = 0;
        int n = data.length();
        while (i < n) {
            while (i < n && Character.isWhitespace(data.charAt(i))) {
                i++;
            }
            if (i >= n || data.charAt(i) != '{') {
                break;
            }
            int depth = 0;
            int start = i;
            int j = i;
            for (; j < n; j++) {
                char c = data.charAt(j);
                if (c == '{') {
                    depth++;
                } else if (c == '}') {
                    depth--;
                    if (depth == 0) {
                        applyStreamJsonObject(data.substring(start, j + 1), onChunk, onReasoningChunk);
                        i = j + 1;
                        break;
                    }
                }
            }
            if (j >= n) {
                break;
            }
        }
    }

    private void applyStreamJsonObject(String json, Consumer<String> onChunk, Consumer<String> onReasoningChunk) {
        try {
            JsonNode root = objectMapper.readTree(json);
            JsonNode choices = root.path("choices");
            if (choices.isArray() && choices.size() > 0) {
                JsonNode delta = choices.get(0).path("delta");
                if (onReasoningChunk != null) {
                    String reasoning = delta.path("reasoning_content").asText("");
                    if (StringUtils.hasText(reasoning)) {
                        onReasoningChunk.accept(reasoning);
                    }
                }
                String content = delta.path("content").asText("");
                if (StringUtils.hasText(content)) {
                    onChunk.accept(content);
                }
            }
        } catch (Exception e) {
            log.debug("Skip SSE JSON object: {}", json.length() > 120 ? json.substring(0, 120) + "…" : json);
        }
    }

    public List<Map<String, String>> toOpenAiMessages(List<MessagePair> pairs) {
        List<Map<String, String>> list = new ArrayList<Map<String, String>>();
        for (MessagePair p : pairs) {
            Map<String, String> m = new LinkedHashMap<String, String>();
            m.put("role", p.getRole());
            m.put("content", p.getContent());
            list.add(m);
        }
        return list;
    }

    public static final class MessagePair {
        private final String role;
        private final String content;

        public MessagePair(String role, String content) {
            this.role = role;
            this.content = content;
        }

        public String getRole() {
            return role;
        }

        public String getContent() {
            return content;
        }
    }
}
