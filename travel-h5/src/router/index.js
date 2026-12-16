import { createRouter, createWebHistory } from 'vue-router'
import { showToast } from 'vant'
import { useUserStore } from '../stores/user'
const routes = [
    {
        path: '/',
        name: 'Home',
        component: () => import('../views/Home.vue')
    },
    {
        path: '/chat',
        name: 'Chat',
        meta: { requiresAuth: true },
        component: () => import('../views/Chat.vue')
    },
    {
        path: '/profile',
        name: 'Profile',
        component: () => import('../views/Profile.vue')
    },
    {
        path: '/detail',
        name: 'Detail',
        component: () => import('../views/Detail.vue')
    },
    {
        path: '/login',
        name: 'Login',
        component: () => import('../views/Login.vue')
    },
    {
        path: '/history',
        name: 'History',
        meta: { requiresAuth: true },
        component: () => import('../views/History.vue')
    },
    {
        path: '/share/:shareKey',   //冒号：动态占位符--动态路由参数
        name: 'Share',
        component: () => import('../views/Share.vue')
    }
]

const router = createRouter({
    history: createWebHistory(),
    routes
})
//全局前置守卫，在路由切换前被调用---判断是否登录
router.beforeEach((to) => {
    const userStore = useUserStore()
    if (to.meta.requiresAuth && !userStore.isLogin) {
        showToast('请先登录后再使用')
        return {
            path: '/login',
            query: {redirect: to.fullPath}//录成功后自动跳回用户原本想去的页面，登录拦截后回跳
        }
    }
})

export default router