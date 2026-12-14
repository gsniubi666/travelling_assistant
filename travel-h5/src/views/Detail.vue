<template>
  <div class="detail-page">
    <!-- 顶部导航栏 -->
    <van-nav-bar
      :title="`${city || '旅游'}行程规划`"
      left-text="返回"
      left-arrow
      fixed
      placeholder
      @click-left="handleBack"
    />

    <!-- 加载中状态 -->
    <div v-if="loading" class="loading-wrapper">
      <van-loading type="spinner" size="24px" color="#c8c9cc">
        正在生成旅游规划...
      </van-loading>
    </div>

    <!-- 错误状态 -->
    <div v-else-if="errorMsg" class="state-wrapper">
      <van-empty image="error" :description="errorMsg" />
      <van-button type="primary" size="small" round @click="fetchRecommend">
        重新生成
      </van-button>
    </div>

    <!-- 详情主体内容 -->
    <div v-else class="detail-content">
      <!-- 顶部概览卡片 -->
      <section class="summary-card">
        <div class="summary-title">{{ displayCity }} · {{ displayDays }}天行程</div>
        <div class="summary-budget">预算：{{ displayTotalBudget }}元</div>
      </section>

      <!-- 每日行程折叠面板 -->
      <section v-if="parsedPlan.days.length > 0" class="days-section">
        <van-collapse v-model="activeDays" :border="false">
          <van-collapse-item
            v-for="(day, dayIndex) in parsedPlan.days"
            :key="dayIndex"
            :name="dayIndex"
            :title="day.title"
          >
            <div
              v-for="(spot, spotIndex) in day.spots"
              :key="spotIndex"
              class="spot-item"
            >
              <span
                v-if="spot.period"
                class="period-tag"
                :class="getPeriodClass(spot.period)"
              >
                {{ spot.period }}
              </span>

              <h3 class="spot-name">{{ spot.name }}</h3>

              <div v-if="spot.duration || spot.ticket || spot.transport" class="spot-meta">
                <span v-if="spot.duration" class="meta-item">
                  <van-icon name="clock-o" class="meta-icon" />
                  {{ spot.duration }}
                </span>
                <span v-if="spot.ticket" class="meta-item">
                  {{ spot.ticket }}
                </span>
                <span v-if="spot.transport" class="meta-item">
                  <van-icon name="logistics" class="meta-icon" />
                  {{ spot.transport }}
                </span>
              </div>

              <p v-if="spot.description" class="spot-desc">
                {{ spot.description }}
              </p>
            </div>

            <van-empty
              v-if="day.spots.length === 0"
              image-size="60"
              description="暂无当日景点安排"
            />
          </van-collapse-item>
        </van-collapse>
      </section>

      <!-- 预算明细卡片 -->
      <section v-if="parsedPlan.budgetItems.length > 0" class="section-card">
        <h2 class="section-title">预算明细</h2>
        <div class="budget-list">
          <div
            v-for="item in parsedPlan.budgetItems"
            :key="item.label"
            class="budget-row"
          >
            <span class="budget-label">{{ item.label }}</span>
            <span class="budget-value">¥{{ item.amount }}</span>
          </div>
        </div>
        <div class="budget-total">
          <span class="total-label">总计</span>
          <span class="total-value">¥{{ parsedPlan.totalBudget }}</span>
        </div>
      </section>

      <!-- 温馨提示卡片（包含 tips 和 warnings） -->
      <section v-if="parsedPlan.tips.length > 0" class="section-card">
        <h2 class="section-title">温馨提示</h2>
        <div class="tips-list">
          <div
            v-for="(tip, idx) in parsedPlan.tips"
            :key="idx"
            class="tip-item"
          >
            {{ tip }}
          </div>
        </div>
      </section>

      <!-- 注意事项卡片（如有 warnings 单独展示或补充） -->
      <section v-if="parsedPlan.warnings.length > 0" class="section-card">
        <h2 class="section-title">注意事项</h2>
        <div class="tips-list">
          <div
            v-for="(warn, idx) in parsedPlan.warnings"
            :key="idx"
            class="tip-item"
          >
            {{ warn }}
          </div>
        </div>
      </section>

      <!-- 兜底：若后端返回非结构化纯文本/未识别结构 -->
      <section
        v-if="
          recommendData &&
          parsedPlan.days.length === 0 &&
          parsedPlan.budgetItems.length === 0 &&
          parsedPlan.tips.length === 0 &&
          parsedPlan.warnings.length === 0
        "
        class="section-card"
      >
        <h2 class="section-title">行程推荐结果</h2>
        <pre v-if="typeof recommendData === 'object'" class="fallback-pre">{{
          JSON.stringify(recommendData, null, 2)
        }}</pre>
        <div v-else class="fallback-text">{{ recommendData }}</div>
      </section>
    </div>

    <!-- 底部固定按钮：咨询 AI 助手 -->
    <div v-if="!loading && !errorMsg" class="bottom-bar">
      <van-button
        type="primary"
        block
        round
        class="consult-btn"
        @click="goToChat"
      >
        咨询 AI 助手
      </van-button>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { recommendTravelApi } from '../components/api/travel'

const route = useRoute()
const router = useRouter()

const city = ref(String(route.query.city || route.query.destination || ''))
const days = ref(Number(route.query.days) || 0)
const budget = ref(Number(route.query.budget) || 0)

const loading = ref(true)
const errorMsg = ref('')
const recommendData = ref(null)
const activeDays = ref([])

const BUDGET_FIELDS = [
  { key: 'accommodation', label: '住宿' },
  { key: 'food', label: '餐饮' },
  { key: 'transportation', label: '交通' },
  { key: 'tickets', label: '门票' },
  { key: 'other', label: '其他' },
]

const TIMESLOT_FIELDS = [
  { key: 'morning', period: '上午' },
  { key: 'afternoon', period: '下午' },
  { key: 'evening', period: '晚上' },
]

function normalizeData(raw) {
  let data = raw
  if (typeof data === 'string') {
    try {
      data = JSON.parse(data)
    } catch {
      return { days: [], budgetItems: [], totalBudget: budget.value, tips: [], warnings: [] }
    }
  }
  if (!data || typeof data !== 'object') {
    return { days: [], budgetItems: [], totalBudget: budget.value, tips: [], warnings: [] }
  }

  // 1. 解析后端 TravelRecommendVO.dailyItinerary
  const rawDays = Array.isArray(data.dailyItinerary) ? data.dailyItinerary : []
  const parsedDays = rawDays.map((dayItem, index) => {
    const spots = []
    for (const { key, period } of TIMESLOT_FIELDS) {
      const slot = dayItem[key]
      if (slot && (slot.spot || slot.description)) {
        spots.push({
          period,
          name: slot.spot || '',
          duration: slot.duration || '',
          ticket: slot.ticket || '',
          transport: slot.transportation || '',
          description: slot.description || '',
        })
      }
    }
    return {
      title: dayItem.date || `第${dayItem.day || index + 1}天`,
      spots,
    }
  })

  // 2. 解析后端 TravelRecommendVO.budgetBreakdown
  const breakdown = data.budgetBreakdown
  const budgetItems = []
  if (breakdown && typeof breakdown === 'object') {
    for (const { key, label } of BUDGET_FIELDS) {
      if (breakdown[key] !== undefined && breakdown[key] !== null) {
        budgetItems.push({
          label,
          amount: Number(breakdown[key]) || 0,
        })
      }
    }
  }

  const sumBudget = budgetItems.reduce((sum, item) => sum + item.amount, 0)
  const totalBudget =
    Number(data.totalBudget) || sumBudget || budget.value || 0

  // 3. 解析 tips 与 warnings
  const tips = Array.isArray(data.tips) ? data.tips.filter(Boolean) : []
  const warnings = Array.isArray(data.warnings) ? data.warnings.filter(Boolean) : []

  return {
    city: data.city || city.value,
    daysCount: typeof data.days === 'number' ? data.days : parsedDays.length || days.value,
    days: parsedDays,
    budgetItems,
    totalBudget,
    tips,
    warnings,
  }
}

const parsedPlan = computed(() => normalizeData(recommendData.value))

const displayCity = computed(() => parsedPlan.value.city || city.value || '未知城市')
const displayDays = computed(() => parsedPlan.value.daysCount || days.value || 0)
const displayTotalBudget = computed(
  () => parsedPlan.value.totalBudget || budget.value || 0
)

function getPeriodClass(period) {
  if (period.includes('上') || period.includes('早')) return 'period-morning'
  if (period.includes('下') || period.includes('午')) return 'period-afternoon'
  if (period.includes('晚') || period.includes('夜')) return 'period-evening'
  return 'period-morning'
}

function handleBack() {
  if (window.history.state?.back) {
    router.back()
  } else {
    router.replace('/')
  }
}

function goToChat() {
  router.push('/chat')
}

async function fetchRecommend() {
  if (!city.value || !budget.value || !days.value) {
    loading.value = false
    errorMsg.value = '缺少行程参数，请返回首页重新填写'
    return
  }

  loading.value = true
  errorMsg.value = ''

  try {
    const res = await recommendTravelApi({
      city: city.value,
      days: days.value,
      budget: budget.value,
    })
    if (res && res.success === false) {
      if (res.rawResponse) {
        recommendData.value = res.rawResponse
      } else {
        const warningText =
            Array.isArray(res.warnings) && res.warnings.length > 0
                ? res.warnings.join('\n')
                : ''
        errorMsg.value = res.error || warningText || '获取行程推荐失败'
      }
      return
    }
    recommendData.value = res
  } catch (err) {
    errorMsg.value = err?.message || '获取行程推荐失败'
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  fetchRecommend()
})
</script>

<style scoped>
.detail-page {
  min-height: 100vh;
  background-color: #f7f8fa;
  text-align: left;
  padding-bottom: 84px;
  box-sizing: border-box;
}

.detail-page :deep(.van-nav-bar__title) {
  font-weight: 600;
  font-size: 16px;
  color: #1d2129;
}

.loading-wrapper {
  padding-top: 64px;
  display: flex;
  justify-content: center;
}

.loading-wrapper :deep(.van-loading__text) {
  color: #969799;
  font-size: 14px;
}

.state-wrapper {
  padding: 120px 16px 40px;
  text-align: center;
}
.state-wrapper {
  padding: 80px 16px 40px;
  text-align: center;
}

.state-wrapper :deep(.van-empty__description) {
  padding: 0 16px;
  text-align: left;
  line-height: 1.6;
  white-space: pre-wrap;
}

.detail-content {
  padding: 12px 14px 16px;
}

.summary-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background-color: #ffffff;
  border-radius: 12px;
  padding: 16px;
  margin-bottom: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
}

.summary-title {
  font-size: 18px;
  font-weight: 600;
  color: #1d2129;
}

.summary-budget {
  font-size: 14px;
  font-weight: 600;
  color: #ee0a24;
}

.days-section {
  background-color: #ffffff;
  border-radius: 10px;
  overflow: hidden;
  margin-bottom: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
}

.days-section :deep(.van-cell) {
  padding: 14px 16px;
  font-size: 15px;
  color: #323233;
}

.days-section :deep(.van-collapse-item__content) {
  padding: 8px 16px 16px;
  color: #323233;
}

.spot-item {
  padding: 12px 0;
  border-bottom: 1px solid #f2f3f5;
}

.spot-item:first-child {
  padding-top: 4px;
}

.spot-item:last-child {
  padding-bottom: 0;
  border-bottom: none;
}

.period-tag {
  display: inline-block;
  padding: 3px 9px;
  border-radius: 4px;
  font-size: 12px;
  font-weight: 500;
  line-height: 1.4;
  margin-bottom: 10px;
}

.period-morning {
  background-color: #fff7e6;
  color: #d48806;
}

.period-afternoon {
  background-color: #e6f4ff;
  color: #1677ff;
}

.period-evening {
  background-color: #f6ffed;
  color: #52c41a;
}

.spot-name {
  margin: 0 0 8px;
  font-size: 15px;
  font-weight: 600;
  color: #1d2129;
  line-height: 1.4;
}

.spot-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 14px;
  margin-bottom: 8px;
  font-size: 13px;
  color: #646566;
}

.meta-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.meta-icon {
  font-size: 14px;
  color: #969799;
}

.spot-desc {
  margin: 0;
  font-size: 13px;
  color: #646566;
  line-height: 1.65;
}

.section-card {
  background-color: #ffffff;
  border-radius: 12px;
  padding: 16px;
  margin-bottom: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
}

.section-title {
  margin: 0 0 12px;
  font-size: 16px;
  font-weight: 600;
  color: #1d2129;
}

.budget-list {
  display: flex;
  flex-direction: column;
}

.budget-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 6px;
  font-size: 14px;
  border-bottom: 1px solid #f7f8fa;
}

.budget-row:last-child {
  border-bottom: none;
}

.budget-label {
  color: #323233;
}

.budget-value {
  color: #969799;
}

.budget-total {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 8px;
  padding: 12px 14px;
  background-color: #f7f8fa;
  border-radius: 8px;
}

.total-label {
  font-size: 15px;
  font-weight: 600;
  color: #1d2129;
}

.total-value {
  font-size: 16px;
  font-weight: 600;
  color: #ee0a24;
}

.tips-list {
  display: flex;
  flex-direction: column;
}

.tip-item {
  padding: 10px 0;
  font-size: 13px;
  color: #646566;
  line-height: 1.65;
  border-bottom: 1px solid #f2f3f5;
}

.tip-item:first-child {
  padding-top: 2px;
}

.tip-item:last-child {
  padding-bottom: 0;
  border-bottom: none;
}

.fallback-text {
  font-size: 14px;
  line-height: 1.65;
  color: #323233;
  white-space: pre-wrap;
  word-break: break-word;
}

.fallback-pre {
  margin: 0;
  padding: 12px;
  background-color: #f5f6f8;
  border-radius: 8px;
  font-size: 13px;
  line-height: 1.5;
  overflow-x: auto;
  white-space: pre-wrap;
  word-break: break-word;
}

.bottom-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  background-color: #ffffff;
  padding: 10px 16px calc(10px + env(safe-area-inset-bottom));
  box-shadow: 0 -2px 10px rgba(0, 0, 0, 0.04);
  z-index: 20;
}

.consult-btn {
  height: 44px;
  font-size: 15px;
  font-weight: 500;
  background-color: #4688f1;
  border-color: #4688f1;
}
</style>