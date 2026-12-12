<template>
  <div class="chat-page">
    <!-- 顶部导航栏 -->
    <van-nav-bar
      title="AI 旅游助手"
      left-text="返回"
      left-arrow
      fixed
      placeholder
      @click-left="onClickLeft"
    />

    <!-- 中间对话内容区 -->
    <div ref="chatBodyRef" class="chat-body">
      <!-- 空状态 + 常见问题 -->
      <div v-if="messages.length === 0 && !thinking" class="empty-wrapper">
        <van-empty description="开始和 AI 助手对话吧!" />

        <div class="faq-section">
          <p class="faq-title">常见问题</p>
          <div class="faq-list">
            <van-tag
              v-for="item in faqList"
              :key="item"
              mark
              size="large"
              color="#969799"
              text-color="#ffffff"
              class="faq-tag"
              @click="handleSelectFaq(item)"
            >
              {{ item }}
            </van-tag>
          </div>
        </div>
      </div>

      <!-- 一问一答消息列表 -->
      <div v-else class="message-list">
        <div
          v-for="msg in messages"
          :key="msg.id"
          class="message-row"
          :class="msg.role"
        >
          <div class="avatar" :class="msg.role">
            <van-icon :name="msg.role === 'user' ? 'user-o' : 'service-o'" />
          </div>
          <div class="message-bubble">
            {{ msg.content }}
          </div>
        </div>

        <!-- AI 正在思考中转圈提示 -->
        <div v-if="thinking" class="message-row assistant">
          <div class="avatar assistant">
            <van-icon name="service-o" />
          </div>
          <div class="message-bubble thinking-bubble">
            <van-loading type="spinner" size="16px" color="#969799">
              AI 正在思考中...
            </van-loading>
          </div>
        </div>
      </div>
    </div>

    <!-- 底部输入栏（位于 Tabbar 上方） -->
    <div class="chat-input-bar">
      <div class="input-wrapper">
        <van-field
          v-model="inputText"
          class="chat-field"
          placeholder="输入您的问题..."
          :border="false"
          autocomplete="off"
          :disabled="isReplying"
          @keyup.enter="handleSend"
        />
        <van-button
          type="primary"
          size="small"
          class="send-btn"
          :disabled="!inputText.trim() || isReplying"
          @click="handleSend"
        >
          发送
        </van-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { nextTick, onUnmounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { chatTravelStreamApi } from '../components/api/travel'

const router = useRouter()

// 底部输入框双向绑定的用户输入文本
const inputText = ref('')
// 对话消息列表，每项格式为 { id, role: 'user' | 'assistant', content }
const messages = ref([])
// 是否正在等待 AI 返回首段内容（控制「AI 正在思考中...」转圈提示，收到首字即关闭）
const thinking = ref(false)
// AI 是否正在完整回复中（从发送到流结束全程为 true，用于禁用输入和发送按钮防重复提交）
const isReplying = ref(false)
// 中间对话内容区的 DOM 容器引用，用于每次发消息/收回复后自动滚到底部
const chatBodyRef = ref(null)
// 请求中断控制器实例，用于在组件卸载或离开页面时主动断开正在进行的 SSE 流连接
let abortController = null

const faqList = [
  '北京有哪些必去的景点?',
  '上海美食推荐',
  '成都三日游攻略',
  '如何选择旅行保险?',
]

/**
 * 点击顶部导航栏左侧「返回」按钮，回到上一页
 */
function onClickLeft() {
  if (window.history.state?.back) {
    router.back()
  } else {
    router.replace('/')
  }
}

/**
 * 等待 DOM 更新后，将对话内容区自动滚动到最底部以显示最新消息
 */
async function scrollToBottom() {
  await nextTick()
  if (chatBodyRef.value) {
    //把滚动条直接拉到最底
    chatBodyRef.value.scrollTop = chatBodyRef.value.scrollHeight
  }
}

/**
 * 点击空状态下的常见问题标签，自动填入问题并立即发送
 * @param {string} question 选中的常见问题文本
 */
function handleSelectFaq(question) {
  if (isReplying.value) return
  inputText.value = question
  handleSend()
}

/**
 * 发送用户消息并发起 POST /api/travel/chat SSE 流式请求，实时渲染 AI 回复
 */
async function handleSend() {
  const text = inputText.value.trim()
  if (!text || isReplying.value) return

  // 1. 插入用户提问
  messages.value.push({ //往数组里追加一条元素
    id: Date.now(),
    role: 'user',
    content: text,
  })
  inputText.value = ''

  // 2. 开启「AI 正在思考中...」并锁定发送
  thinking.value = true
  isReplying.value = true
  await scrollToBottom()

  // 3. 发起 POST /api/travel/chat SSE 流式请求
  abortController = new AbortController()
  let aiMessage = null

  // 为什么用fetch，而不用axios
  // 浏览器端 axios 底层默认是 XHR，不适`原生ReadableStream` 合逐块消费流；原生 EventSource 又只支持 GET，无法 POST 传 { message }。
  await chatTravelStreamApi(text, {
      signal: abortController.signal,
      /**
       * 接收到流式片段时的回调：关闭思考状态，创建或追加 AI 气泡内容
       */
      onChunk(chunk) {
        if (!aiMessage) {
          // 收到首段内容时关闭「思考中」，创建 AI 消息气泡
          thinking.value = false
          aiMessage = reactive({
            id: Date.now() + 1,
            role: 'assistant',
            content: '',
          })
          messages.value.push(aiMessage)
        }
        aiMessage.content += chunk
        scrollToBottom()
      },
      /**
       * 流式输出正常结束时的回调：关闭加载态并解锁输入
       */
      onDone() {
        thinking.value = false
        isReplying.value = false
        scrollToBottom()
      },
      /**
       * 流式请求发生异常时的回调：恢复输入状态并在无内容时提示错误
       */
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
        scrollToBottom()
      },
    })

  abortController = null
}

// 组件卸载（如离开对话页）时主动中断未完成的 SSE 请求，避免资源浪费
onUnmounted(() => {
  abortController?.abort()
})
</script>

<style scoped>
.chat-page {
  height: 100vh;
  background-color: #f7f8fa;
  display: flex;
  flex-direction: column;
  padding-bottom: 108px;
  box-sizing: border-box;
  overflow: hidden;
}

.chat-page :deep(.van-nav-bar__title) {
  font-weight: 600;
  font-size: 16px;
  color: #1d2129;
}

.chat-body {
  flex: 1;
  padding: 16px 14px;
  overflow-y: auto;
}

.empty-wrapper {
  padding-top: 64px;
  display: flex;
  flex-direction: column;
  align-items: center;
}

.empty-wrapper :deep(.van-empty) {
  padding: 0;
}

.empty-wrapper :deep(.van-empty__description) {
  margin-top: 16px;
  font-size: 14px;
  color: #969799;
}

.faq-section {
  margin-top: 48px;
  width: 100%;
  text-align: center;
}

.faq-title {
  margin: 0 0 16px;
  font-size: 14px;
  color: #969799;
}

.faq-list {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 12px 14px;
  padding: 0 8px;
}

.faq-tag {
  padding: 6px 12px;
  font-size: 13px;
  cursor: pointer;
}

.message-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.message-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.message-row.user {
  flex-direction: row-reverse;
}

.avatar {
  flex-shrink: 0;
  width: 34px;
  height: 34px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
}

.avatar.assistant {
  background-color: #e8f3ff;
  color: #4688f1;
}

.avatar.user {
  background-color: #4688f1;
  color: #ffffff;
}

.message-bubble {
  max-width: 74%;
  padding: 10px 14px;
  border-radius: 12px;
  font-size: 14px;
  line-height: 1.6;
  text-align: left;
  white-space: pre-wrap;
  word-break: break-word;
}

.message-row.user .message-bubble {
  background-color: #4688f1;
  color: #ffffff;
  border-top-right-radius: 4px;
}

.message-row.assistant .message-bubble {
  background-color: #ffffff;
  color: #323233;
  border-top-left-radius: 4px;
  box-shadow: 0 1px 6px rgba(0, 0, 0, 0.04);
}

.thinking-bubble {
  padding: 10px 14px;
}

.thinking-bubble :deep(.van-loading__text) {
  color: #969799;
  font-size: 13px;
}

.chat-input-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 50px;
  background-color: #ffffff;
  border-top: 1px solid #f0f1f3;
  padding: 8px 14px;
  z-index: 10;
}

.input-wrapper {
  display: flex;
  align-items: center;
  background-color: #f5f6f8;
  border-radius: 22px;
  padding: 4px 6px 4px 12px;
}

.chat-field {
  flex: 1;
  background: transparent;
  padding: 6px 8px 6px 4px;
}

.chat-field :deep(.van-field__control) {
  font-size: 14px;
  color: #323233;
}

.chat-field :deep(.van-field__control::placeholder) {
  color: #c8c9cc;
}

.send-btn {
  flex-shrink: 0;
  height: 32px;
  padding: 0 14px;
  border-radius: 6px;
  font-size: 13px;
  background-color: #4688f1;
  border-color: #4688f1;
}
</style>
