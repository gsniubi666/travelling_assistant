import axios from 'axios'
import { showToast } from 'vant'
import router from '../router'
import { useUserStore } from '../stores/user'
import {useChatStore} from "../stores/chat.js";

// 开发环境走 Vite 代理（/api -> http://127.0.0.1:8086），避免跨域
const BASE_URL = import.meta.env.DEV ? '' : 'http://127.0.0.1:8086'

const request = axios.create({
  baseURL: BASE_URL,
  timeout: 180000,
})

function handleUnauthorized() {
  const userStore = useUserStore()
  const chatStore = useChatStore()
  userStore.logout()
  // 退出登录后重置聊天状态，防止登录后继续使用旧的 sessionId
  chatStore.resetChat()
  showToast('登录已过期，请重新登录')

  const currentPath = router.currentRoute.value.fullPath
  if (router.currentRoute.value.path !== '/login') {
    router.replace({
      path: '/login',
      query: { redirect: currentPath },
    })
  }
}

// 请求拦截器：统一处理请求配置与鉴权 Token
request.interceptors.request.use(
  (config) => {
    const userStore = useUserStore()
    if (userStore.token) {
      config.headers.Authorization = userStore.token
    }
    return config
  },
  (error) => Promise.reject(error)
)

// 响应拦截器：统一解包 Result<T> 与处理异常响应
request.interceptors.response.use(
  (response) => {
    const res = response.data
    if (res && typeof res === 'object' && ('code' in res || 'success' in res)) {
      const isOk =
        (res.code === 200 || res.code === 0) && res.success !== false
      if (isOk) {
        return res.data !== undefined ? res.data : res
      }
      if (res.code === 401) {
        handleUnauthorized()
        return Promise.reject(new Error(res.message || '未登录或登录已过期'))
      }
      const msg = res.message || res.error || res.msg || '请求失败'
      showToast(msg)
      return Promise.reject(new Error(msg))
    }
    return res
  },
  (error) => {
    if (error.response?.status === 401) {
      handleUnauthorized()
      return Promise.reject(new Error('未登录或登录已过期'))
    }

    const msg =
      error.response?.data?.message ||
      error.response?.data?.error ||
      error.response?.data?.msg ||
      (error.code === 'ECONNABORTED'
        ? '请求超时，请稍后重试'
        : '网络请求失败，请检查后端服务是否启动')
    showToast(msg)
    return Promise.reject(error instanceof Error ? error : new Error(msg))
  }
)

export default request
