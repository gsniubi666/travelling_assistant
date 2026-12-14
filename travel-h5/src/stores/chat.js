import { reactive, ref } from 'vue'
import { defineStore } from 'pinia'
import { chatTravelStreamApi } from '../components/api/travel'

export const useChatStore = defineStore(
  'chat',
  () => {
    const messages = ref([])
    const thinking = ref(false)
    const isReplying = ref(false)
    let abortController = null

    async function sendMessage(text) {
      const content = text.trim()
      if (!content || isReplying.value) return

      messages.value.push({
        id: Date.now(),
        role: 'user',
        content,
      })

      thinking.value = true
      isReplying.value = true
      abortController = new AbortController()
      let aiMessage = null

      try {
        await chatTravelStreamApi(content, {
          signal: abortController.signal,
          onChunk(chunk) {
            if (!aiMessage) {
              thinking.value = false
              aiMessage = reactive({
                id: Date.now() + 1,
                role: 'assistant',
                content: '',
              })
              messages.value.push(aiMessage)
            }
            aiMessage.content += chunk
          },
          onDone() {
            thinking.value = false
            isReplying.value = false
          },
          onError(err) {
            thinking.value = false
            isReplying.value = false
            if (!aiMessage) {
              messages.value.push({
                id: Date.now() + 1,
                role: 'assistant',
                content: `抱歉，回复失败：${err?.message || '请稍后重试'}`,
              })
            }
          },
        })
      } finally {
        abortController = null
      }
    }

    function stopReply() {
      if (!isReplying.value) return
      abortController?.abort()
      abortController = null
      thinking.value = false
      isReplying.value = false
    }

    function clearMessages() {
      if (isReplying.value) return
      messages.value = []
    }

    return {
      messages,
      thinking,
      isReplying,
      sendMessage,
      stopReply,
      clearMessages,
    }
  },
  {
    persist: {
      key: 'travel-chat',
      storage: localStorage,
      pick: ['messages'], //pick 只持久化 messages，不持久化 thinking 和 isReplying——避免流式输出一半时用户刷新浏览器，导致页面一直卡在转圈状态。
    },
  }
)
