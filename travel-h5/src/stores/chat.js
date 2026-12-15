import {reactive, ref} from 'vue'
import {defineStore} from 'pinia'
import {chatTravelStreamApi, getSessionMessagesApi} from '../components/api/travel'

export const useChatStore = defineStore(
    'chat',
    () => {
        const currentSessionId = ref(null) // 当前会话 ID，null 表示新对话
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
                await chatTravelStreamApi(
                    {sessionId: currentSessionId.value, message: content}, // 带上 sessionId
                    {
                        signal: abortController.signal,
                        onMeta(sessionId) { // 👈 新增：接收后端新建的 sessionId
                            currentSessionId.value = sessionId
                        },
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
            currentSessionId.value = null // 清空时一并重置会话 ID
            messages.value = []
        }

        function startNewChat() {
            if (isReplying.value) return
            currentSessionId.value = null
            messages.value = []
        }

        // 加载历史会话消息（历史记录页点进来用）
        async function loadSession(sessionId) {
            stopReply()
            const list = await getSessionMessagesApi(sessionId)
            currentSessionId.value = sessionId
            messages.value = Array.isArray(list) ? list : []
        }

        // 退出登录时彻底重置
        function resetChat() {
            stopReply()
            currentSessionId.value = null
            messages.value = []
        }

        return {
            currentSessionId,
            messages,
            thinking,
            isReplying,
            sendMessage,
            stopReply,
            startNewChat,
            loadSession,
            clearMessages,
            resetChat
        }
    },
    {
        persist: {
            key: 'travel-chat',
            storage: localStorage,
            pick: ['currentSessionId','messages'], //pick 不持久化 thinking 和 isReplying——避免流式输出一半时用户刷新浏览器，导致页面一直卡在转圈状态。
        },
    }
)
