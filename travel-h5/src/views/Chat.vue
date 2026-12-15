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
    >
      <template #right>
        <span
            v-if="messages.length > 0 && !isReplying"
            class="nav-new-chat"
            @click="handleNewChat"
        >
          <van-icon name="add-o"/>
          新对话
        </span>
      </template>
    </van-nav-bar>

    <!-- 中间对话内容区 -->
    <div ref="chatBodyRef" class="chat-body">
      <!-- 空状态 + 常见问题 & 猜你想问 -->
      <div v-if="messages.length === 0 && !thinking" class="empty-wrapper">
        <van-empty description="开始和 AI 助手对话吧!"/>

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

        <div class="faq-section hot-faq-section">
          <p class="faq-title">猜你想问 · 季节热榜</p>
          <div class="faq-list">
            <van-tag
                v-for="item in seasonHotList"
                :key="item"
                mark
                size="large"
                color="#e8f3ff"
                text-color="#4688f1"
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
            <van-icon :name="msg.role === 'user' ? 'user-o' : 'service-o'"/>
          </div>
          <div class="message-bubble">
            {{ msg.content }}
          </div>
        </div>

        <!-- AI 正在思考中转圈提示 -->
        <div v-if="thinking" class="message-row assistant">
          <div class="avatar assistant">
            <van-icon name="service-o"/>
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
        <!-- 正在回复时显示停止按钮 -->
        <button
            v-if="isReplying"
            type="button"
            class="stop-btn"
            aria-label="停止回答"
            @click="handleStop"
        >
          <span class="stop-ring">
            <span class="stop-square"></span>
          </span>
        </button>

        <!-- 空闲时显示发送按钮 -->
        <van-button
            v-else
            type="primary"
            size="small"
            class="send-btn"
            :disabled="!inputText.trim()"
            @click="handleSend"
        >
          发送
        </van-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import {nextTick, onActivated, onMounted, ref, watch} from 'vue'
import {storeToRefs} from 'pinia'
import {useRouter} from 'vue-router'
import {showConfirmDialog, showToast} from 'vant'
import {useChatStore} from '../stores/chat'

defineOptions({name: 'Chat'})

const router = useRouter()
const chatStore = useChatStore()
const {messages, thinking, isReplying} = storeToRefs(chatStore)

// 底部输入框双向绑定的用户输入文本
const inputText = ref('')
// 中间对话内容区的 DOM 容器引用，用于每次发消息/收回复后自动滚到底部
const chatBodyRef = ref(null)

const faqList = [
  '北京有哪些必去的景点?',
  '上海美食推荐',
  '成都三日游攻略',
  '如何选择旅行保险?',
]

const seasonHotList = [
  '冬季国内有哪些暖冬旅游城市推荐?',
  '春节出游怎么规划才能避开人潮?',
  '带老人和小孩出行有什么实用建议?',
  '自由行出发前必带物品清单',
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

async function handleClear() {
  if (messages.value.length === 0 || isReplying.value) return
  try {
    await showConfirmDialog({
      title: '提示',
      message: '确定要清空本次对话吗？',
    })
    chatStore.clearMessages()
  } catch {
    // 用户点击取消，不做处理
  }
}

// 点击顶部导航栏右侧「新对话」按钮，开启新对话
function handleNewChat() {
  if (isReplying.value) return
  chatStore.startNewChat()
  showToast('已开启新对话')
}

/**
 * 等待 DOM 更新后，将对话内容区自动滚动到最底部以显示最新消息
 */
async function scrollToBottom() {
  await nextTick()
  if (chatBodyRef.value) {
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
 * 手动停止 AI 流式回答：中断 fetch 请求并重置思考/回复状态
 */
function handleStop() {
  chatStore.stopReply()
}

/**
 * 发送用户消息并发起 POST /api/travel/chat SSE 流式请求，实时渲染 AI 回复
 */
async function handleSend() {
  const text = inputText.value.trim()
  if (!text || isReplying.value) return
  inputText.value = ''
  await chatStore.sendMessage(text)
}

watch(
    () => [
      messages.value.length,
      messages.value[messages.value.length - 1]?.content,
      thinking.value,
    ],
    () => {
      scrollToBottom()
    }
)

onMounted(() => {
  if (messages.value.length > 0 || thinking.value) {
    scrollToBottom()
  }
})

onActivated(() => {
  if (messages.value.length > 0 || thinking.value) {
    scrollToBottom()
  }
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
  margin-top: 32px;
  width: 100%;
  text-align: center;
}

.hot-faq-section {
  margin-top: 22px;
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

.stop-btn {
  flex-shrink: 0;
  width: 34px;
  height: 34px;
  padding: 0;
  border: none;
  border-radius: 50%;
  background-color: #f0f1f3;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
}

.stop-btn:active {
  background-color: #e5e6eb;
}

.stop-ring {
  width: 20px;
  height: 20px;
  border: 1.8px solid #1d2129;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
}

.stop-square {
  width: 7px;
  height: 7px;
  border-radius: 1.5px;
  background-color: #1d2129;
}
.nav-new-chat {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 14px;
  color: #4688f1;
  cursor: pointer;
}
</style>
