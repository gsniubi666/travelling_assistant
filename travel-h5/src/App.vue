<script setup>
import { useRoute } from 'vue-router'

const route = useRoute()
</script>

<template>
  <router-view v-slot="{ Component }">
    <keep-alive :include="['Chat']">
      <component :is="Component" />
    </keep-alive>
  </router-view>
<!--  只有当前页面不是详情页、登录页、历史记录页时， /share开头才显示底部 tabbar-->
  <van-tabbar v-if="!['/detail', '/login', '/history'].includes(route.path) && !route.path.startsWith('/share')" route>
    <van-tabbar-item to="/" icon="home-o">首页</van-tabbar-item>
    <van-tabbar-item to="/chat" icon="chat-o">对话</van-tabbar-item>
    <van-tabbar-item to="/profile" icon="user-o">我的</van-tabbar-item>
  </van-tabbar>
</template>

