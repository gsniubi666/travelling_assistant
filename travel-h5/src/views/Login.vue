<template>
  <div class="login-page">
    <van-nav-bar
      :title="activeTab === 'login' ? '账号登录' : '注册账号'"
      left-text="返回"
      left-arrow
      fixed
      placeholder
      @click-left="handleBack"
    />

    <div class="login-banner">
      <h1 class="brand-title">智能旅游助手</h1>
      <p class="brand-desc">登录后可同步个人头像、行程记录与偏好设置</p>
    </div>

    <div class="form-card">
      <van-tabs v-model:active="activeTab" animated shrink>
        <van-tab title="登录" name="login" />
        <van-tab title="注册" name="register" />
      </van-tabs>

      <van-form class="auth-form" @submit="onSubmit">
        <van-cell-group inset>
          <van-field
            v-model="form.username"
            name="username"
            label="用户名"
            placeholder="请输入用户名（3-20位）"
            clearable
            :rules="[
              { required: true, message: '请输入用户名' },
              {
                validator: (val) => val.trim().length >= 3 && val.trim().length <= 20,
                message: '用户名长度需在 3-20 位之间',
              },
            ]"
          />

          <van-field
            v-if="activeTab === 'register'"
            v-model="form.nickname"
            name="nickname"
            label="昵称"
            placeholder="选填，默认同用户名"
            clearable
          />

          <van-field
            v-model="form.password"
            type="password"
            name="password"
            label="密码"
            placeholder="请输入密码（6-20位）"
            clearable
            :rules="[
              { required: true, message: '请输入密码' },
              {
                validator: (val) => val.length >= 6 && val.length <= 20,
                message: '密码长度需在 6-20 位之间',
              },
            ]"
          />

          <van-field
            v-if="activeTab === 'register'"
            v-model="form.confirmPassword"
            type="password"
            name="confirmPassword"
            label="确认密码"
            placeholder="请再次输入密码"
            clearable
            :rules="[
              { required: true, message: '请再次输入密码' },
              {
                validator: (val) => val === form.password,
                message: '两次输入的密码不一致',
              },
            ]"
          />
        </van-cell-group>

        <div class="submit-wrapper">
          <van-button
            round
            block
            type="primary"
            native-type="submit"
            :loading="submitting"
            class="submit-btn"
          >
            {{ activeTab === 'login' ? '登录' : '立即注册' }}
          </van-button>
        </div>
      </van-form>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showSuccessToast } from 'vant'
import { loginApi, registerApi } from '../components/api/user'
import { useUserStore } from '../stores/user'
import { useChatStore } from '../stores/chat'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const chatStore = useChatStore()

const activeTab = ref('login')
const submitting = ref(false)

const form = reactive({
  username: '',
  nickname: '',
  password: '',
  confirmPassword: '',
})

function handleBack() {
  if (window.history.state?.back) {
    router.back()
  } else {
    router.replace('/profile')
  }
}

async function onSubmit() {
  submitting.value = true
  try {
    const username = form.username.trim()
    if (activeTab.value === 'register') {
      await registerApi({
        username,
        password: form.password,
        nickname: form.nickname.trim() || undefined,
      })
      showSuccessToast('注册成功，请登录')
      activeTab.value = 'login'
      form.password = ''
      form.confirmPassword = ''
      return
    }

    const res = await loginApi({
      username,
      password: form.password,
    })
    userStore.setAuth(res.token, res.user)
    showSuccessToast('登录成功')
    // 登录成功后重置聊天状态，防止登录后继续使用旧的 sessionId
    chatStore.resetChat()
    const redirect = route.query.redirect
    router.replace(typeof redirect === 'string' && redirect ? redirect : '/profile')
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  background-color: #f7f8fa;
  text-align: left;
}

.login-page :deep(.van-nav-bar__title) {
  font-weight: 600;
  font-size: 16px;
  color: #1d2129;
}

.login-banner {
  padding: 32px 20px 28px;
  background: linear-gradient(135deg, #4b8bff 0%, #5bc5c9 100%);
  color: #ffffff;
}

.brand-title {
  margin: 0 0 8px;
  font-size: 22px;
  font-weight: 600;
}

.brand-desc {
  margin: 0;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.9);
}

.form-card {
  margin: -14px 14px 0;
  padding: 12px 0 20px;
  background-color: #ffffff;
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.05);
}

.auth-form {
  margin-top: 12px;
}

.submit-wrapper {
  padding: 24px 16px 4px;
}

.submit-btn {
  height: 44px;
  font-size: 15px;
  font-weight: 500;
  background-color: #4688f1;
  border-color: #4688f1;
}
</style>
