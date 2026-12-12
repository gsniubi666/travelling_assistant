import request from '../../utils/request'

// 用户注册
export function registerApi(data) {
  return request.post('/api/user/register', data)
}

// 用户登录
export function loginApi(data) {
  return request.post('/api/user/login', data)
}

// 获取当前登录用户信息
export function getUserInfoApi() {
  return request.get('/api/user/info')
}

// 更新用户头像
export function updateAvatarApi(avatar) {
  return request.put('/api/user/avatar', { avatar })
}
// 退出登录
export function logoutApi() {
  return request.post('/api/user/logout')
}
