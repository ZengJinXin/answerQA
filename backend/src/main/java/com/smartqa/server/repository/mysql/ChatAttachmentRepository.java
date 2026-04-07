package com.smartqa.server.repository.mysql;

import com.smartqa.server.entity.mysql.ChatAttachment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatAttachmentRepository extends JpaRepository<ChatAttachment, String> {

    List<ChatAttachment> findByConversationIdOrderByCreatedAtAsc(String conversationId);

    void deleteByConversationId(String conversationId);
}
