import axios from 'axios'
import { showToast } from 'vant'

// 开发环境走 Vite 代理（/api -> http://127.0.0.1:8086），避免跨域
const BASE_URL = import.meta.env.DEV ? '' : 'http://127.0.0.1:8086'

const request = axios.create({
  baseURL: BASE_URL,
  timeout: 180000,
  headers: {
    'Content-Type': 'application/json',
  },
})

// 请求拦截器
request.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

// 响应拦截器
request.interceptors.response.use(
  (response) => {
    const res = response.data
    // 兼容后端 Result<T> { success, code, message, data, error }
    if (res && typeof res === 'object' && 'code' in res) {
      if (res.code === 200 || res.code === 0) {
        return res.data !== undefined ? res.data : res
      }
      const msg = res.message || res.error || res.msg || '请求失败'
      showToast(msg)
      return Promise.reject(new Error(msg))
    }
    return res
  },
  (error) => {
    const msg =
      error.response?.data?.message ||
      error.response?.data?.error ||
      error.response?.data?.msg ||
      (error.code === 'ECONNABORTED'
        ? '请求超时，请稍后重试'
        : '网络请求失败，请检查后端服务是否启动')
    showToast(msg)
    return Promise.reject(error)
  }
)

export function get(url, params, config = {}) {
  return request.get(url, { params, ...config })
}

export function post(url, data, config = {}) {
  return request.post(url, data, config)
}

/**
 * POST SSE 流式请求封装（适配后端 StreamChunkVO / StreamDoneVO / StreamErrorVO）
 */
export async function fetchStream(
  url,
  data,
  { onChunk, onDone, onError, signal } = {}
) {
  let finished = false
  const finishOnce = () => {
    if (!finished) {
      finished = true
      onDone?.()
    }
  }

  try {
    const headers = {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream',
    }
    const token = localStorage.getItem('token')
    if (token) {
      headers.Authorization = `Bearer ${token}`
    }

    const response = await fetch(`${BASE_URL}${url}`, {
      method: 'POST',
      headers,
      body: JSON.stringify(data),
      signal,
    })

    if (!response.ok) {
      let errMsg = `请求失败 (${response.status})`
      try {
        const errJson = await response.json()
        errMsg = errJson.message || errJson.error || errMsg
      } catch {
        // ignore parse error
      }
      throw new Error(errMsg)
    }

    if (!response.body) {
      throw new Error('当前浏览器不支持流式响应')
    }

    const reader = response.body.getReader()
    const decoder = new TextDecoder('utf-8')
    let buffer = ''

    const handleLine = (rawLine) => {
      const line = rawLine.trim()
      if (!line || !line.startsWith('data:')) return false

      const jsonStr = line.slice(5).trim()
      if (!jsonStr) return false

      try {
        const payload = JSON.parse(jsonStr)
        if (payload.error) {
          throw new Error(payload.error)
        }
        if (payload.done === true) {
          finishOnce()
          return true
        }
        if (payload.type === 'chunk' && payload.content !== undefined && payload.content !== null) {
          onChunk?.(payload.content)
        }
      } catch (parseErr) {
        // 如果是上面显式抛出的业务错误，继续向外抛
        if (parseErr instanceof Error && !jsonStr.startsWith('{')) {
          onChunk?.(jsonStr)
        } else if (parseErr instanceof SyntaxError) {
          onChunk?.(jsonStr)
        } else {
          throw parseErr
        }
      }
      return false
    }

    while (true) {
      const { done, value } = await reader.read()
      if (done) break

      buffer += decoder.decode(value, { stream: true })
      const lines = buffer.split(/\r?\n/)
      buffer = lines.pop() || ''

      for (const line of lines) {
        const shouldStop = handleLine(line)
        if (shouldStop) return
      }
    }

    // 处理流结束时残留的最后一行
    if (buffer.trim()) {
      handleLine(buffer)
    }
    finishOnce()
  } catch (err) {
    if (err?.name === 'AbortError') return
    const msg = err?.message || '流式对话请求失败'
    showToast(msg)
    onError?.(err instanceof Error ? err : new Error(msg))
  }
}

export default request
