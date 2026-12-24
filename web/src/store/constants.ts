// API origin 可由 VITE_API_BASE_URL 覆盖。开发环境默认连本机后端，生产环境默认同源，
// 适用于由 Nginx 把 /api 反向代理到 Spring Boot 的部署方式。
const configuredBaseUrl = import.meta.env.VITE_API_BASE_URL?.trim()
const BASE_URL = configuredBaseUrl
  ? configuredBaseUrl.replace(/\/+$/, '')
  : import.meta.env.DEV ? 'http://127.0.0.1:9200' : ''

const USER_ID = 'user_id'
const USER_NAME = 'user_name'
const USER_TOKEN = 'user_token'
const USER_ROLE = 'user_role'

const ADMIN_USER_ID = 'admin_user_id'
const ADMIN_USER_NAME = 'admin_user_name'
const ADMIN_USER_TOKEN = 'admin_user_token'


export {BASE_URL, USER_TOKEN, USER_NAME, USER_ID, USER_ROLE, ADMIN_USER_ID,ADMIN_USER_NAME,ADMIN_USER_TOKEN }
