/**
 * 通用展示格式化工具:时间、文件大小
 */

/** 时间格式化:后端返回 ISO 时间,展示为 yyyy-MM-dd HH:mm:ss */
export const formatTime = (value?: string) => {
  if (!value) {
    return '-'
  }
  return value.replace('T', ' ').slice(0, 19)
}

/** 文件大小格式化:字节转为人类可读单位 */
export const formatSize = (bytes?: number) => {
  if (bytes === undefined || bytes === null) {
    return '-'
  }
  if (bytes < 1024) {
    return `${bytes} B`
  }
  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(1)} KB`
  }
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

/**
 * 展示用图片地址:返回上传时云端压缩生成的 webp 变体(同路径、扩展名换 .webp)
 * <p>
 * 实测变体 key 规则:xxx.jpg -> xxx.webp(数据万象 setIsCompress 生成)。
 * 下载/放大预览仍用原图 url;老图(无变体)由调用方回退原图。
 */
export const toDisplayUrl = (url?: string) => {
  if (!url) {
    return ''
  }
  const dotIndex = url.lastIndexOf('.')
  if (dotIndex < 0) {
    return url
  }
  return url.substring(0, dotIndex) + '.webp'
}

/**
 * 列表缩略图地址:优先使用后端返回的 thumbUrl(上传时数据万象生成的 600px webp),
 * 老图无 thumbUrl 时退化为原图的 webp 变体
 */
export const toThumbUrl = (picture?: { thumbUrl?: string; url?: string }) => {
  if (picture?.thumbUrl) {
    return picture.thumbUrl
  }
  return toDisplayUrl(picture?.url)
}
