package com.smartqa.server.service;

import com.smartqa.server.entity.mysql.ChatLine;
import com.smartqa.server.repository.mysql.ChatLineRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "smartqa", name = "message-storage", havingValue = "mysql")
public class MysqlChatMessageStore implements ChatMessageStore {

    private static final AtomicLong TS_SEQ = new AtomicLong();

    private final ChatLineRepository chatLineRepository;

    public MysqlChatMessageStore(ChatLineRepository chatLineRepository) {
        this.chatLineRepository = chatLineRepository;
    }

    @Override
    public List<ChatTurn> loadOrdered(String conversationId) {
        return chatLineRepository.findByConversationIdOrderByCreatedAtAsc(conversationId).stream()
                .map(l -> new ChatTurn(l.getCreatedAt(), l.getRole(), l.getContent(), l.getAttachmentIds()))
                .collect(Collectors.toList());
    }

    @Override
    public void append(String conversationId, String role, String content, String attachmentIdsJson) {
        ChatLine line = new ChatLine();
        line.setConversationId(conversationId);
        line.setRole(role);
        line.setContent(content);
        line.setAttachmentIds(attachmentIdsJson);
        line.setCreatedAt(Instant.now().plusNanos(TS_SEQ.incrementAndGet() % 1_000_000L));
        chatLineRepository.save(line);
    }

    @Override
    public void deleteByConversationId(String conversationId) {
        chatLineRepository.deleteByConversationId(conversationId);
    }

    @Override
    public boolean removeLastAssistant(String conversationId) {
        Optional<ChatLine> opt = chatLineRepository.findTopByConversationIdOrderByCreatedAtDesc(conversationId);
        if (!opt.isPresent()) {
            return false;
        }
        ChatLine last = opt.get();
        if (!"assistant".equals(last.getRole())) {
            return false;
        }
        chatLineRepository.delete(last);
        return true;
    }
}
