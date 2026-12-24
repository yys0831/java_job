import { defineStore } from 'pinia';
import {loginApi as adminLogin, userLoginApi} from '/@/api/user';
import { setToken, clearToken } from '/@/utils/auth';
import { UserState } from './types';
import {USER_ID, USER_NAME, USER_TOKEN, USER_ROLE, ADMIN_USER_ID,ADMIN_USER_NAME,ADMIN_USER_TOKEN} from "/@/store/constants";
import { useChatStore } from '/@/store/modules/chat';
import {createLogger} from '/@/utils/logger';

const log = createLogger('user');

export const useUserStore = defineStore('user', {
  state: (): UserState => ({
    user_id: undefined,
    user_name: undefined,
    user_token: undefined,
    user_role: undefined,

    admin_user_id: undefined,
    admin_user_name: undefined,
    admin_user_token: undefined,
  }),
  getters: {},
  actions: {
    // 用户登录
    async login(loginForm) {
      log.info('提交登录 username=%s', loginForm && loginForm.username);
      const result = await userLoginApi(loginForm);

      if(result.code === 200) {
        const role = result.data.role === undefined || result.data.role === null ? '' : String(result.data.role)
        this.$patch((state)=>{
          state.user_id = result.data.id
          state.user_name = result.data.username
          state.user_token = result.data.token
          state.user_role = role
        })

        localStorage.setItem(USER_TOKEN, result.data.token)
        localStorage.setItem(USER_NAME, result.data.username)
        localStorage.setItem(USER_ID, result.data.id)
        localStorage.setItem(USER_ROLE, role)
        log.info('登录成功 userId=%s username=%s', result.data.id, result.data.username);
      } else {
        // 登录失败是"正常业务分支"，用 warn 而不是 error，避免干扰真正的异常告警
        log.warn('登录失败 code=%s msg=%s', result.code, result.msg);
      }

      return result;
    },
    // 用户登出
    async logout() {
      // await userLogout();
      // 先断开聊天长连接：它是按"登录时的身份"建立的，若不主动断开，
      // 退出登录后这条连接仍会以旧身份收到消息推送（同时未读数也不会清）
      useChatStore().disconnect();

      // 从「后台管理」入口进入时，后台 token 是从前台 token 复制过去的；
      // 前台退出后必须一并清掉，否则别人还能直接打开 /admin。
      const userToken = localStorage.getItem(USER_TOKEN)
      const adminToken = localStorage.getItem(ADMIN_USER_TOKEN)
      const adminFromPortal = !!userToken && adminToken === userToken

      this.$patch((state)=>{
        localStorage.removeItem(USER_ID)
        localStorage.removeItem(USER_NAME)
        localStorage.removeItem(USER_TOKEN)
        localStorage.removeItem(USER_ROLE)

        state.user_id = undefined
        state.user_name = undefined
        state.user_token = undefined
        state.user_role = undefined

        if (adminFromPortal) {
          localStorage.removeItem(ADMIN_USER_ID)
          localStorage.removeItem(ADMIN_USER_NAME)
          localStorage.removeItem(ADMIN_USER_TOKEN)
          state.admin_user_id = undefined
          state.admin_user_name = undefined
          state.admin_user_token = undefined
        }
      })
      log.info('用户已退出登录');
    },

    // 管理员从「后台管理」入口进入：复用当前前台登录态，免二次登录
    enterAdmin() {
      const token = localStorage.getItem(USER_TOKEN) || this.user_token
      if (!token) {
        return false
      }
      const id = localStorage.getItem(USER_ID) || this.user_id || ''
      const name = localStorage.getItem(USER_NAME) || this.user_name || ''
      this.$patch((state)=>{
        state.admin_user_id = id
        state.admin_user_name = name
        state.admin_user_token = token
      })
      localStorage.setItem(ADMIN_USER_ID, id)
      localStorage.setItem(ADMIN_USER_NAME, name)
      localStorage.setItem(ADMIN_USER_TOKEN, token)
      return true
    },

    // 管理员登录
    async adminLogin(loginForm) {
      log.info('提交管理员登录 username=%s', loginForm && loginForm.username);
      const result = await adminLogin(loginForm);

      if(result.code === 200) {
        this.$patch((state)=>{
          state.admin_user_id = result.data.id
          state.admin_user_name = result.data.username
          state.admin_user_token = result.data.token
        })

        localStorage.setItem(ADMIN_USER_TOKEN, result.data.token)
        localStorage.setItem(ADMIN_USER_NAME, result.data.username)
        localStorage.setItem(ADMIN_USER_ID, result.data.id)
        log.info('管理员登录成功 userId=%s username=%s', result.data.id, result.data.username);
      } else {
        log.warn('管理员登录失败 code=%s msg=%s', result.code, result.msg);
      }

      return result;
    },
    // 管理员登出
    async adminLogout() {
      // await userLogout();
      // 如果后台登录态是从前台登录态同步过来的（同一个 token），退出后台时前台也一并退出，
      // 避免退出后回到前台仍然处于登录状态。
      const userToken = localStorage.getItem(USER_TOKEN)
      const adminToken = localStorage.getItem(ADMIN_USER_TOKEN)
      const adminFromPortal = !!userToken && adminToken === userToken

      this.$patch((state)=>{
        localStorage.removeItem(ADMIN_USER_ID)
        localStorage.removeItem(ADMIN_USER_NAME)
        localStorage.removeItem(ADMIN_USER_TOKEN)

        state.admin_user_id = undefined
        state.admin_user_name = undefined
        state.admin_user_token = undefined

        if (adminFromPortal) {
          useChatStore().disconnect()
          localStorage.removeItem(USER_ID)
          localStorage.removeItem(USER_NAME)
          localStorage.removeItem(USER_TOKEN)
          localStorage.removeItem(USER_ROLE)

          state.user_id = undefined
          state.user_name = undefined
          state.user_token = undefined
          state.user_role = undefined
        }
      })
      log.info('管理员已退出登录');
    },
  },
});
