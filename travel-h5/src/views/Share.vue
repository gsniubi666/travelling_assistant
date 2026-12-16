<template>
  <div class="share-page">
    <van-nav-bar
        title="AI 旅游助手 · 分享"
        left-text="首页"
        left-arrow
        fixed
        placeholder
        @click-left="router.push('/')"
    />

    <!-- 加载中 -->
    <div v-if="loading" class="state-box">
      <van-loading size="28px" vertical color="#4688f1">
        正在加载分享内容...
      </van-loading>
    </div>

    <!-- 分享不存在或失效 -->
    <div v-else-if="errorMsg" class="state-box">
      <van-empty image="error" :description="errorMsg" />
      <van-button type="primary" size="small" round @click="router.push('/')">
        去首页体验 AI 旅游助手
      </van-button>
    </div>

    <!-- 分享内容展示 -->
    <div v-else-if="shareData" class="share-content">
      <div class="share-header-card">
        <h2 class="share-title">{{ shareData.title || 'AI 旅游对话分享' }}</h2>
        <p v-if="shareData.createTime" class="share-time">
          分享于 {{ formatTime(shareData.createTime) }}
        </p>
      </div>

      <div class="message-list">
        <div
            v-for="(msg, index) in shareData.messages"
            :key="index"
            class="message-row"
            :class="msg.role"
        >
          <div class="avatar" :class="msg.role">
            <van-icon :name="msg.role === 'user' ? 'user-o' : 'service-o'" />
          </div>
          <div class="message-body">
            <div class="message-bubble">
              {{ msg.content }}
            </div>
            <div class="message-actions">
              <span class="action-item" @click="handleCopy(msg.content)">
                <van-icon name="description" />
                复制
              </span>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 底部引导栏 -->
    <div class="bottom-cta">
      <van-button type="primary" block round class="cta-btn" @click="router.push('/chat')">
        我也要和 AI 旅游助手对话
      </van-button>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import { getShareDetailApi } from '../components/api/travel'
import { copyText } from '../utils/clipboard'

const route = useRoute()
const router = useRouter()

const loading = ref(true)
const errorMsg = ref('')
const shareData = ref(null)

function formatTime(rawTime) {
  if (!rawTime) return ''
  return String(rawTime).replace('T', ' ').slice(0, 16)
}

async function handleCopy(content) {
  const ok = await copyText(content)
  showToast(ok ? '已复制到剪贴板' : '复制失败，请手动长按复制')
}

async function fetchShareDetail() {
  const shareKey = route.params.shareKey
  if (!shareKey) {
    loading.value = false
    errorMsg.value = '无效的分享链接'
    return
  }

  loading.value = true
  errorMsg.value = ''
  try {
    shareData.value = await getShareDetailApi(shareKey)
  } catch (err) {
    errorMsg.value = err?.message || '分享内容不存在或已失效'
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  fetchShareDetail()
})
</script>

<style scoped>
.share-page {
  min-height: 100vh;
  background-color: #f7f8fa;
  text-align: left;
  padding-bottom: 84px;
  box-sizing: border-box;
}

.share-page :deep(.van-nav-bar__title) {
  font-weight: 600;
  font-size: 16px;
  color: #1d2129;
}

.state-box {
  padding: 110px 16px 40px;
  text-align: center;
}

.share-content {
  padding: 12px 14px 16px;
}

.share-header-card {
  background-color: #ffffff;
  border-radius: 12px;
  padding: 14px 16px;
  margin-bottom: 16px;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.04);
}

.share-title {
  margin: 0 0 6px;
  font-size: 16px;
  font-weight: 600;
  color: #1d2129;
  line-height: 1.4;
}

.share-time {
  margin: 0;
  font-size: 12px;
  color: #86909c;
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

.message-body {
  max-width: 74%;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
}

.message-row.user .message-body {
  align-items: flex-end;
}

.message-bubble {
  max-width: 100%;
  padding: 10px 14px;
  border-radius: 12px;
  font-size: 14px;
  line-height: 1.6;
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

.message-actions {
  margin-top: 6px;
  padding: 0 4px;
}

.action-item {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: 12px;
  color: #86909c;
  cursor: pointer;
}

.bottom-cta {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  background-color: #ffffff;
  padding: 10px 16px calc(10px + env(safe-area-inset-bottom));
  box-shadow: 0 -2px 10px rgba(0, 0, 0, 0.04);
}

.cta-btn {
  height: 44px;
  font-size: 15px;
  background-color: #4688f1;
  border-color: #4688f1;
}
</style>