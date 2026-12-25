// @ts-ignore
/* eslint-disable */
import request from '@/request'

/** 列出全部标签(按排序值升序,公开接口) */
export async function listTagUsingGet(options?: { [key: string]: any }) {
  return request<API.BaseResponseListTag_>('/api/tag/list', {
    method: 'GET',
    ...(options || {}),
  })
}

/** 新增标签(仅管理员) */
export async function addTagUsingPost(body: API.TagAddRequest, options?: { [key: string]: any }) {
  return request<API.BaseResponseLong_>('/api/tag/add', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    ...(options || {}),
  })
}

/** 修改标签(仅管理员,改名同步已有图片) */
export async function updateTagUsingPost(
  body: API.TagUpdateRequest,
  options?: { [key: string]: any },
) {
  return request<API.BaseResponseBoolean_>('/api/tag/update', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    ...(options || {}),
  })
}

/** 删除标签(仅管理员,已有图片上的该标签会被移除) */
export async function deleteTagUsingPost(
  body: API.DeleteRequest,
  options?: { [key: string]: any },
) {
  return request<API.BaseResponseBoolean_>('/api/tag/delete', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    ...(options || {}),
  })
}
