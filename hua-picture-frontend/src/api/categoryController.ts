// @ts-ignore
/* eslint-disable */
import request from '@/request'

/** 列出全部分类(按排序值升序,公开接口) */
export async function listCategoryUsingGet(options?: { [key: string]: any }) {
  return request<API.BaseResponseListCategory_>('/api/category/list', {
    method: 'GET',
    ...(options || {}),
  })
}

/** 新增分类(仅管理员) */
export async function addCategoryUsingPost(
  body: API.CategoryAddRequest,
  options?: { [key: string]: any },
) {
  return request<API.BaseResponseLong_>('/api/category/add', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    ...(options || {}),
  })
}

/** 修改分类(仅管理员,改名同步已有图片) */
export async function updateCategoryUsingPost(
  body: API.CategoryUpdateRequest,
  options?: { [key: string]: any },
) {
  return request<API.BaseResponseBoolean_>('/api/category/update', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    ...(options || {}),
  })
}

/** 删除分类(仅管理员,已有图片上的该分类会被移除) */
export async function deleteCategoryUsingPost(
  body: API.DeleteRequest,
  options?: { [key: string]: any },
) {
  return request<API.BaseResponseBoolean_>('/api/category/delete', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    ...(options || {}),
  })
}
