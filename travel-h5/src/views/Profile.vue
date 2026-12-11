<template>
  <div class="profile-page">
    <!-- 1.顶部导航栏 -->
    <van-nav-bar title="我的" left-arrow fixed placeholder />

    <!-- 2.顶部用户信息卡片 -->
    <div class="user-card">
<!--    Vant 提供了 <van-uploader> 支持自定义上传区域-->
      <van-uploader :after-read="onAfterRead" accept="image/*">
        <van-image
            round
            width="68"
            height="68"
            fit="cover"
            :src="avatarUrl"
            class="user-avatar"
        />
      </van-uploader>
      <div class="user-info">
        <h2 class="user-name">游客</h2>
        <p class="user-desc">欢迎使用智能旅游助手</p>
      </div>
    </div>
    <!-- 3.我的服务 -->
    <div class="menu-section">
      <div class="section-title">我的服务</div>
      <van-cell-group :border="false">
        <van-cell title="我的收藏" icon="star-o" is-link />
        <van-cell title="历史记录" is-link />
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
  </div>
</template>

<script setup>
import { ref } from 'vue'
const avatarUrl = ref('https://fastly.jsdelivr.net/npm/@vant/assets/cat.jpeg')
function onAfterRead(file) {
  // file.content 是 Vant 自动生成的本地预览 Base64 地址
  // 后续接后端时，在这里把 file.file 上传给接口即可
  avatarUrl.value = file.content
}
</script>

<style scoped>
.profile-page {
  min-height: 100vh;
  background-color: #ffffff;
  text-align: left;
  padding-bottom: 60px;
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
</style>
