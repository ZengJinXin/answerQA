package com.smartqa.server.dto;

public class ChatResponseVO {
    private String reply;
    /** deepseek-reasoner 等返回的思维链；不入库，仅本次响应带给前端展示 */
    private String reasoning;

    public ChatResponseVO() {
    }

    public ChatResponseVO(String reply) {
        this.reply = reply;
    }

    public ChatResponseVO(String reply, String reasoning) {
        this.reply = reply;
        this.reasoning = reasoning;
    }

    public String getReply() {
        return reply;
    }

    public void setReply(String reply) {
        this.reply = reply;
    }

    public String getReasoning() {
        return reasoning;
    }

    public void setReasoning(String reasoning) {
        this.reasoning = reasoning;
    }
}
