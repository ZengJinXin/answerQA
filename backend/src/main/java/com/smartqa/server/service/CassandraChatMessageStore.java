package com.smartqa.server.service;

import com.smartqa.server.entity.cassandra.ChatMessage;
import com.smartqa.server.entity.cassandra.ChatMessageKey;
import com.smartqa.server.repository.cassandra.ChatMessageRepository;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "smartqa", name = "message-storage", havingValue = "cassandra")
public class CassandraChatMessageStore implements ChatMessageStore {

    private static final AtomicLong TS_SEQ = new AtomicLong();

    private final ChatMessageRepository chatMessageRepository;

    public CassandraChatMessageStore(ChatMessageRepository chatMessageRepository) {
        this.chatMessageRepository = chatMessageRepository;
    }

    @Override
    public List<ChatTurn> loadOrdered(String conversationId) {
        return chatMessageRepository.findByKeyConversationIdOrderByKeyCreatedAtAsc(conversationId).stream()
                .map(m -> new ChatTurn(m.getKey().getCreatedAt(), m.getRole(), m.getContent(), m.getAttachmentIds()))
                .collect(Collectors.toList());
    }

    @Override
    public void append(String conversationId, String role, String content, String attachmentIdsJson) {
        ChatMessageKey key = new ChatMessageKey();
        key.setConversationId(conversationId);
        key.setCreatedAt(uniqueInstant());
        ChatMessage msg = new ChatMessage();
        msg.setKey(key);
        msg.setRole(role);
        msg.setContent(content);
        msg.setAttachmentIds(attachmentIdsJson);
        chatMessageRepository.save(msg);
    }

    @Override
    public void deleteByConversationId(String conversationId) {
        List<ChatMessage> rows = chatMessageRepository.findByKeyConversationIdOrderByKeyCreatedAtAsc(conversationId);
        if (!rows.isEmpty()) {
            chatMessageRepository.deleteAll(rows);
        }
    }

    @Override
    public boolean removeLastAssistant(String conversationId) {
        List<ChatMessage> list = chatMessageRepository.findByKeyConversationIdOrderByKeyCreatedAtAsc(conversationId);
        if (list.isEmpty()) {
            return false;
        }
        ChatMessage last = list.get(list.size() - 1);
        if (!"assistant".equals(last.getRole())) {
            return false;
        }
        chatMessageRepository.delete(last);
        return true;
    }

    private static Instant uniqueInstant() {
        return Instant.now().plusNanos(TS_SEQ.incrementAndGet() % 1_000_000L);
    }
}
