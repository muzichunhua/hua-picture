// @ts-ignore
/* eslint-disable */
import request from '@/request'

/**
 * 查询某张图片的 AI 建议
 * <p>
 * 上传成功后轮询这个接口,直到 aiStatus 不再是 0(待处理)
 */
export async function getAiSuggestionUsingGet(
  params: { pictureId: number | string },
  options?: { [key: string]: any },
) {
  return request<API.BaseResponsePictureAiSuggestionVO_>('/api/picture/ai/suggestion', {
    method: 'GET',
    params: { ...params },
    ...(options || {}),
  })
}

/** 采纳 AI 建议 POST /api/picture/ai/accept */
export async function acceptAiSuggestionUsingPost(
  body: API.AiAcceptRequest,
  options?: { [key: string]: any },
) {
  return request<API.BaseResponseBoolean_>('/api/picture/ai/accept', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    ...(options || {}),
  })
}

/** 驳回 AI 建议 POST /api/picture/ai/reject */
export async function rejectAiSuggestionUsingPost(
  body: API.AiAcceptRequest,
  options?: { [key: string]: any },
) {
  return request<API.BaseResponseBoolean_>('/api/picture/ai/reject', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    ...(options || {}),
  })
}

/** 重新生成 AI 建议 POST /api/picture/ai/retag */
export async function retagPictureUsingPost(
  body: API.AiAcceptRequest,
  options?: { [key: string]: any },
) {
  return request<API.BaseResponseBoolean_>('/api/picture/ai/retag', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    ...(options || {}),
  })
}
