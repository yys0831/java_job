// localStorage 恢复到内存

import {createLogger} from "/@/utils/logger";
import {useUserStore} from "/@/store";
import {USER_ID, USER_NAME, USER_TOKEN, ADMIN_USER_ID, ADMIN_USER_NAME, ADMIN_USER_TOKEN} from "/@/store/constants";

const log = createLogger('bootstrap')

export default function Initializer () {
  const userStore = useUserStore()
  userStore.$patch((state)=>{
    state.user_id = localStorage.getItem(USER_ID)
    state.user_name = localStorage.getItem(USER_NAME)
    state.user_token = localStorage.getItem(USER_TOKEN)

    state.admin_user_id = localStorage.getItem(ADMIN_USER_ID)
    state.admin_user_name = localStorage.getItem(ADMIN_USER_NAME)
    state.admin_user_token = localStorage.getItem(ADMIN_USER_TOKEN)
    // 只打印"是否已登录"，不打印 token 本体
    log.debug('已从 localStorage 恢复登录态 userId=%s 是否为管理员=%s',
      state.user_id || '(未登录)', !!state.admin_user_token)
  })

}
