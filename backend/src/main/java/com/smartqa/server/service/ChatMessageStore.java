package com.smartqa.server.service;

import java.time.Instant;
import java.util.List;

/**
 * 消息持久化抽象：Cassandra 或 MySQL 实现二选一。
 */
public interface ChatMessageStore {

    List<ChatTurn> loadOrdered(String conversationId);

    /** @param attachmentIdsJson 用户消息的附件 id 列表 JSON；非用户或无附件传 null */
    void append(String conversationId, String role, String content, String attachmentIdsJson);

    /** 删除某会话下全部消息（删除会话前调用）。 */
    void deleteByConversationId(String conversationId);

    /** 若最后一条为 assistant 则删除并返回 true，否则 false（用于重新生成）。 */
    boolean removeLastAssistant(String conversationId);

    final class ChatTurn {
        private final Instant createdAt;
        private final String role;
        private final String content;
        private final String attachmentIdsJson;

        public ChatTurn(Instant createdAt, String role, String content, String attachmentIdsJson) {
            this.createdAt = createdAt;
            this.role = role;
            this.content = content;
            this.attachmentIdsJson = attachmentIdsJson;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public String getRole() {
            return role;
        }

        public String getContent() {
            return content;
        }

        public String getAttachmentIdsJson() {
            return attachmentIdsJson;
        }
    }
}
