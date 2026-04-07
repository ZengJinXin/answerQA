package com.smartqa.server.dto;

import java.util.Collections;
import java.util.List;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

public class ChatRequest {

    @NotBlank
    @Size(max = 32000)
    private String message;

    /** 本会话下已上传附件的 id，与发消息一并提交；单次最多 5 个（见 smartqa.attachment.max-per-message） */
    @Size(max = 5)
    private List<String> attachmentIds;

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public List<String> getAttachmentIds() {
        return attachmentIds;
    }

    public void setAttachmentIds(List<String> attachmentIds) {
        this.attachmentIds = attachmentIds;
    }

    /** 安全默认，避免 NPE */
    public List<String> attachmentIdsOrEmpty() {
        return attachmentIds != null ? attachmentIds : Collections.emptyList();
    }
}
