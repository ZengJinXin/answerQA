package com.smartqa.server.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartqa.server.client.DeepSeekClient;
import com.smartqa.server.client.DeepSeekClient.MessagePair;
import com.smartqa.server.client.DeepSeekProperties;
import com.smartqa.server.common.BusinessException;
import com.smartqa.server.common.ResultCode;
import com.smartqa.server.dto.ChatResponseVO;
import com.smartqa.server.dto.MessageVO;
import com.smartqa.server.service.ChatMessageStore.ChatTurn;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    private final ChatMessageStore chatMessageStore;
    private final DeepSeekClient deepSeekClient;
    private final ConversationService conversationService;
    private final DeepSeekProperties deepSeekProperties;
    private final AttachmentService attachmentService;
    private final ObjectMapper objectMapper;

    public ChatService(
            ChatMessageStore chatMessageStore,
            DeepSeekClient deepSeekClient,
            ConversationService conversationService,
            DeepSeekProperties deepSeekProperties,
            AttachmentService attachmentService,
            ObjectMapper objectMapper) {
        this.chatMessageStore = chatMessageStore;
        this.deepSeekClient = deepSeekClient;
        this.conversationService = conversationService;
        this.deepSeekProperties = deepSeekProperties;
        this.attachmentService = attachmentService;
        this.objectMapper = objectMapper;
    }

    public List<MessageVO> listMessages(String conversationId) {
        return chatMessageStore.loadOrdered(conversationId).stream()
                .map(m -> toVo(conversationId, m))
                .collect(Collectors.toList());
    }

    public ChatResponseVO chatBlocking(String conversationId, String userMessage, List<String> attachmentIds) {
        conversationService.touchTitle(conversationId, userMessage);
        persistUser(conversationId, userMessage, attachmentIds);
        return completeBlockingAssistant(conversationId);
    }

    public ChatResponseVO regenerateBlocking(String conversationId) {
        conversationService.getRequired(conversationId);
        if (!chatMessageStore.removeLastAssistant(conversationId)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "没有可重新生成的助手回复");
        }
        return completeBlockingAssistant(conversationId);
    }

    private ChatResponseVO completeBlockingAssistant(String conversationId) {
        List<MessagePair> pairs = buildContext(conversationId);
        List<Map<String, String>> payload = deepSeekClient.toOpenAiMessages(pairs);
        DeepSeekClient.BlockingResult result = deepSeekClient.chatBlocking(payload);
        String reply = result.getContent();
        persistAssistant(conversationId, reply);
        return new ChatResponseVO(reply, result.getReasoningContent());
    }

    public SseEmitter chatStream(String conversationId, String userMessage, List<String> attachmentIds) {
        conversationService.touchTitle(conversationId, userMessage);
        persistUser(conversationId, userMessage, attachmentIds);
        return startAssistantStream(conversationId);
    }

    public SseEmitter regenerateStream(String conversationId) {
        conversationService.getRequired(conversationId);
        if (!chatMessageStore.removeLastAssistant(conversationId)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "没有可重新生成的助手回复");
        }
        return startAssistantStream(conversationId);
    }

    private SseEmitter startAssistantStream(String conversationId) {
        List<MessagePair> pairs = buildContext(conversationId);
        List<Map<String, String>> payload = deepSeekClient.toOpenAiMessages(pairs);
        SseEmitter emitter = new SseEmitter(0L);
        StringBuilder assistant = new StringBuilder(4096);
        deepSeekClient.chatStream(
                payload,
                token -> {
                    try {
                        assistant.append(token);
                        emitter.send(SseEmitter.event().name("token").data(token, MediaType.TEXT_PLAIN));
                    } catch (Exception e) {
                        emitter.completeWithError(e);
                    }
                },
                reasoningToken -> {
                    try {
                        emitter.send(
                                SseEmitter.event().name("reasoning").data(reasoningToken, MediaType.TEXT_PLAIN));
                    } catch (Exception e) {
                        emitter.completeWithError(e);
                    }
                },
                err -> {
                    log.error("stream error", err);
                    try {
                        String msg = deepSeekClient.formatErrorForUser(err);
                        emitter.send(SseEmitter.event().name("error").data(msg, MediaType.TEXT_PLAIN));
                        emitter.complete();
                    } catch (Exception ex) {
                        emitter.completeWithError(err);
                    }
                },
                () -> {
                    try {
                        persistAssistant(conversationId, assistant.toString());
                        emitter.send(SseEmitter.event().name("done").data("[DONE]", MediaType.TEXT_PLAIN));
                        emitter.complete();
                    } catch (Exception e) {
                        emitter.completeWithError(e);
                    }
                });
        return emitter;
    }

    private List<MessagePair> buildContext(String conversationId) {
        List<ChatTurn> history = chatMessageStore.loadOrdered(conversationId);
        int max = deepSeekProperties.getMaxHistory();
        int from = Math.max(0, history.size() - max);
        List<MessagePair> pairs = new ArrayList<MessagePair>();
        boolean injectSystem = StringUtils.hasText(deepSeekProperties.getSystemPrompt());
        if (injectSystem) {
            pairs.add(new MessagePair("system", deepSeekProperties.getSystemPrompt()));
        }
        for (int i = from; i < history.size(); i++) {
            ChatTurn m = history.get(i);
            if (injectSystem && "system".equals(m.getRole())) {
                continue;
            }
            String content = m.getContent();
            if ("user".equals(m.getRole())) {
                List<String> ids = parseAttachmentIds(m.getAttachmentIdsJson());
                content = attachmentService.augmentUserMessage(conversationId, content, ids);
            }
            pairs.add(new MessagePair(m.getRole(), content));
        }
        return pairs;
    }

    private List<String> parseAttachmentIds(String json) {
        if (!StringUtils.hasText(json)) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            log.debug("ignore attachment_ids json: {}", json);
            return Collections.emptyList();
        }
    }

    private void persistUser(String conversationId, String content, List<String> attachmentIds) {
        String json = null;
        if (attachmentIds != null && !attachmentIds.isEmpty()) {
            try {
                json = objectMapper.writeValueAsString(attachmentIds);
            } catch (Exception e) {
                json = null;
            }
        }
        chatMessageStore.append(conversationId, "user", content, json);
    }

    private void persistAssistant(String conversationId, String content) {
        chatMessageStore.append(conversationId, "assistant", content, null);
    }

    private MessageVO toVo(String conversationId, ChatTurn m) {
        MessageVO vo = new MessageVO();
        vo.setCreatedAt(m.getCreatedAt());
        vo.setRole(m.getRole());
        vo.setContent(m.getContent());
        if ("user".equals(m.getRole())) {
            List<String> ids = parseAttachmentIds(m.getAttachmentIdsJson());
            vo.setAttachmentIds(ids);
            vo.setAttachmentNames(attachmentService.resolveOriginalNames(conversationId, ids));
        }
        return vo;
    }
}
