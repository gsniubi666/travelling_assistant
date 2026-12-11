import { showToast } from 'vant'
import router from '../../router'
import { useUserStore } from '../../stores/user'
import request from '../../utils/request'

// 生成旅游行程推荐
export function recommendTravelApi(data) {
  return request.post('/api/travel/recommend', data)
}

// AI 旅游对话（SSE 流式输出）
export async function chatTravelStreamApi(
  message,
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
    const userStore = useUserStore()
    const baseURL = request.defaults.baseURL || ''
    const headers = {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream',
    }
    if (userStore.token) {
      headers.Authorization = userStore.token
    }

    const response = await fetch(`${baseURL}/api/travel/chat`, {
      method: 'POST',
      headers,
      body: JSON.stringify({ message }),
      signal,
    })

    if (response.status === 401) {
      userStore.logout()
      showToast('登录已过期，请重新登录')
      const currentPath = router.currentRoute.value.fullPath
      if (router.currentRoute.value.path !== '/login') {
        router.replace({ path: '/login', query: { redirect: currentPath } })
      }
      throw new Error('未登录或登录已过期')
    }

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
        if (
          payload.type === 'chunk' &&
          payload.content !== undefined &&
          payload.content !== null
        ) {
          onChunk?.(payload.content)
        }
      } catch (parseErr) {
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
        if (handleLine(line)) return
      }
    }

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
