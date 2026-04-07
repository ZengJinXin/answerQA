package com.smartqa.server.repository.cassandra;

import com.smartqa.server.entity.cassandra.ChatMessage;
import com.smartqa.server.entity.cassandra.ChatMessageKey;
import java.util.List;
import org.springframework.data.cassandra.repository.CassandraRepository;

public interface ChatMessageRepository extends CassandraRepository<ChatMessage, ChatMessageKey> {

    List<ChatMessage> findByKeyConversationIdOrderByKeyCreatedAtAsc(String conversationId);
}
