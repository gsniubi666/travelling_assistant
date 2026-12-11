import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

const DEFAULT_AVATAR = 'https://fastly.jsdelivr.net/npm/@vant/assets/cat.jpeg'

export const useUserStore = defineStore(
  'user',
  () => {
    const token = ref('')
    const userInfo = ref(null)
      //计算属性，判断是否登录成功 自带缓存
    const isLogin = computed(() => Boolean(token.value))
    const avatarUrl = computed(() => userInfo.value?.avatar || DEFAULT_AVATAR)
    const displayName = computed(
      () => userInfo.value?.nickname || userInfo.value?.username || '游客'
    )

    function setAuth(newToken, user) {
      token.value = newToken || ''
      userInfo.value = user || null
    }

    function setUserInfo(user) {
      userInfo.value = user || null
    }

    function updateAvatar(avatar) {
      if (userInfo.value) {
        userInfo.value = { ...userInfo.value, avatar }
      }
    }

    function logout() {
      token.value = ''
      userInfo.value = null
    }

    return {
      token,
      userInfo,
      isLogin,
      avatarUrl,
      displayName,
      setAuth,
      setUserInfo,
      updateAvatar,
      logout,
    }
  },
  {
    persist: {
      key: 'travel-user',
      storage: localStorage,
      pick: ['token', 'userInfo'],
    },
  }
)
