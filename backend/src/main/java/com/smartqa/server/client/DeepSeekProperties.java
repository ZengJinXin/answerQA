package com.smartqa.server.client;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * DeepSeek OpenAI 兼容配置。模型与基址以官方文档为准。
 *
 * @see <a href="https://api-docs.deepseek.com/zh-cn/quick_start/pricing">模型与价格</a>
 */
@ConfigurationProperties(prefix = "deepseek")
public class DeepSeekProperties {

    /** 默认与官方 curl 一致：{@code https://api.deepseek.com}（亦可配置带 {@code /v1} 的地址）。 */
    private String baseUrl = "https://api.deepseek.com";
    private String apiKey = "";
    /**
     * 默认 {@code deepseek-chat}（DeepSeek-V3.2 非思考）；思考模式用 {@code deepseek-reasoner}。官方说明见 pricing 页。
     */
    private String model = "deepseek-chat";
    private int maxHistory = 20;
    /** 非空时注入为首条 system 消息（与官方示例一致）；库内若已有 system 轮次会被忽略以免重复 */
    private String systemPrompt = "";
    /** 未设置则不传，由 DeepSeek 默认；deepseek-reasoner 下部分参数会被忽略但不报错 */
    private Double temperature;
    /** 对应请求体 max_tokens；未设置则不传 */
    private Integer maxTokens;
    /**
     * 为 true 时在 {@code /chat/completions} 请求体顶层增加 {@code "search": true}，用于平台联网搜索能力（若当前密钥/版本不支持，可能报错，可改为 false）。
     */
    private boolean webSearch = true;

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public int getMaxHistory() {
        return maxHistory;
    }

    public void setMaxHistory(int maxHistory) {
        this.maxHistory = maxHistory;
    }

    public String getSystemPrompt() {
        return systemPrompt;
    }

    public void setSystemPrompt(String systemPrompt) {
        this.systemPrompt = systemPrompt != null ? systemPrompt : "";
    }

    public Double getTemperature() {
        return temperature;
    }

    public void setTemperature(Double temperature) {
        this.temperature = temperature;
    }

    public Integer getMaxTokens() {
        return maxTokens;
    }

    public void setMaxTokens(Integer maxTokens) {
        this.maxTokens = maxTokens;
    }

    public boolean isWebSearch() {
        return webSearch;
    }

    public void setWebSearch(boolean webSearch) {
        this.webSearch = webSearch;
    }
}
