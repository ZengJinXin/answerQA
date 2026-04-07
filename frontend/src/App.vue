<template>
  <div class="layout">
    <aside class="sidebar">
      <div class="brand">
        <span class="logo">◇</span>
        <div>
          <div class="title">智能问答</div>
          <div class="sub">DeepSeek-V3.2</div>
        </div>
      </div>
      <el-button type="primary" class="new-btn" round @click="onNewChat">新建对话</el-button>
      <el-input
        v-model="convSearch"
        class="conv-search"
        clearable
        placeholder="搜索会话标题"
        size="small"
      />
      <el-scrollbar class="conv-list">
        <el-dropdown
          v-for="c in filteredConversations"
          :key="c.id"
          class="conv-dropdown"
          trigger="contextmenu"
          @command="(cmd) => onConvContextCommand(cmd, c)"
        >
          <div class="conv-row" :class="{ active: c.id === activeId }">
            <div class="conv-main" @click="selectConv(c.id)">
              <span class="conv-title">{{ c.title }}</span>
            </div>
          </div>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="rename">重命名</el-dropdown-item>
              <el-dropdown-item command="delete">删除对话</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </el-scrollbar>
    </aside>
    <main class="main">
      <header class="topbar">
        <h1>{{ activeTitle }}</h1>
        <div class="topbar-actions">
          <el-button text type="primary" @click="openSettings">设置</el-button>
          <el-switch v-model="streamMode" active-text="流式" inactive-text="整段" />
        </div>
      </header>
      <el-scrollbar ref="scrollRef" class="messages">
        <div v-if="!activeId" class="empty">
          <p>请选择或新建对话</p>
          <p class="empty-hint">试试示例问题：</p>
          <div class="quick-prompts">
            <el-button
              v-for="(q, qi) in quickPrompts"
              :key="qi"
              size="small"
              round
              @click="input = q"
            >
              {{ q }}
            </el-button>
          </div>
        </div>
        <div v-else class="msg-wrap">
          <template v-for="(m, i) in messages" :key="i">
            <details
              v-if="m.role === 'assistant' && m.reasoning"
              class="reasoning-details history-reasoning"
            >
              <summary>思考过程（本段仅展示，不会写入会话历史传给模型）</summary>
              <div class="content markdown-body reasoning-inner" v-html="renderMd(m.reasoning)" />
            </details>
            <div class="bubble" :class="m.role">
              <div class="bubble-head">
                <div class="role">{{ m.role === 'user' ? '我' : '助手' }}</div>
                <div v-if="m.role === 'assistant'" class="msg-toolbar">
                  <el-button link type="primary" size="small" @click="copyPlain(m.content)">
                    复制
                  </el-button>
                  <el-button
                    v-if="i === lastAssistantIndex && !streamingText && !sending"
                    link
                    type="primary"
                    size="small"
                    @click="onRegenerate"
                  >
                    重新生成
                  </el-button>
                </div>
              </div>
              <div v-if="m.role === 'user' && (m.attachmentNames?.length || m.attachmentIds?.length)" class="attach-badge">
                <span class="attach-label">附件</span>
                {{ (m.attachmentNames || m.attachmentIds || []).join(" · ") }}
              </div>
              <div class="content markdown-body" v-html="renderMd(m.content)" />
            </div>
          </template>
          <details v-if="streamingReasoning" class="reasoning-details" open>
            <summary>思考过程（可折叠）</summary>
            <div class="content markdown-body reasoning-inner" v-html="renderMd(streamingReasoning)" />
          </details>
          <div v-if="streamingText" class="bubble assistant">
            <div class="role">助手</div>
            <div class="content markdown-body" v-html="renderMd(streamingText)" />
          </div>
        </div>
      </el-scrollbar>
      <footer
        class="composer"
        :class="{ 'composer-drag': composerDragOver }"
        @dragover.prevent="composerDragOver = true"
        @dragleave.prevent="onComposerDragLeave"
        @drop.prevent="onComposerDrop"
      >
        <input
          ref="fileInputRef"
          type="file"
          class="file-input"
          accept=".txt,.md,.pdf,application/pdf,text/plain,text/markdown"
          multiple
          @change="onFilesPicked"
        />
        <div v-if="uploadingAttachments" class="upload-hint">正在上传附件…</div>
        <div v-if="pendingFiles.length" class="pending-files">
          <el-tag
            v-for="(f, idx) in pendingFiles"
            :key="idx"
            closable
            type="info"
            class="file-tag"
            @close="removePending(idx)"
          >
            {{ f.name }}
          </el-tag>
        </div>
        <el-input
          v-model="input"
          type="textarea"
          :rows="3"
          :disabled="sending"
          spellcheck="false"
          placeholder="可附加 .txt / .md / .pdf；Enter 发送（Shift+Enter 换行）"
          @keydown.enter.exact.prevent="send"
        />
        <div class="actions">
          <el-button :disabled="!activeId || sending" @click="triggerPickFiles">附件</el-button>
          <el-button
            v-if="streamMode && sending"
            type="warning"
            plain
            @click="stopStream"
          >
            停止
          </el-button>
          <el-button :disabled="!activeId || sending || uploadingAttachments" type="primary" @click="send">
            发送
          </el-button>
        </div>
      </footer>
    </main>

    <el-drawer v-model="settingsVisible" title="关于当前助手" size="320px" direction="rtl">
      <div v-if="publicConfig" class="settings-body">
        <p><strong>模型</strong>（API 字段）</p>
        <p class="mono">{{ publicConfig.model }}</p>
        <p class="muted">官方 <code>deepseek-chat</code> / <code>deepseek-reasoner</code> 均为 DeepSeek-V3.2。</p>
        <p><strong>联网搜索</strong></p>
        <p>{{ publicConfig.webSearch ? "已开启（请求体 search）" : "未开启" }}</p>
        <p><strong>API 基址</strong></p>
        <p class="mono break-all">{{ publicConfig.baseUrl }}</p>
        <p><strong>附件</strong></p>
        <p>
          单次最多 {{ publicConfig.attachmentMaxPerMessage }} 个；单文件最大
          {{ Math.round(publicConfig.attachmentMaxSizeBytes / 1024 / 1024) }} MB；类型
          {{ publicConfig.attachmentAllowedTypes }}
        </p>
        <p class="muted">附件仅存于本服务与当前会话，删除会话将一并清理。</p>
        <el-link
          type="primary"
          href="https://api-docs.deepseek.com/quick_start/pricing"
          target="_blank"
          rel="noopener noreferrer"
        >
          查看官方模型与计费说明
        </el-link>
      </div>
      <el-skeleton v-else :rows="6" animated />
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import MarkdownIt from "markdown-it";
import hljs from "highlight.js";
import "highlight.js/styles/github.css";
import * as chatApi from "./api/chatApi";
import type { ConversationVO, MessageVO, PublicConfigVO } from "./api/chatApi";

const md = new MarkdownIt({
  html: false,
  linkify: true,
  breaks: true,
  highlight(str, lang) {
    if (lang && hljs.getLanguage(lang)) {
      try {
        return `<pre class="hljs"><code>${hljs.highlight(str, { language: lang, ignoreIllegals: true }).value}</code></pre>`;
      } catch {
        /* ignore */
      }
    }
    return `<pre class="hljs"><code>${md.utils.escapeHtml(str)}</code></pre>`;
  },
});

const conversations = ref<ConversationVO[]>([]);
const activeId = ref<string | null>(null);
const messages = ref<MessageVO[]>([]);
const input = ref("");
const sending = ref(false);
const streamMode = ref(true);
const streamingText = ref("");
const streamingReasoning = ref("");
const lastStreamError = ref("");
const scrollRef = ref();
const fileInputRef = ref<HTMLInputElement | null>(null);
const pendingFiles = ref<File[]>([]);
const convSearch = ref("");
const settingsVisible = ref(false);
const publicConfig = ref<PublicConfigVO | null>(null);
const composerDragOver = ref(false);
const uploadingAttachments = ref(false);
const streamAbortController = ref<AbortController | null>(null);
const streamUserCancelled = ref(false);

const quickPrompts = [
  "用三句话解释大模型能帮我做什么",
  "把下面这段话改得更口语化：",
  "帮我列一个本周学习计划框架（我填科目即可）",
];

const activeTitle = computed(() => {
  const c = conversations.value.find((x) => x.id === activeId.value);
  return c?.title || "智能问答";
});

const filteredConversations = computed(() => {
  const q = convSearch.value.trim().toLowerCase();
  if (!q) {
    return conversations.value;
  }
  return conversations.value.filter((c) => (c.title || "").toLowerCase().includes(q));
});

const lastAssistantIndex = computed(() => {
  const arr = messages.value;
  for (let i = arr.length - 1; i >= 0; i--) {
    if (arr[i].role === "assistant") {
      return i;
    }
  }
  return -1;
});

function renderMd(text: string) {
  return md.render(text || "");
}

async function loadConversations() {
  const res = await chatApi.listConversations();
  if (res.code === 0) {
    conversations.value = res.data || [];
  }
}

async function selectConv(id: string) {
  activeId.value = id;
  pendingFiles.value = [];
  streamingText.value = "";
  streamingReasoning.value = "";
  const res = await chatApi.listMessages(id);
  if (res.code === 0) {
    messages.value = res.data || [];
    await scrollBottom();
  }
}

async function onNewChat() {
  const res = await chatApi.createConversation();
  if (res.code === 0 && res.data) {
    await loadConversations();
    await selectConv(res.data.id);
    pendingFiles.value = [];
  }
}

function triggerPickFiles() {
  fileInputRef.value?.click();
}

function addFilesToPending(list: FileList | null) {
  if (!list?.length) {
    return;
  }
  const next = [...pendingFiles.value];
  for (let i = 0; i < list.length; i++) {
    const f = list.item(i);
    if (f) {
      next.push(f);
    }
  }
  if (next.length > 5) {
    ElMessage.warning("单次最多 5 个附件");
    pendingFiles.value = next.slice(0, 5);
  } else {
    pendingFiles.value = next;
  }
}

function onFilesPicked(ev: Event) {
  const el = ev.target as HTMLInputElement;
  addFilesToPending(el.files);
  el.value = "";
}

function onComposerDragLeave(ev: DragEvent) {
  const cur = ev.currentTarget as HTMLElement;
  const rel = ev.relatedTarget as Node | null;
  if (rel && cur.contains(rel)) {
    return;
  }
  composerDragOver.value = false;
}

function onComposerDrop(ev: DragEvent) {
  composerDragOver.value = false;
  addFilesToPending(ev.dataTransfer?.files ?? null);
}

function removePending(idx: number) {
  pendingFiles.value = pendingFiles.value.filter((_, i) => i !== idx);
}

function onConvContextCommand(command: string | number, c: ConversationVO) {
  if (command === "rename") {
    renameConversation(c);
    return;
  }
  if (command === "delete") {
    confirmDeleteConv(c);
  }
}

async function renameConversation(c: ConversationVO) {
  try {
    const { value } = await ElMessageBox.prompt("新的会话标题", "重命名", {
      inputValue: c.title,
      confirmButtonText: "保存",
      cancelButtonText: "取消",
      inputPattern: /\S+/,
      inputErrorMessage: "标题不能为空",
    });
    const res = await chatApi.renameConversation(c.id, String(value).trim());
    if (res.code === 0) {
      ElMessage.success("已保存");
      await loadConversations();
    } else {
      ElMessage.error(res.message || "保存失败");
    }
  } catch {
    /* 取消 */
  }
}

async function openSettings() {
  settingsVisible.value = true;
  publicConfig.value = null;
  const res = await chatApi.getPublicConfig();
  if (res.code === 0 && res.data) {
    publicConfig.value = res.data;
  }
}

function copyPlain(text: string) {
  const t = text || "";
  void navigator.clipboard.writeText(t).then(
    () => ElMessage.success("已复制到剪贴板"),
    () => ElMessage.error("复制失败"),
  );
}

function stopStream() {
  streamAbortController.value?.abort();
}

async function onRegenerate() {
  const id = activeId.value;
  if (!id || sending.value) {
    return;
  }
  const list = [...messages.value];
  const last = list[list.length - 1];
  if (!last || last.role !== "assistant") {
    ElMessage.warning("没有可重新生成的助手回复");
    return;
  }
  list.pop();
  messages.value = list;
  sending.value = true;
  streamingText.value = "";
  streamingReasoning.value = "";
  lastStreamError.value = "";
  streamUserCancelled.value = false;
  streamAbortController.value = new AbortController();
  const signal = streamAbortController.value.signal;
  let lastBlockingReasoning: string | undefined;
  try {
    if (streamMode.value) {
      await streamRegenerate(id, signal);
    } else {
      const res = await chatApi.regenerateBlocking(id);
      if (res.code === 0 && res.data) {
        lastBlockingReasoning = res.data.reasoning?.trim() || undefined;
        messages.value = [
          ...messages.value,
          {
            createdAt: new Date().toISOString(),
            role: "assistant",
            content: res.data.reply,
            reasoning: lastBlockingReasoning,
          },
        ];
      } else {
        messages.value = [
          ...messages.value,
          { createdAt: new Date().toISOString(), role: "assistant", content: "错误: " + res.message },
        ];
      }
    }
  } catch (e: unknown) {
    const err = e as { name?: string };
    if (err?.name === "AbortError") {
      streamUserCancelled.value = true;
    } else {
      lastStreamError.value = "重新生成失败";
    }
  } finally {
    streamAbortController.value = null;
    sending.value = false;
    streamingText.value = "";
    streamingReasoning.value = "";
    await loadConversations();
    const mid = activeId.value;
    if (mid) {
      const r = await chatApi.listMessages(mid);
      if (r.code === 0) {
        const loaded = r.data || [];
        if (lastBlockingReasoning && loaded.length > 0) {
          const la = loaded[loaded.length - 1];
          if (la.role === "assistant") {
            messages.value = [...loaded.slice(0, -1), { ...la, reasoning: lastBlockingReasoning }];
          } else {
            messages.value = loaded;
          }
        } else {
          messages.value = loaded;
        }
      }
    }
    if (lastStreamError.value) {
      const errText = lastStreamError.value;
      lastStreamError.value = "";
      messages.value = [
        ...messages.value,
        { createdAt: new Date().toISOString(), role: "assistant", content: "错误: " + errText },
      ];
    }
    if (streamUserCancelled.value) {
      streamUserCancelled.value = false;
      ElMessage.info("已停止接收后续内容（若服务端已完成，刷新列表可看到完整回复）");
      const mid2 = activeId.value;
      if (mid2) {
        const r2 = await chatApi.listMessages(mid2);
        if (r2.code === 0) {
          messages.value = r2.data || [];
        }
      }
    }
  }
}

async function confirmDeleteConv(c: ConversationVO) {
  try {
    await ElMessageBox.confirm(
      `确定删除「${c.title || "未命名"}」及其全部消息？此操作不可恢复。`,
      "删除对话",
      {
        type: "warning",
        confirmButtonText: "删除",
        cancelButtonText: "取消",
      },
    );
  } catch {
    return;
  }
  const res = await chatApi.deleteConversation(c.id);
  if (res.code === 0) {
    ElMessage.success("已删除");
    if (activeId.value === c.id) {
      activeId.value = null;
      messages.value = [];
    }
    await loadConversations();
  } else {
    ElMessage.error(res.message || "删除失败");
  }
}

async function scrollBottom() {
  await nextTick();
  const wrap = scrollRef.value?.wrapRef;
  if (wrap) {
    wrap.scrollTop = wrap.scrollHeight;
  }
}

watch(messages, () => scrollBottom());
watch(streamingText, () => scrollBottom());
watch(streamingReasoning, () => scrollBottom());

async function send() {
  if (!activeId.value || sending.value) {
    return;
  }
  const text = input.value.trim();
  if (!text) {
    return;
  }
  const convId = activeId.value;
  const files = [...pendingFiles.value];
  const attachmentIds: string[] = [];
  uploadingAttachments.value = files.length > 0;
  try {
    for (const f of files) {
      const up = await chatApi.uploadAttachment(convId, f);
      if (up.code !== 0 || !up.data) {
        ElMessage.error(up.message || "附件上传失败");
        return;
      }
      attachmentIds.push(up.data.id);
    }
  } finally {
    uploadingAttachments.value = false;
  }
  pendingFiles.value = [];
  input.value = "";
  const names =
    files.length && attachmentIds.length
      ? files.slice(0, attachmentIds.length).map((f) => f.name)
      : undefined;
  messages.value = [
    ...messages.value,
    {
      createdAt: new Date().toISOString(),
      role: "user",
      content: text,
      attachmentIds: attachmentIds.length ? attachmentIds : undefined,
      attachmentNames: names,
    },
  ];
  sending.value = true;
  streamingText.value = "";
  streamingReasoning.value = "";
  lastStreamError.value = "";
  streamUserCancelled.value = false;
  streamAbortController.value = streamMode.value ? new AbortController() : null;
  const signal = streamAbortController.value?.signal;
  let lastBlockingReasoning: string | undefined;
  try {
    if (streamMode.value) {
      await streamChat(convId, text, attachmentIds, signal);
    } else {
      const res = await chatApi.chatBlocking(convId, text, attachmentIds);
      if (res.code === 0 && res.data) {
        lastBlockingReasoning = res.data.reasoning?.trim() || undefined;
        messages.value = [
          ...messages.value,
          {
            createdAt: new Date().toISOString(),
            role: "assistant",
            content: res.data.reply,
            reasoning: lastBlockingReasoning,
          },
        ];
      } else {
        messages.value = [
          ...messages.value,
          { createdAt: new Date().toISOString(), role: "assistant", content: "错误: " + res.message },
        ];
      }
    }
  } catch (e: unknown) {
    const err = e as { name?: string };
    if (err?.name === "AbortError") {
      streamUserCancelled.value = true;
    }
  } finally {
    streamAbortController.value = null;
    sending.value = false;
    streamingText.value = "";
    streamingReasoning.value = "";
    await loadConversations();
    const mid = activeId.value;
    if (mid) {
      const r = await chatApi.listMessages(mid);
      if (r.code === 0) {
        const list = r.data || [];
        if (lastBlockingReasoning && list.length > 0) {
          const last = list[list.length - 1];
          if (last.role === "assistant") {
            messages.value = [
              ...list.slice(0, -1),
              { ...last, reasoning: lastBlockingReasoning },
            ];
          } else {
            messages.value = list;
          }
        } else {
          messages.value = list;
        }
      }
    }
    if (lastStreamError.value) {
      const errText = lastStreamError.value;
      lastStreamError.value = "";
      messages.value = [
        ...messages.value,
        { createdAt: new Date().toISOString(), role: "assistant", content: "错误: " + errText },
      ];
    }
    if (streamUserCancelled.value) {
      streamUserCancelled.value = false;
      ElMessage.info("已停止接收后续内容（若服务端已完成，列表已同步）");
      const mid2 = activeId.value;
      if (mid2) {
        const r2 = await chatApi.listMessages(mid2);
        if (r2.code === 0) {
          messages.value = r2.data || [];
        }
      }
    }
  }
}

async function consumeSseResponse(res: Response): Promise<void> {
  if (!res.ok) {
    let t = "";
    try {
      t = (await res.text()).trim();
    } catch {
      /* ignore */
    }
    lastStreamError.value = t || `HTTP ${res.status}`;
    return;
  }
  if (!res.body) {
    lastStreamError.value = "无响应体";
    return;
  }
  const reader = res.body.getReader();
  const decoder = new TextDecoder();
  let buffer = "";
  let acc = "";
  let accReasoning = "";
  while (true) {
    const { done, value } = await reader.read();
    if (done) {
      break;
    }
    buffer += decoder.decode(value, { stream: true });
    const parts = buffer.split("\n\n");
    buffer = parts.pop() || "";
    for (const block of parts) {
      const lines = block.split("\n");
      let eventName = "";
      let dataLine = "";
      for (const line of lines) {
        if (line.startsWith("event:")) {
          eventName = line.slice(6).trim();
        } else if (line.startsWith("data:")) {
          dataLine = line.slice(5).trim();
        }
      }
      if (eventName === "error" && dataLine) {
        lastStreamError.value = dataLine;
      }
      if (eventName === "reasoning" && dataLine) {
        accReasoning += dataLine;
        streamingReasoning.value = accReasoning;
      }
      if (eventName === "token" && dataLine) {
        acc += dataLine;
        streamingText.value = acc;
      }
    }
  }
}

async function streamChat(
  conversationId: string,
  message: string,
  attachmentIds: string[] = [],
  signal?: AbortSignal,
) {
  const base = import.meta.env.VITE_API_BASE || "";
  const url = `${base}/api/v1/conversations/${conversationId}/chat/stream`;
  const res = await fetch(url, {
    method: "POST",
    headers: { "Content-Type": "application/json", Accept: "text/event-stream" },
    body: JSON.stringify({
      message,
      attachmentIds: attachmentIds.length ? attachmentIds : undefined,
    }),
    signal,
  });
  await consumeSseResponse(res);
}

async function streamRegenerate(conversationId: string, signal?: AbortSignal) {
  const base = import.meta.env.VITE_API_BASE || "";
  const url = `${base}/api/v1/conversations/${conversationId}/regenerate/stream`;
  const res = await fetch(url, {
    method: "POST",
    headers: { "Content-Type": "application/json", Accept: "text/event-stream" },
    body: "{}",
    signal,
  });
  await consumeSseResponse(res);
}

onMounted(() => {
  loadConversations();
});
</script>

<style scoped>
.layout {
  display: flex;
  height: 100vh;
  background: linear-gradient(160deg, #eef2ff 0%, #f0f9ff 35%, #f8fafc 70%, #ecfeff 100%);
  color: #1e293b;
  font-family: "Segoe UI", system-ui, -apple-system, sans-serif;
  --accent: #0284c7;
  --accent-soft: #e0f2fe;
  --accent-ring: rgba(14, 165, 233, 0.35);
}
.layout ::selection {
  background: #bae6fd;
  color: #0c4a6e;
}
.sidebar {
  width: 280px;
  padding: 20px 16px;
  background: #ffffff;
  border-right: 1px solid #e2e8f0;
  box-shadow: 4px 0 24px rgba(15, 23, 42, 0.04);
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.brand {
  display: flex;
  align-items: center;
  gap: 12px;
}
.logo {
  font-size: 28px;
  color: #0ea5e9;
}
.title {
  font-weight: 700;
  font-size: 18px;
  color: #0f172a;
  letter-spacing: -0.02em;
}
.sub {
  font-size: 12px;
  color: #64748b;
}
.new-btn {
  width: 100%;
}
.conv-list {
  flex: 1;
}
.conv-dropdown {
  display: block;
  width: 100%;
  margin-bottom: 6px;
}
.conv-row {
  position: relative;
  padding: 11px 14px 11px 16px;
  border-radius: 12px;
  background: #f8fafc;
  border: 1px solid transparent;
  transition:
    background 0.15s ease,
    border-color 0.15s ease,
    box-shadow 0.15s ease;
}
.conv-row::before {
  content: "";
  position: absolute;
  left: 6px;
  top: 50%;
  transform: translateY(-50%) scaleY(0);
  width: 3px;
  height: 0;
  border-radius: 2px;
  background: linear-gradient(180deg, #0ea5e9, #6366f1);
  transition: transform 0.2s ease, height 0.2s ease;
}
.conv-row:hover {
  background: #f1f5f9;
  border-color: #cbd5e1;
}
.conv-row.active {
  background: linear-gradient(105deg, #e0f2fe 0%, #f0f9ff 100%);
  border-color: #7dd3fc;
  box-shadow:
    0 0 0 1px rgba(14, 165, 233, 0.12),
    0 4px 14px rgba(14, 165, 233, 0.08);
}
.conv-row.active::before {
  transform: translateY(-50%) scaleY(1);
  height: 60%;
}
.conv-main {
  min-width: 0;
  padding: 2px 0;
  cursor: pointer;
}
.conv-title {
  display: block;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  font-size: 14px;
  color: #334155;
  line-height: 1.4;
}
.conv-row.active .conv-title {
  color: #0c4a6e;
  font-weight: 600;
}
.main {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
  background: rgba(255, 255, 255, 0.72);
  backdrop-filter: blur(16px);
}
.topbar {
  padding: 16px 24px;
  border-bottom: 1px solid #e2e8f0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: rgba(255, 255, 255, 0.9);
}
.topbar h1 {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
  color: #0f172a;
}
.messages {
  flex: 1;
  padding: 20px 24px;
}
.empty {
  text-align: center;
  margin-top: 80px;
  color: #64748b;
  font-size: 15px;
}
.msg-wrap {
  max-width: 900px;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.bubble {
  padding: 14px 16px;
  border-radius: 14px;
  max-width: 100%;
}
.bubble.user {
  align-self: flex-end;
  background: linear-gradient(135deg, #0ea5e9, #6366f1);
  color: #ffffff;
  box-shadow: 0 4px 14px rgba(14, 165, 233, 0.25);
}
.bubble.user .role {
  color: rgba(255, 255, 255, 0.9);
}
.bubble.assistant {
  align-self: flex-start;
  background: #ffffff;
  border: 1px solid #e2e8f0;
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.04);
  color: #1e293b;
}
.reasoning-details {
  align-self: flex-start;
  max-width: 100%;
  padding: 12px 14px;
  border-radius: 14px;
  background: #fffbeb;
  border: 1px dashed #fcd34d;
  font-size: 13px;
  color: #78350f;
}
.reasoning-details summary {
  cursor: pointer;
  font-weight: 600;
  color: #b45309;
  margin-bottom: 8px;
  user-select: none;
}
.reasoning-details summary:hover {
  color: #92400e;
}
.reasoning-inner {
  max-height: 240px;
  overflow-y: auto;
}
.history-reasoning {
  margin-bottom: 4px;
}
.role {
  font-size: 12px;
  opacity: 0.85;
  margin-bottom: 8px;
  color: #64748b;
}
.bubble.assistant .role {
  color: #64748b;
}
.content :deep(p),
.content :deep(li) {
  color: inherit;
}
.content :deep(a) {
  color: #0284c7;
}
.content :deep(pre) {
  border-radius: 8px;
  padding: 12px;
  overflow-x: auto;
  border: 1px solid #e2e8f0;
}
.composer {
  padding: 16px 24px 24px;
  border-top: 1px solid #e2e8f0;
  background: rgba(255, 255, 255, 0.85);
}
.composer :deep(.el-textarea__inner) {
  border-radius: 12px;
  border-color: #cbd5e1;
  background: #ffffff;
  color: #0f172a;
  box-shadow: inset 0 1px 2px rgba(15, 23, 42, 0.04);
}
.composer :deep(.el-textarea__inner:focus) {
  border-color: #38bdf8;
  box-shadow: 0 0 0 3px var(--accent-ring);
}
.actions {
  margin-top: 10px;
  text-align: right;
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}
.file-input {
  position: absolute;
  width: 0;
  height: 0;
  opacity: 0;
  pointer-events: none;
}
.pending-files {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 10px;
}
.file-tag {
  max-width: 100%;
}
.attach-badge {
  font-size: 12px;
  opacity: 0.95;
  margin-bottom: 8px;
  padding: 4px 10px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.2);
  display: inline-block;
}
.attach-label {
  font-weight: 600;
  margin-right: 6px;
}
.conv-search {
  margin-bottom: 4px;
}
.topbar-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}
.bubble-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 8px;
}
.bubble-head .role {
  margin-bottom: 0;
}
.msg-toolbar {
  flex-shrink: 0;
}
.composer-drag {
  outline: 2px dashed #38bdf8;
  outline-offset: 2px;
  border-radius: 12px;
  background: #f0f9ff;
}
.upload-hint {
  font-size: 13px;
  color: #0369a1;
  margin-bottom: 8px;
}
.empty-hint {
  margin-top: 16px;
  font-size: 14px;
  color: #64748b;
}
.quick-prompts {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  justify-content: center;
  max-width: 420px;
  margin: 12px auto 0;
}
.settings-body p {
  margin: 0 0 10px;
  line-height: 1.5;
}
.settings-body .muted {
  color: #64748b;
  font-size: 13px;
}
.settings-body .mono {
  font-family: ui-monospace, monospace;
  font-size: 13px;
  word-break: break-all;
}
.break-all {
  word-break: break-all;
}
</style>
