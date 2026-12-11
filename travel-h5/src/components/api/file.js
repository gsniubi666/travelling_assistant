import request from '../../utils/request'

// 上传图片到 MinIO
export function uploadFileApi(file) {
  const formData = new FormData()
  formData.append('file', file)
  return request.post('/api/file/upload', formData)
}
