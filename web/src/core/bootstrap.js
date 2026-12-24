// localStorage 恢复到内存

import {createLogger} from "/@/utils/logger";
import {useUserStore} from "/@/store";
import {USER_ID, USER_NAME, USER_TOKEN, USER_ROLE, ADMIN_USER_ID, ADMIN_USER_NAME, ADMIN_USER_TOKEN} from "/@/store/constants";

const log = createLogger('bootstrap')

// 旧版本登录态里没有单独存 user_role，刷新页面时从 JWT 载荷里补一次
function readRoleFromToken(token) {
  if (!token || token.split('.').length < 2) return ''
  try {
    const base64 = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
    const payload = JSON.parse(decodeURIComponent(escape(atob(base64))))
    return payload && payload.role ? String(payload.role) : ''
  } catch (e) {
    return ''
  }
}

export default function Initializer () {
  const userStore = useUserStore()
  const userToken = localStorage.getItem(USER_TOKEN)
  let userRole = localStorage.getItem(USER_ROLE)
  if (!userRole && userToken) {
    userRole = readRoleFromToken(userToken)
    if (userRole) {
      localStorage.setItem(USER_ROLE, userRole)
    }
  }
  userStore.$patch((state)=>{
    state.user_id = localStorage.getItem(USER_ID)
    state.user_name = localStorage.getItem(USER_NAME)
    state.user_token = userToken
    state.user_role = userRole || ''

    state.admin_user_id = localStorage.getItem(ADMIN_USER_ID)
    state.admin_user_name = localStorage.getItem(ADMIN_USER_NAME)
    state.admin_user_token = localStorage.getItem(ADMIN_USER_TOKEN)
    // 只打印"是否已登录"，不打印 token 本体
    log.debug('已从 localStorage 恢复登录态 userId=%s 是否为管理员=%s',
      state.user_id || '(未登录)', !!state.admin_user_token)
  })

}
