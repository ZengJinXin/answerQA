package com.smartqa.server.dto;

import java.time.Instant;
import java.util.List;

public class MessageVO {
    private Instant createdAt;
    private String role;
    private String content;
    /** 用户消息关联的附件 id，便于前端展示角标 */
    private List<String> attachmentIds;
    /** 与 attachmentIds 顺序对应的展示名 */
    private List<String> attachmentNames;

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public List<String> getAttachmentIds() {
        return attachmentIds;
    }

    public void setAttachmentIds(List<String> attachmentIds) {
        this.attachmentIds = attachmentIds;
    }

    public List<String> getAttachmentNames() {
        return attachmentNames;
    }

    public void setAttachmentNames(List<String> attachmentNames) {
        this.attachmentNames = attachmentNames;
    }
}
