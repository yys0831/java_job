// 后端地址。
// 后端 server.port=9200、context-path=/api，所以接口与静态资源的完整地址是
//   http://127.0.0.1:9200/api/thing/list
//   http://127.0.0.1:9200/api/staticfiles/image/xxx.jpeg
// 原值为 'http://127.0.0.1'（依赖生产环境 Nginx 反向代理到 80 端口），本地开发必须带端口。
// 端口 9200 而非 9100：9100 落在 Windows 的系统保留端口段内，bind 会报 WinError 10013。
const BASE_URL = 'http://127.0.0.1:9200'

const USER_ID = 'user_id'
const USER_NAME = 'user_name'
const USER_TOKEN = 'user_token'

const ADMIN_USER_ID = 'admin_user_id'
const ADMIN_USER_NAME = 'admin_user_name'
const ADMIN_USER_TOKEN = 'admin_user_token'


export {BASE_URL, USER_TOKEN, USER_NAME, USER_ID, ADMIN_USER_ID,ADMIN_USER_NAME,ADMIN_USER_TOKEN }
