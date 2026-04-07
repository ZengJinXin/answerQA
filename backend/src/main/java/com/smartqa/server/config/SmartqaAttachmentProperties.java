package com.smartqa.server.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** 会话附件：本地落盘 + 文本抽取，供 DeepSeek 上下文使用。 */
@ConfigurationProperties(prefix = "smartqa.attachment")
public class SmartqaAttachmentProperties {

    private long maxSizeBytes = 10L * 1024 * 1024;
    private int maxPerMessage = 5;
    private int maxExtractedCharsPerFile = 24000;
    private int maxTotalExtractedChars = 80000;
    private String storageDir = "data/smartqa-uploads";

    public long getMaxSizeBytes() {
        return maxSizeBytes;
    }

    public void setMaxSizeBytes(long maxSizeBytes) {
        this.maxSizeBytes = maxSizeBytes;
    }

    public int getMaxPerMessage() {
        return maxPerMessage;
    }

    public void setMaxPerMessage(int maxPerMessage) {
        this.maxPerMessage = maxPerMessage;
    }

    public int getMaxExtractedCharsPerFile() {
        return maxExtractedCharsPerFile;
    }

    public void setMaxExtractedCharsPerFile(int maxExtractedCharsPerFile) {
        this.maxExtractedCharsPerFile = maxExtractedCharsPerFile;
    }

    public int getMaxTotalExtractedChars() {
        return maxTotalExtractedChars;
    }

    public void setMaxTotalExtractedChars(int maxTotalExtractedChars) {
        this.maxTotalExtractedChars = maxTotalExtractedChars;
    }

    public String getStorageDir() {
        return storageDir;
    }

    public void setStorageDir(String storageDir) {
        this.storageDir = storageDir;
    }
}
