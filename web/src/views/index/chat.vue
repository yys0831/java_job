<template>
  <div class="chat-page">
    <Header/>

    <div class="chat-shell">
      <!-- ============ 左：会话列表 ============ -->
      <aside class="conv-panel">
        <div class="panel-head">
          <div class="panel-head-left">
            <span class="panel-title">消息</span>
            <span class="panel-count" v-if="chatStore.conversations.length">{{ chatStore.conversations.length }}</span>
          </div>
          <span class="conn-dot" :class="{ on: chatStore.connected }"
                :title="chatStore.connected ? '实时连接已建立' : '暂未连接，消息将走 HTTP'"></span>
        </div>

        <div class="conv-list">
          <div class="conv-item" :class="{ active: isActive(c.id) }"
               v-for="c in chatStore.conversations" :key="c.id"
               @click="selectConversation(c)">
            <div class="avatar">
              <span>{{ firstChar(c.peerName, c.peerId) }}</span>
              <img v-if="avatarSrc(c.peerAvatar)" :src="avatarSrc(c.peerAvatar)" alt=""
                   @error="onAvatarError"/>
            </div>
            <div class="conv-main">
              <div class="conv-row">
                <span class="peer">{{ c.peerName || ('用户' + c.peerId) }}</span>
                <span class="time">{{ shortTime(c.lastTime) }}</span>
              </div>
              <div class="conv-row">
                <span class="summary">{{ c.lastContent || '还没有聊天记录' }}</span>
                <span class="badge" v-if="Number(c.unread) > 0">{{ c.unread }}</span>
              </div>
              <div class="thing-line" v-if="c.thingTitle">
                <span class="thing-tag">{{ c.thingTitle }}</span>
              </div>
            </div>
          </div>

          <div class="empty-box" v-if="!chatStore.conversations.length">
            <span class="empty-icon"><message-outlined /></span>
            <p>还没有会话</p>
            <p class="tip">在职位详情页点「立即沟通」即可发起</p>
          </div>
        </div>
      </aside>

      <!-- ============ 右：消息面板 ============ -->
      <section class="msg-panel">
        <template v-if="chatStore.activeId">
          <header class="msg-head">
            <div class="head-avatar">
              <span>{{ firstChar(activePeerName, activeConv && activeConv.peerId) }}</span>
              <img v-if="avatarSrc(activeConv && activeConv.peerAvatar)"
                   :src="avatarSrc(activeConv && activeConv.peerAvatar)" alt="" @error="onAvatarError"/>
            </div>
            <div class="head-info">
              <div class="head-row">
                <span class="peer-name">{{ activePeerName }}</span>
                <span class="conn-pill" :class="{ on: chatStore.connected }">
                  <i class="conn-dot"></i>{{ chatStore.connected ? '实时在线' : '离线消息' }}
                </span>
              </div>
              <div class="head-sub" v-if="activeThing">
                <span class="thing-tag">{{ activeThing }}</span>
                <span class="head-hint">围绕该岗位的沟通</span>
              </div>
            </div>
          </header>

          <div class="msg-body" ref="bodyRef">
            <a-spin :spinning="chatStore.loadingMessages">
              <template v-for="(m, idx) in chatStore.messages" :key="m.id">
                <div class="day-divider" v-if="showDayDivider(idx)">
                  <span>{{ dayLabel(m.createTime) }}</span>
                </div>
                <div class="msg-item" :class="{ mine: isMine(m) }">
                  <div class="avatar small">
                    <span>{{ firstChar(m.fromName, m.fromUserId) }}</span>
                    <img v-if="avatarSrc(m.fromAvatar)" :src="avatarSrc(m.fromAvatar)" alt=""
                         @error="onAvatarError"/>
                  </div>
                  <div class="bubble-wrap">
                    <div v-if="m.messageType === 'resume_attachment'" class="resume-file-card">
                      <div class="resume-file-icon"><paper-clip-outlined /></div>
                      <div class="resume-file-main">
                        <div class="resume-file-title">{{ m.attachmentName || '简历附件' }}</div>
                        <div class="resume-file-subtitle">{{ isMine(m) ? '已发送给招聘方' : '对方分享的简历附件' }}</div>
                      </div>
                      <button class="resume-file-open" @click="openSharedAttachment(m)">查看</button>
                    </div>
                    <div v-else-if="m.messageType === 'interview_invite'" class="interview-card">
                      <div class="interview-card-head">
                        <span class="interview-card-icon"><calendar-outlined /></span>
                        <div class="interview-card-head-text">
                          <div class="interview-card-title">面试邀请</div>
                          <div class="interview-card-sub">{{ m.fromName || activePeerName }} 发来的面试安排</div>
                        </div>
                        <span v-if="interviewStateText" class="interview-state-pill"
                              :class="interviewStatusClass">{{ interviewStateText }}</span>
                      </div>
                      <div class="interview-card-content">{{ m.content }}</div>
                      <div class="interview-card-actions"
                           v-if="!isMine(m) && activeConv && activeConv.myRole === 'user' && canRespondInvite">
                        <button class="interview-btn accept" :disabled="respondLoading"
                                @click="respondInvite(true)">接受邀请</button>
                        <button class="interview-btn reject" :disabled="respondLoading"
                                @click="respondInvite(false)">拒绝</button>
                      </div>
                    </div>
                    <div v-else class="bubble">{{ m.content }}</div>
                    <div class="msg-time">{{ fullTime(m.createTime) }}</div>
                  </div>
                </div>
              </template>

              <div class="empty-box" v-if="!chatStore.messages.length && !chatStore.loadingMessages">
                <span class="empty-icon"><message-outlined /></span>
                <p>还没有消息</p>
                <p class="tip">发个消息，主动介绍一下自己吧</p>
              </div>
            </a-spin>
          </div>

          <footer class="msg-foot">
            <div class="foot-input">
              <textarea v-model="draft"
                        :maxlength="1000"
                        placeholder="输入消息内容…"
                        @keydown.enter.exact.prevent="doSend"></textarea>
              <div class="foot-bar">
                <span class="foot-tip">Enter 发送 · Shift + Enter 换行</span>
                <div class="foot-actions">
                  <a-popover v-model:visible="quickReplyOpen" trigger="click" placement="topRight"
                             overlay-class-name="quick-reply-pop">
                    <template #content>
                      <div class="quick-panel">
                        <div class="quick-panel-head">
                          <span class="quick-panel-title">我的常用语</span>
                          <span class="quick-panel-count">{{ quickReplies.length }}/20</span>
                        </div>
                        <div class="quick-list" v-if="quickReplies.length">
                          <div class="quick-item" v-for="q in quickReplies" :key="q.id">
                            <span class="quick-text" :title="q.content" @click="applyQuickReply(q)">{{ q.content }}</span>
                            <button class="quick-del" type="button" title="删除" @click.stop="removeQuickReply(q)">
                              <close-outlined />
                            </button>
                          </div>
                        </div>
                        <div class="quick-empty" v-else>还没有常用语，添加一条试试</div>
                        <div class="quick-add">
                          <input v-model="quickDraft" maxlength="200" placeholder="输入常用语，回车添加"
                                 @keydown.enter.prevent="addQuickReply"/>
                          <button type="button" :disabled="!quickDraft.trim() || quickSaving"
                                  @click="addQuickReply">添加</button>
                        </div>
                      </div>
                    </template>
                    <button class="quick-send-btn" type="button"><comment-outlined /> 常用语</button>
                  </a-popover>
                  <button v-if="activeConv && activeConv.myRole === 'user'" class="resume-send-btn"
                          :disabled="resumeShareLoading" @click="openResumeShare">
                    <paper-clip-outlined /> 发送简历
                  </button>
                  <!-- HR 端：邀请面试 / 等待确认 / 通知面试结果 -->
                  <template v-if="isHr">
                    <button v-if="canInvite" class="result-send-btn invite" :disabled="inviteModal.submitting"
                            @click="openInviteModal">{{ postInfo && postInfo.status === 'INVITED' ? '重发面试邀请' : '邀请面试' }}</button>
                    <span v-if="postInfo && postInfo.status === 'INVITED'" class="status-hint">等待求职者确认面试邀请</span>
                    <template v-if="canNotifyResult">
                      <button class="result-send-btn pass" :disabled="resultModal.submitting"
                              @click="openResultModal('PASS')">面试通过</button>
                      <button class="result-send-btn fail" :disabled="resultModal.submitting"
                              @click="openResultModal('FAIL')">面试不通过</button>
                    </template>
                    <span v-if="postInfo && postInfo.status === 'HIRED'" class="status-hint">已录用</span>
                    <span v-if="postInfo && postInfo.status === 'REJECTED'" class="status-hint">面试未通过</span>
                  </template>
                  <button class="send-btn" :disabled="!draft.trim()" @click="doSend">发送</button>
                </div>
              </div>
            </div>
          </footer>
        </template>

        <div class="empty-box big" v-else>
          <span class="empty-icon"><message-outlined /></span>
          <p>从左侧选择一个会话</p>
          <p class="tip">或者在职位详情页点「立即沟通」新建会话</p>
        </div>
      </section>
    </div>

    <a-modal :visible="resumeShareOpen" title="选择要发送的简历附件" :confirm-loading="resumeShareSending"
             ok-text="发送给对方" cancel-text="取消" @ok="shareSelectedResume" @cancel="closeResumeShare">
      <div v-if="resumeShareLoading" class="resume-share-loading">正在读取已保存的简历附件…</div>
      <a-radio-group v-else v-model:value="selectedAttachmentId" class="resume-share-list">
        <a-radio v-for="attachment in shareableAttachments" :key="String(attachment.id)"
                 :value="String(attachment.id)" class="resume-share-option">
          <paper-clip-outlined class="resume-share-icon" />
          <span class="resume-share-name" :title="attachmentName(attachment)">{{ attachmentName(attachment) }}</span>
        </a-radio>
      </a-radio-group>
      <p v-if="!resumeShareLoading && !shareableAttachments.length" class="resume-share-empty">
        还没有可发送的附件，请先到“我的简历”上传并保存。
      </p>
      <p v-if="shareableAttachments.length" class="resume-share-tip">每次发送一份附件；对方只能查看你主动发送的文件。</p>
    </a-modal>

    <!-- HR 端：发送面试邀请弹窗 -->
    <a-modal :visible="inviteModal.open" title="发送面试邀请" :confirm-loading="inviteModal.submitting"
             ok-text="发送邀请" cancel-text="取消" @cancel="closeInviteModal" @ok="submitInvite">
      <div class="invite-form">
        <div class="invite-field">
          <label>面试时间 <span class="required">*</span></label>
          <input type="datetime-local" v-model="inviteModal.time" class="invite-input"/>
        </div>
        <div class="invite-field">
          <label>面试方式</label>
          <a-radio-group v-model:value="inviteModal.mode">
            <a-radio value="OFFLINE">线下面试</a-radio>
            <a-radio value="ONLINE">线上面试</a-radio>
          </a-radio-group>
        </div>
        <div class="invite-field">
          <label>{{ inviteModal.mode === 'ONLINE' ? '会议链接' : '面试地点' }} <span class="required">*</span></label>
          <input v-model="inviteModal.place" type="text" class="invite-input"
                 :placeholder="inviteModal.mode === 'ONLINE' ? '请填写线上会议链接' : '请填写详细面试地址'"/>
        </div>
        <div class="invite-field">
          <label>补充说明</label>
          <a-textarea v-model:value="inviteModal.remark" :rows="3" :maxlength="200" show-count
                      placeholder="可选：面试准备事项或联系人信息"/>
        </div>
      </div>
    </a-modal>

    <!-- HR 端：面试结果通知确认弹窗 -->
    <a-modal :visible="resultModal.open" :title="resultModal.title" :confirm-loading="resultModal.submitting"
             ok-text="发送通知" cancel-text="取消" @cancel="closeResultModal" @ok="confirmResult">
      <p class="result-modal-tip">
        将向 <b>{{ activePeerName }}</b> 发送站内面试结果通知，求职者会收到未读消息提醒。
      </p>
      <a-textarea v-model:value="resultModal.remark" :rows="3" :maxlength="200" show-count
                  placeholder="可选：补充面试评价或后续安排"/>
    </a-modal>

    <Footer/>
  </div>
</template>

<script setup lang="ts">
import Header from '/@/views/index/components/header.vue'
import Footer from '/@/views/index/components/footer.vue'
import {message} from 'ant-design-vue'
import {useChatStore, useUserStore} from '/@/store'
import {BASE_URL, USER_ID} from '/@/store/constants'
import {getFormatTime} from '/@/utils'
import {createLogger} from '/@/utils/logger'
import {CalendarOutlined, CloseOutlined, CommentOutlined, MessageOutlined, PaperClipOutlined} from '@ant-design/icons-vue'
import {detailApi, downloadAttachmentApi} from '/@/api/resume'
import {shareResumeAttachmentApi} from '/@/api/chat'
import {createQuickReplyApi, deleteQuickReplyApi, listQuickReplyApi} from '/@/api/quickReply'
import {getInterviewInfoApi, inviteInterviewApi, respondInterviewApi, notifyInterviewResultApi} from '/@/api/post'

const log = createLogger('chat-page')

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const chatStore = useChatStore()

const draft = ref('')
const bodyRef = ref()
// 常用语：每个登录用户自己维护，点击后填入输入框
const quickReplyOpen = ref(false)
const quickReplies = ref<any[]>([])
const quickDraft = ref('')
const quickSaving = ref(false)
const resumeShareOpen = ref(false)
const resumeShareLoading = ref(false)
const resumeShareSending = ref(false)
const shareableAttachments = ref<any[]>([])
const selectedAttachmentId = ref('')
const shareableResumeId = ref('')

// 刷新页面后 pinia 里可能没有用户信息，用 localStorage 兜底判断"哪条消息是我发的"
const myId = computed(() => String(userStore.user_id || localStorage.getItem(USER_ID) || ''))

const activeConv = computed(() => {
  const hit = chatStore.conversations.find((c: any) => String(c.id) === String(chatStore.activeId))
  return hit || chatStore.activeConversation || null
})
const activePeerName = computed(() => {
  const c = activeConv.value
  if (!c) return '会话'
  return c.peerName || ('用户' + c.peerId)
})
const activeThing = computed(() => (activeConv.value ? activeConv.value.thingTitle : ''))

// 会话关联的投递记录（含面试状态与安排），由后端按当前登录者权限返回
const postInfo = ref<any>(null)
const respondLoading = ref(false)

const isHr = computed(() => !!(activeConv.value && activeConv.value.myRole === 'hr'))

// HR 端：存在投递记录且尚未进入面试/终态时，可以发送（或重发）面试邀请
const canInvite = computed(() => {
  const c = activeConv.value
  const status = String(postInfo.value?.status || 'PENDING')
  return !!(c && c.myRole === 'hr' && postInfo.value
    && ['PENDING', 'VIEWED', 'INVITED', 'INVITE_REJECTED'].includes(status))
})

// 只有求职者已接受面试邀请（面试中）才允许通知面试结果
const canNotifyResult = computed(() => {
  const c = activeConv.value
  return !!(c && c.myRole === 'hr' && postInfo.value && postInfo.value.status === 'INTERVIEWING')
})

// 求职者端：收到面试邀请且尚未回应时可以接受 / 拒绝
const canRespondInvite = computed(() => {
  const c = activeConv.value
  return !!(c && c.myRole === 'user' && postInfo.value && postInfo.value.status === 'INVITED')
})

const interviewStateText = computed(() => {
  const p = postInfo.value
  if (!p) return ''
  const isUser = activeConv.value && activeConv.value.myRole === 'user'
  switch (String(p.status || '')) {
    case 'INVITED': return isUser ? '待你确认' : '等待确认'
    case 'INTERVIEWING': return '已接受邀请'
    case 'INVITE_REJECTED': return '已拒绝邀请'
    case 'HIRED': return '已录用'
    case 'REJECTED': return '未通过'
    default: return ''
  }
})

const interviewStatusClass = computed(() => {
  const status = String(postInfo.value?.status || '')
  if (status === 'INVITED') return 'warn'
  if (status === 'HIRED' || status === 'INTERVIEWING') return 'success'
  if (status === 'REJECTED' || status === 'INVITE_REJECTED') return 'danger'
  return ''
})

/** 消息按自然日分组：首条消息或跨天时显示日期分隔 */
const dayLabel = (ts: any) => {
  if (!ts) return ''
  const d = new Date(parseInt(ts))
  if (isNaN(d.getTime())) return ''
  return `${d.getFullYear()}年${d.getMonth() + 1}月${d.getDate()}日`
}

const showDayDivider = (idx: number) => {
  const list = chatStore.messages
  if (!list.length) return false
  if (idx === 0) return true
  return dayLabel(list[idx]?.createTime) !== dayLabel(list[idx - 1]?.createTime)
}

const resultModal = reactive({
  open: false,
  result: '',
  title: '',
  remark: '',
  submitting: false,
})

const inviteModal = reactive({
  open: false,
  time: '',
  mode: 'OFFLINE',
  place: '',
  remark: '',
  submitting: false,
})

const loadPostInfo = async () => {
  const c = activeConv.value
  if (!c || !c.peerId || !c.thingId || String(c.thingId) === '0') {
    postInfo.value = null
    return
  }
  try {
    // 会话的 userId 一侧固定是求职者（投递人），HR 在另一侧
    const candidateId = c.userId || (c.myRole === 'user' ? myId.value : c.peerId)
    const response: any = await getInterviewInfoApi({candidateId, thingId: c.thingId})
    postInfo.value = response?.data || null
  } catch (err: any) {
    log.warn('加载投递面试信息失败 conversationId=%s : %s', c.id, err?.msg, err)
    postInfo.value = null
  }
}

const loadQuickReplies = async () => {
  try {
    const res: any = await listQuickReplyApi()
    quickReplies.value = res?.data || []
  } catch (e) {
    log.warn('加载常用语失败：%s', e)
  }
}

const addQuickReply = async () => {
  const content = quickDraft.value.trim()
  if (!content || quickSaving.value) return
  if (quickReplies.value.length >= 20) {
    message.warning('常用语最多保存 20 条')
    return
  }
  quickSaving.value = true
  try {
    const res: any = await createQuickReplyApi({content})
    if (res?.code === 200) {
      quickDraft.value = ''
      await loadQuickReplies()
      message.success('已添加常用语')
    } else {
      message.error(res?.msg || '添加失败')
    }
  } catch (e: any) {
    message.error(e?.msg || '添加失败，请稍后重试')
  } finally {
    quickSaving.value = false
  }
}

const removeQuickReply = async (q: any) => {
  try {
    const res: any = await deleteQuickReplyApi({id: q.id})
    if (res?.code === 200) {
      await loadQuickReplies()
      message.success('已删除常用语')
    } else {
      message.error(res?.msg || '删除失败')
    }
  } catch (e: any) {
    message.error(e?.msg || '删除失败，请稍后重试')
  }
}

const applyQuickReply = (q: any) => {
  draft.value = q.content || ''
  quickReplyOpen.value = false
  nextTick(() => {
    const el = document.querySelector('.msg-foot textarea') as HTMLTextAreaElement | null
    el?.focus()
  })
}

onMounted(async () => {
  // 顶栏与本页共用 store 里的同一条长连接（重复调用是幂等的）
  chatStore.ensureConnected()
  loadQuickReplies()
  await chatStore.loadConversations()
  log.info('聊天页进入，共 %s 个会话', chatStore.conversations.length)

  const fromRoute = (route.query.conversationId || '').toString()
  if (fromRoute) {
    await openById(fromRoute)
  } else if (chatStore.conversations.length) {
    selectConversation(chatStore.conversations[0])
  } else {
    log.info('暂无会话：既没有路由参数，会话列表也为空')
  }
})

// 从别的页面点「立即沟通」跳过来时，只改 query 不会重挂组件，所以要监听
watch(() => route.query.conversationId, (nv) => {
  const id = (nv || '').toString()
  if (id && id !== chatStore.activeId) {
    openById(id)
  }
})

// 新消息到达后滚到底部，并刷新投递面试状态（邀请/接受/拒绝都会改变按钮显示）
watch(() => chatStore.messages.length, () => {
  nextTick(() => {
    if (bodyRef.value) {
      bodyRef.value.scrollTop = bodyRef.value.scrollHeight
    }
  })
  loadPostInfo()
})

// 切换会话时重新加载该会话关联的投递记录
watch(() => chatStore.activeId, () => {
  loadPostInfo()
})

const isActive = (id: any) => String(id) === String(chatStore.activeId)

const isMine = (m: any) => String(m.fromUserId) === myId.value

/** 先选会话再拉消息：顺序反了会出现"消息到了但不知道是哪条会话"的闪烁 */
const selectConversation = async (c: any) => {
  if (!c) return
  const id = String(c.id)
  if (id === String(chatStore.activeId)) return
  await openById(id)
}

const openById = async (id: string) => {
  log.debug('打开会话 conversationId=%s', id)
  await chatStore.loadMessages(id)
  // 打开即视为已读：清服务端未读，同时把本地列表上的角标抹掉
  chatStore.markRead(id)
  const hit = chatStore.conversations.find((c: any) => String(c.id) === String(id))
  if (hit) {
    hit.unread = '0'
  }
  await loadPostInfo()
  scrollToBottom()
}

const doSend = async () => {
  const text = draft.value.trim()
  if (!text) return
  if (!chatStore.activeId) {
    log.warn('发送被拦截：当前没有选中会话')
    message.warn('请先选择一个会话')
    return
  }
  draft.value = ''
  try {
    await chatStore.sendMessage(chatStore.activeId, text)
    log.debug('消息已提交 conversationId=%s 长度=%s', chatStore.activeId, text.length)
  } catch (e: any) {
    // 发送失败把内容还给输入框，避免用户白打一段字
    draft.value = text
    log.error('消息发送失败 conversationId=%s : %s', chatStore.activeId, e?.msg, e)
    message.error(e?.msg || '发送失败，请重试')
  }
}

const attachmentName = (attachment: any) => {
  if (attachment?.originalName && attachment.originalName !== attachment.storedName) {
    return attachment.originalName
  }
  return attachment?.storedName || '简历附件'
}

const openResumeShare = async () => {
  if (!chatStore.activeId || !activeConv.value || activeConv.value.myRole !== 'user') {
    message.warning('请选择与招聘方的会话后再发送简历附件')
    return
  }
  resumeShareOpen.value = true
  resumeShareLoading.value = true
  shareableAttachments.value = []
  selectedAttachmentId.value = ''
  shareableResumeId.value = ''
  try {
    const response: any = await detailApi({})
    const resume = response?.data
    shareableResumeId.value = resume?.id ? String(resume.id) : ''
    const attachments = Array.isArray(resume?.attachments)
      ? resume.attachments
      : (resume?.raw ? [{id: 0, storedName: resume.raw, originalName: ''}] : [])
    shareableAttachments.value = attachments.slice(0, 3)
    if (shareableAttachments.value.length) {
      selectedAttachmentId.value = String(shareableAttachments.value[0].id)
    }
  } catch (err: any) {
    log.warn('读取可发送的简历附件失败: %s', err?.msg, err)
    message.error(err?.msg || '读取简历附件失败，请稍后重试')
    resumeShareOpen.value = false
  } finally {
    resumeShareLoading.value = false
  }
}

const closeResumeShare = () => {
  if (resumeShareSending.value) return
  resumeShareOpen.value = false
}

const shareSelectedResume = async () => {
  const attachment = shareableAttachments.value.find(item => String(item.id) === selectedAttachmentId.value)
  if (!attachment || !shareableResumeId.value) {
    message.warning('请先选择一份简历附件')
    return
  }
  if (!chatStore.activeId || !activeConv.value || activeConv.value.myRole !== 'user') {
    message.warning('当前会话不可发送简历附件')
    return
  }
  resumeShareSending.value = true
  try {
    const response: any = await shareResumeAttachmentApi({
      conversationId: chatStore.activeId,
      resumeId: shareableResumeId.value,
      attachmentId: attachment.id,
    })
    const sharedMessage = response?.data
    if (sharedMessage && !chatStore.messages.some((item: any) => String(item.id) === String(sharedMessage.id))) {
      chatStore.messages.push(sharedMessage)
    }
    resumeShareOpen.value = false
    message.success('简历附件已发送')
    scrollToBottom()
  } catch (err: any) {
    log.warn('发送简历附件失败 conversationId=%s : %s', chatStore.activeId, err?.msg, err)
    message.error(err?.msg || '发送简历附件失败，请稍后重试')
  } finally {
    resumeShareSending.value = false
  }
}

const openSharedAttachment = async (item: any) => {
  if (!item?.resumeId || item?.attachmentId === undefined || !item?.conversationId) {
    message.warning('附件分享信息不完整，无法打开')
    return
  }
  const previewWindow = window.open('', '_blank')
  try {
    const file = await downloadAttachmentApi(item.resumeId, item.attachmentId, item.conversationId)
    const url = URL.createObjectURL(file.blob)
    const fileName = file.fileName || item.attachmentName || '简历附件'
    const extension = fileName.split('.').pop()?.toLowerCase() || ''
    if (extension === 'pdf' || ['png', 'jpg', 'jpeg', 'gif', 'webp'].includes(extension)) {
      if (previewWindow) previewWindow.location.href = url
      else window.open(url, '_blank')
    } else {
      previewWindow?.close()
      const anchor = document.createElement('a')
      anchor.href = url
      anchor.download = fileName
      document.body.appendChild(anchor)
      anchor.click()
      anchor.remove()
    }
    window.setTimeout(() => URL.revokeObjectURL(url), 60_000)
  } catch (err: any) {
    previewWindow?.close()
    log.warn('打开聊天中的简历附件失败 conversationId=%s : %s', item.conversationId, err?.msg, err)
    message.error(err?.msg || '打开简历附件失败')
  }
}

/** 打开面试邀请弹窗（重发时回填上次填写的内容） */
const openInviteModal = () => {
  if (!canInvite.value || !postInfo.value) {
    message.warning('当前会话暂不支持发送面试邀请')
    return
  }
  inviteModal.open = true
  inviteModal.time = postInfo.value.interviewTime ? String(postInfo.value.interviewTime).replace(' ', 'T') : ''
  inviteModal.mode = postInfo.value.interviewMode === 'ONLINE' ? 'ONLINE' : 'OFFLINE'
  inviteModal.place = postInfo.value.interviewPlace || ''
  inviteModal.remark = postInfo.value.interviewRemark || ''
  inviteModal.submitting = false
}

const closeInviteModal = () => {
  if (inviteModal.submitting) return
  inviteModal.open = false
}

/** 发送面试邀请：投递状态变为待确认，同时往会话里发一条邀请卡片 */
const submitInvite = async () => {
  if (!postInfo.value || inviteModal.submitting) return
  if (!inviteModal.time) {
    message.warning('请选择面试时间')
    return
  }
  if (!inviteModal.place.trim()) {
    message.warning(inviteModal.mode === 'ONLINE' ? '请填写会议链接' : '请填写面试地点')
    return
  }
  inviteModal.submitting = true
  try {
    const response: any = await inviteInterviewApi({
      postId: postInfo.value.id,
      interviewTime: inviteModal.time.replace('T', ' '),
      interviewMode: inviteModal.mode,
      interviewPlace: inviteModal.place.trim(),
      interviewRemark: inviteModal.remark,
    })
    const notice = response?.data
    if (notice && !chatStore.messages.some((item: any) => String(item.id) === String(notice.id))) {
      chatStore.messages.push(notice)
    }
    if (notice) {
      const hit = chatStore.conversations.find((c: any) => String(c.id) === String(activeConv.value?.id))
      if (hit) {
        hit.lastContent = notice.content
        hit.lastTime = notice.createTime
      }
    }
    inviteModal.open = false
    message.success('面试邀请已发送')
    await loadPostInfo()
    scrollToBottom()
  } catch (err: any) {
    log.warn('发送面试邀请失败 postId=%s : %s', postInfo.value.id, err?.msg, err)
    message.error(err?.msg || '面试邀请发送失败，请稍后重试')
  } finally {
    inviteModal.submitting = false
  }
}

/** 求职者接受 / 拒绝面试邀请 */
const respondInvite = async (accept: boolean) => {
  if (!postInfo.value || respondLoading.value) return
  respondLoading.value = true
  try {
    await respondInterviewApi({postId: postInfo.value.id, accept: accept ? '1' : '0'})
    message.success(accept ? '已接受面试邀请' : '已拒绝面试邀请')
    await loadPostInfo()
  } catch (err: any) {
    log.warn('回应面试邀请失败 postId=%s : %s', postInfo.value.id, err?.msg, err)
    message.error(err?.msg || '操作失败，请稍后重试')
  } finally {
    respondLoading.value = false
  }
}

/** 打开面试结果通知弹窗 */
const openResultModal = (result: string) => {
  if (!canNotifyResult.value) {
    message.warning('求职者尚未接受面试邀请，暂不能发送面试结果')
    return
  }
  resultModal.open = true
  resultModal.result = result
  resultModal.title = result === 'PASS' ? '通知面试通过' : '通知面试不通过'
  resultModal.remark = ''
  resultModal.submitting = false
}

const closeResultModal = () => {
  if (resultModal.submitting) return
  resultModal.open = false
}

/** 发送面试结果通知：接口会把通知消息写入当前会话，同时推送双方实时刷新 */
const confirmResult = async () => {
  const conv = activeConv.value
  if (!conv || !canNotifyResult.value || resultModal.submitting) return
  resultModal.submitting = true
  try {
    const response: any = await notifyInterviewResultApi({
      candidateId: conv.peerId,
      thingId: conv.thingId,
      result: resultModal.result,
      remark: resultModal.remark,
    })
    const notice = response?.data
    // WebSocket 推送与接口返回可能先后到达，按消息 id 去重
    if (notice && !chatStore.messages.some((item: any) => String(item.id) === String(notice.id))) {
      chatStore.messages.push(notice)
    }
    if (notice) {
      const hit = chatStore.conversations.find((c: any) => String(c.id) === String(conv.id))
      if (hit) {
        hit.lastContent = notice.content
        hit.lastTime = notice.createTime
      }
    }
    resultModal.open = false
    message.success(resultModal.result === 'PASS' ? '已通知求职者面试通过' : '已通知求职者面试未通过')
    await loadPostInfo()
    scrollToBottom()
    log.info('聊天中发送面试结果通知 conversationId=%s result=%s', conv.id, resultModal.result)
  } catch (err: any) {
    log.warn('聊天中发送面试结果通知失败 conversationId=%s : %s', conv.id, err?.msg, err)
    message.error(err?.msg || '通知发送失败，请稍后重试')
  } finally {
    resultModal.submitting = false
  }
}

const scrollToBottom = () => {
  nextTick(() => {
    if (bodyRef.value) {
      bodyRef.value.scrollTop = bodyRef.value.scrollHeight
    }
  })
}

const firstChar = (name: any, fallback: any) => {
  const s = String(name || fallback || '')
  return s ? s.charAt(0).toUpperCase() : '?'
}

/** 用户头像地址：与顶栏一致，走后端静态资源接口；无头像时返回空串，展示文字头像兜底 */
const avatarSrc = (avatar: any) => (avatar ? `${BASE_URL}/api/staticfiles/avatar/${avatar}` : '')

/** 头像图片加载失败时隐藏图片，露出底下的文字头像 */
const onAvatarError = (e: any) => {
  if (e && e.target) {
    e.target.style.display = 'none'
  }
}

/** 会话列表里的时间：今天只显示时分，否则显示月-日 */
const shortTime = (ts: any) => {
  if (!ts) return ''
  const d = new Date(parseInt(ts))
  if (isNaN(d.getTime())) return ''
  const now = new Date()
  const sameDay = d.getFullYear() === now.getFullYear()
    && d.getMonth() === now.getMonth() && d.getDate() === now.getDate()
  const hh = d.getHours() < 10 ? '0' + d.getHours() : d.getHours()
  const mm = d.getMinutes() < 10 ? '0' + d.getMinutes() : d.getMinutes()
  if (sameDay) return `${hh}:${mm}`
  const M = d.getMonth() + 1 < 10 ? '0' + (d.getMonth() + 1) : d.getMonth() + 1
  const D = d.getDate() < 10 ? '0' + d.getDate() : d.getDate()
  return `${M}-${D}`
}

const fullTime = (ts: any) => (ts ? getFormatTime(ts, true) : '')
</script>

<style scoped lang="less">
.chat-page {
  min-height: 100vh;
  background: var(--page-bg);
}

.chat-shell {
  display: flex;
  width: 1120px;
  max-width: calc(100% - 32px);
  // 顶栏是 position:fixed、高 64px，这里必须留出等高偏移，否则内容被盖住
  padding-top: 84px;
  padding-bottom: 24px;
  margin: 0 auto;
  gap: 18px;
  // 视口高度减去顶栏与上下留白，让两个面板各自出现滚动条而不是整页滚动；
  // 窗口过矮时保底高度，避免消息区被压缩得几乎看不见
  height: 100vh;
  min-height: 620px;
  box-sizing: border-box;
}

// ==================== 会话列表 ====================
.conv-panel {
  width: 300px;
  flex: none;
  background: #fff;
  border-radius: 14px;
  border: 1px solid rgba(15, 35, 55, .06);
  box-shadow: 0 8px 24px rgba(15, 35, 55, .06);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 18px 18px 14px;
  border-bottom: 1px solid var(--line);

  .panel-head-left {
    display: flex;
    align-items: center;
    gap: 8px;
  }

  .panel-title {
    font-size: 17px;
    font-weight: 700;
    color: var(--text-1);
    letter-spacing: .5px;
  }

  .panel-count {
    min-width: 20px;
    height: 20px;
    padding: 0 6px;
    border-radius: 10px;
    background: var(--brand-soft);
    color: var(--brand);
    font-size: 11px;
    font-weight: 600;
    line-height: 20px;
    text-align: center;
  }

  .conn-dot {
    width: 8px;
    height: 8px;
    border-radius: 50%;
    background: #d9d9d9;

    &.on {
      background: #52c41a;
      box-shadow: 0 0 0 3px rgba(82, 196, 26, .15);
    }
  }
}

.conv-list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 8px;

  &::-webkit-scrollbar {
    width: 6px;
  }

  &::-webkit-scrollbar-thumb {
    background: rgba(15, 35, 55, .12);
    border-radius: 3px;
  }
}

.conv-item {
  position: relative;
  display: flex;
  padding: 12px;
  border-radius: 10px;
  cursor: pointer;
  transition: background .18s;

  & + & {
    margin-top: 2px;
  }

  &:hover {
    background: #f5f8fc;
  }

  &.active {
    background: var(--brand-soft);

    &::before {
      content: '';
      position: absolute;
      left: 0;
      top: 14px;
      bottom: 14px;
      width: 3px;
      border-radius: 0 3px 3px 0;
      background: var(--brand);
    }

    .peer {
      color: var(--brand);
    }
  }

  .conv-main {
    flex: 1;
    min-width: 0;
    margin-left: 12px;
  }

  .conv-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
  }

  .peer {
    font-size: 14px;
    font-weight: 600;
    color: var(--text-1);
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .time {
    flex: none;
    font-size: 11px;
    color: var(--text-3);
  }

  .summary {
    font-size: 12px;
    color: var(--text-3);
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    line-height: 20px;
  }

  .badge {
    flex: none;
    min-width: 18px;
    height: 18px;
    padding: 0 5px;
    border-radius: 9px;
    background: #ff4d4f;
    color: #fff;
    font-size: 11px;
    line-height: 18px;
    text-align: center;
    box-shadow: 0 2px 6px rgba(255, 77, 79, .35);
  }

  .thing-line {
    margin-top: 6px;
  }
}

.thing-tag {
  display: inline-block;
  max-width: 100%;
  padding: 2px 8px;
  border-radius: 6px;
  background: var(--brand-soft);
  color: var(--brand);
  font-size: 12px;
  line-height: 18px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

// ==================== 消息面板 ====================
.msg-panel {
  flex: 1;
  min-width: 0;
  background: #fff;
  border-radius: 14px;
  border: 1px solid rgba(15, 35, 55, .06);
  box-shadow: 0 8px 24px rgba(15, 35, 55, .06);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.msg-head {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 20px;
  border-bottom: 1px solid var(--line);
  background: #fff;

  .head-avatar {
    position: relative;
    flex: none;
    width: 40px;
    height: 40px;
    border-radius: 50%;
    overflow: hidden;
    background: var(--brand-gradient);
    color: #fff;
    font-size: 16px;
    font-weight: 600;
    display: flex;
    align-items: center;
    justify-content: center;

    img {
      position: absolute;
      inset: 0;
      width: 100%;
      height: 100%;
      object-fit: cover;
    }
  }

  .head-info {
    min-width: 0;
    flex: 1;
  }

  .head-row {
    display: flex;
    align-items: center;
    gap: 10px;
  }

  .peer-name {
    font-size: 16px;
    font-weight: 700;
    color: var(--text-1);
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .conn-pill {
    flex: none;
    display: inline-flex;
    align-items: center;
    gap: 5px;
    padding: 2px 8px;
    border-radius: 10px;
    background: #f5f6f8;
    color: var(--text-3);
    font-size: 11px;

    .conn-dot {
      width: 6px;
      height: 6px;
      border-radius: 50%;
      background: #bfbfbf;
    }

    &.on {
      background: #edf9f1;
      color: #1f9d55;

      .conn-dot {
        background: #52c41a;
      }
    }
  }

  .head-sub {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-top: 4px;
  }

  .head-hint {
    font-size: 12px;
    color: var(--text-3);
  }
}

.msg-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 20px 22px;
  background: #f6f8fb;

  &::-webkit-scrollbar {
    width: 6px;
  }

  &::-webkit-scrollbar-thumb {
    background: rgba(15, 35, 55, .12);
    border-radius: 3px;
  }
}

.day-divider {
  display: flex;
  justify-content: center;
  margin: 6px 0 18px;

  span {
    padding: 3px 12px;
    border-radius: 10px;
    background: rgba(15, 35, 55, .06);
    color: var(--text-3);
    font-size: 11px;
    letter-spacing: .3px;
  }
}

.msg-item {
  display: flex;
  align-items: flex-start;
  margin-bottom: 18px;

  .bubble-wrap {
    max-width: 68%;
    margin-left: 10px;
  }

  .bubble {
    padding: 10px 14px;
    border-radius: 4px 14px 14px 14px;
    background: #fff;
    border: 1px solid rgba(15, 35, 55, .07);
    box-shadow: 0 2px 8px rgba(15, 35, 55, .04);
    color: var(--text-1);
    font-size: 14px;
    line-height: 22px;
    word-break: break-word;
    white-space: pre-wrap;
  }

  .msg-time {
    margin-top: 5px;
    font-size: 11px;
    color: #b0bac9;
  }

  // 我发出的消息靠右、用品牌色气泡
  &.mine {
    flex-direction: row-reverse;

    .bubble-wrap {
      margin-left: 0;
      margin-right: 10px;
      display: flex;
      flex-direction: column;
      align-items: flex-end;
    }

    .bubble {
      border-radius: 14px 4px 14px 14px;
      background: var(--brand-gradient);
      border-color: transparent;
      box-shadow: 0 4px 12px rgba(22, 119, 255, .22);
      color: #fff;
    }
  }
}

.msg-foot {
  padding: 12px 20px 16px;
  border-top: 1px solid var(--line);
  background: #fff;

  .foot-input {
    border: 1px solid var(--line);
    border-radius: 12px;
    background: #fafbfc;
    transition: border-color .2s, box-shadow .2s;

    &:focus-within {
      border-color: var(--brand);
      background: #fff;
      box-shadow: 0 0 0 3px rgba(22, 119, 255, .08);
    }
  }

  textarea {
    display: block;
    width: 100%;
    height: 54px;
    resize: none;
    padding: 10px 14px 2px;
    border: 0;
    background: transparent;
    font-size: 14px;
    line-height: 21px;
    color: var(--text-1);
    outline: none;
    box-sizing: border-box;
    font-family: inherit;
  }

  .foot-bar {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    padding: 6px 10px 8px 14px;
  }

  .foot-tip {
    flex: none;
    font-size: 11px;
    color: #b0bac9;
    white-space: nowrap;
  }

  .foot-actions {
    display: flex;
    align-items: center;
    justify-content: flex-end;
    flex-wrap: wrap;
    gap: 8px;
    min-width: 0;
  }

  .send-btn {
    flex: none;
    height: 34px;
    padding: 0 22px;
    border: 0;
    border-radius: 17px;
    background: var(--brand);
    color: #fff;
    font-size: 14px;
    font-weight: 600;
    cursor: pointer;
    transition: background .2s, box-shadow .2s;

    &:hover:not(:disabled) {
      background: var(--brand-hover);
      box-shadow: 0 4px 10px rgba(22, 119, 255, .25);
    }

    &:disabled {
      background: #c8d6d6;
      cursor: not-allowed;
      box-shadow: none;
    }
  }

  .quick-send-btn {
    flex: none;
    height: 34px;
    padding: 0 12px;
    border: 1px solid var(--line);
    border-radius: 17px;
    background: #fff;
    color: var(--text-2);
    font-size: 12px;
    cursor: pointer;
    transition: border-color .2s, color .2s;

    &:hover {
      border-color: var(--brand);
      color: var(--brand);
    }
  }

  .resume-send-btn {
    flex: none;
    height: 34px;
    padding: 0 12px;
    border: 1px solid var(--line);
    border-radius: 17px;
    background: #fff;
    color: var(--text-2);
    font-size: 12px;
    cursor: pointer;
    transition: border-color .2s, color .2s;

    &:hover:not(:disabled) {
      border-color: var(--brand);
      color: var(--brand);
    }

    &:disabled {
      opacity: .55;
      cursor: not-allowed;
    }
  }

  .result-send-btn {
    flex: none;
    height: 34px;
    padding: 0 12px;
    border-radius: 17px;
    border: 1px solid transparent;
    font-size: 12px;
    font-weight: 600;
    cursor: pointer;
    white-space: nowrap;
    transition: background .2s, border-color .2s;

    &.pass {
      color: #1f9d55;
      background: #e9f8ef;
      border-color: #bfe8cf;

      &:hover:not(:disabled) {
        background: #d9f3e3;
      }
    }

    &.fail {
      color: #d93025;
      background: #ffecec;
      border-color: #f6c9c6;

      &:hover:not(:disabled) {
        background: #ffdada;
      }
    }

    &.invite {
      color: var(--brand);
      background: var(--brand-soft);
      border-color: #bcd6ff;

      &:hover:not(:disabled) {
        background: #e6f0ff;
      }
    }

    &:disabled {
      opacity: .55;
      cursor: not-allowed;
    }
  }

  .status-hint {
    flex: none;
    font-size: 12px;
    color: var(--text-3);
    white-space: nowrap;
  }
}

.result-modal-tip {
  margin: 0 0 10px;
  font-size: 13px;
  color: var(--text-2);

  b {
    color: var(--text-1);
  }
}

// ==================== 面试邀请卡片 / 弹窗 ====================
.interview-card {
  min-width: 280px;
  max-width: 440px;
  padding: 14px 16px;
  border: 1px solid #d6e4ff;
  border-radius: 12px;
  background: linear-gradient(180deg, #f7faff 0%, #ffffff 100%);
  box-shadow: 0 4px 14px rgba(22, 119, 255, .08);
  color: var(--text-1);

  .interview-card-head {
    display: flex;
    align-items: center;
    gap: 10px;
    margin-bottom: 10px;
  }

  .interview-card-icon {
    flex: none;
    width: 34px;
    height: 34px;
    border-radius: 10px;
    background: var(--brand-soft);
    color: var(--brand);
    font-size: 16px;
    display: flex;
    align-items: center;
    justify-content: center;
  }

  .interview-card-head-text {
    flex: 1;
    min-width: 0;
  }

  .interview-card-title {
    color: var(--text-1);
    font-size: 14px;
    font-weight: 700;
  }

  .interview-card-sub {
    margin-top: 2px;
    color: var(--text-3);
    font-size: 11px;
  }

  .interview-state-pill {
    flex: none;
    padding: 3px 9px;
    border-radius: 10px;
    font-size: 11px;
    font-weight: 600;
    background: #f2f4f7;
    color: var(--text-2);

    &.success {
      background: #e9f8ef;
      color: #1f9d55;
    }

    &.warn {
      background: #fff4e6;
      color: #d97706;
    }

    &.danger {
      background: #ffecec;
      color: #d93025;
    }
  }

  .interview-card-content {
    padding-top: 10px;
    border-top: 1px dashed #dbe7fb;
    color: #4a5568;
    font-size: 13px;
    line-height: 22px;
    white-space: pre-wrap;
    word-break: break-word;
  }

  .interview-card-actions {
    display: flex;
    align-items: center;
    gap: 10px;
    margin-top: 12px;
  }
}

.interview-btn {
  height: 32px;
  padding: 0 18px;
  border-radius: 16px;
  border: 1px solid transparent;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: opacity .2s, box-shadow .2s, background .2s;

  &.accept {
    color: #fff;
    background: var(--brand);
    box-shadow: 0 4px 10px rgba(22, 119, 255, .25);

    &:hover:not(:disabled) {
      background: var(--brand-hover);
    }
  }

  &.reject {
    color: #d93025;
    background: #fff;
    border-color: #f6c9c6;

    &:hover:not(:disabled) {
      background: #fff5f5;
    }
  }

  &:disabled {
    opacity: .55;
    cursor: not-allowed;
    box-shadow: none;
  }
}

.invite-form {
  .invite-field {
    margin-bottom: 14px;

    label {
      display: block;
      margin-bottom: 6px;
      font-size: 13px;
      color: var(--text-2);
    }

    .required {
      color: #d93025;
    }
  }

  .invite-input {
    width: 100%;
    height: 34px;
    padding: 0 10px;
    border: 1px solid var(--line);
    border-radius: 6px;
    font-size: 14px;
    color: var(--text-1);
    outline: none;
    box-sizing: border-box;
    font-family: inherit;

    &:focus {
      border-color: var(--brand);
    }
  }
}

.resume-file-card {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 240px;
  max-width: 380px;
  padding: 11px 12px;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: #fff;
  color: var(--text-1);

  .resume-file-icon {
    display: flex;
    align-items: center;
    justify-content: center;
    width: 36px;
    height: 36px;
    border-radius: 8px;
    background: var(--brand-soft);
    color: var(--brand);
    font-size: 17px;
    flex: none;
  }

  .resume-file-main {
    min-width: 0;
    flex: 1;
  }

  .resume-file-title {
    overflow: hidden;
    color: var(--text-1);
    font-size: 13px;
    font-weight: 600;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .resume-file-subtitle {
    margin-top: 3px;
    color: var(--text-3);
    font-size: 11px;
  }

  .resume-file-open {
    flex: none;
    padding: 5px 10px;
    border: 0;
    border-radius: 14px;
    background: var(--brand-soft);
    color: var(--brand);
    font-size: 12px;
    cursor: pointer;
  }
}

.msg-item.mine .resume-file-card {
  border-color: rgba(22, 119, 255, .2);
  background: #f5f9ff;
}

.resume-share-loading,
.resume-share-empty {
  padding: 18px 6px;
  color: var(--text-3);
  text-align: center;
}

.resume-share-list {
  display: block;
}

.resume-share-option {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 11px 12px;
  border: 1px solid var(--line);
  border-radius: 8px;
  cursor: pointer;

  & + & {
    margin-top: 8px;
  }

  &:hover {
    border-color: var(--brand);
  }

  .resume-share-icon {
    color: var(--brand);
  }

  .resume-share-name {
    min-width: 0;
    overflow: hidden;
    color: var(--text-1);
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}

.resume-share-tip {
  margin: 12px 0 0;
  color: var(--text-3);
  font-size: 12px;
}

// ==================== 头像 / 空态 ====================
.avatar {
  position: relative;
  flex: none;
  width: 40px;
  height: 40px;
  border-radius: 50%;
  overflow: hidden;
  background: var(--brand-gradient);
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 2px 6px rgba(22, 119, 255, .18);

  img {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: cover;
  }

  &.small {
    width: 34px;
    height: 34px;
    font-size: 14px;
    box-shadow: none;
  }
}

.empty-box {
  padding: 48px 16px;
  text-align: center;
  color: var(--text-3);

  .empty-icon {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 56px;
    height: 56px;
    margin-bottom: 12px;
    border-radius: 50%;
    background: #f0f4fa;
    color: #b0bac9;
    font-size: 24px;
  }

  p {
    margin: 0;
    font-size: 14px;
    color: var(--text-2);
  }

  .tip {
    margin-top: 6px;
    font-size: 12px;
    color: #b0bac9;
  }

  &.big {
    margin: auto;
  }
}
</style>

<style lang="less">
/* 常用语浮层由 Popover 挂到 body 上，scoped 样式匹配不到，这里单独写全局样式 */
.quick-reply-pop {
  .ant-popover-inner {
    border-radius: 12px;
    box-shadow: 0 8px 24px rgba(15, 35, 55, .14);
  }

  .quick-panel {
    width: 300px;
  }

  .quick-panel-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 8px;
  }

  .quick-panel-title {
    font-size: 14px;
    font-weight: 700;
    color: var(--text-1);
  }

  .quick-panel-count {
    font-size: 11px;
    color: var(--text-3);
  }

  .quick-list {
    max-height: 240px;
    overflow-y: auto;
    margin: 0 -4px 8px;
    padding: 0 4px;
  }

  .quick-item {
    display: flex;
    align-items: center;
    gap: 6px;
    padding: 7px 8px;
    border-radius: 8px;
    transition: background .18s;

    &:hover {
      background: #f5f8fc;
    }
  }

  .quick-text {
    flex: 1;
    min-width: 0;
    font-size: 13px;
    line-height: 19px;
    color: var(--text-1);
    cursor: pointer;
    display: -webkit-box;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
  }

  .quick-del {
    flex: none;
    width: 22px;
    height: 22px;
    border: 0;
    border-radius: 50%;
    background: transparent;
    color: #b0bac9;
    font-size: 11px;
    cursor: pointer;
    display: inline-flex;
    align-items: center;
    justify-content: center;

    &:hover {
      background: #ffecec;
      color: #d93025;
    }
  }

  .quick-empty {
    padding: 18px 0;
    text-align: center;
    font-size: 12px;
    color: #b0bac9;
  }

  .quick-add {
    display: flex;
    gap: 6px;
    padding-top: 8px;
    border-top: 1px solid var(--line);

    input {
      flex: 1;
      min-width: 0;
      height: 32px;
      padding: 0 10px;
      border: 1px solid var(--line);
      border-radius: 8px;
      font-size: 13px;
      color: var(--text-1);
      outline: none;
      box-sizing: border-box;

      &:focus {
        border-color: var(--brand);
      }
    }

    button {
      flex: none;
      height: 32px;
      padding: 0 14px;
      border: 0;
      border-radius: 8px;
      background: var(--brand);
      color: #fff;
      font-size: 12px;
      font-weight: 600;
      cursor: pointer;

      &:disabled {
        background: #c8d6d6;
        cursor: not-allowed;
      }
    }
  }
}
</style>
