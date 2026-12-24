<template>
  <div class="detail-page">
    <Header/>

    <div class="page-body">

      <!-- ============ 职位主卡片 ============ -->
      <div class="detail-job-card">
        <!-- 岗位图片：有图才渲染；选「不显示图片」时 cover 已置空，这里自然隐藏 -->
        <div class="detail-job-cover" v-if="detailData.cover">
          <img :src="detailData.cover" alt="">
        </div>
        <div class="detail-job-main">
          <div class="job-title-row">
            <h1 class="job-title">{{ detailData.title }}</h1>
            <span class="job-salary">{{ detailData.salary }}</span>
          </div>

          <div class="job-meta">
            <span class="meta-item" v-if="detailData.location">
              <i class="meta-dot"></i>{{ detailData.location }}
            </span>
            <span class="meta-item" v-if="detailData.workExpe">
              <i class="meta-dot"></i>{{ detailData.workExpe }}
            </span>
            <span class="meta-item" v-if="detailData.education">
              <i class="meta-dot"></i>{{ detailData.education }}
            </span>
            <span class="meta-item" v-if="detailData.companyTitle">
              <i class="meta-dot"></i>{{ detailData.companyTitle }}
            </span>
          </div>

          <div class="job-tags" v-if="tagTitles.length">
            <span class="job-tag" v-for="t in tagTitles" :key="t">{{ t }}</span>
          </div>
        </div>

        <div class="detail-job-side">
          <!-- 招聘/管理账号只浏览岗位，不参与投递与求职沟通 -->
          <template v-if="!isRecruiter">
            <a-popconfirm v-if="!alreadyApplied" title="确定投递该岗位?" ok-text="确认投递" cancel-text="再想想"
                          @confirm="handleOrder(detailData)">
              <button class="apply-btn">投递简历</button>
            </a-popconfirm>
            <button v-else class="apply-btn apply-btn--done" disabled>已投递</button>
            <!-- 立即沟通：打开与岗位发布者(HR)的站内会话，随后跳进聊天页 -->
            <button class="chat-btn" @click="handleChat()">立即沟通</button>
          </template>
          <button v-else class="apply-btn apply-btn--done" disabled>{{ recruiterLabel }}仅浏览岗位</button>
          <p class="apply-tip" v-if="!userStore.user_id">投递 / 沟通前需先登录</p>
          <p class="apply-tip" v-else-if="isRecruiter">当前为{{ recruiterLabel }}，仅求职者账号可以投递岗位或发起求职沟通</p>

          <div class="side-actions">
            <button v-if="!isRecruiter" type="button" class="side-action"
                    :class="{'side-action--active': isInWishList}"
                    :aria-pressed="isInWishList"
                    :disabled="wishActionBusy || reactionStatusLoading"
                    @click="toggleWish()">
              <img :src="WantIcon">
              <span class="side-num">{{ detailData.wishCount || 0 }}</span>
              <span class="side-label">{{ isInWishList ? '取消心愿' : '心愿单' }}</span>
            </button>
            <button v-if="!isRecruiter" type="button" class="side-action"
                    :class="{'side-action--active': isCollected}"
                    :aria-pressed="isCollected"
                    :disabled="collectActionBusy || reactionStatusLoading"
                    @click="toggleCollect()">
              <img :src="RecommendIcon">
              <span class="side-num">{{ detailData.collectCount || 0 }}</span>
              <span class="side-label">{{ isCollected ? '取消收藏' : '收藏' }}</span>
            </button>
            <div class="side-action" @click="share()">
              <img :src="ShareIcon">
              <span class="side-label">分享</span>
            </div>
          </div>
        </div>
      </div>

      <!-- ============ 内容区 ============ -->
      <div class="content-grid">

        <!-- 左：职位描述 + 评论 -->
        <div class="content-main">
          <div class="card">
            <div class="tabs">
              <span class="tab" :class="selectTabIndex === 0 ? 'tab-select' : ''"
                    @click="selectTab(0)">职位描述</span>
              <span class="tab" :class="selectTabIndex === 1 ? 'tab-select' : ''"
                    @click="selectTab(1)">评论 {{ commentData.length ? '(' + commentData.length + ')' : '' }}</span>
            </div>

            <!-- 职位描述 -->
            <div class="job-desc" v-show="selectTabIndex === 0">
              <template v-if="detailData.description">
                <p class="text">{{ detailData.description }}</p>
              </template>
              <div class="empty-tip" v-else>该岗位暂未填写详细描述</div>
            </div>

            <!-- 评论 -->
            <div class="thing-comment" v-show="selectTabIndex === 1">
              <div class="title">发表新的评论</div>
              <div class="publish flex-view">
                <img :src="AvatarIcon" class="mine-img">
                <input placeholder="说点什么..." class="content-input" ref="commentRef"
                       @keyup.enter="sendComment()">
                <button class="send-btn" :disabled="commentSubmitting" @click="sendComment()">
                  {{ commentSubmitting ? '发送中…' : '发送' }}
                </button>
              </div>

              <div class="tab-view flex-view">
                <div class="count-text">共有 {{ commentData.length }} 条评论</div>
                <div class="tab-box flex-view" v-if="commentData.length > 0">
                  <span :class="sortIndex === 0 ? 'tab-select' : ''"
                        @click="sortCommentList('recent')">最新</span>
                  <div class="line"></div>
                  <span :class="sortIndex === 1 ? 'tab-select' : ''"
                        @click="sortCommentList('hot')">热门</span>
                </div>
              </div>

              <div class="comments-list">
                <div class="comment-item" v-for="item in commentData" :key="item.id">
                  <div class="flex-item flex-view">
                    <img :src="AvatarIcon" class="avator">
                    <div class="person">
                      <div class="name">{{ item.username }}</div>
                      <div class="time">{{ item.commentTime }}</div>
                    </div>
                    <div class="float-right">
                      <span @click="like(item.id)">点赞</span>
                      <span class="num">{{ item.likeCount }}</span>
                    </div>
                  </div>
                  <p class="comment-content">{{ item.content }}</p>
                </div>

                <div class="empty-tip" v-if="commentData.length === 0">还没有评论，来说两句</div>
              </div>
            </div>
          </div>

          <!-- 岗位信息：补齐左栏留白，让详情更完整 -->
          <div class="card job-info-card">
            <div class="job-info-title">岗位信息</div>
            <div class="job-info-grid">
              <div class="job-info-item">
                <span class="k">工作城市</span>
                <span class="v">{{ detailData.location || '不限' }}</span>
              </div>
              <div class="job-info-item">
                <span class="k">经验要求</span>
                <span class="v">{{ detailData.workExpe || '不限' }}</span>
              </div>
              <div class="job-info-item">
                <span class="k">学历要求</span>
                <span class="v">{{ detailData.education || '不限' }}</span>
              </div>
              <div class="job-info-item">
                <span class="k">招聘企业</span>
                <span class="v">{{ detailData.companyTitle || '未填写' }}</span>
              </div>
              <div class="job-info-item">
                <span class="k">岗位浏览</span>
                <span class="v">{{ detailData.pv || 0 }} 次</span>
              </div>
              <div class="job-info-item">
                <span class="k">收藏人数</span>
                <span class="v">{{ detailData.collectCount || 0 }} 人</span>
              </div>
            </div>
          </div>
        </div>

        <!-- 右：相似职位 / 热门职位 -->
        <aside class="content-side">
          <div class="card">
            <div class="side-title">
              相似职位
              <span class="side-sub">基于岗位相似度</span>
            </div>
            <div class="side-list" v-if="similarData.length">
              <div class="side-item" v-for="item in similarData" :key="item.id"
                   @click="handleDetail(item)">
                <div class="side-item-top">
                  <p class="name">{{ item.title }}</p>
                  <p class="salary">{{ item.salary }}</p>
                </div>
                <p class="side-item-meta">
                  <span v-if="item.location">{{ item.location }}</span>
                  <span v-if="item.workExpe">{{ item.workExpe }}</span>
                  <span v-if="item.education">{{ item.education }}</span>
                </p>
                <p class="side-item-reason" v-if="item.reason">
                  {{ item.reason }}
                  <em v-if="item.matchPercent">推荐指数 {{ item.matchPercent }}%</em>
                </p>
              </div>
            </div>
            <div class="empty-tip" v-else>暂无相似岗位</div>
          </div>

          <div class="card" style="margin-top:16px">
            <div class="side-title">热门职位<span class="side-sub">按热度排序</span></div>
            <div class="side-list" v-if="hotData.length">
              <div class="side-item" v-for="(item, idx) in hotData" :key="item.id"
                   @click="handleDetail(item)">
                <div class="side-item-top">
                  <p class="name">
                    <em class="rank" :class="idx < 3 ? 'rank-top' : ''">{{ idx + 1 }}</em>
                    {{ item.title }}
                  </p>
                  <p class="salary">{{ item.salary }}</p>
                </div>
                <p class="side-item-meta">
                  <span v-if="item.location">{{ item.location }}</span>
                  <span v-if="item.education">{{ item.education }}</span>
                </p>
              </div>
            </div>
            <div class="empty-tip" v-else>暂无数据</div>
          </div>
        </aside>
      </div>
    </div>

    <Footer/>
  </div>
</template>

<script setup>
import {computed, onMounted, ref, watch} from 'vue';
import {message} from "ant-design-vue";
import Header from '/@/views/index/components/header.vue'
import Footer from '/@/views/index/components/footer.vue'
import WantIcon from '/@/assets/images/want-read-hover.svg';
import RecommendIcon from '/@/assets/images/recommend-hover.svg';
import ShareIcon from '/@/assets/images/share-icon.svg';
import AvatarIcon from '/@/assets/images/avatar.jpg';
import {detailApi} from '/@/api/thing'
import {listThingCommentsApi, createApi as createCommentApi, likeApi} from '/@/api/comment'
import {wishApi, unWishApi, userWishListApi} from '/@/api/thingWish'
import {collectApi, unCollectApi, userCollectListApi} from '/@/api/thingCollect'
import {similarApi, hotApi} from '/@/api/recommend'
import {BASE_URL, USER_TOKEN} from "/@/store/constants";
import {useRoute, useRouter} from "vue-router/dist/vue-router";
import {useChatStore, useUserStore} from "/@/store";
import {getFormatTime} from "/@/utils";

import {
  detailApi as resumeDetailApi
} from '/@/api/resume'
import {
  createApi as createPostApi
} from '/@/api/post'
import {listUserPostApi} from '/@/api/post'
import {createLogger} from '/@/utils/logger'

const log = createLogger('detail')

const router = useRouter()
const route = useRoute()
const userStore = useUserStore();
const chatStore = useChatStore();

let thingId = ref('')
let detailData = ref({})
let tabData = ref(['职位描述', '评论'])
let selectTabIndex = ref(0)

let commentData = ref([])
let similarData = ref([])
let hotData = ref([])
let alreadyApplied = ref(false)
let isInWishList = ref(false)
let isCollected = ref(false)
let wishActionBusy = ref(false)
let collectActionBusy = ref(false)
let reactionStatusLoading = ref(false)
let sortIndex = ref(0)
let order = ref('recent') // 默认排序最新

let commentRef = ref()
let commentSubmitting = ref(false)

// 已登录的 HR / 平台管理员只浏览岗位，不能投递、收藏、加心愿或发起求职沟通
const isRecruiter = computed(() => !!userStore.user_id
  && ['2', '3'].includes(String(userStore.user_role)))
// 按当前角色区分提示文案，避免管理员账号被显示成"招聘账号"
const recruiterLabel = computed(() => String(userStore.user_role) === '3' ? '管理员账号' : '招聘账号')

// 岗位标签（后端 tagTitles 或 tags 兜底）
const tagTitles = computed(() => {
  const d = detailData.value || {}
  if (Array.isArray(d.tagTitles) && d.tagTitles.length) {
    return d.tagTitles
  }
  if (Array.isArray(d.tags) && d.tags.length) {
    return d.tags
  }
  return []
})

// 统一的数据加载入口：初次进入与"在详情页内跳到另一个岗位"都走这里。
const loadAll = () => {
  const id = (route.query.id || '').toString().trim()
  // 没有 id 说明当前并不是一个有效的详情页（例如路由正在切走）。
  // 必须在这里短路：否则会带着空 id 去请求详情，拿回"岗位不存在"，
  // 弹出"获取详情失败" —— 这就是"点开职位再退出后报错"的直接原因。
  if (!id) {
    return
  }
  thingId.value = id
  getThingDetail()
  getSimilarThing()
  getHotThing()
  getCommentList()
  checkAlreadyApplied()
  checkReactionStatus()
  // 详情页之间用路由内跳转（不再整页重载），组件会被复用，
  // 滚动位置不会自动归零，这里手动回到顶部，否则点"相似岗位"后看到的是页面中段。
  if (typeof window !== 'undefined') {
    window.scrollTo({top: 0, behavior: 'auto'})
  }
}

onMounted(loadAll)

// 路由内跳转（router.push）时组件被复用，onMounted 不会再次执行，
// 必须监听 query.id 变化手动重新加载，否则页面内容不刷新。
//
// 三重守卫缺一不可：离开详情页时 route.query.id 会先变成 undefined、
// 组件随后才卸载，这个"卸载前"的回调必须被挡掉（否则退出后还会请求一次空 id）。
watch(() => route.query.id, (newId, oldId) => {
  if (route.name !== 'detail') {
    return
  }
  const id = (newId || '').toString().trim()
  if (!id || id === (oldId || '').toString().trim()) {
    return
  }
  loadAll()
})

watch(() => userStore.user_id, () => {
  checkReactionStatus()
})

const selectTab = (index) => {
  selectTabIndex.value = index
}

const getThingDetail = () => {
  detailApi({id: thingId.value}).then(res => {
    detailData.value = res.data || {}
    // 封面：普通文件名 → 拼静态资源地址；哨兵值 'none'（岗位选择"不显示图片"）→ 置空，
    // 交给模板的 v-if 隐藏，避免去请求一个不存在的图片地址
    if (detailData.value.cover && detailData.value.cover !== 'none') {
      detailData.value.cover = BASE_URL + '/api/staticfiles/image/' + detailData.value.cover
    } else {
      detailData.value.cover = ''
    }
    // 基础信息展示字段缺失时用标签名兜底
    if (!detailData.value.companyTitle && detailData.value.company_title) {
      detailData.value.companyTitle = detailData.value.company_title
    }
    log.debug('岗位详情加载完成 id=%s title=%s', thingId.value, detailData.value.title)
  }).catch(err => {
    log.error('岗位详情加载失败 id=%s : %s', thingId.value, err && err.msg, err)
    message.error('获取详情失败')
  })
}

// 相似职位推荐（协同过滤 + 内容相似）
const getSimilarThing = () => {
  similarApi({thingId: thingId.value, size: 6}).then(res => {
    similarData.value = res.data || []
    log.debug('相似岗位 %s 条', similarData.value.length)
  }).catch(err => {
    // 侧栏推荐缺失不影响主内容，降级为 warn
    log.warn('相似岗位加载失败 id=%s', thingId.value, err)
  })
}

// 热门职位榜
const getHotThing = () => {
  hotApi({size: 6}).then(res => {
    hotData.value = res.data || []
    log.debug('热门岗位 %s 条', hotData.value.length)
  }).catch(err => {
    log.warn('热门岗位加载失败', err)
  })
}

/** 登录用户打开岗位详情时，提前标记已经投递过的岗位，避免重复点击。 */
const checkAlreadyApplied = () => {
  alreadyApplied.value = false
  if (!userStore.user_id) {
    return
  }
  listUserPostApi({}).then(res => {
    const list = res.data || []
    alreadyApplied.value = list.some(item => String(item.thingId) === String(thingId.value))
  }).catch(err => {
    // 后端创建接口仍会再次校验，预检查失败不影响正常投递。
    log.warn('检查重复投递状态失败 thingId=%s', thingId.value, err)
  })
}

/** 从当前用户的两个列表读取状态；切换岗位或账号时丢弃过期请求结果。 */
const checkReactionStatus = () => {
  const requestedThingId = String(thingId.value || '')
  const requestedUserId = userStore.user_id
  isInWishList.value = false
  isCollected.value = false
  wishActionBusy.value = false
  collectActionBusy.value = false

  if (!requestedThingId || !requestedUserId) {
    reactionStatusLoading.value = false
    return
  }

  reactionStatusLoading.value = true
  Promise.all([userWishListApi({}), userCollectListApi({})]).then(([wishRes, collectRes]) => {
    if (String(thingId.value) !== requestedThingId || userStore.user_id !== requestedUserId) {
      return
    }
    isInWishList.value = (wishRes.data || []).some(item => String(item.thingId) === requestedThingId)
    isCollected.value = (collectRes.data || []).some(item => String(item.thingId) === requestedThingId)
  }).catch(err => {
    log.warn('读取心愿单/收藏状态失败 thingId=%s', requestedThingId, err)
  }).finally(() => {
    if (String(thingId.value) === requestedThingId && userStore.user_id === requestedUserId) {
      reactionStatusLoading.value = false
    }
  })
}

const updateReactionCount = (field, delta) => {
  const count = Number(detailData.value[field])
  detailData.value[field] = Math.max(0, (Number.isFinite(count) ? count : 0) + delta)
}

const toggleWish = async () => {
  const userId = userStore.user_id
  const requestedThingId = String(thingId.value || '')
  if (!userId) {
    message.warn('请先登录')
    router.push({name: 'login'})
    return
  }
  if (!requestedThingId || wishActionBusy.value || reactionStatusLoading.value) return

  wishActionBusy.value = true
  try {
    if (isInWishList.value) {
      const res = await unWishApi({thingId: requestedThingId})
      if (String(thingId.value) === requestedThingId && userStore.user_id === userId) {
        isInWishList.value = false
        if (!String(res.msg || '').includes('不存在')) updateReactionCount('wishCount', -1)
      }
      message.success(res.msg || '已从心愿单移除')
      log.info('取消心愿单 thingId=%s userId=%s', requestedThingId, userId)
    } else {
      const res = await wishApi({thingId: requestedThingId})
      if (String(thingId.value) === requestedThingId && userStore.user_id === userId) {
        isInWishList.value = true
        if (!String(res.msg || '').includes('已添加')) updateReactionCount('wishCount', 1)
      }
      message.success(res.msg || '已加入心愿单')
      log.info('加入心愿单 thingId=%s userId=%s', requestedThingId, userId)
    }
  } catch (err) {
    log.warn('更新心愿单失败 thingId=%s', requestedThingId, err)
    message.error(err?.msg || '操作失败，请稍后重试')
  } finally {
    if (String(thingId.value) === requestedThingId && userStore.user_id === userId) {
      wishActionBusy.value = false
    }
  }
}

const toggleCollect = async () => {
  const userId = userStore.user_id
  const requestedThingId = String(thingId.value || '')
  if (!userId) {
    message.warn('请先登录')
    router.push({name: 'login'})
    return
  }
  if (!requestedThingId || collectActionBusy.value || reactionStatusLoading.value) return

  collectActionBusy.value = true
  try {
    if (isCollected.value) {
      const res = await unCollectApi({thingId: requestedThingId})
      if (String(thingId.value) === requestedThingId && userStore.user_id === userId) {
        isCollected.value = false
        if (!String(res.msg || '').includes('不存在')) updateReactionCount('collectCount', -1)
      }
      message.success(res.msg || '已取消收藏')
      log.info('取消收藏 thingId=%s userId=%s', requestedThingId, userId)
    } else {
      const res = await collectApi({thingId: requestedThingId})
      if (String(thingId.value) === requestedThingId && userStore.user_id === userId) {
        isCollected.value = true
        if (!String(res.msg || '').includes('已收藏')) updateReactionCount('collectCount', 1)
      }
      message.success(res.msg || '收藏成功')
      log.info('收藏岗位 thingId=%s userId=%s', requestedThingId, userId)
    }
  } catch (err) {
    log.warn('更新收藏失败 thingId=%s', requestedThingId, err)
    message.error(err?.msg || '操作失败，请稍后重试')
  } finally {
    if (String(thingId.value) === requestedThingId && userStore.user_id === userId) {
      collectActionBusy.value = false
    }
  }
}

const share = () => {
  let content = '分享一个非常好的岗位 ' + window.location.href
  let shareHref = 'http://service.weibo.com/share/share.php?title=' + content
  window.open(shareHref)
}

const handleOrder = (detailData) => {
  const userId = userStore.user_id

  if (!userId) {
    message.warn("请先登录")
    router.push({name: 'login'})
    return
  }
  if (isRecruiter.value) {
    message.warn(`当前为${recruiterLabel.value}，仅求职者账号可以投递岗位`)
    return
  }

  log.info('提交投递 thingId=%s companyId=%s userId=%s', detailData.id, detailData.companyId, userId)

  // 获取简历
  resumeDetailApi({
    userId: userId
  }).then(res => {
    if (!res.data || !res.data.id) {
      message.warn('请先完善简历')
      router.push({name: 'resumeEditView'})
      return
    }
    let resumeId = res.data.id
    let companyId = detailData.companyId
    let thingId = detailData.id
    createPostApi({
      userId: userId,
      companyId: companyId,
      resumeId: resumeId,
      thingId: thingId
    }).then(res => {
      // 后端已把这次投递同步成一条聊天消息发给岗位发布者，
      // 提示里说明一下，用户才知道去「消息」里能看到这段记录
      log.info('投递成功 thingId=%s resumeId=%s', thingId, resumeId)
      alreadyApplied.value = true
      message.success("投递成功，已同步到与招聘方的聊天")
    }).catch(err => {
      log.warn('投递失败 thingId=%s : %s', thingId, err && err.msg, err)
      message.error(err.msg || "投递失败")
    })
  }).catch(err => {
    // 取不到简历说明求职者还没建过简历，引导去填写 —— 属于正常引导而非异常
    log.warn('投递前未取到简历 userId=%s，跳转简历编辑页：%s', userId, err && err.msg)
    message.warn("请先完善简历")
    router.push({name: 'resumeEditView'})
  })
}

/**
 * 立即沟通。
 *
 * <p>沟通对象是岗位的发布者 —— 即 b_thing.user_id，详情接口会一并返回。</p>
 *
 * <p>会话由后端"打开或创建"（表上有唯一键，同一岗位重复点击不会生成重复会话），
 * 拿到 conversationId 后通过路由参数交给聊天页。聊天页只改 query 不会重挂组件，
 * 所以它那边用 watch 监听 query 变化来加载会话。</p>
 */
const handleChat = async () => {
  if (!localStorage.getItem(USER_TOKEN)) {
    message.warn('请先登录后再发起沟通')
    router.push({name: 'login', query: {redirect: route.fullPath}})
    return
  }
  if (isRecruiter.value) {
    message.warn(`当前为${recruiterLabel.value}，不能以求职者身份发起沟通`)
    return
  }
  const hrId = detailData.value.userId
  if (!hrId) {
    log.warn('岗位缺少发布者信息，无法沟通 thingId=%s', thingId.value)
    message.error('该岗位缺少发布者信息，暂时无法沟通')
    return
  }
  log.info('发起沟通 thingId=%s hrId=%s', thingId.value, hrId)
  try {
    const conversationId = await chatStore.openConversation(hrId, thingId.value)
    if (!conversationId) {
      log.warn('打开会话失败（后端未返回会话）hrId=%s', hrId)
      message.error('打开会话失败，请重试')
      return
    }
    log.info('会话已打开，跳转聊天页 conversationId=%s', conversationId)
    router.push({name: 'chat', query: {conversationId}})
  } catch (err) {
    log.error('打开会话异常 hrId=%s', hrId, err)
    message.error(err?.msg || '打开会话失败')
  }
}

const handleDetail = (item) => {
  // 站内跳转改为路由内跳转：避免新开标签导致的整页重载与整站重新初始化。
  // 组件会被复用，由上面的 watch(route.query.id) 负责重新拉取数据。
  router.push({name: 'detail', query: {id: item.id}})
}

const sendComment = async () => {
  if (commentSubmitting.value || !commentRef.value) {
    return
  }
  let text = commentRef.value.value.trim()
  if (text.length <= 0) {
    return
  }
  let userId = userStore.user_id
  if (userId) {
    log.info('发表评论 thingId=%s userId=%s', thingId.value, userId)
    commentSubmitting.value = true
    try {
      await createCommentApi({content: text, thingId: thingId.value, userId: userId})
      if (commentRef.value && commentRef.value.value.trim() === text) {
        commentRef.value.value = ''
      }
      getCommentList()
      message.success('评论已发布')
    } catch (err) {
      log.warn('评论发布失败 thingId=%s : %s', thingId.value, err && err.msg, err)
      message.error(err?.msg || '评论发布失败，请稍后重试')
    } finally {
      commentSubmitting.value = false
    }
  } else {
    message.warn('请先登录！')
    router.push({name: 'login', query: {redirect: route.fullPath}})
  }
}

const like = (commentId) => {
  likeApi({id: commentId}).then(res => {
    getCommentList()
  }).catch(err => {
    log.warn('评论点赞失败 commentId=%s', commentId, err)
  })
}

const getCommentList = () => {
  listThingCommentsApi({thingId: thingId.value, order: order.value}).then(res => {
    (res.data || []).forEach(item => {
      item.commentTime = getFormatTime(item.commentTime, true)
    })
    commentData.value = res.data || []
    log.debug('评论加载完成 thingId=%s %s 条', thingId.value, commentData.value.length)
  }).catch(err => {
    log.warn('评论加载失败 thingId=%s', thingId.value, err)
  })
}

const sortCommentList = (sortType) => {
  if (sortType === 'recent') {
    sortIndex.value = 0
  } else {
    sortIndex.value = 1
  }
  order.value = sortType
  getCommentList()
}
</script>

<style scoped lang="less">

.hide {
  display: none;
}

.flex-view {
  display: flex;
}

.page-body {
  width: min(1100px, calc(100% - 48px));
  // 顶栏是 position:fixed，高度 64px，这里必须留出等高内边距，否则内容被盖住
  padding-top: 84px;
  margin: 0 auto 40px;
}

// ==================== 职位主卡片 ====================
.detail-job-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-radius: 16px;
  padding: 30px 34px;
  box-shadow: var(--shadow-card);
  border: 1px solid var(--line);
}

.detail-job-main {
  flex: 1;
  min-width: 0;
}

/* 岗位图片（公司 Logo 或自定义上传） */
.detail-job-cover {
  flex: 0 0 88px;
  width: 88px;
  height: 88px;
  margin-right: 24px;
  border-radius: 14px;
  overflow: hidden;
  background: var(--brand-soft);

  img {
    display: block;
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
}

.job-title-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 16px;
}

.job-title {
  font-size: 26px;
  font-weight: 600;
  color: var(--text-1);
  line-height: 34px;
  margin: 0;
}

.job-salary {
  font-size: 26px;
  font-weight: 600;
  color: var(--salary);
  line-height: 34px;
}

.job-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  margin-top: 16px;
  gap: 0 20px;
}

.meta-item {
  display: inline-flex;
  align-items: center;
  font-size: 14px;
  color: var(--text-2);
  line-height: 22px;
}

.meta-dot {
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: var(--brand);
  margin-right: 8px;
  display: inline-block;
}

.job-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 18px;
}

.job-tag {
  display: inline-block;
  height: 28px;
  line-height: 28px;
  padding: 0 14px;
  border-radius: 14px;
  background: var(--brand-soft);
  color: var(--brand);
  font-size: 13px;
}

.detail-job-side {
  flex: 0 0 190px;
  margin-left: 32px;
  text-align: center;
}

.apply-btn {
  width: 100%;
  height: 44px;
  line-height: 44px;
  border: none;
  outline: none;
  border-radius: 22px;
  background: var(--brand-gradient);
  color: #fff;
  font-size: 16px;
  font-weight: 500;
  cursor: pointer;
  transition: opacity .2s;

  &:hover {
    opacity: .9;
  }
}

.apply-btn--done {
  background: #b8c2d1;
  cursor: not-allowed;
}

// 立即沟通：主按钮是实心渐变，这个用描边按钮做次级动作，视觉上从属
.chat-btn {
  width: 100%;
  height: 40px;
  line-height: 38px;
  margin-top: 10px;
  border: 1px solid var(--brand);
  outline: none;
  border-radius: 20px;
  background: #fff;
  color: var(--brand);
  font-size: 15px;
  font-weight: 500;
  cursor: pointer;
  transition: background .2s;

  &:hover {
    background: var(--brand-soft);
  }
}

.apply-tip {
  font-size: 12px;
  color: var(--text-3);
  margin: 8px 0 0;
}

.side-actions {
  display: flex;
  justify-content: space-between;
  margin-top: 22px;
  padding-top: 18px;
  border-top: 1px solid var(--line);
}

.side-action {
  flex: 1;
  padding: 0;
  border: 0;
  background: transparent;
  color: inherit;
  display: flex;
  flex-direction: column;
  align-items: center;
  cursor: pointer;
  font-size: 0;

  img {
    width: 22px;
    height: 22px;
    display: block;
    margin-bottom: 4px;
    opacity: .75;
    transition: opacity .2s;
  }

  &:hover img {
    opacity: 1;
  }

  &:disabled {
    cursor: wait;
    opacity: .65;
  }
}

.side-action--active {
  .side-label,
  .side-num {
    color: var(--brand);
  }

  img {
    opacity: 1;
  }
}

.side-num {
  font-size: 14px;
  font-weight: 600;
  color: var(--text-1);
  line-height: 18px;
}

.side-label {
  font-size: 12px;
  color: var(--text-3);
  line-height: 16px;
}

// ==================== 内容网格 ====================
.content-grid {
  display: flex;
  align-items: flex-start;
  margin-top: 20px;
}

.content-main {
  flex: 1;
  min-width: 0;
}

.content-side {
  flex: 0 0 300px;
  margin-left: 20px;
  position: sticky;
  top: 84px;
}

/* 岗位信息卡片：与职位描述卡片之间留出间距 */
.job-info-card {
  margin-top: 16px;
}

.job-info-title {
  padding-bottom: 12px;
  border-bottom: 1px solid var(--line);
  font-size: 16px;
  font-weight: 600;
  color: var(--text-1);
}

.job-info-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18px 24px;
  padding-top: 18px;
}

.job-info-item {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;

  .k {
    font-size: 12px;
    color: var(--text-3);
  }

  .v {
    font-size: 14px;
    color: var(--text-1);
    font-weight: 500;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}

.card {
  background: #fff;
  border-radius: 16px;
  padding: 24px 28px;
  box-shadow: var(--shadow-card);
  border: 1px solid var(--line);
}

// ==================== Tabs ====================
.tabs {
  position: relative;
  display: flex;
  border-bottom: 1px solid var(--line);
  padding-bottom: 12px;
}

.tab {
  position: relative;
  padding: 0 36px 0 0;
  font-size: 16px;
  color: var(--text-2);
  cursor: pointer;
  transition: color .2s;

  &:hover {
    color: var(--brand);
  }
}

.tab-select {
  color: var(--text-1);
  font-weight: 600;
}

.tab-select::after {
  content: '';
  position: absolute;
  bottom: -13px;
  left: 0;
  width: 22px;
  height: 3px;
  border-radius: 2px;
  background: var(--brand);
}

// ==================== 职位描述 ====================
.job-desc {
  padding-top: 20px;
}

.text {
  color: var(--text-2);
  font-size: 15px;
  line-height: 27px;
  white-space: pre-wrap;
  word-break: break-word;
  margin: 0;
}

.empty-tip {
  color: var(--text-3);
  font-size: 14px;
  text-align: center;
  padding: 32px 0;
}

// ==================== 评论 ====================
.thing-comment {
  padding-top: 4px;

  .title {
    font-weight: 600;
    font-size: 15px;
    line-height: 22px;
    color: var(--text-1);
    margin: 20px 0 12px;
  }

  .publish {
    align-items: center;

    .mine-img {
      flex: 0 0 40px;
      margin-right: 12px;
      border-radius: 50%;
      width: 40px;
      height: 40px;
    }

    .content-input {
      flex: 1;
      background: var(--page-bg);
      border-radius: 20px;
      height: 40px;
      line-height: 40px;
      color: var(--text-1);
      padding: 0 16px;
      outline: none;
      border: 1px solid var(--line);

      &:focus {
        border-color: var(--brand);
        background: #fff;
      }
    }

    .send-btn {
      margin-left: 10px;
      background: var(--brand);
      border-radius: 20px;
      flex: 0 0 82px;
      color: #fff;
      font-size: 14px;
      text-align: center;
      height: 40px;
      line-height: 40px;
      outline: none;
      border: 0;
      cursor: pointer;
      transition: background .2s;

      &:disabled {
        cursor: wait;
        opacity: .65;
      }

      &:hover {
        background: var(--brand-hover);
      }
    }
  }

  .tab-view {
    justify-content: space-between;
    font-size: 14px;
    align-items: center;
    margin: 22px 0 4px;

    .count-text {
      color: var(--text-2);
    }

    .tab-box {
      color: var(--text-3);
      align-items: center;

      .tab-select {
        color: var(--brand);
        font-weight: 500;
      }

      span {
        cursor: pointer;
      }
    }

    .line {
      width: 1px;
      height: 12px;
      margin: 0 12px;
      background: var(--line);
    }
  }
}

.comments-list {
  .comment-item {
    .flex-item {
      align-items: center;
      padding-top: 18px;

      .avator {
        flex: 0 0 40px;
        width: 40px;
        height: 40px;
        margin-right: 12px;
        border-radius: 50%;
        cursor: pointer;
      }

      .person {
        flex: 1;
      }

      .name {
        color: var(--text-1);
        font-weight: 600;
        font-size: 14px;
        line-height: 22px;
        cursor: pointer;
      }

      .time {
        color: var(--text-3);
        font-size: 12px;
        line-height: 16px;
        margin-top: 2px;
      }

      .float-right {
        color: var(--brand);
        font-size: 14px;

        span {
          margin-left: 19px;
          cursor: pointer;
        }

        .num {
          color: var(--text-2);
          margin-left: 6px;
          cursor: auto;
        }
      }
    }
  }
}

.comment-content {
  margin: 8px 0 0 52px;
  color: var(--text-2);
  font-size: 14px;
  line-height: 22px;
  padding-bottom: 16px;
  border-bottom: 1px dashed var(--line);
  word-break: break-word;
}

// ==================== 侧栏 ====================
.side-title {
  font-weight: 600;
  font-size: 16px;
  line-height: 24px;
  color: var(--text-1);
  margin-bottom: 16px;
  display: flex;
  align-items: baseline;
  justify-content: space-between;
}

.side-sub {
  font-size: 12px;
  font-weight: 400;
  color: var(--text-3);
}

.side-list {
  display: flex;
  flex-direction: column;
}

.side-item {
  padding: 14px 0;
  border-top: 1px solid var(--line);
  cursor: pointer;

  &:first-child {
    border-top: none;
    padding-top: 0;
  }

  &:hover {
    .name {
      color: var(--brand);
    }
  }
}

.side-item-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;

  .name {
    flex: 1;
    min-width: 0;
    font-size: 15px;
    font-weight: 500;
    color: var(--text-1);
    line-height: 22px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    transition: color .2s;
  }

  .salary {
    flex: none;
    font-size: 15px;
    font-weight: 600;
    color: var(--salary);
    line-height: 22px;
  }
}

.rank {
  display: inline-block;
  width: 16px;
  height: 16px;
  line-height: 16px;
  text-align: center;
  border-radius: 3px;
  font-size: 11px;
  font-style: normal;
  background: #ececec;
  color: var(--text-3);
  margin-right: 6px;
  vertical-align: 1px;
}

.rank-top {
  background: var(--brand);
  color: #fff;
}

.side-item-meta {
  margin: 6px 0 0;
  font-size: 12px;
  color: var(--text-3);
  line-height: 18px;

  span {
    display: inline-block;
    margin-right: 10px;
    padding: 1px 8px;
    border-radius: 4px;
    background: var(--page-bg);
  }
}

.side-item-reason {
  margin: 8px 0 0;
  font-size: 12px;
  color: var(--brand);
  line-height: 18px;

  em {
    font-style: normal;
    font-weight: 600;
    margin-left: 6px;
  }
}

@media (max-width: 980px) {
  .content-grid {
    flex-direction: column;
    gap: 16px;
  }

  .content-main, .content-side {
    width: 100%;
    flex: auto;
  }

  .content-side {
    margin-left: 0;
  }
}

@media (max-width: 760px) {
  .page-body {
    width: calc(100% - 32px);
    padding-top: 76px;
  }

  .detail-job-card {
    flex-direction: column;
    padding: 22px 20px;
  }

  .detail-job-main {
    width: 100%;
  }

  .detail-job-cover {
    flex-basis: 64px;
    width: 64px;
    height: 64px;
    margin-right: 16px;
  }

  .job-title {
    font-size: 22px;
    line-height: 29px;
  }

  .job-salary {
    font-size: 21px;
    line-height: 29px;
  }

  .detail-job-side {
    width: 100%;
    max-width: 360px;
    flex-basis: auto;
    margin: 24px 0 0;
  }

  .card {
    padding: 20px 18px;
  }

  .tabs {
    gap: 0;
  }

  .tab {
    padding-right: 36px;
    font-size: 15px;
  }

  .thing-comment .publish {
    flex-wrap: wrap;
    gap: 8px;
  }

  .thing-comment .publish .mine-img {
    margin-right: 2px;
  }

  .thing-comment .publish .content-input {
    min-width: 0;
  }

  .thing-comment .publish .send-btn {
    margin-left: auto;
  }
}
</style>
