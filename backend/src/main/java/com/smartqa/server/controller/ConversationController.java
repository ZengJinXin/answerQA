package com.smartqa.server.controller;

import com.smartqa.server.common.Result;
import com.smartqa.server.dto.AttachmentVO;
import com.smartqa.server.dto.ChatRequest;
import com.smartqa.server.dto.ChatResponseVO;
import com.smartqa.server.dto.ConversationVO;
import com.smartqa.server.dto.CreateConversationRequest;
import com.smartqa.server.dto.MessageVO;
import com.smartqa.server.dto.RenameConversationRequest;
import com.smartqa.server.service.AttachmentService;
import com.smartqa.server.service.ChatService;
import com.smartqa.server.service.ConversationService;
import java.util.List;
import javax.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/v1/conversations")
@Validated
public class ConversationController {

    private final ConversationService conversationService;
    private final ChatService chatService;
    private final AttachmentService attachmentService;

    public ConversationController(
            ConversationService conversationService,
            ChatService chatService,
            AttachmentService attachmentService) {
        this.conversationService = conversationService;
        this.chatService = chatService;
        this.attachmentService = attachmentService;
    }

    @PostMapping
    public Result<ConversationVO> create(@RequestBody(required = false) CreateConversationRequest req) {
        String title = req != null ? req.getTitle() : null;
        return Result.success(conversationService.create(title));
    }

    @GetMapping
    public Result<List<ConversationVO>> list() {
        return Result.success(conversationService.listAll());
    }

    @GetMapping("/{id}/messages")
    public Result<List<MessageVO>> messages(@PathVariable("id") String id) {
        conversationService.getRequired(id);
        return Result.success(chatService.listMessages(id));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") String id) {
        conversationService.delete(id);
        return Result.success();
    }

    @PatchMapping("/{id}")
    public Result<ConversationVO> rename(
            @PathVariable("id") String id, @Valid @RequestBody RenameConversationRequest req) {
        conversationService.getRequired(id);
        return Result.success(conversationService.rename(id, req.getTitle()));
    }

    @PostMapping("/{id}/regenerate")
    public Result<ChatResponseVO> regenerateBlocking(@PathVariable("id") String id) {
        conversationService.getRequired(id);
        return Result.success(chatService.regenerateBlocking(id));
    }

    @PostMapping(value = "/{id}/regenerate/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter regenerateStream(@PathVariable("id") String id) {
        conversationService.getRequired(id);
        return chatService.regenerateStream(id);
    }

    @PostMapping("/{id}/chat")
    public Result<ChatResponseVO> chat(@PathVariable("id") String id, @Valid @RequestBody ChatRequest req) {
        conversationService.getRequired(id);
        return Result.success(chatService.chatBlocking(id, req.getMessage(), req.attachmentIdsOrEmpty()));
    }

    @PostMapping(value = "/{id}/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(@PathVariable("id") String id, @Valid @RequestBody ChatRequest req) {
        conversationService.getRequired(id);
        return chatService.chatStream(id, req.getMessage(), req.attachmentIdsOrEmpty());
    }

    @PostMapping(value = "/{id}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<AttachmentVO> uploadAttachment(
            @PathVariable("id") String id, @RequestPart("file") MultipartFile file) {
        conversationService.getRequired(id);
        return Result.success(attachmentService.upload(id, file));
    }
}
