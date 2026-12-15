<template>
  <div class="history-page">
    <van-nav-bar
        title="历史记录"
        left-text="返回"
        left-arrow
        fixed
        placeholder
        @click-left="handleBack"
    />

    <!-- 加载中 -->
    <div v-if="loading" class="state-box">
      <van-loading size="26px" vertical color="#4688f1">
        正在加载历史记录...
      </van-loading>
    </div>

    <!-- 空状态 -->
    <div v-else-if="groupedList.length === 0" class="state-box">
      <van-empty description="暂无历史对话记录" />
      <van-button type="primary" size="small" round @click="goNewChat">
        去开启一段新对话
      </van-button>
    </div>

    <!-- 按日期分组展示 -->
    <div v-else class="history-content">
      <div v-for="group in groupedList" :key="group.dateLabel" class="date-group">
        <div class="date-title">{{ group.dateLabel }}</div>

        <van-cell-group inset class="session-group">
          <van-swipe-cell v-for="item in group.items" :key="item.id">
            <van-cell
                :title="item.title || '新对话'"
                :label="formatTime(item.updateTime || item.createTime)"
                is-link
                center
                @click="handleOpenSession(item.id)"
            >
              <template #icon>
                <van-icon name="chat-o" class="session-icon" />
              </template>
            </van-cell>

            <template #right>
              <van-button
                  square
                  type="danger"
                  text="删除"
                  class="delete-btn"
                  @click="handleDelete(item)"
              />
            </template>
          </van-swipe-cell>
        </van-cell-group>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  closeToast,
  showConfirmDialog,
  showLoadingToast,
  showSuccessToast,
} from 'vant'
import {
  deleteChatSessionApi,
  getChatSessionsApi,
} from '../components/api/travel'
import { useChatStore } from '../stores/chat'

const router = useRouter()
const chatStore = useChatStore()

const loading = ref(true)
const sessions = ref([])

function toDateStr(date) {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

function getDateLabel(rawTime) {
  if (!rawTime) return '未知日期'
  const datePart = String(rawTime).slice(0, 10)
  const today = new Date()
  const yesterday = new Date(today)
  yesterday.setDate(today.getDate() - 1)

  if (datePart === toDateStr(today)) return '今天'
  if (datePart === toDateStr(yesterday)) return '昨天'
  return datePart
}

function formatTime(rawTime) {
  if (!rawTime) return ''
  const str = String(rawTime)
  return str.length >= 16 ? `最后对话 ${str.slice(11, 16)}` : str
}

// 按日期分组（保持后端倒序）
const groupedList = computed(() => {
  const groups = []
  const map = new Map()

  for (const item of sessions.value) {
    const label = getDateLabel(item.updateTime || item.createTime)
    if (!map.has(label)) {
      const group = { dateLabel: label, items: [] }
      map.set(label, group)
      groups.push(group)
    }
    map.get(label).items.push(item)
  }
  return groups
})

function handleBack() {
  if (window.history.state?.back) {
    router.back()
  } else {
    router.replace('/profile')
  }
}

function goNewChat() {
  chatStore.startNewChat()
  router.push('/chat')
}

async function fetchSessions() {
  loading.value = true
  try {
    const res = await getChatSessionsApi()
    sessions.value = Array.isArray(res) ? res : []
  } finally {
    loading.value = false
  }
}

async function handleOpenSession(sessionId) {
  showLoadingToast({ message: '加载对话中...', forbidClick: true, duration: 0 })
  try {
    await chatStore.loadSession(sessionId)
    closeToast()
    router.push('/chat')
  } catch {
    closeToast()
  }
}

async function handleDelete(item) {
  try {
    await showConfirmDialog({
      title: '提示',
      message: `确定要删除「${item.title || '该对话'}」吗？`,
    })
  } catch {
    return
  }

  await deleteChatSessionApi(item.id)
  sessions.value = sessions.value.filter((s) => s.id !== item.id)

  // 如果删掉的是当前正在展示的会话，一并重置对话窗口
  if (chatStore.currentSessionId === item.id) {
    chatStore.startNewChat()
  }
  showSuccessToast('已删除')
}

onMounted(() => {
  fetchSessions()
})
</script>

<style scoped>
.history-page {
  min-height: 100vh;
  background-color: #f7f8fa;
  text-align: left;
  padding-bottom: 24px;
  box-sizing: border-box;
}

.history-page :deep(.van-nav-bar__title) {
  font-weight: 600;
  font-size: 16px;
  color: #1d2129;
}

.state-box {
  padding: 100px 16px 40px;
  text-align: center;
}

.history-content {
  padding: 12px 0;
}

.date-group {
  margin-bottom: 16px;
}

.date-title {
  padding: 0 18px 8px;
  font-size: 13px;
  font-weight: 600;
  color: #86909c;
}

.session-group {
  overflow: hidden;
}

.session-icon {
  margin-right: 10px;
  font-size: 18px;
  color: #4688f1;
}

.delete-btn {
  height: 100%;
}
</style>