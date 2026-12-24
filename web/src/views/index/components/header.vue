<template>
  <div class="main-bar-view">
    <div class="bar-inner">
      <button v-if="!['portal', 'login', 'register'].includes(String(route.name))" class="back-button" type="button"
              aria-label="返回上一页" title="返回上一页" @click="goBack">
        <svg viewBox="0 0 24 24" width="18" height="18" fill="none" aria-hidden="true">
          <path d="M15 5 8 12l7 7M8 12h12" stroke="currentColor" stroke-width="1.8"
                stroke-linecap="round" stroke-linejoin="round"/>
        </svg>
        <span>返回</span>
      </button>
      <!-- 品牌 -->
      <div class="brand" @click="goHome">
        <div class="brand-logo">
          <svg viewBox="0 0 24 24" width="22" height="22" fill="none" aria-hidden="true">
            <rect x="4.9" y="9.4" width="14.2" height="9.4" rx="2.6" stroke="#fff" stroke-width="1.5"/>
            <path d="M9 9.4V7.5a1.9 1.9 0 0 1 1.9-1.9h2.2A1.9 1.9 0 0 1 15 7.5v1.9"
                  stroke="#fff" stroke-width="1.5" stroke-linecap="round"/>
            <path d="M18.4 3c.2 1.5 1.1 2.4 2.6 2.6-1.5.2-2.4 1.1-2.6 2.6-.2-1.5-1.1-2.4-2.6-2.6 1.5-.2 2.4-1.1 2.6-2.6Z"
                  fill="#fff"/>
          </svg>
        </div>
        <div class="brand-name">
          智聘
          <span>岗位智能推荐</span>
        </div>
      </div>

      <button class="mobile-menu-toggle" type="button" :aria-expanded="mobileMenuVisible"
              aria-label="打开导航菜单" @click="mobileMenuVisible = !mobileMenuVisible">
        <span></span>
        <span></span>
        <span></span>
      </button>

      <!-- 导航 -->
      <nav class="nav">
        <a :class="{ active: route.name === 'portal' }" @click="go('portal')">首页</a>
        <a :class="{ active: route.name === 'search' }" @click="goSearch('')">职位</a>
        <a v-if="!isRecruiter" :class="{ active: isUserCenter('resumeEditView') }" @click="goUserCenter('resumeEditView')">我的简历</a>
        <a v-if="!isRecruiter" :class="{ active: isUserCenter('myPostView') }" @click="goUserCenter('myPostView')">投递记录</a>
        <a v-if="!isRecruiter" :class="{ active: isUserCenter('collectThingView') }" @click="goUserCenter('collectThingView')">我的收藏</a>
      </nav>

      <!-- 搜索 -->
      <div class="search-entry">
        <img :src="SearchIcon" class="search-icon">
        <input placeholder="搜索职位、公司" ref="keywordRef" @keyup.enter="search"/>
        <button class="search-btn" @click="search">搜索</button>
      </div>

      <!-- 右侧 -->
      <div class="right-view">
        <!-- 站内聊天：有未读时右上角显示红点，点击进入聊天页 -->
        <div class="right-icon" @click="goChat"
             :title="chatStore.unreadTotal > 0 ? ('消息（' + chatStore.unreadTotal + ' 条未读）') : '消息'">
          <svg class="chat-svg" viewBox="0 0 24 24" width="20" height="20" fill="none">
            <path d="M4 6A2.5 2.5 0 0 1 6.5 3.5h11A2.5 2.5 0 0 1 20 6v7.5a2.5 2.5 0 0 1-2.5 2.5H10.4l-4.1 3.3c-.4.3-1 .05-1-.45V15.6A2.5 2.5 0 0 1 4 13.5V6Z"
                  stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/>
            <path d="M8.6 8.4h6.8M8.6 11.4h4" stroke="currentColor" stroke-width="1.6"
                  stroke-linecap="round"/>
          </svg>
          <span class="msg-point" v-if="chatStore.unreadTotal > 0"></span>
        </div>

        <!-- 系统公告。原按钮标题写的是「我的消息」，但接口读的是 b_notice 公告表、
             既不按用户过滤也没有收发双方 —— 文案与实现不符，这里改正 -->
        <div class="right-icon" @click="openMsg" title="系统公告">
          <img :src="MessageIcon">
        </div>

        <template v-if="userStore.user_token">
          <a-dropdown placement="bottomRight">
            <div class="user-entry">
              <img v-if="avatarUrl" :src="avatarUrl" class="self-avatar-image" alt="用户头像" @error="clearAvatar">
              <div v-else class="self-avatar">{{ avatarText }}</div>
              <span class="nickname">{{ userStore.user_name }}</span>
            </div>
            <template #overlay>
              <a-menu>
                <a-menu-item v-if="!isRecruiter">
                  <a @click="goUserCenter('resumeEditView')">求职中心</a>
                </a-menu-item>
                <a-menu-item v-if="isHr">
                  <a @click="goUserCenter('hrWorkbench')">招聘中心</a>
                </a-menu-item>
                <a-menu-item>
                  <a @click="goUserCenter('userInfoEditView')">个人设置</a>
                </a-menu-item>
                <a-menu-item v-if="isAdmin">
                  <a @click="goAdmin">后台管理</a>
                </a-menu-item>
                <a-menu-item>
                  <a @click="quit()">退出登录</a>
                </a-menu-item>
              </a-menu>
            </template>
          </a-dropdown>
        </template>
        <template v-else>
          <button class="ghost-btn" @click="goLogin()">登录 / 注册</button>
        </template>
      </div>
    </div>

    <div v-if="mobileMenuVisible" class="mobile-menu">
      <nav class="mobile-menu-links" aria-label="主导航">
        <a @click="goMobile('portal')">首页</a>
        <a @click="goSearchMobile('')">职位</a>
        <a v-if="!isRecruiter" @click="goUserCenterMobile('resumeEditView')">我的简历</a>
        <a v-if="!isRecruiter" @click="goUserCenterMobile('myPostView')">投递记录</a>
        <a v-if="!isRecruiter" @click="goUserCenterMobile('collectThingView')">我的收藏</a>
      </nav>
      <div class="mobile-menu-search">
        <img :src="SearchIcon" class="search-icon" alt="">
        <input v-model="mobileKeyword" placeholder="搜索职位或公司" @keyup.enter="goSearchMobile(mobileKeyword)">
        <button type="button" @click="goSearchMobile(mobileKeyword)">搜索</button>
      </div>
    </div>

    <!-- 系统公告抽屉（数据来自 b_notice，全站可见，与聊天无关） -->
    <a-drawer
        title="系统公告"
        placement="right"
        :closable="true"
        :maskClosable="true"
        :visible="msgVisible"
        @close="onClose"
    >
      <a-spin :spinning="loading" style="min-height: 200px;">
        <div class="list-content">
          <div class="notification-view">
            <div class="list">
              <div class="notification-item flex-view" v-for="item in msgData" :key="item.id">
                <div class="content-box">
                  <div class="header">
                    <span class="title-txt">{{ item.title }}</span>
                    <br/>
                    <span class="time">{{ item.createTime }}</span>
                  </div>
                  <div class="content">
                    <p>{{ item.content }}</p>
                  </div>
                </div>
              </div>
              <div v-if="msgData.length === 0 && !loading" class="empty-box">暂无公告</div>
            </div>
          </div>
        </div>
      </a-spin>
    </a-drawer>
  </div>
</template>

<script setup lang="ts">
import {createLogger} from '/@/utils/logger';
const log = createLogger('index:components:header');

import {listApi} from '/@/api/notice'
import {detailApi as userDetailApi} from '/@/api/user'
import {useChatStore, useUserStore} from "/@/store";
import {BASE_URL, USER_ID, USER_TOKEN} from '/@/store/constants';
import SearchIcon from '/@/assets/images/search-icon.svg';
import MessageIcon from '/@/assets/images/message-icon.svg';

const router = useRouter();
const route = useRoute();
const userStore = useUserStore();
const chatStore = useChatStore();

const keywordRef = ref()
const mobileKeyword = ref('')
const mobileMenuVisible = ref(false)
const avatarUrl = ref('')

let loading = ref(false)
let msgVisible = ref(false)
let msgData = ref([] as any)
// 消息列表加载标记：抽屉首次打开时才请求，避免每次进页面都白跑一次接口
let msgLoaded = false

const avatarText = computed(() => {
  const name = userStore.user_name || ''
  return name ? name.charAt(0).toUpperCase() : '用'
})

/**
 * 站内聊天：顶栏要显示未读角标，因此在这里建立（或复用）全局唯一的长连接。
 * ensureConnected 是幂等的 —— 聊天页也会调用它，不会产生第二条连接。
 * 两个方法内部都会检查登录态，未登录时直接返回，不会发请求也不会建连接。
 */
onMounted(() => {
  chatStore.ensureConnected()
  chatStore.refreshUnread()
  loadUserAvatar()
  window.addEventListener('user-avatar-updated', handleUserAvatarUpdated)
})

onBeforeUnmount(() => {
  window.removeEventListener('user-avatar-updated', handleUserAvatarUpdated)
})

let avatarLoadVersion = 0
const loadUserAvatar = async () => {
  const currentLoad = ++avatarLoadVersion
  const userId = userStore.user_id || localStorage.getItem(USER_ID)
  if (!userId) {
    avatarUrl.value = ''
    return
  }
  try {
    const user = await userDetailApi({userId})
    if (currentLoad !== avatarLoadVersion) return
    const avatar = user.data && user.data.avatar
    avatarUrl.value = avatar ? `${BASE_URL}/api/staticfiles/avatar/${avatar}` : ''
  } catch (err) {
    avatarUrl.value = ''
  }
}

const handleUserAvatarUpdated = (event) => {
  loadUserAvatar()
}

const clearAvatar = () => {
  avatarUrl.value = ''
}

/** 进入聊天页；未登录先去登录（与「我的收藏」等入口的处理保持一致） */
const goChat = () => {
  if (!localStorage.getItem(USER_TOKEN)) {
    router.push({name: 'login', query: {redirect: 'chat'}})
    return
  }
  router.push({name: 'chat'})
}

/**
 * 打开消息抽屉。
 * 原先消息列表挂在 onMounted 里，导致每个页面（首页/搜索/详情/个人中心…）
 * 挂载时都会请求一次 /notice/list，未登录用户也一样，属于无谓请求。
 * 改成"点开时才拉、且只拉一次"，并保持原有交互不变。
 */
const openMsg = () => {
  msgVisible.value = true
  if (!msgLoaded) {
    getMessageList()
  }
}

const getMessageList = () => {
  loading.value = true
  listApi({}).then(res => {
    msgData.value = res.data || []
    msgLoaded = true
    loading.value = false
  }).catch(err => {
    log.debug(err)
    loading.value = false
  })
}

const goHome = () => {
  router.push({name: 'portal'})
}
const goBack = () => {
  if (typeof window !== 'undefined' && typeof window.history.state?.back === 'string') {
    router.back()
  } else {
    router.replace({name: 'portal'})
  }
}
const go = (name: string) => {
  router.push({name})
}
const goMobile = (name: string) => {
  mobileMenuVisible.value = false
  go(name)
}
const goSearchMobile = (keyword: string) => {
  mobileMenuVisible.value = false
  goSearch(keyword)
}
const goUserCenterMobile = (menuName: string) => {
  mobileMenuVisible.value = false
  goUserCenter(menuName)
}
const isUserCenter = (menu: string) => {
  return route.name === menu
}

const search = () => {
  const keyword = keywordRef.value?.value || ''
  goSearch(keyword)
}
const goSearch = (keyword: string) => {
  // 统一走路由内跳转：原来在非搜索页时会开新标签，导致整页重载 + 整站重新初始化，
  // 是"点一下要卡很久"的诱因之一。SPA 内跳转瞬时完成，浏览器后退键也能正常回退。
  router.push({name: 'search', query: {keyword}})
}
const goLogin = () => {
  router.push({name: 'login'})
}

const goUserCenter = (menuName) => {
  if (!userStore.user_token) {
    router.push({name: 'login', query: {redirect: menuName}})
    return
  }
  router.push({name: menuName})
}
// 仅平台管理员（role=3）显示后台入口；HR 虽可进后台，但用户管理等 SUPER 页面无权限
const isAdmin = computed(() => String(userStore.user_role) === '3')
// 仅企业 HR（role=2）显示招聘中心入口；平台管理员只做后台管理，不参与招聘业务
const isHr = computed(() => String(userStore.user_role) === '2')
// 已登录的 HR / 平台管理员不再显示求职者菜单（我的简历、投递记录、我的收藏等）
const isRecruiter = computed(() => !!userStore.user_token && ['2', '3'].includes(String(userStore.user_role)))
const goAdmin = () => {
  if (userStore.enterAdmin()) {
    router.push({path: '/admin'})
  } else {
    router.push({name: 'adminLogin'})
  }
}
const quit = () => {
  userStore.logout().then(() => {
    router.push({name: 'portal'})
  })
}
const onClose = () => {
  msgVisible.value = false;
}
</script>

<style scoped lang="less">
.main-bar-view {
  position: fixed;
  top: 0;
  left: 0;
  height: 64px;
  width: 100%;
  background: #fff;
  border-bottom: 1px solid var(--line);
  box-shadow: 0 1px 4px rgba(0, 0, 0, .03);
  z-index: 16;
}

.bar-inner {
  width: min(1200px, calc(100% - 48px));
  height: 64px;
  margin: 0 auto;
  display: flex;
  align-items: center;
}

.mobile-menu-toggle {
  display: none;
  flex: none;
  width: 34px;
  height: 34px;
  margin-right: 12px;
  padding: 8px;
  border: 1px solid var(--line) !important;
  border-radius: 9px;
  background: #fff;
  color: var(--text-2);
  flex-direction: column;
  justify-content: center;
  gap: 4px;

  span {
    display: block;
    width: 16px;
    height: 2px;
    border-radius: 2px;
    background: currentColor;
  }
}

.mobile-menu {
  display: none;
  position: absolute;
  top: 64px;
  left: 0;
  width: 100%;
  padding: 14px max(16px, calc((100% - 1200px) / 2));
  border-top: 1px solid var(--line);
  background: #fff;
  box-shadow: 0 14px 24px rgba(23, 43, 61, .12);
}

.mobile-menu-links {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 4px 8px;
  margin-bottom: 12px;

  a {
    padding: 10px 12px;
    border-radius: 8px;
    color: var(--text-2);
    cursor: pointer;

    &:hover {
      color: var(--brand);
      background: var(--brand-soft);
    }
  }
}

.mobile-menu-search {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 42px;
  padding: 0 5px 0 12px;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: #f7f9fb;

  .search-icon {
    width: 16px;
    height: 16px;
    opacity: .55;
  }

  input {
    flex: 1;
    min-width: 0;
    height: 100%;
    background: transparent;
    color: var(--text-1);
  }

  button {
    flex: none;
    height: 32px;
    padding: 0 14px;
    border: 0;
    cursor: pointer;
    border-radius: 8px;
    background: var(--brand);
    color: #fff;
  }
}

.back-button {
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  height: 34px;
  padding: 0 12px 0 10px;
  margin-right: 10px;
  border: 1px solid var(--line);
  border-radius: 999px;
  background: #fff;
  color: var(--text-2);
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  box-shadow: 0 2px 6px rgba(12, 62, 78, .05);
  transition: color .18s, border-color .18s, background .18s, box-shadow .18s;

  &:hover {
    color: var(--brand);
    border-color: var(--brand);
    background: var(--brand-soft);
    box-shadow: 0 4px 10px rgba(0, 166, 167, .12);
  }
}

// ---------------- 品牌 ----------------
.brand {
  display: flex;
  align-items: center;
  cursor: pointer;
  margin-right: 32px;
  flex: none;

  .brand-logo {
    width: 36px;
    height: 36px;
    border-radius: 9px;
    background: var(--brand-gradient);
    display: flex;
    align-items: center;
    justify-content: center;
    margin-right: 10px;
    box-shadow: 0 3px 8px rgba(0, 166, 167, .28);
  }

  .brand-name {
    font-size: 19px;
    font-weight: 700;
    color: var(--text-1);
    letter-spacing: .5px;
    line-height: 20px;

    span {
      display: block;
      font-size: 11px;
      font-weight: 400;
      color: var(--text-3);
      letter-spacing: 0;
      margin-top: 2px;
    }
  }
}

// ---------------- 导航 ----------------
.nav {
  display: flex;
  align-items: center;
  flex: none;

  a {
    position: relative;
    padding: 0 14px;
    font-size: 15px;
    line-height: 64px;
    color: var(--text-2);
    cursor: pointer;
    transition: color .2s;

    &:hover {
      color: var(--brand);
    }

    &.active {
      color: var(--brand);
      font-weight: 600;

      &::after {
        content: '';
        position: absolute;
        left: 14px;
        right: 14px;
        bottom: 0;
        height: 3px;
        border-radius: 2px 2px 0 0;
        background: var(--brand);
      }
    }
  }
}

// ---------------- 搜索 ----------------
.search-entry {
  position: relative;
  flex: 1;
  min-width: 0;
  max-width: 300px;
  height: 36px;
  margin-left: 20px;
  background: #f2f4f6;
  border-radius: 18px;
  display: flex;
  align-items: center;
  padding: 0 4px 0 12px;
  transition: background .2s, box-shadow .2s;

  &:focus-within {
    background: #fff;
    box-shadow: 0 0 0 2px rgba(0, 166, 167, .18);
  }

  .search-icon {
    width: 16px;
    height: 16px;
    flex: none;
    margin-right: 8px;
    opacity: .5;
  }

  input {
    flex: 1;
    min-width: 0;
    height: 100%;
    border: 0;
    outline: none;
    background: transparent;
    font-size: 13px;
    color: var(--text-1);

    &::placeholder {
      color: var(--text-3);
    }
  }

  .search-btn {
    flex: none;
    height: 28px;
    padding: 0 14px;
    border: 0;
    border-radius: 14px;
    background: var(--brand);
    color: #fff;
    font-size: 13px;
    cursor: pointer;
    transition: background .2s;

    &:hover {
      background: var(--brand-hover);
    }
  }
}

// ---------------- 右侧 ----------------
.right-view {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 18px;

  button {
    outline: none;
    border: none;
    cursor: pointer;
  }

  img {
    cursor: pointer;
  }

  .right-icon {
    position: relative;
    width: 22px;
    display: flex;
    align-items: center;

    img {
      width: 20px;
      height: 20px;
      opacity: .72;

      &:hover {
        opacity: 1;
      }
    }

    // 聊天图标用内联 SVG 绘制（用 currentColor 描边，hover 时加深）
    .chat-svg {
      color: #5a5a5a;
      opacity: .78;
      transition: opacity .2s, color .2s;

      &:hover {
        opacity: 1;
        color: var(--brand);
      }
    }

    .msg-point {
      position: absolute;
      right: -2px;
      top: -1px;
      width: 7px;
      height: 7px;
      background: #ff4d4f;
      border-radius: 50%;
    }
  }

  .user-entry {
    display: flex;
    align-items: center;
    cursor: pointer;
    gap: 8px;
  }

  .self-avatar {
    width: 32px;
    height: 32px;
    border-radius: 50%;
    background: var(--brand-gradient);
    color: #fff;
    font-size: 14px;
    font-weight: 600;
    display: flex;
    align-items: center;
    justify-content: center;
  }

  .self-avatar-image {
    width: 32px;
    height: 32px;
    border-radius: 50%;
    object-fit: cover;
  }

  .nickname {
    font-size: 14px;
    color: var(--text-2);
    max-width: 90px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .ghost-btn {
    height: 34px;
    padding: 0 20px;
    border-radius: 17px;
    background: var(--brand);
    color: #fff;
    font-size: 14px;
    transition: background .2s;

    &:hover {
      background: var(--brand-hover);
    }
  }
}

// ---------------- 消息抽屉 ----------------
.flex-view {
  display: flex;
}

.notification-item {
  padding-top: 16px;

  .content-box {
    flex: 1;
    border-bottom: 1px dashed var(--line);
    padding: 4px 0 16px;
  }

  .header {
    margin-bottom: 8px;
  }

  .title-txt {
    color: var(--brand);
    font-weight: 600;
    font-size: 14px;
  }

  .time {
    color: var(--text-3);
    font-size: 12px;
  }

  .content {
    color: var(--text-2);
    font-size: 13px;
    line-height: 21px;
  }
}

@media (max-width: 980px) {
  .mobile-menu {
    display: block;
  }
  .nav {
    display: none;
  }

  .brand {
    margin-right: 16px;
  }

  .mobile-menu-toggle {
    display: inline-flex;
  }
}

@media (max-width: 640px) {
  .bar-inner {
    width: calc(100% - 24px);
  }

  .back-button {
    width: 30px;
    height: 30px;
    padding: 0;
    margin-right: 8px;

    span {
      display: none;
    }
  }

  .brand {
    margin-right: 10px;

    .brand-logo {
      width: 32px;
      height: 32px;
      margin-right: 7px;
    }

    .brand-name {
      font-size: 17px;

      span {
        display: none;
      }
    }
  }

  .search-entry {
    max-width: none;
    height: 32px;
    margin-left: 0;

    .search-btn {
      padding: 0 10px;
    }
  }

  .right-view {
    flex: none;
    gap: 10px;
    margin-left: auto;

    .nickname {
      display: none;
    }

    .ghost-btn {
      padding: 0 12px;
      font-size: 13px;
    }
  }

  .mobile-menu-toggle {
    margin-right: 8px;
  }

  .search-entry {
    display: none;
  }
}
@media (max-width: 380px) {
  .brand .brand-name {
    display: none;
  }

  .brand .brand-logo {
    margin-right: 0;
  }

  .right-view {
    gap: 8px;
  }
}
</style>
