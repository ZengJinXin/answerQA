package com.smartqa.server.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.smartqa.server.client.DeepSeekProperties;
import com.smartqa.server.config.SmartqaAttachmentProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = PublicConfigController.class)
@Import(GlobalExceptionHandler.class)
class PublicConfigControllerMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private DeepSeekProperties deepSeekProperties;

    @MockBean
    private SmartqaAttachmentProperties attachmentProperties;

    @BeforeEach
    void setUp() {
        when(deepSeekProperties.getModel()).thenReturn("deepseek-chat");
        when(deepSeekProperties.isWebSearch()).thenReturn(true);
        when(deepSeekProperties.getBaseUrl()).thenReturn("https://api.deepseek.com");
        when(attachmentProperties.getMaxPerMessage()).thenReturn(5);
        when(attachmentProperties.getMaxSizeBytes()).thenReturn(10485760L);
    }

    @Test
    void publicConfig_returnsModelAndAttachmentPolicy() throws Exception {
        mockMvc.perform(get("/api/v1/public-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.model").value("deepseek-chat"))
                .andExpect(jsonPath("$.data.webSearch").value(true))
                .andExpect(jsonPath("$.data.attachmentMaxPerMessage").value(5));
    }
}
