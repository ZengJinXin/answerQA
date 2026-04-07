package com.smartqa.server.repository.mysql;

import com.smartqa.server.entity.mysql.ChatLine;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatLineRepository extends JpaRepository<ChatLine, Long> {

    List<ChatLine> findByConversationIdOrderByCreatedAtAsc(String conversationId);

    Optional<ChatLine> findTopByConversationIdOrderByCreatedAtDesc(String conversationId);

    void deleteByConversationId(String conversationId);
}
