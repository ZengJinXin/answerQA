import { http, type Result } from "./http";

export interface ConversationVO {
  id: string;
  title: string;
  createdAt: string;
  updatedAt: string;
}

export interface MessageVO {
  createdAt: string;
  role: string;
  content: string;
  attachmentIds?: string[];
  attachmentNames?: string[];
  /** 仅前端展示：非流式 reasoner 最近一次返回的思维链，刷新后可能丢失（未持久化） */
  reasoning?: string;
}

export interface PublicConfigVO {
  model: string;
  webSearch: boolean;
  baseUrl: string;
  attachmentMaxPerMessage: number;
  attachmentMaxSizeBytes: number;
  attachmentAllowedTypes: string;
}

export interface AttachmentVO {
  id: string;
  originalName: string;
  contentType: string;
  sizeBytes: number;
  createdAt: string;
}

export async function listConversations() {
  const { data } = await http.get<Result<ConversationVO[]>>("/api/v1/conversations");
  return data;
}

export async function deleteConversation(conversationId: string) {
  const { data } = await http.delete<Result<unknown>>(`/api/v1/conversations/${conversationId}`);
  return data;
}

export async function createConversation(title?: string) {
  const { data } = await http.post<Result<ConversationVO>>("/api/v1/conversations", { title });
  return data;
}

export async function listMessages(conversationId: string) {
  const { data } = await http.get<Result<MessageVO[]>>(`/api/v1/conversations/${conversationId}/messages`);
  return data;
}

export async function chatBlocking(
  conversationId: string,
  message: string,
  attachmentIds?: string[],
) {
  const { data } = await http.post<Result<{ reply: string; reasoning?: string }>>(
    `/api/v1/conversations/${conversationId}/chat`,
    { message, attachmentIds: attachmentIds?.length ? attachmentIds : undefined },
  );
  return data;
}

export async function uploadAttachment(conversationId: string, file: File) {
  const base = import.meta.env.VITE_API_BASE || "";
  const form = new FormData();
  form.append("file", file);
  const res = await fetch(`${base}/api/v1/conversations/${conversationId}/attachments`, {
    method: "POST",
    body: form,
  });
  return (await res.json()) as Result<AttachmentVO>;
}

export async function renameConversation(conversationId: string, title: string) {
  const { data } = await http.patch<Result<ConversationVO>>(`/api/v1/conversations/${conversationId}`, {
    title,
  });
  return data;
}

export async function getPublicConfig() {
  const { data } = await http.get<Result<PublicConfigVO>>("/api/v1/public-config");
  return data;
}

export async function regenerateBlocking(conversationId: string) {
  const { data } = await http.post<Result<{ reply: string; reasoning?: string }>>(
    `/api/v1/conversations/${conversationId}/regenerate`,
    {},
  );
  return data;
}
