package com.smartqa.server.entity.cassandra;

import org.springframework.data.cassandra.core.mapping.Column;
import org.springframework.data.cassandra.core.mapping.PrimaryKey;
import org.springframework.data.cassandra.core.mapping.Table;

@Table("chat_message")
public class ChatMessage {

    @PrimaryKey
    private ChatMessageKey key;

    @Column("role")
    private String role;

    @Column("content")
    private String content;

    /** JSON 数组；Cassandra 表需含 attachment_ids 列（存量库请 ALTER TABLE 添加）。 */
    @Column("attachment_ids")
    private String attachmentIds;

    public ChatMessageKey getKey() {
        return key;
    }

    public void setKey(ChatMessageKey key) {
        this.key = key;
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

    public String getAttachmentIds() {
        return attachmentIds;
    }

    public void setAttachmentIds(String attachmentIds) {
        this.attachmentIds = attachmentIds;
    }
}
