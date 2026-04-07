<template>
  <div class="dashboard">
    <div class="page-header">
      <h2>安全态势概览</h2>
      <p class="subtitle">实时监控系统访问状态和安全事件</p>
    </div>

    <el-row :gutter="20" class="stats-row">
      <el-col :span="6">
        <el-card class="stat-card" shadow="hover">
          <div class="stat-content">
            <div class="stat-icon total">
              <el-icon size="32"><DataAnalysis /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-value">{{ stats.totalAccess || 0 }}</div>
              <div class="stat-label">近7天访问总数</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="stat-card" shadow="hover">
          <div class="stat-content">
            <div class="stat-icon success">
              <el-icon size="32"><CircleCheck /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-value success-text">{{ stats.allowedAccess || 0 }}</div>
              <div class="stat-label">允许访问</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="stat-card" shadow="hover">
          <div class="stat-content">
            <div class="stat-icon danger">
              <el-icon size="32"><CircleClose /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-value danger-text">{{ stats.deniedAccess || 0 }}</div>
              <div class="stat-label">拒绝访问</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="stat-card" shadow="hover">
          <div class="stat-content">
            <div class="stat-icon info">
              <el-icon size="32"><Monitor /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-value">{{ stats.activeApps || 0 }}</div>
              <div class="stat-label">活跃应用</div>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20" class="chart-row">
      <el-col :span="16">
        <el-card shadow="hover">
          <template #header>
            <div class="card-header">
              <span>访问趋势（近7天）</span>
              <el-tag type="info" size="small">实时更新</el-tag>
            </div>
          </template>
          <div ref="chartRef" class="chart-container" v-loading="loading"></div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="hover" class="denied-card">
          <template #header>
            <div class="card-header">
              <span>近期拒绝访问</span>
              <el-badge :value="recentDenied.length" type="danger" />
            </div>
          </template>
          <div v-if="recentDenied.length === 0" class="empty-state">
            <el-icon size="48" color="#c0c4cc"><Warning /></el-icon>
            <p>暂无拒绝记录</p>
          </div>
          <el-scrollbar v-else height="280px">
            <div v-for="item in recentDenied" :key="item.id" class="denied-item">
              <div class="denied-header">
                <span class="username">{{ item.username }}</span>
                <el-tag type="danger" size="small">拒绝</el-tag>
              </div>
              <div class="denied-info">
                <span>{{ item.appName }}</span>
                <span class="reason">{{ item.denyReason || '策略拒绝' }}</span>
              </div>
            </div>
          </el-scrollbar>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick, onUnmounted } from 'vue'
import { dashboardApi, auditApi } from '../api'
import * as echarts from 'echarts'
import { DataAnalysis, CircleCheck, CircleClose, Monitor, Warning } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'

const stats = ref({ totalAccess: 0, allowedAccess: 0, deniedAccess: 0, activeApps: 0 })
const recentDenied = ref([])
const chartRef = ref(null)
const loading = ref(true)
let chart = null

const initChart = (trend) => {
  if (!chartRef.value) return
  
  if (chart) {
    chart.dispose()
  }
  
  chart = echarts.init(chartRef.value)
  chart.setOption({
    tooltip: { 
      trigger: 'axis',
      backgroundColor: 'rgba(255, 255, 255, 0.9)',
      borderColor: '#eee',
      borderWidth: 1,
      textStyle: { color: '#333' }
    },
    legend: { 
      data: ['允许', '拒绝'],
      bottom: 0
    },
    grid: {
      left: '3%',
      right: '4%',
      bottom: '15%',
      top: '10%',
      containLabel: true
    },
    xAxis: { 
      type: 'category', 
      data: trend.map(t => t.date),
      axisLine: { lineStyle: { color: '#ddd' } },
      axisLabel: { color: '#666' }
    },
    yAxis: { 
      type: 'value',
      axisLine: { show: false },
      splitLine: { lineStyle: { color: '#f0f0f0' } },
      axisLabel: { color: '#666' }
    },
    series: [
      { 
        name: '允许', 
        type: 'line', 
        data: trend.map(t => t.allowed), 
        smooth: true, 
        itemStyle: { color: '#67c23a' },
        areaStyle: { color: 'rgba(103, 194, 58, 0.1)' }
      },
      { 
        name: '拒绝', 
        type: 'line', 
        data: trend.map(t => t.denied), 
        smooth: true, 
        itemStyle: { color: '#f56c6c' },
        areaStyle: { color: 'rgba(245, 108, 108, 0.1)' }
      }
    ]
  })
}

const handleResize = () => {
  chart?.resize()
}

onMounted(async () => {
  try {
    const [statsRes, deniedRes] = await Promise.all([
      dashboardApi.getStats(),
      auditApi.getRecentDenied()
    ])
    stats.value = statsRes.data || {}
    recentDenied.value = deniedRes.data || []
    
    await nextTick()
    initChart(statsRes.data?.accessTrend || [])
    
    window.addEventListener('resize', handleResize)
  } catch (error) {
    ElMessage.error('加载数据失败')
    console.error(error)
  } finally {
    loading.value = false
  }
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  chart?.dispose()
})
</script>

<style scoped>
.dashboard {
  padding: 24px;
  background: #f5f7fa;
  min-height: calc(100vh - 60px);
}

.page-header {
  margin-bottom: 24px;
}

.page-header h2 {
  margin: 0;
  color: #303133;
  font-size: 24px;
}

.subtitle {
  margin: 8px 0 0;
  color: #909399;
  font-size: 14px;
}

.stats-row {
  margin-bottom: 24px;
}

.stat-card {
  border-radius: 12px;
  transition: transform 0.3s;
}

.stat-card:hover {
  transform: translateY(-4px);
}

.stat-content {
  display: flex;
  align-items: center;
  padding: 8px;
}

.stat-icon {
  width: 64px;
  height: 64px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-right: 16px;
}

.stat-icon.total { background: linear-gradient(135deg, #409eff 0%, #66b1ff 100%); color: white; }
.stat-icon.success { background: linear-gradient(135deg, #67c23a 0%, #85ce61 100%); color: white; }
.stat-icon.danger { background: linear-gradient(135deg, #f56c6c 0%, #f78989 100%); color: white; }
.stat-icon.info { background: linear-gradient(135deg, #909399 0%, #a6a9ad 100%); color: white; }

.stat-info {
  flex: 1;
}

.stat-value {
  font-size: 28px;
  font-weight: 600;
  color: #303133;
  line-height: 1.2;
}

.stat-value.success-text { color: #67c23a; }
.stat-value.danger-text { color: #f56c6c; }

.stat-label {
  font-size: 14px;
  color: #909399;
  margin-top: 4px;
}

.chart-row .el-card {
  border-radius: 12px;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.chart-container {
  height: 320px;
}

.denied-card {
  height: 100%;
}

.empty-state {
  text-align: center;
  padding: 60px 0;
  color: #c0c4cc;
}

.empty-state p {
  margin-top: 12px;
}

.denied-item {
  padding: 12px;
  border-bottom: 1px solid #f0f0f0;
  transition: background 0.2s;
}

.denied-item:hover {
  background: #f5f7fa;
}

.denied-item:last-child {
  border-bottom: none;
}

.denied-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 4px;
}

.username {
  font-weight: 500;
  color: #303133;
}

.denied-info {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: #909399;
}

.reason {
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
