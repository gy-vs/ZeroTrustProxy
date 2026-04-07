import axios from 'axios'

const api = axios.create({ baseURL: '/api' })

// 请求拦截器：自动添加 Authorization header
api.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('admin_token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

// 响应拦截器：处理 401 未授权
api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      localStorage.removeItem('admin_token')
      localStorage.removeItem('admin_username')
      localStorage.removeItem('admin_role')
      window.location.href = '/login'
    }
    return Promise.reject(error)
  }
)

export const applicationApi = {
  list: () => api.get('/applications'),
  get: (id) => api.get(`/applications/${id}`),
  create: (data) => api.post('/applications', data),
  update: (id, data) => api.put(`/applications/${id}`, data),
  updateStatus: (id, enabled) => api.put(`/applications/${id}/status?enabled=${enabled}`),
  delete: (id) => api.delete(`/applications/${id}`)
}

export const policyApi = {
  list: () => api.get('/policies'),
  getByApp: (appName) => api.get(`/policies/app/${appName}`),
  create: (data) => api.post('/policies', data),
  update: (id, data) => api.put(`/policies/${id}`, data),
  updateStatus: (id, enabled) => api.put(`/policies/${id}/status?enabled=${enabled}`),
  delete: (id) => api.delete(`/policies/${id}`)
}

export const auditApi = {
  queryLogs: (params) => api.get('/audit/logs', { params }),
  exportLogs: (params) => api.get('/audit/export', { params, responseType: 'blob' }),
  getStats: () => api.get('/audit/stats'),
  getRecentDenied: (limit = 10) => api.get(`/audit/recent-denied?limit=${limit}`)
}

export const dashboardApi = {
  getStats: () => api.get('/dashboard/stats')
}
