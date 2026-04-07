package com.smartqa.server.service;

import com.smartqa.server.common.BusinessException;
import com.smartqa.server.common.ResultCode;
import com.smartqa.server.config.SmartqaAttachmentProperties;
import com.smartqa.server.dto.AttachmentVO;
import com.smartqa.server.entity.mysql.ChatAttachment;
import com.smartqa.server.repository.mysql.ChatAttachmentRepository;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AttachmentService {

    private static final Logger log = LoggerFactory.getLogger(AttachmentService.class);
    private static final Pattern SAFE_NAME = Pattern.compile("[^a-zA-Z0-9._\\-()（）\\u4e00-\\u9fa5 ]+");

    private final ChatAttachmentRepository chatAttachmentRepository;
    private final SmartqaAttachmentProperties properties;

    public AttachmentService(
            ChatAttachmentRepository chatAttachmentRepository, SmartqaAttachmentProperties properties) {
        this.chatAttachmentRepository = chatAttachmentRepository;
        this.properties = properties;
    }

    @Transactional(readOnly = true)
    public List<String> resolveOriginalNames(String conversationId, List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return new ArrayList<String>();
        }
        List<ChatAttachment> rows = chatAttachmentRepository.findAllById(ids);
        Map<String, String> byId = new HashMap<String, String>();
        for (ChatAttachment a : rows) {
            if (conversationId.equals(a.getConversationId())) {
                byId.put(a.getId(), a.getOriginalName());
            }
        }
        List<String> out = new ArrayList<String>();
        for (String id : ids) {
            String name = byId.get(id);
            out.add(name != null ? name : "（附件）");
        }
        return out;
    }

    @Transactional
    public AttachmentVO upload(String conversationId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请选择文件");
        }
        if (file.getSize() > properties.getMaxSizeBytes()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "文件超过大小限制");
        }
        String original = sanitizeOriginalName(file.getOriginalFilename());
        String lower = original.toLowerCase(Locale.ROOT);
        if (!(lower.endsWith(".txt") || lower.endsWith(".md") || lower.endsWith(".pdf"))) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "仅支持 .txt、.md、.pdf");
        }
        final byte[] raw;
        try {
            raw = file.getBytes();
        } catch (Exception e) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "无法读取文件内容");
        }
        String extracted;
        try {
            extracted = extractTextFromBytes(lower, raw);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("extract failed: {}", original, e);
            throw new BusinessException(ResultCode.BAD_REQUEST, "无法解析文件（如 PDF 损坏）");
        }
        extracted = truncate(extracted, properties.getMaxExtractedCharsPerFile());

        String id = UUID.randomUUID().toString();
        Path base = Paths.get(properties.getStorageDir()).toAbsolutePath().normalize();
        Path dir = base.resolve(safePathSegment(conversationId));
        try {
            Files.createDirectories(dir);
        } catch (Exception e) {
            throw new BusinessException(ResultCode.INTERNAL_ERROR, "无法创建上传目录");
        }
        String diskName = id + extension(lower);
        Path target = dir.resolve(diskName);
        try {
            Files.write(target, raw);
        } catch (Exception e) {
            log.warn("save file failed", e);
            throw new BusinessException(ResultCode.INTERNAL_ERROR, "保存文件失败");
        }

        String relative = base.relativize(target).toString().replace('\\', '/');
        ChatAttachment row = new ChatAttachment();
        row.setId(id);
        row.setConversationId(conversationId);
        row.setOriginalName(original);
        row.setContentType(file.getContentType());
        row.setSizeBytes(file.getSize());
        row.setStoragePath(relative);
        row.setExtractedText(extracted);
        chatAttachmentRepository.save(row);

        AttachmentVO vo = new AttachmentVO();
        vo.setId(id);
        vo.setOriginalName(original);
        vo.setContentType(file.getContentType());
        vo.setSizeBytes(file.getSize());
        vo.setCreatedAt(row.getCreatedAt());
        return vo;
    }

    /**
     * 将附件正文拼入用户消息，供发给模型；数据库存用户原文，调用本方法生成实际上下文。
     */
    public String augmentUserMessage(String conversationId, String userMessage, List<String> attachmentIds) {
        if (attachmentIds == null || attachmentIds.isEmpty()) {
            return userMessage;
        }
        if (attachmentIds.size() > properties.getMaxPerMessage()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "单次最多引用 " + properties.getMaxPerMessage() + " 个附件");
        }
        StringBuilder body = new StringBuilder();
        int total = 0;
        int cap = properties.getMaxTotalExtractedChars();
        for (String aid : attachmentIds) {
            if (!StringUtils.hasText(aid)) {
                continue;
            }
            ChatAttachment a =
                    chatAttachmentRepository.findById(aid.trim()).orElseThrow(() -> new BusinessException(
                            ResultCode.BAD_REQUEST, "附件不存在: " + aid));
            if (!conversationId.equals(a.getConversationId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "附件不属于当前会话");
            }
            String text = a.getExtractedText() != null ? a.getExtractedText() : "";
            body.append("--- 附件：")
                    .append(a.getOriginalName())
                    .append(" ---\n");
            if (total + text.length() <= cap) {
                body.append(text).append("\n\n");
                total += text.length();
            } else {
                int rest = cap - total;
                if (rest > 0) {
                    body.append(text, 0, rest).append("\n\n");
                }
                body.append("[系统提示：附件摘录总长度已达上限，后续内容已省略]\n\n");
                break;
            }
        }
        body.append("用户问题：\n").append(userMessage != null ? userMessage : "");
        return body.toString();
    }

    @Transactional
    public void deleteAllForConversation(String conversationId) {
        List<ChatAttachment> list = chatAttachmentRepository.findByConversationIdOrderByCreatedAtAsc(conversationId);
        Path base = Paths.get(properties.getStorageDir()).toAbsolutePath().normalize();
        for (ChatAttachment a : list) {
            try {
                Path p = base.resolve(a.getStoragePath()).normalize();
                if (p.startsWith(base)) {
                    Files.deleteIfExists(p);
                }
            } catch (Exception e) {
                log.debug("delete file skip: {}", a.getStoragePath(), e);
            }
        }
        chatAttachmentRepository.deleteByConversationId(conversationId);
    }

    private static String sanitizeOriginalName(String name) {
        if (!StringUtils.hasText(name)) {
            return "upload";
        }
        String n = name.replace('\\', '/');
        int slash = n.lastIndexOf('/');
        if (slash >= 0) {
            n = n.substring(slash + 1);
        }
        n = SAFE_NAME.matcher(n).replaceAll("_");
        if (n.length() > 200) {
            n = n.substring(0, 200);
        }
        return n;
    }

    private static String safePathSegment(String conversationId) {
        if (!StringUtils.hasText(conversationId) || conversationId.length() > 40) {
            return "unknown";
        }
        return conversationId.replaceAll("[^a-zA-Z0-9\\-]", "_");
    }

    private static String extension(String lowerName) {
        if (lowerName.endsWith(".pdf")) {
            return ".pdf";
        }
        if (lowerName.endsWith(".md")) {
            return ".md";
        }
        return ".txt";
    }

    private static String extractTextFromBytes(String lowerName, byte[] bytes) throws Exception {
        if (lowerName.endsWith(".pdf")) {
            try (PDDocument doc = PDDocument.load(new ByteArrayInputStream(bytes))) {
                PDFTextStripper stripper = new PDFTextStripper();
                return stripper.getText(doc);
            }
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        if (s.length() <= max) {
            return s;
        }
        return s.substring(0, max) + "\n[… 本附件摘录已截断 …]";
    }
}
