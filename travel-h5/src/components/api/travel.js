import { showToast } from 'vant'
import router from '../../router'
import { useUserStore } from '../../stores/user'
import { useChatStore } from '../../stores/chat'
import request from '../../utils/request'

// 生成旅游行程推荐
export function recommendTravelApi(data) {
  return request.post('/api/travel/recommend', data)
}

// AI 旅游对话（SSE 流式输出）
export async function chatTravelStreamApi(
    {sessionId,message},
    {onMeta, onChunk, onDone, onError, signal } = {}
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
    const chatStore = useChatStore()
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
      body: JSON.stringify({sessionId: sessionId || null, message }),
      signal,
    })

    if (response.status === 401) {
      // 退出登录后重置聊天状态，防止登录后继续使用旧的 sessionId
      userStore.logout()
      chatStore.resetChat()
      showToast('登录已过期，请重新登录')
      const currentPath = router.currentRoute.value.fullPath
      if (router.currentRoute.value.path !== '/login') {
        router.replace({path: '/login', query: {redirect: currentPath}})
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
    //原始文本行 → 提取 data: 后面的内容 → JSON 解析 → 按 payload 类型分发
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
        if (payload.done === true) { //流结束了
          finishOnce()
          return true
        }
        if (payload.type === 'meta' && payload.sessionId !== undefined) {
          onMeta?.(payload.sessionId) //?.防空保护
          return false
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
      const {done, value} = await reader.read()
      if (done) break

      buffer += decoder.decode(value, {stream: true})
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
  // 获取当前用户的历史会话列表
  export function getChatSessionsApi() {
    return request.get('/api/chat/sessions')
  }

// 获取指定会话下的消息列表
  export function getSessionMessagesApi(sessionId) {
    return request.get(`/api/chat/sessions/${sessionId}/messages`)
  }

// 删除指定历史会话
  export function deleteChatSessionApi(sessionId) {
    return request.delete(`/api/chat/sessions/${sessionId}`)
  }

// 创建对话分享快照，返回 shareKey 短码
export function createShareApi(data) {
  return request.post('/api/chat/share', data)
}

// 公开查询分享详情（免登录）
export function getShareDetailApi(shareKey) {
  return request.get(`/api/share/${shareKey}`)
}