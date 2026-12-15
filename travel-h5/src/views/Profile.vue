<template>
  <div class="profile-page">
    <!-- 1.顶部导航栏 -->
    <van-nav-bar title="我的" left-arrow fixed placeholder @click-left="handleBack" />

    <!-- 2.顶部用户信息卡片 -->
    <div class="user-card" @click="handleCardClick">
      <div @click.stop>
        <van-uploader
          :after-read="onAfterRead"
          :before-read="onBeforeRead"
          accept="image/*"
          :disabled="!userStore.isLogin"
        >
          <van-image
            round
            width="68"
            height="68"
            fit="cover"
            :src="userStore.avatarUrl"
            class="user-avatar"
          />
        </van-uploader>
      </div>
      <div class="user-info">
        <h2 class="user-name">
          {{ userStore.isLogin ? userStore.displayName : '游客（点击登录）' }}
        </h2>
        <p class="user-desc">
          {{
            userStore.isLogin
              ? `@${userStore.userInfo?.username || ''} · 点击头像可更换`
              : '登录体验完整智能旅游助手服务'
          }}
        </p>
      </div>
    </div>

    <!-- 3.我的服务 -->
    <div class="menu-section">
      <div class="section-title">我的服务</div>
      <van-cell-group :border="false">
        <van-cell title="我的收藏" icon="star-o" is-link />
        <van-cell title="历史记录" to="/history" is-link />
        <van-cell title="设置" is-link />
      </van-cell-group>
    </div>

    <!-- 4.关于 -->
    <div class="menu-section">
      <div class="section-title">关于</div>
      <van-cell-group :border="false">
        <van-cell title="关于我们" is-link />
        <van-cell title="版本信息" value="v1.0.0" />
      </van-cell-group>
    </div>

    <!-- 5.登录 / 退出登录按钮 -->
    <div class="action-section">
      <van-button
        v-if="userStore.isLogin"
        block
        round
        plain
        type="danger"
        @click="handleLogout"
      >
        退出登录
      </van-button>
      <van-button
        v-else
        block
        round
        type="primary"
        class="login-btn"
        @click="goLogin"
      >
        登录 / 注册
      </van-button>
    </div>
  </div>
</template>

<script setup>
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import {
  closeToast,
  showConfirmDialog,
  showLoadingToast,
  showSuccessToast,
  showToast,
} from 'vant'
import { uploadFileApi } from '../components/api/file'
import { getUserInfoApi, updateAvatarApi, logoutApi } from '../components/api/user'
import { useUserStore } from '../stores/user'
import { useChatStore } from '../stores/chat'
const chatStore = useChatStore()

const router = useRouter()
const userStore = useUserStore()

function handleBack() {
  if (window.history.state?.back) {
    router.back()
  } else {
    router.replace('/')
  }
}

function goLogin() {
  router.push({
    path: '/login',
    query: { redirect: '/profile' },
  })
}

function handleCardClick() {
  if (!userStore.isLogin) {
    goLogin()
  }
}

function onBeforeRead(file) {
  if (!userStore.isLogin) {
    showToast('请先登录后再更换头像')
    goLogin()
    return false
  }
  const target = Array.isArray(file) ? file[0] : file
  if (target && target.size > 5 * 1024 * 1024) {
    showToast('图片大小不能超过 5MB')
    return false
  }
  return true
}

async function onAfterRead(item) {
  const file = Array.isArray(item) ? item[0]?.file : item?.file
  if (!file) return

  showLoadingToast({
    message: '头像上传中...',
    forbidClick: true,
    duration: 0,
  })

  try {
    const url = await uploadFileApi(file)
    const updatedUser = await updateAvatarApi(url)
    userStore.setUserInfo(updatedUser)
    closeToast()
    showSuccessToast('头像更新成功')
  } catch {
    closeToast()
  }
}

async function syncUserInfo() {
  if (!userStore.isLogin) return
  try {
    const res = await getUserInfoApi()
    userStore.setUserInfo(res)
  } catch {
    // 401 等异常已在 request.js 中统一处理
  }
}

async function handleLogout() {
  try {
    await showConfirmDialog({
      title: '提示',
      message: '确定要退出当前账号吗？',
    })
  } catch {
    return // 用户点击“取消”，直接结束
  }

  try {
    await logoutApi()
  } catch {
    // 即使后端请求失败，也继续执行 finally 清理前端状态
  } finally {
    userStore.logout()
    chatStore.resetChat()// 退出登录时彻底重置聊天状态
    showSuccessToast('已退出登录')
  }
}

onMounted(() => {
  syncUserInfo()
})
</script>

<style scoped>
.profile-page {
  min-height: 100vh;
  background-color: #ffffff;
  text-align: left;
  padding-bottom: 76px;
  box-sizing: border-box;
}

.user-card {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 28px 20px;
  background: linear-gradient(135deg, #4b8bff 0%, #5bc5c9 100%);
  color: #ffffff;
}

.user-avatar {
  flex-shrink: 0;
  border: 2px solid rgba(255, 255, 255, 0.45);
}

.user-name {
  margin: 0 0 6px;
  font-size: 20px;
  font-weight: 600;
  color: #ffffff;
  line-height: 1.3;
}

.user-desc {
  margin: 0;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.9);
}

.menu-section {
  padding: 20px 16px 0;
}

.section-title {
  font-size: 14px;
  font-weight: 600;
  color: #323233;
  margin-bottom: 8px;
}

.menu-section :deep(.van-cell) {
  padding: 14px 4px;
  font-size: 15px;
  color: #323233;
}

.action-section {
  padding: 28px 16px 12px;
}

.login-btn {
  background-color: #4688f1;
  border-color: #4688f1;
}
</style>
