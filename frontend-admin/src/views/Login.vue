<template>
  <div class="login-container">
    <div class="login-card">
      <div class="logo">
        <div class="logo-icon">⚙️</div>
        <h1>ZeroTrust IAP</h1>
        <p>管理控制台</p>
      </div>
      

      
      <form @submit.prevent="login">
        <div class="form-group">
          <label>用户名</label>
          <input v-model="form.username" type="text" placeholder="请输入用户名" required />
        </div>
        <div class="form-group">
          <label>密码</label>
          <input v-model="form.password" type="password" placeholder="请输入密码" required />
        </div>
        <button type="submit" class="btn">登 录</button>
      </form>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { toast } from '../composables/useGlobal'
import axios from 'axios'

const router = useRouter()
const form = ref({ username: '', password: '' })

const login = async () => {
  try {
    const response = await axios.post('/api/auth/login', form.value)
    const { token, username, role } = response.data
    localStorage.setItem('admin_token', token)
    localStorage.setItem('admin_username', username)
    localStorage.setItem('admin_role', role)
    toast.success('登录成功')
    router.push('/dashboard')
  } catch (error) {
    toast.error(error.response?.data?.error || '用户名或密码错误')
  }
}
</script>

<style scoped>
.login-container {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #1a365d 0%, #2d3748 100%);
}
.login-card {
  background: white;
  border-radius: 16px;
  padding: 40px;
  width: 380px;
  box-shadow: 0 20px 60px rgba(0,0,0,0.4);
}
.logo {
  text-align: center;
  margin-bottom: 30px;
}
.logo-icon {
  width: 60px;
  height: 60px;
  background: linear-gradient(135deg, #1a365d 0%, #2d3748 100%);
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 0 auto 16px;
  font-size: 28px;
}
.logo h1 {
  color: #1a365d;
  font-size: 22px;
  font-weight: 600;
}
.logo p {
  color: #718096;
  font-size: 13px;
  margin-top: 6px;
}

.form-group {
  margin-bottom: 20px;
}
.form-group label {
  display: block;
  margin-bottom: 8px;
  color: #2d3748;
  font-weight: 500;
  font-size: 14px;
}
.form-group input {
  width: 100%;
  padding: 12px 16px;
  border: 2px solid #e2e8f0;
  border-radius: 10px;
  font-size: 14px;
  transition: all 0.3s;
  background: #f7fafc;
  box-sizing: border-box;
}
.form-group input:focus {
  outline: none;
  border-color: #3182ce;
  background: white;
}
.btn {
  width: 100%;
  padding: 14px;
  background: linear-gradient(135deg, #1a365d 0%, #2d3748 100%);
  color: white;
  border: none;
  border-radius: 10px;
  font-size: 15px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.3s;
  margin-top: 10px;
}
.btn:hover {
  transform: translateY(-2px);
  box-shadow: 0 6px 20px rgba(26, 54, 93, 0.4);
}
</style>
