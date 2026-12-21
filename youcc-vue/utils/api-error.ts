/**
 * 接口错误：统一携带业务码、HTTP 状态码与参数校验明细。
 */
export class ApiError extends Error {
  /** 业务错误码（200 成功；-1 表示网络或未知错误） */
  code: number

  /** HTTP 状态码，0 表示未收到响应 */
  status: number

  /** 40001 参数校验失败时的字段明细 */
  fields?: Record<string, string>

  constructor(code: number, message: string, status = 0, fields?: Record<string, string>) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.status = status
    this.fields = fields
  }
}

/** 把接口错误转成 Nuxt 错误页（详情页 404、其余按 502 兜底） */
export function toPageError(error: unknown): never {
  const err = error as ApiError
  const statusCode = err?.status || (err?.code === 40401 ? 404 : 502)
  throw createError({
    statusCode,
    statusMessage: err?.message || '内容加载失败，请稍后重试',
  })
}
