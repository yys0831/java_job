<template>
  <div class="content-list">
    <div class="list-title">我的投递</div>
    <a-spin :spinning="loading" style="min-height: 200px;">
      <div class="list-content">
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
            <span class="text">{{item.thingTitle}}</span>
            <span class="open" @click="handleDetail(item.thingId)">岗位详情</span>
          </div>
          <div class="right flex-view">
            <template v-if="item.status === 'INVITED'">
              <a-button type="primary" size="small" :loading="respondingId === item.id" @click="respond(item, true)">
                接受面试邀请
              </a-button>
              <a-button size="small" :disabled="respondingId === item.id" @click="respond(item, false)">拒绝</a-button>
            </template>
            <span class="text">投递时间</span>
            <span class="money">{{getFormatTime(item.createTime,true)}}</span>
          </div>
        </div>
      </div>
      <template v-if="!postData || postData.length <= 0">
        <a-empty style="width: 100%;margin-top: 200px;"/>
      </template>
    </div>
    </a-spin>
  </div>
</template>

<script setup>
import {createLogger} from '/@/utils/logger';
const log = createLogger('index:user:my-post-view');

import {message} from "ant-design-vue";
import {listUserPostApi, respondInterviewApi} from '/@/api/post'
import {BASE_URL} from "/@/store/constants";
import {useUserStore} from "/@/store";
import {getFormatTime} from "/@/utils";

const router = useRouter();
const route = useRoute();
const userStore = useUserStore();

const loading = ref(false)
const postData = ref([
])
const orderStatus = ref('')
const respondingId = ref(null)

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

/** 接受 / 拒绝面试邀请 */
const respond = async (item, accept) => {
  if (!item || !item.id || respondingId.value) return
  respondingId.value = item.id
  try {
    await respondInterviewApi({postId: item.id, accept: accept ? '1' : '0'})
    message.success(accept ? '已接受面试邀请' : '已拒绝面试邀请')
    getList()
  } catch (err) {
    log.warn('回应面试邀请失败 postId=%s : %s', item.id, err && err.msg)
    message.error(err?.msg || '操作失败，请稍后重试')
  } finally {
    respondingId.value = null
  }
}

onMounted(()=>{
  getList()
})


const getList= ()=> {
  loading.value = true
  let userId = userStore.user_id
  listUserPostApi({userId: userId}).then(res => {
    postData.value = res.data
    loading.value = false
  }).catch(err => {
    log.debug(err)
    loading.value = false
  })
}
const handleDetail =(thingId) =>{
  // 路由内跳转，避免新标签整页重载
  router.push({name: 'detail', query: {id: thingId}})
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
      color: #4684e2;
      margin-left: 8px;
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
      margin: 0 40px 0 8px;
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

</style>
