package com.smartqa.server.service;

import com.smartqa.server.common.BusinessException;
import com.smartqa.server.common.ResultCode;
import com.smartqa.server.dto.ConversationVO;
import com.smartqa.server.entity.mysql.Conversation;
import com.smartqa.server.repository.mysql.ConversationRepository;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class ConversationService {

    private final ConversationRepository conversationRepository;
    private final ChatMessageStore chatMessageStore;
    private final AttachmentService attachmentService;

    public ConversationService(
            ConversationRepository conversationRepository,
            ChatMessageStore chatMessageStore,
            AttachmentService attachmentService) {
        this.conversationRepository = conversationRepository;
        this.chatMessageStore = chatMessageStore;
        this.attachmentService = attachmentService;
    }

    @Transactional
    public ConversationVO create(String title) {
        Conversation c = new Conversation();
        if (StringUtils.hasText(title)) {
            c.setTitle(title.trim());
        } else {
            c.setTitle("新对话");
        }
        conversationRepository.save(c);
        return toVo(c);
    }

    @Transactional(readOnly = true)
    public List<ConversationVO> listAll() {
        return conversationRepository.findAllByOrderByUpdatedAtDesc().stream()
                .map(this::toVo)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Conversation getRequired(String id) {
        return conversationRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ResultCode.NOT_FOUND, "会话不存在"));
    }

    @Transactional
    public void delete(String id) {
        getRequired(id);
        attachmentService.deleteAllForConversation(id);
        chatMessageStore.deleteByConversationId(id);
        conversationRepository.deleteById(id);
    }

    @Transactional
    public ConversationVO rename(String id, String title) {
        Conversation c = getRequired(id);
        if (!StringUtils.hasText(title)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "标题不能为空");
        }
        String t = title.trim();
        if (t.length() > 200) {
            t = t.substring(0, 200);
        }
        c.setTitle(t);
        conversationRepository.save(c);
        return toVo(c);
    }

    @Transactional
    public void touchTitle(String id, String firstUserMessage) {
        Conversation c = getRequired(id);
        if ("新对话".equals(c.getTitle()) && StringUtils.hasText(firstUserMessage)) {
            String t = firstUserMessage.trim();
            if (t.length() > 40) {
                t = t.substring(0, 40) + "...";
            }
            c.setTitle(t);
            conversationRepository.save(c);
        }
    }

    private ConversationVO toVo(Conversation c) {
        ConversationVO vo = new ConversationVO();
        vo.setId(c.getId());
        vo.setTitle(c.getTitle());
        vo.setCreatedAt(c.getCreatedAt());
        vo.setUpdatedAt(c.getUpdatedAt());
        return vo;
    }
}
