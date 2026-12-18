<template>
  <span class="countdown" :class="levelClass">
    {{ display }}
  </span>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch } from 'vue'

/**
 * 支付倒计时。
 *
 * 以前端倒计时为主（每秒自减），
 * 同时每隔一段时间与后端对一次表，防止标签页休眠导致走偏。
 */
const props = defineProps({
  /** 剩余秒数（后端下发） */
  seconds: { type: Number, default: 0 },
  /** 小于这个秒数时标红告警 */
  warnAt: { type: Number, default: 300 }
})

const emit = defineEmits(['expired'])

const remain = ref(props.seconds)
let timer = null
let emitted = false

const display = computed(() => {
  const s = Math.max(0, remain.value)
  const m = Math.floor(s / 60)
  const sec = s % 60
  if (s >= 3600) {
    const h = Math.floor(s / 3600)
    const mm = Math.floor((s % 3600) / 60)
    return `${h}:${String(mm).padStart(2, '0')}:${String(sec).padStart(2, '0')}`
  }
  return `${String(m).padStart(2, '0')}:${String(sec).padStart(2, '0')}`
})

const levelClass = computed(() => {
  const s = remain.value
  if (s <= 0) return 'expired'
  if (s <= props.warnAt) return 'warn'
  return ''
})

function tick() {
  if (remain.value > 0) {
    remain.value -= 1
    if (remain.value === 0 && !emitted) {
      emitted = true
      emit('expired')
    }
  }
}

watch(
  () => props.seconds,
  (v) => {
    remain.value = v
    emitted = false
  }
)

onMounted(() => {
  timer = setInterval(tick, 1000)
})

onUnmounted(() => {
  if (timer) clearInterval(timer)
})
</script>

<style scoped>
.countdown {
  font-variant-numeric: tabular-nums;
  font-family: ui-monospace, Menlo, Consolas, monospace;
  font-weight: 600;
  color: #e6a23c;
}

.countdown.warn {
  color: #f56c6c;
}

.countdown.expired {
  color: #909399;
}
</style>
