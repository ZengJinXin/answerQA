package com.smartqa.server.dto;

public class PublicConfigVO {

    private String model;
    private boolean webSearch;
    private String baseUrl;
    private int attachmentMaxPerMessage;
    private long attachmentMaxSizeBytes;
    private String attachmentAllowedTypes;

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public boolean isWebSearch() {
        return webSearch;
    }

    public void setWebSearch(boolean webSearch) {
        this.webSearch = webSearch;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public int getAttachmentMaxPerMessage() {
        return attachmentMaxPerMessage;
    }

    public void setAttachmentMaxPerMessage(int attachmentMaxPerMessage) {
        this.attachmentMaxPerMessage = attachmentMaxPerMessage;
    }

    public long getAttachmentMaxSizeBytes() {
        return attachmentMaxSizeBytes;
    }

    public void setAttachmentMaxSizeBytes(long attachmentMaxSizeBytes) {
        this.attachmentMaxSizeBytes = attachmentMaxSizeBytes;
    }

    public String getAttachmentAllowedTypes() {
        return attachmentAllowedTypes;
    }

    public void setAttachmentAllowedTypes(String attachmentAllowedTypes) {
        this.attachmentAllowedTypes = attachmentAllowedTypes;
    }
}
