<template>
  <div class="content-list">
    <div class="list-title">投递管理</div>
    <a-spin :spinning="loading" style="min-height: 200px;">
    <div v-if="companyMissing" class="company-missing">
      <div class="missing-title">暂未绑定企业</div>
      <p>企业招聘账号需要先完善企业资料，完成后才能查看投递记录和下载简历附件。</p>
      <a-button type="primary" @click="goCompany">去完善企业资料</a-button>
    </div>
    <div v-else class="list-content">
      <div class="order-item-view" v-for="(item, index) in postData" :key="index">
        <div class="header flex-view">
          <div class="left">
            <span class="text">投递编号</span>
            <span class="num mg-4">#</span>
            <span class="num">{{item.id}}</span>
          </div>
          <div class="right">
            <span class="text">投递状态</span>
            <span class="state" :class="statusClass(item.status)">{{ statusText(item.status) }}</span>
          </div>
        </div>
        <div class="interview-info" v-if="item.interviewTime">
          <span class="interview-label">面试安排</span>
          <span>时间：{{ item.interviewTime }}</span>
          <span>方式：{{ item.interviewMode === 'ONLINE' ? '线上' : '线下' }}</span>
          <span>{{ item.interviewMode === 'ONLINE' ? '会议链接' : '地点' }}：{{ item.interviewPlace }}</span>
          <span v-if="item.interviewRemark">备注：{{ item.interviewRemark }}</span>
        </div>
        <div class="bottom flex-view">
          <div class="left">
            <span class="open" @click="handleDetail(item.thingId)">岗位详情</span>
          </div>
          <div class="right flex-view">
            <span class="text">投递人</span>
            <span class="num">{{item.name}}</span>
            <span class="open" @click="handleChat(item)">联系求职者</span>
            <span class="open" @click="handleResume(item)">在线简历</span>
            <span class="open invite" v-if="canInvite(item)" @click="openInviteModal(item)">
              {{ item.status === 'INVITED' ? '重发面试邀请' : '邀请面试' }}
            </span>
            <span class="open result-pass" v-if="item.status === 'INTERVIEWING'" @click="openResultModal(item, 'PASS')">面试通过</span>
            <span class="open result-fail" v-if="item.status === 'INTERVIEWING'" @click="openResultModal(item, 'FAIL')">面试不通过</span>
            <span class="text">投递时间</span>
            <span class="money">{{item.createTime}}</span>
          </div>
        </div>
      </div>
      <template v-if="!postData || postData.length <= 0">
        <a-empty style="width: 100%;margin-top: 200px;"/>
      </template>
    </div>
    </a-spin>

    <!-- 在线简历弹窗（Boss 风格）：点「在线简历」打开 -->
    <resume-preview v-model:open="previewOpen" :resume-id="previewResumeId"/>

    <!-- 发送面试邀请弹窗 -->
    <a-modal :visible="inviteModal.open" title="发送面试邀请" :confirm-loading="inviteModal.submitting"
             ok-text="发送邀请" cancel-text="取消" @cancel="closeInviteModal" @ok="submitInvite">
      <p class="result-modal-tip">
        将向 <b>{{ inviteModal.name }}</b> 发送面试邀请，求职者确认接受后才能发送面试结果。
      </p>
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

    <!-- 面试结果通知确认弹窗 -->
    <a-modal :visible="resultModal.open" :title="resultModal.title" :confirm-loading="resultModal.submitting"
             ok-text="发送通知" cancel-text="取消" @cancel="resultModal.open = false" @ok="confirmResult">
      <p class="result-modal-tip">
        将向 <b>{{ resultModal.name }}</b> 发送一条站内通知消息，求职者可在消息中心查看。
      </p>
      <a-textarea v-model:value="resultModal.remark" :rows="3" :maxlength="200" show-count
                  placeholder="可选：补充面试评价或后续安排" />
    </a-modal>
  </div>
</template>

<script setup>
import {message} from "ant-design-vue";
import {listCompanyPostApi, inviteInterviewApi, notifyInterviewResultApi} from '/@/api/post'
import {listUserCompanyApi} from '/@/api/company'
import {useChatStore, useUserStore} from "/@/store";
import {getFormatTime} from "/@/utils";
import {viewApi} from '/@/api/resume';
import ResumePreview from './resume-preview.vue'
import {createLogger} from '/@/utils/logger';

const log = createLogger('hr-post');

const router = useRouter();
const route = useRoute();
const userStore = useUserStore();
const chatStore = useChatStore();

const loading = ref(false)
const postData = ref([])
const orderStatus = ref('')

// 在线简历弹窗
const previewOpen = ref(false)
const previewResumeId = ref('')
const companyMissing = ref(false)

// 面试结果通知弹窗
const resultModal = reactive({
  open: false,
  postId: null,
  name: '',
  result: '',
  title: '',
  remark: '',
  submitting: false,
})

// 面试邀请弹窗
const inviteModal = reactive({
  open: false,
  postId: null,
  name: '',
  time: '',
  mode: 'OFFLINE',
  place: '',
  remark: '',
  submitting: false,
})

const STATUS_TEXT = {
  PENDING: '待处理',
  VIEWED: '已查看',
  INVITED: '待确认',
  INTERVIEWING: '面试中',
  HIRED: '已录用',
  REJECTED: '未通过',
  INVITE_REJECTED: '已拒绝面试',
}

const statusText = (status) => STATUS_TEXT[String(status || 'PENDING')] || '待处理'

const statusClass = (status) => {
  const s = String(status || 'PENDING')
  if (s === 'HIRED' || s === 'INTERVIEWING') return 'state-success'
  if (s === 'REJECTED' || s === 'INVITE_REJECTED') return 'state-danger'
  if (s === 'INVITED') return 'state-warn'
  return ''
}

// 未进入面试/终态的投递可以发送（或重发）面试邀请
const canInvite = (item) => {
  const s = String(item && item.status || 'PENDING')
  return ['PENDING', 'VIEWED', 'INVITED', 'INVITE_REJECTED'].includes(s)
}

const openInviteModal = (item) => {
  if (!item || !item.id) {
    message.warn('缺少投递记录信息')
    return
  }
  inviteModal.open = true
  inviteModal.postId = item.id
  inviteModal.name = item.name || '求职者'
  inviteModal.time = item.interviewTime ? String(item.interviewTime).replace(' ', 'T') : ''
  inviteModal.mode = item.interviewMode === 'ONLINE' ? 'ONLINE' : 'OFFLINE'
  inviteModal.place = item.interviewPlace || ''
  inviteModal.remark = item.interviewRemark || ''
  inviteModal.submitting = false
}

const closeInviteModal = () => {
  if (inviteModal.submitting) return
  inviteModal.open = false
}

const submitInvite = async () => {
  if (!inviteModal.postId || inviteModal.submitting) return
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
    await inviteInterviewApi({
      postId: inviteModal.postId,
      interviewTime: inviteModal.time.replace('T', ' '),
      interviewMode: inviteModal.mode,
      interviewPlace: inviteModal.place.trim(),
      interviewRemark: inviteModal.remark,
    })
    message.success('面试邀请已发送')
    inviteModal.open = false
    getList()
  } catch (err) {
    log.warn('面试邀请发送失败 postId=%s : %s', inviteModal.postId, err && err.msg)
    message.error(err?.msg || '面试邀请发送失败，请稍后重试')
  } finally {
    inviteModal.submitting = false
  }
}

onMounted(()=>{
  getList()
})


const getList= ()=> {
  loading.value = true

  let userId = userStore.user_id

  log.debug('加载投递管理列表 userId=%s', userId)
  listUserCompanyApi({userId: userId}).then(res=>{
    if(res.data && res.data.length>0){
      companyMissing.value = false
      let company = res.data[0]
      listCompanyPostApi({companyId: company.id}).then(res => {
        postData.value = res.data
        loading.value = false
        log.info('投递管理加载完成 companyId=%s 共 %s 条投递', company.id, postData.value.length)
      }).catch(err => {
        log.warn('投递列表加载失败 companyId=%s : %s', company.id, err && err.msg, err)
        loading.value = false
      })
    }else {
      log.warn('当前账号未绑定公司资料，无法展示投递管理 userId=%s', userId)
      companyMissing.value = true
      loading.value = false
    }
  }).catch(err=>{
    // 原来这里的 catch 是空的：出错了页面只会一直转圈，什么线索都没有
    log.error('公司信息加载失败 userId=%s', userId, err)
    loading.value = false
  })


}
/**
 * 查看在线简历：打开 Boss 直聘风格的简历弹窗。
 *
 * 传的是投递记录里的 resumeId —— 后端会校验"这份简历是否投递到我发布的岗位"，
 * 因此 HR 只能看到真正投到自己岗位上的简历，拿别人的 resumeId 查不到。
 */
const handleResume = (item) => {
  if (!item || !item.resumeId) {
    log.warn('该投递记录没有关联的在线简历 postId=%s', item && item.id)
    message.warn('该投递记录没有关联的在线简历')
    return
  }
  log.info('查看在线简历 resumeId=%s 投递人=%s', item.resumeId, item.name)
  previewResumeId.value = item.resumeId
  previewOpen.value = true
}

const goCompany = () => {
  router.push({name: 'myCompanyView'})
}

const handleDetail =(thingId) =>{
  // 路由内跳转，避免新标签整页重载
  router.push({name: 'detail', query: {id: thingId}})
}

/**
 * 联系求职者：打开（或创建）与投递人的站内会话。
 *
 * 这里是"招聘方主动发起"的场景 —— 后端会根据我的角色把 hr_id 记为我、
 * user_id 记为对方，所以和求职者点「立即沟通」调用的是同一个接口。
 * 一并把 thingId 带过去，会话里就能显示对方投的是哪个岗位。
 */
/**
 * 打开面试结果通知弹窗。
 * @param item 投递记录
 * @param result PASS 面试通过 / FAIL 面试不通过
 */
const openResultModal = (item, result) => {
  if (!item || !item.id) {
    message.warn('缺少投递记录信息')
    return
  }
  resultModal.open = true
  resultModal.postId = item.id
  resultModal.name = item.name || '求职者'
  resultModal.result = result
  resultModal.title = result === 'PASS' ? '通知面试通过' : '通知面试不通过'
  resultModal.remark = ''
  resultModal.submitting = false
}

const confirmResult = async () => {
  if (!resultModal.postId || resultModal.submitting) {
    return
  }
  resultModal.submitting = true
  try {
    const res = await notifyInterviewResultApi({
      postId: resultModal.postId,
      result: resultModal.result,
      remark: resultModal.remark,
    })
    message.success(resultModal.result === 'PASS' ? '已通知求职者面试通过' : '已通知求职者面试未通过')
    log.info('面试结果通知已发送 postId=%s result=%s', resultModal.postId, resultModal.result)
    resultModal.open = false
    getList()
  } catch (err) {
    log.warn('面试结果通知发送失败 postId=%s : %s', resultModal.postId, err && err.msg)
    message.error(err?.msg || '通知发送失败，请稍后重试')
  } finally {
    resultModal.submitting = false
  }
}

const handleChat = async (item) => {
  const peerId = item.userId
  if (!peerId) {
    log.warn('该投递记录缺少投递人信息 postId=%s', item && item.id)
    message.warn('该投递记录缺少投递人信息')
    return
  }
  log.info('HR 主动发起沟通 peerId=%s thingId=%s', peerId, item.thingId)
  try {
    const conversationId = await chatStore.openConversation(peerId, item.thingId)
    if (!conversationId) {
      log.warn('打开会话失败（后端未返回会话）peerId=%s', peerId)
      message.error('打开会话失败，请重试')
      return
    }
    router.push({name: 'chat', query: {conversationId}})
  } catch (err) {
    log.error('打开会话异常 peerId=%s', peerId, err)
    message.error(err?.msg || '打开会话失败')
  }
}


</script>
<style scoped lang="less">
.flex-view {
  display: -webkit-box;
  display: -ms-flexbox;
  display: flex;
}

.content-list {
  -webkit-box-flex: 1;
  -ms-flex: 1;
  flex: 1;

  .list-title {
    color: #152844;
    font-weight: 600;
    font-size: 18px;
    line-height: 24px;
    height: 24px;
    margin-bottom: 4px;
  }
}

.company-missing {
  padding: 96px 24px;
  text-align: center;
  background: #fff;
  border-radius: 8px;

  .missing-title {
    color: #152844;
    font-size: 20px;
    font-weight: 600;
  }

  p {
    margin: 12px 0 20px;
    color: #6f6f6f;
    font-size: 14px;
  }
}

.order-item-view {
  background: #f7f9fb;
  border-radius: 4px;
  padding: 16px;
  margin-top: 12px;

  .header {
    border-bottom: 1px solid #cedce4;
    padding-bottom: 12px;
    -webkit-box-pack: justify;
    -ms-flex-pack: justify;
    justify-content: space-between;
    font-size: 14px;

    .text {
      color: #6f6f6f;
    }

    .mg-4 {
      margin-left: 4px;
    }

    .num {
      font-weight: 500;
      color: #152844;
    }

    .num {
      font-weight: 500;
      color: #152844;
    }

    .time {
      margin-left: 16px;
      color: #a1adc5;
    }

    .state {
      color: #ff7b31;
      font-weight: 600;
      margin-left: 10px;

      &.state-success {
        color: #1f9d55;
      }

      &.state-danger {
        color: #d93025;
      }

      &.state-warn {
        color: #fa8c16;
      }
    }
  }

  .content {
    padding: 12px 0;
    overflow: hidden;

    .left-list {
      overflow: hidden;
      height: 132px;
      -webkit-box-flex: 2;
      -ms-flex: 2;
      flex: 2;
      padding-right: 16px;

      .list-item {
        height: 60px;
        margin-bottom: 12px;
        overflow: hidden;
        cursor: pointer;
      }

      .thing-img {
        width: 48px;
        height: 100%;
        margin-right: 12px;
      }

      .detail {
        -webkit-box-flex: 1;
        -ms-flex: 1;
        flex: 1;
        -webkit-box-orient: vertical;
        -webkit-box-direction: normal;
        -ms-flex-direction: column;
        flex-direction: column;
      }

      .flex-between {
        -webkit-box-pack: justify;
        -ms-flex-pack: justify;
        justify-content: space-between;
      }

      .flex-between {
        -webkit-box-pack: justify;
        -ms-flex-pack: justify;
        justify-content: space-between;
      }

      .flex-top {
        -webkit-box-align: start;
        -ms-flex-align: start;
        align-items: flex-start;
      }

      .name {
        color: #152844;
        font-weight: 600;
        font-size: 14px;
        line-height: 18px;
      }

      .count {
        color: #484848;
        font-size: 12px;
      }

      .flex-between {
        -webkit-box-pack: justify;
        -ms-flex-pack: justify;
        justify-content: space-between;
      }

      .flex-center {
        -webkit-box-align: center;
        -ms-flex-align: center;
        align-items: center;
      }

      .type {
        color: #6f6f6f;
        font-size: 12px;
      }

      .price {
        color: #ff7b31;
        font-weight: 600;
        font-size: 14px;
      }
    }

    .right-info {
      -webkit-box-flex: 1;
      -ms-flex: 1;
      flex: 1;
      border-left: 1px solid #cedce4;
      padding-left: 12px;
      line-height: 22px;
      font-size: 14px;

      .title {
        color: #6f6f6f;
      }

      .name {
        color: #152844;
      }

      .text {
        color: #484848;
      }

      .mg {
        margin-bottom: 4px;
      }
    }
  }

  .bottom {
    -webkit-box-align: center;
    -ms-flex-align: center;
    align-items: center;
    -webkit-box-pack: justify;
    -ms-flex-pack: justify;
    justify-content: space-between;
    font-size: 14px;
    padding-top: 14px;

    .text {
      color: #6f6f6f;
    }

    .open {
      margin-right: 16px;
      color: #4684e2;
      cursor: pointer;
    }

    .right {
      -webkit-box-align: center;
      -ms-flex-align: center;
      align-items: center;
    }

    .text {
      color: #6f6f6f;
    }

    .num {
      color: #152844;
      margin: 0 8px 0 8px;
    }

    .money {
      font-size: 14px;
      color: #6f6f6f;
      margin-left: 8px;
    }
  }

}

.order-item-view:first-child {
  margin-top: 16px;
}

.result-pass {
  color: #1f9d55 !important;
}

.result-fail {
  color: #d93025 !important;
}

.invite {
  color: #1677ff !important;
}

.interview-info {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 16px;
  margin-top: 10px;
  padding: 8px 12px;
  border-radius: 4px;
  background: #eef5ff;
  color: #34495e;
  font-size: 13px;

  .interview-label {
    color: #1677ff;
    font-weight: 600;
  }
}

.invite-form {
  .invite-field {
    margin-bottom: 14px;

    label {
      display: block;
      margin-bottom: 6px;
      font-size: 13px;
      color: #56616d;
    }

    .required {
      color: #d93025;
    }
  }

  .invite-input {
    width: 100%;
    height: 34px;
    padding: 0 10px;
    border: 1px solid #d9d9d9;
    border-radius: 6px;
    font-size: 14px;
    color: #17212b;
    outline: none;
    box-sizing: border-box;
    font-family: inherit;

    &:focus {
      border-color: #1677ff;
    }
  }
}

.result-modal-tip {
  margin: 0 0 10px;
  font-size: 13px;
  color: #56616d;

  b {
    color: #17212b;
  }
}

</style>
