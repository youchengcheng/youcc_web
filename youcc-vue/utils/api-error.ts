/**
 * 接口错误类型：携带后端业务码、HTTP 状态码与参数校验明细。
 */
export class ApiError extends Error {
  /** 业务错误码（0 成功；-1 表示网络/未知错误） */
  code: number

  /** HTTP 状态码，0 表示未收到响应 */
  status: number

  /** 参数校验失败时的字段明细（40001） */
  fields?: Record<string, string>

  constructor(code: number, message: string, status = 0, fields?: Record<string, string>) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.status = status
    this.fields = fields
  }
}

/**
 * 从 $fetch 抛出的异常中解析后端统一响应体，转换为 ApiError。
 */
export function toApiError(e: any): ApiError {
  const status: number = e?.response?.status ?? 0
  const data = e?.response?._data as
    | { code?: number; message?: string; data?: { fields?: Record<string, string> } }
    | undefined
  const code = typeof data?.code === 'number' ? data.code : -1
  let message = data?.message || e?.message || '请求失败'
  const fields = data?.data?.fields
  // 参数校验失败时把字段明细拼成可读提示
  if (code === 40001 && fields) {
    const detail = Object.values(fields).join('；')
    if (detail) message = detail
  }
  return new ApiError(code, message, status, fields)
}
