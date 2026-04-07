<template>
  <div class="audit-logs">
    <h2>访问审计日志</h2>
    
    <el-form :inline="true" :model="query" class="filter-form">
      <el-form-item label="用户"><el-input v-model="query.username" clearable placeholder="输入用户名" /></el-form-item>
      <el-form-item label="应用"><el-input v-model="query.appName" clearable placeholder="输入应用名" /></el-form-item>
      <el-form-item label="时间范围">
        <el-date-picker v-model="query.dateRange" type="datetimerange" range-separator="至" start-placeholder="开始时间" end-placeholder="结束时间" />
      </el-form-item>
      <el-form-item label="结果">
        <el-select v-model="query.allowed" clearable placeholder="全部" style="width: 100px">
          <el-option label="允许" value="true" />
          <el-option label="拒绝" value="false" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="search" :loading="loading">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
        <el-button type="success" @click="exportLogs">导出 CSV</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="logs" stripe v-loading="loading" empty-text="暂无数据">
      <el-table-column prop="timestamp" label="时间" width="180">
        <template #default="{ row }">{{ formatDateTime(row.timestamp) }}</template>
      </el-table-column>
      <el-table-column prop="username" label="用户" width="120">
        <template #default="{ row }">{{ row.username || '-' }}</template>
      </el-table-column>
      <el-table-column prop="appName" label="应用" width="120">
        <template #default="{ row }">{{ row.appName || '-' }}</template>
      </el-table-column>
      <el-table-column prop="sourceIp" label="来源IP" width="140" />
      <el-table-column prop="method" label="方法" width="80" />
      <el-table-column prop="path" label="路径" show-overflow-tooltip />
      <el-table-column prop="statusCode" label="状态码" width="80">
        <template #default="{ row }">
          <el-tag :type="getStatusType(row.statusCode)" size="small">{{ row.statusCode }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="latencyMs" label="延迟" width="80">
        <template #default="{ row }">{{ row.latencyMs }}ms</template>
      </el-table-column>
      <el-table-column prop="allowed" label="结果" width="80">
        <template #default="{ row }">
          <el-tag :type="row.allowed ? 'success' : 'danger'" size="small">{{ row.allowed ? '允许' : '拒绝' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="denyReason" label="拒绝原因" show-overflow-tooltip />
    </el-table>

    <div class="pagination-wrapper">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :page-sizes="[10, 20, 50, 100]"
        :total="total"
        layout="total, sizes, prev, pager, next, jumper"
        @current-change="search"
        @size-change="search"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { auditApi } from '../api'
import { toast } from '../composables/useGlobal'

const logs = ref([])
const total = ref(0)
const loading = ref(false)
const query = ref({ 
  username: '', 
  appName: '', 
  dateRange: null, 
  allowed: '',
  page: 1, 
  size: 20 
})

const formatDateTime = (timestamp) => {
  if (!timestamp) return ''
  const date = new Date(timestamp)
  return date.toLocaleString('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit'
  })
}

const getStatusType = (code) => {
  if (code >= 200 && code < 300) return 'success'
  if (code >= 400 && code < 500) return 'warning'
  if (code >= 500) return 'danger'
  return 'info'
}

// 格式化为 yyyy-MM-ddTHH:mm:ss，供后端 LocalDateTime 解析（避免 toISOString 的 Z 导致 400）
const formatDateTimeForApi = (date) => {
  if (!date) return undefined
  const d = new Date(date)
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

const search = async () => {
  loading.value = true
  try {
    const params = {
      username: query.value.username || undefined,
      appName: query.value.appName || undefined,
      startTime: formatDateTimeForApi(query.value.dateRange?.[0]),
      endTime: formatDateTimeForApi(query.value.dateRange?.[1]),
      page: query.value.page - 1,
      size: query.value.size
    }
    // allowed 参数：字符串 'true'/'false' 转为布尔值
    if (query.value.allowed === 'true') {
      params.allowed = true
    } else if (query.value.allowed === 'false') {
      params.allowed = false
    }
    const res = await auditApi.queryLogs(params)
    logs.value = res.data.content || []
    total.value = res.data.totalElements || 0
  } catch (error) {
    toast.error('查询失败: ' + (error.message || '未知错误'))
  } finally {
    loading.value = false
  }
}

const resetQuery = () => {
  query.value = { username: '', appName: '', dateRange: null, allowed: '', page: 1, size: 20 }
  search()
}

const exportLogs = async () => {
  try {
    const params = {
      username: query.value.username || undefined,
      appName: query.value.appName || undefined,
      startTime: formatDateTimeForApi(query.value.dateRange?.[0]),
      endTime: formatDateTimeForApi(query.value.dateRange?.[1])
    }
    if (query.value.allowed === 'true') {
      params.allowed = true
    } else if (query.value.allowed === 'false') {
      params.allowed = false
    }
    
    const res = await auditApi.exportLogs(params)
    const blob = new Blob([res.data], { type: 'text/csv;charset=utf-8' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `access_logs_${new Date().toISOString().slice(0, 10)}.csv`
    document.body.appendChild(a)
    a.click()
    document.body.removeChild(a)
    URL.revokeObjectURL(url)
    toast.success('导出成功')
  } catch (error) {
    toast.error('导出失败: ' + (error.message || '未知错误'))
  }
}

onMounted(search)
</script>

<style scoped>
.audit-logs { padding: 20px; }
.filter-form { margin-bottom: 20px; padding: 20px; background: #f5f7fa; border-radius: 8px; }
.pagination-wrapper { margin-top: 20px; display: flex; justify-content: flex-end; }
</style>
