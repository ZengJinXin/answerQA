package com.smartqa.server.controller;

import com.smartqa.server.client.DeepSeekProperties;
import com.smartqa.server.common.Result;
import com.smartqa.server.config.SmartqaAttachmentProperties;
import com.smartqa.server.dto.PublicConfigVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class PublicConfigController {

    private final DeepSeekProperties deepSeekProperties;
    private final SmartqaAttachmentProperties attachmentProperties;

    public PublicConfigController(
            DeepSeekProperties deepSeekProperties, SmartqaAttachmentProperties attachmentProperties) {
        this.deepSeekProperties = deepSeekProperties;
        this.attachmentProperties = attachmentProperties;
    }

    @GetMapping("/public-config")
    public Result<PublicConfigVO> publicConfig() {
        PublicConfigVO vo = new PublicConfigVO();
        vo.setModel(deepSeekProperties.getModel());
        vo.setWebSearch(deepSeekProperties.isWebSearch());
        vo.setBaseUrl(deepSeekProperties.getBaseUrl());
        vo.setAttachmentMaxPerMessage(attachmentProperties.getMaxPerMessage());
        vo.setAttachmentMaxSizeBytes(attachmentProperties.getMaxSizeBytes());
        vo.setAttachmentAllowedTypes(".txt, .md, .pdf");
        return Result.success(vo);
    }
}
