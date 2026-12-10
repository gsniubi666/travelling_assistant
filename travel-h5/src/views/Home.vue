<template>
  <div class="page-container">
    <!-- 顶部导航栏 -->
    <van-nav-bar title="智能旅游助手" fixed placeholder />

    <div class="page-content">
      <!-- 顶部提示通告栏 -->
      <van-notice-bar
        class="intro-notice"
        left-icon="info-o"
        text="基于 AI 的智能景点介绍与行程规划系统"
        :scrollable="false"
      />

      <!-- 规划你的旅程 -->
      <section class="section-card">
        <h2 class="section-title">规划你的旅程</h2>

        <div class="plan-form">
          <van-field
            v-model="city"
            class="plan-field"
            label="目的地"
            placeholder="请选择城市"
            readonly
            is-link
            :border="false"
            @click="showCityPicker = true"
          />

          <van-field
            v-model="budget"
            class="plan-field"
            label="预算（元）"
            type="number"
            placeholder="请输入预算金额（最低100元）"
            :border="false"
          />

          <van-field
            v-model="days"
            class="plan-field"
            label="天数"
            type="digit"
            placeholder="请输入天数（1-30天）"
            :border="false"
          />
        </div>

        <van-button
          class="start-btn"
          type="primary"
          block
          round
          @click="handleStartPlan"
        >
          开始规划
        </van-button>
      </section>

      <!-- 快捷入口 -->
      <section class="section-card">
        <h2 class="section-title">快捷入口</h2>
        <van-grid :column-num="2" :gutter="10" class="quick-grid">
          <van-grid-item icon="chat-o" text="AI 对话" to="/chat" />
          <van-grid-item icon="user-o" text="我的" to="/profile" />
        </van-grid>
      </section>

      <!-- 热门目的地 -->
      <section class="section-card">
        <h2 class="section-title">热门目的地</h2>
        <van-grid :column-num="4" :gutter="8" class="hot-grid">
          <van-grid-item
            v-for="item in hotCities"
            :key="item"
            @click="selectHotCity(item)"
          >
            <van-tag
              round
              size="medium"
              :color="city === item ? '#e8f3ff' : '#f5f6f8'"
              :text-color="city === item ? '#4080ff' : '#646566'"
              class="city-tag"
            >
              {{ item }}
            </van-tag>
          </van-grid-item>
        </van-grid>
      </section>
    </div>

    <!-- 城市选择器弹窗 -->
    <van-popup v-model:show="showCityPicker" position="bottom" round>
      <van-picker
        title="选择目的地"
        :columns="cityColumns"
        @confirm="onCityConfirm"
        @cancel="showCityPicker = false"
      />
    </van-popup>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'

const router = useRouter()

const city = ref('')
const budget = ref('')
const days = ref('')
const showCityPicker = ref(false)

const hotCities = ['北京', '上海', '广州', '深圳', '成都', '杭州', '西安', '重庆']

const cityColumns = [
  ...hotCities,
  '三亚',
  '丽江',
  '厦门',
  '青岛',
  '南京',
  '苏州',
  '长沙',
  '大理',
].map((name) => ({ text: name, value: name }))

function onCityConfirm({ selectedOptions }) {
  city.value = selectedOptions[0]?.text || ''
  showCityPicker.value = false
}

function selectHotCity(name) {
  city.value = name
  showToast(`已选择目的地：${name}`)
}

function handleStartPlan() {
  if (!city.value) {
    showToast('请选择目的地城市')
    return
  }
  const budgetNum = Number(budget.value)
  if (!budget.value || Number.isNaN(budgetNum) || budgetNum < 100) {
    showToast('预算不能小于100元')
    return
  }
  const daysNum = Number(days.value)
  if (!days.value || !Number.isInteger(daysNum) || daysNum < 1 || daysNum > 30) {
    showToast('天数需在 1 ~ 30 天之间')
    return
  }

  router.push({
    path: '/detail',
    query: {
      city: city.value,
      days: daysNum,
      budget: budgetNum,
    },
  })
}
</script>

<style scoped>
.page-container {
  min-height: 100vh;
  background-color: #f7f8fa;
  text-align: left;
  padding-bottom: 72px;
  box-sizing: border-box;
}

.page-container :deep(.van-nav-bar__title) {
  font-weight: 600;
  font-size: 16px;
  color: #1d2129;
}

.page-content {
  padding: 12px 14px 16px;
}

.intro-notice {
  border-radius: 6px;
  margin-bottom: 14px;
  font-size: 13px;
}

.section-card {
  background-color: #ffffff;
  border-radius: 12px;
  padding: 16px;
  margin-bottom: 14px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
}

.section-title {
  margin: 0 0 14px;
  font-size: 16px;
  font-weight: 600;
  color: #1d2129;
  line-height: 1.4;
}

.plan-form {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.plan-field {
  background-color: #f5f6f8;
  border-radius: 8px;
  padding: 11px 14px;
}

.plan-field :deep(.van-field__label) {
  width: 78px;
  color: #323233;
  font-size: 14px;
}

.plan-field :deep(.van-field__control) {
  font-size: 14px;
  color: #323233;
}

.plan-field :deep(.van-field__control::placeholder) {
  color: #c8c9cc;
}

.start-btn {
  margin-top: 14px;
  height: 44px;
  font-size: 15px;
  font-weight: 500;
  background-color: #4688f1;
  border-color: #4688f1;
}

.quick-grid :deep(.van-grid-item__content) {
  padding: 18px 8px;
  border-radius: 6px;
  border: 1px solid #f0f1f3;
}

.quick-grid :deep(.van-grid-item__content::after) {
  display: none;
}

.quick-grid :deep(.van-grid-item__icon) {
  font-size: 26px;
  color: #323233;
}

.quick-grid :deep(.van-grid-item__text) {
  margin-top: 8px;
  font-size: 13px;
  color: #323233;
}

.hot-grid :deep(.van-grid-item__content) {
  padding: 14px 4px;
  border-radius: 6px;
  border: 1px solid #f2f3f5;
}

.hot-grid :deep(.van-grid-item__content::after) {
  display: none;
}

.city-tag {
  padding: 4px 12px;
  font-size: 13px;
}
</style>
