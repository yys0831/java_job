import {createRouter, createWebHistory} from 'vue-router';
import root from './root';

import { ADMIN_USER_TOKEN, USER_ROLE, USER_TOKEN } from '/@/store/constants'
import { createLogger } from '/@/utils/logger'

const log = createLogger('router')

// 路由权限白名单
const allowList = ['adminLogin', 'login', 'register', 'portal', 'search', 'detail', '403', '404']
// 前台登录地址
const loginRoutePath = '/index/login'
// 后台登录地址
const adminLoginRoutePath = '/adminLogin'
// 仅求职者（role=1）使用的页面：HR / 平台管理员不能进入
const jobSeekerOnlyRoutes = [
  'addressView', 'wishThingView', 'collectThingView', 'myPostView',
  'resumeEditView', 'commentView',
]
// 仅企业 HR（role=2）使用的招聘页面：求职者 / 平台管理员不能进入
const hrOnlyRoutes = ['hrWorkbench', 'companyPostView', 'myThingView', 'myCompanyView']


const router = createRouter({
  history: createWebHistory(),
  routes: root,
});

router.beforeEach(async (to, from, next) => {
  // 路由跳转是排查"页面为什么没刷新 / 跳错地方"的第一现场。
  // 用 debug 级别：开发期默认可见，生产环境不输出（需要时执行
  // __logger.setLevel('debug') 即可打开）。
  log.debug('路由 %s → %s（from=%s to=%s）', from.path, to.path, from.name, to.name)

  if (to.matched.length === 0) {
    next({ path: '/' })
    return
  }

  /** 后台路由 **/
  if (to.path.startsWith('/admin')) {
    if (localStorage.getItem(ADMIN_USER_TOKEN)) {
      if (to.path === adminLoginRoutePath) {
        next({ path: '/' })
      } else {
        next()
      }
    } else {
      if (allowList.includes(to.name as string)) {
        // 在免登录名单，直接进入
        next()
      } else {
        next({ path: adminLoginRoutePath, query: { redirect: to.fullPath } })
      }
    }
    // next()
  }

  /** 前台路由 **/
  if (to.path.startsWith('/index')) {
    if (localStorage.getItem(USER_TOKEN)) {
      const role = String(localStorage.getItem(USER_ROLE) || '')
      const isRecruiterRole = role === '2' || role === '3'
      if (to.path === loginRoutePath) {
        next({ path: '/' })
      } else if (isRecruiterRole && jobSeekerOnlyRoutes.includes(to.name as string)) {
        // 角色边界：HR / 平台管理员不参与求职者业务，访问求职者页面时送回对应首页
        next(role === '2' ? { name: 'hrWorkbench' } : { path: '/index/portal' })
      } else if (role !== '2' && hrOnlyRoutes.includes(to.name as string)) {
        // 角色边界：招聘中心只对 HR 开放，求职者与平台管理员访问时送回门户首页
        next({ path: '/index/portal' })
      } else {
        next()
      }
    } else {
      if (allowList.includes(to.name as string)) {
        // 在免登录名单，直接进入
        next()
      } else {
        next({ path: loginRoutePath, query: { redirect: to.fullPath } })
      }
    }
    // next()
  }

});

router.afterEach((_to) => {
  // 回到顶部
  document.getElementById("html")?.scrollTo(0, 0)
});

export default router;
