/**
 * 批量上传队列中的一项
 * <p>
 * 单独定义类型,方便组件与页面共享,也便于以后加字段(如进度百分比)。
 */

/** 单项状态:排队 → 上传中 → 已挂上 / 失败 */
export type UploadStatus = 'waiting' | 'uploading' | 'done' | 'error'

export interface UploadTask {
  /** 本地唯一 id,File 本身不是稳定 key */
  uid: string
  file: File
  /** 本地预览地址(objectURL),任务移除时要 revoke */
  previewUrl: string
  status: UploadStatus
  /** 上传成功后的图片 id(雪花 Long,按字符串保存) */
  pictureId?: string
  /** 失败原因,直接展示给用户 */
  error?: string
}
