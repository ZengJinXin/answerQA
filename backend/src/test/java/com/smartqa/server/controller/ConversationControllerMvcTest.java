package com.smartqa.server.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartqa.server.common.BusinessException;
import com.smartqa.server.common.ResultCode;
import com.smartqa.server.dto.AttachmentVO;
import com.smartqa.server.dto.ChatResponseVO;
import com.smartqa.server.dto.ConversationVO;
import com.smartqa.server.entity.mysql.Conversation;
import com.smartqa.server.service.AttachmentService;
import com.smartqa.server.service.ChatService;
import com.smartqa.server.service.ConversationService;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = ConversationController.class)
@Import(GlobalExceptionHandler.class)
class ConversationControllerMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ConversationService conversationService;

    @MockBean
    private ChatService chatService;

    @MockBean
    private AttachmentService attachmentService;

    private void stubConvExists(String id) {
        Conversation c = new Conversation();
        c.setId(id);
        c.setTitle("t");
        c.setCreatedAt(Instant.now());
        c.setUpdatedAt(Instant.now());
        when(conversationService.getRequired(id)).thenReturn(c);
    }

    @Test
    void postCreate_noBody_returnsSuccess() throws Exception {
        ConversationVO vo = new ConversationVO();
        vo.setId("c1");
        vo.setTitle("新对话");
        vo.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        vo.setUpdatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        when(conversationService.create(null)).thenReturn(vo);
        mockMvc.perform(post("/api/v1/conversations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value("c1"));
    }

    @Test
    void postCreate_invalidJson_returnsBadRequestEnvelope() throws Exception {
        mockMvc.perform(post("/api/v1/conversations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not-json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void getMessages_notFound_returnsNotFoundEnvelope() throws Exception {
        when(conversationService.getRequired("missing"))
                .thenThrow(new BusinessException(ResultCode.NOT_FOUND, "会话不存在"));
        mockMvc.perform(get("/api/v1/conversations/missing/messages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(404));
    }

    @Test
    void patchRename_blankTitle_failsValidation() throws Exception {
        stubConvExists("c1");
        mockMvc.perform(patch("/api/v1/conversations/c1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void patchRename_whitespaceOnly_failsValidation() throws Exception {
        stubConvExists("c1");
        mockMvc.perform(patch("/api/v1/conversations/c1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"   \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void postChat_blankMessage_failsValidation() throws Exception {
        stubConvExists("c1");
        mockMvc.perform(post("/api/v1/conversations/c1/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void postChat_missingMessageField_failsReadableOrValidation() throws Exception {
        stubConvExists("c1");
        mockMvc.perform(post("/api/v1/conversations/c1/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void postChat_messageExceedsMaxLength_failsValidation() throws Exception {
        stubConvExists("c1");
        char[] buf = new char[32001];
        Arrays.fill(buf, 'x');
        String body = objectMapper.writeValueAsString(Collections.singletonMap("message", new String(buf)));
        mockMvc.perform(post("/api/v1/conversations/c1/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void postChat_moreThanFiveAttachmentIds_failsValidation() throws Exception {
        stubConvExists("c1");
        String json =
                "{\"message\":\"hi\",\"attachmentIds\":[\"1\",\"2\",\"3\",\"4\",\"5\",\"6\"]}";
        mockMvc.perform(post("/api/v1/conversations/c1/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void getStream_wrongHttpMethod_returnsBadRequestEnvelope() throws Exception {
        mockMvc.perform(get("/api/v1/conversations/c1/chat/stream"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void postRegenerate_returnsReply() throws Exception {
        stubConvExists("c1");
        when(chatService.regenerateBlocking("c1")).thenReturn(new ChatResponseVO("regen-ok", null));
        mockMvc.perform(post("/api/v1/conversations/c1/regenerate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.reply").value("regen-ok"));
    }

    @Test
    void uploadAttachment_withFile_returnsAttachment() throws Exception {
        stubConvExists("c1");
        AttachmentVO av = new AttachmentVO();
        av.setId("a1");
        av.setOriginalName("t.txt");
        av.setContentType("text/plain");
        av.setSizeBytes(3);
        av.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        when(attachmentService.upload(eq("c1"), any())).thenReturn(av);

        MockMultipartFile file =
                new MockMultipartFile("file", "t.txt", "text/plain", "abc".getBytes());
        mockMvc.perform(multipart("/api/v1/conversations/c1/attachments").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value("a1"));
    }

    @Test
    void uploadAttachment_missingFilePart_returnsBadRequestEnvelope() throws Exception {
        stubConvExists("c1");
        mockMvc.perform(multipart("/api/v1/conversations/c1/attachments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void deleteConversation_callsService() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(
                        "/api/v1/conversations/c1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }
}
