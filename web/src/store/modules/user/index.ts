import { defineStore } from 'pinia';
import {loginApi as adminLogin, userLoginApi} from '/@/api/user';
import { setToken, clearToken } from '/@/utils/auth';
import { UserState } from './types';
import {USER_ID, USER_NAME, USER_TOKEN, ADMIN_USER_ID,ADMIN_USER_NAME,ADMIN_USER_TOKEN} from "/@/store/constants";
import { useChatStore } from '/@/store/modules/chat';
import {createLogger} from '/@/utils/logger';

const log = createLogger('user');

export const useUserStore = defineStore('user', {
  state: (): UserState => ({
    user_id: undefined,
    user_name: undefined,
    user_token: undefined,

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
        this.$patch((state)=>{
          state.user_id = result.data.id
          state.user_name = result.data.username
          state.user_token = result.data.token
        })

        localStorage.setItem(USER_TOKEN, result.data.token)
        localStorage.setItem(USER_NAME, result.data.username)
        localStorage.setItem(USER_ID, result.data.id)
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

      this.$patch((state)=>{
        localStorage.removeItem(USER_ID)
        localStorage.removeItem(USER_NAME)
        localStorage.removeItem(USER_TOKEN)

        state.user_id = undefined
        state.user_name = undefined
        state.user_token = undefined
      })
      log.info('用户已退出登录');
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
      this.$patch((state)=>{
        localStorage.removeItem(ADMIN_USER_ID)
        localStorage.removeItem(ADMIN_USER_NAME)
        localStorage.removeItem(ADMIN_USER_TOKEN)

        state.admin_user_id = undefined
        state.admin_user_name = undefined
        state.admin_user_token = undefined
      })
      log.info('管理员已退出登录');
    },
  },
});
