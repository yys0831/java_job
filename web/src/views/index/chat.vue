<template>
  <div class="chat-page">
    <Header/>

    <div class="chat-shell">
      <!-- ============ 左：会话列表 ============ -->
      <aside class="conv-panel">
        <div class="panel-head">
          <span class="panel-title">消息</span>
          <span class="conn-dot" :class="{ on: chatStore.connected }"
                :title="chatStore.connected ? '实时连接已建立' : '暂未连接，消息将走 HTTP'"></span>
        </div>

        <div class="conv-list">
          <div class="conv-item" :class="{ active: isActive(c.id) }"
               v-for="c in chatStore.conversations" :key="c.id"
               @click="selectConversation(c)">
            <div class="avatar">{{ firstChar(c.peerName, c.peerId) }}</div>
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
            <p>还没有会话</p>
            <p class="tip">在职位详情页点「立即沟通」即可发起</p>
          </div>
        </div>
      </aside>

      <!-- ============ 右：消息面板 ============ -->
      <section class="msg-panel">
        <template v-if="chatStore.activeId">
          <header class="msg-head">
            <span class="peer-name">{{ activePeerName }}</span>
            <span class="thing-tag" v-if="activeThing">{{ activeThing }}</span>
            <span class="state on" v-if="chatStore.connected">实时</span>
          </header>

          <div class="msg-body" ref="bodyRef">
            <a-spin :spinning="chatStore.loadingMessages">
              <div class="msg-item" :class="{ mine: isMine(m) }"
                   v-for="m in chatStore.messages" :key="m.id">
                <div class="avatar small">{{ firstChar(m.fromName, m.fromUserId) }}</div>
                <div class="bubble-wrap">
                  <div v-if="m.messageType === 'resume_attachment'" class="resume-file-card">
                    <div class="resume-file-icon"><paper-clip-outlined /></div>
                    <div class="resume-file-main">
                      <div class="resume-file-title">{{ m.attachmentName || '简历附件' }}</div>
                      <div class="resume-file-subtitle">{{ isMine(m) ? '已发送给招聘方' : '对方分享的简历附件' }}</div>
                    </div>
                    <button class="resume-file-open" @click="openSharedAttachment(m)">查看</button>
                  </div>
                  <div v-else class="bubble">{{ m.content }}</div>
                  <div class="msg-time">{{ fullTime(m.createTime) }}</div>
                </div>
              </div>

              <div class="empty-box" v-if="!chatStore.messages.length && !chatStore.loadingMessages">
                <p>还没有消息</p>
                <p class="tip">发个消息，主动介绍一下自己吧</p>
              </div>
            </a-spin>
          </div>

          <footer class="msg-foot">
            <textarea v-model="draft"
                      :maxlength="1000"
                      placeholder="请输入消息，Enter 发送，Shift + Enter 换行"
                      @keydown.enter.exact.prevent="doSend"></textarea>
            <button v-if="activeConv && activeConv.myRole === 'user'" class="resume-send-btn"
                    :disabled="resumeShareLoading" @click="openResumeShare">
              <paper-clip-outlined /> 发送简历
            </button>
            <!-- HR 端：直接在当前会话通知面试结果 -->
            <template v-if="canNotifyResult">
              <button class="result-send-btn pass" :disabled="resultModal.submitting"
                      @click="openResultModal('PASS')">面试通过</button>
              <button class="result-send-btn fail" :disabled="resultModal.submitting"
                      @click="openResultModal('FAIL')">面试不通过</button>
            </template>
            <button class="send-btn" :disabled="!draft.trim()" @click="doSend">发送</button>
          </footer>
        </template>

        <div class="empty-box big" v-else>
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
import {USER_ID} from '/@/store/constants'
import {getFormatTime} from '/@/utils'
import {createLogger} from '/@/utils/logger'
import {PaperClipOutlined} from '@ant-design/icons-vue'
import {detailApi, downloadAttachmentApi} from '/@/api/resume'
import {shareResumeAttachmentApi} from '/@/api/chat'
import {notifyInterviewResultApi} from '/@/api/post'

const log = createLogger('chat-page')

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const chatStore = useChatStore()

const draft = ref('')
const bodyRef = ref()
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

// HR 端且会话关联了具体岗位时，才允许直接通知面试结果
const canNotifyResult = computed(() => {
  const c = activeConv.value
  return !!(c && c.myRole === 'hr' && c.peerId && c.thingId && String(c.thingId) !== '0')
})

const resultModal = reactive({
  open: false,
  result: '',
  title: '',
  remark: '',
  submitting: false,
})

onMounted(async () => {
  // 顶栏与本页共用 store 里的同一条长连接（重复调用是幂等的）
  chatStore.ensureConnected()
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

// 新消息到达后滚到底部
watch(() => chatStore.messages.length, () => {
  nextTick(() => {
    if (bodyRef.value) {
      bodyRef.value.scrollTop = bodyRef.value.scrollHeight
    }
  })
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

/** 打开面试结果通知弹窗 */
const openResultModal = (result: string) => {
  if (!canNotifyResult.value) {
    message.warning('当前会话未关联具体岗位，无法发送面试结果通知')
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
  width: 1100px;
  // 顶栏是 position:fixed、高 64px，这里必须留出等高偏移，否则内容被盖住
  padding-top: 84px;
  padding-bottom: 24px;
  margin: 0 auto;
  gap: 16px;
  // 视口高度减去顶栏与上下留白，让两个面板各自出现滚动条而不是整页滚动
  height: 100vh;
  box-sizing: border-box;
}

// ==================== 会话列表 ====================
.conv-panel {
  width: 300px;
  flex: none;
  background: #fff;
  border-radius: var(--radius);
  box-shadow: var(--shadow-card);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 18px;
  border-bottom: 1px solid var(--line);

  .panel-title {
    font-size: 16px;
    font-weight: 600;
    color: var(--text-1);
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
  overflow-y: auto;
}

.conv-item {
  display: flex;
  padding: 14px 16px;
  cursor: pointer;
  border-bottom: 1px solid #f5f5f5;
  transition: background .18s;

  &:hover {
    background: #fafafa;
  }

  &.active {
    background: var(--brand-soft);
  }

  .conv-main {
    flex: 1;
    min-width: 0;
    margin-left: 10px;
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
    font-size: 12px;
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
  }

  .thing-line {
    margin-top: 6px;
  }
}

.thing-tag {
  display: inline-block;
  max-width: 100%;
  padding: 1px 8px;
  border-radius: 4px;
  background: var(--brand-soft);
  color: var(--brand);
  font-size: 12px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

// ==================== 消息面板 ====================
.msg-panel {
  flex: 1;
  min-width: 0;
  background: #fff;
  border-radius: var(--radius);
  box-shadow: var(--shadow-card);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.msg-head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 16px 20px;
  border-bottom: 1px solid var(--line);

  .peer-name {
    font-size: 16px;
    font-weight: 600;
    color: var(--text-1);
  }

  .state {
    margin-left: auto;
    font-size: 12px;
    color: var(--text-3);

    &.on {
      color: #52c41a;
    }
  }
}

.msg-body {
  flex: 1;
  overflow-y: auto;
  padding: 18px 20px;
  background: #fafbfc;
}

.msg-item {
  display: flex;
  align-items: flex-start;
  margin-bottom: 16px;

  .bubble-wrap {
    max-width: 66%;
    margin-left: 10px;
  }

  .bubble {
    padding: 9px 14px;
    border-radius: 4px 12px 12px 12px;
    background: #fff;
    border: 1px solid var(--line);
    color: var(--text-1);
    font-size: 14px;
    line-height: 22px;
    word-break: break-word;
    white-space: pre-wrap;
  }

  .msg-time {
    margin-top: 4px;
    font-size: 11px;
    color: var(--text-3);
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
      border-radius: 12px 4px 12px 12px;
      background: var(--brand);
      border-color: var(--brand);
      color: #fff;
    }
  }
}

.msg-foot {
  display: flex;
  align-items: flex-end;
  gap: 12px;
  padding: 14px 20px;
  border-top: 1px solid var(--line);

  textarea {
    flex: 1;
    height: 68px;
    resize: none;
    padding: 9px 12px;
    border: 1px solid var(--line);
    border-radius: 6px;
    font-size: 14px;
    line-height: 20px;
    color: var(--text-1);
    outline: none;
    box-sizing: border-box;
    font-family: inherit;

    &:focus {
      border-color: var(--brand);
    }
  }

  .send-btn {
    flex: none;
    height: 36px;
    padding: 0 22px;
    border: 0;
    border-radius: 18px;
    background: var(--brand);
    color: #fff;
    font-size: 14px;
    cursor: pointer;
    transition: background .2s;

    &:hover:not(:disabled) {
      background: var(--brand-hover);
    }

    &:disabled {
      background: #c8d6d6;
      cursor: not-allowed;
    }
  }

  .resume-send-btn {
    flex: none;
    height: 36px;
    padding: 0 14px;
    border: 1px solid var(--line);
    border-radius: 18px;
    background: #fff;
    color: var(--text-2);
    font-size: 13px;
    cursor: pointer;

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
    height: 36px;
    padding: 0 12px;
    border-radius: 18px;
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

    &:disabled {
      opacity: .55;
      cursor: not-allowed;
    }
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
  flex: none;
  width: 38px;
  height: 38px;
  border-radius: 50%;
  background: var(--brand-gradient);
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;

  &.small {
    width: 34px;
    height: 34px;
    font-size: 14px;
  }
}

.empty-box {
  padding: 40px 16px;
  text-align: center;
  color: var(--text-3);

  p {
    margin: 0;
    font-size: 14px;
  }

  .tip {
    margin-top: 8px;
    font-size: 12px;
    color: #bfbfbf;
  }

  &.big {
    margin: auto;
  }
}
</style>
