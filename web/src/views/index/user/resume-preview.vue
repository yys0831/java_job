<template>
  <a-modal
      :visible="open"
      :width="920"
      :footer="null"
      :closable="false"
      :destroyOnClose="true"
      :bodyStyle="{padding: '0', borderRadius: '8px', overflow: 'hidden'}"
      class="resume-preview-modal"
      @cancel="handleClose">

    <div class="rp-loading" v-if="loading">
      <a-spin tip="简历加载中..."/>
    </div>

    <div class="rp-empty" v-else-if="!resume">
      <a-empty description="该求职者还没有填写在线简历"/>
    </div>

    <div class="rp-wrap" v-else>
      <!-- ---------------- 顶部栏 ---------------- -->
      <div class="rp-header">
        <div class="rp-header-left">
          <span class="rp-title">在线简历</span>
          <span class="rp-tip">招聘方视角 · 仅供本次求职沟通使用</span>
        </div>
        <div class="rp-header-right">
          <a v-if="resume.raw" href="#" @click.prevent="handleRaw" class="rp-file-btn" :title="resume.raw">
            <file-pdf-outlined/> 附件简历
          </a>
          <span v-else class="rp-file-none">未上传附件</span>
          <a-button type="text" @click="handleClose">
            <close-outlined/>
          </a-button>
        </div>
      </div>

      <div class="rp-body">
        <!-- ---------------- 左侧：基本信息 ---------------- -->
        <div class="rp-side">
          <img class="rp-avatar" :src="avatarUrl" alt="头像">
          <div class="rp-name">{{ resume.name || '未填写姓名' }}</div>
          <div class="rp-brief">{{ briefText || '暂无基本信息' }}</div>

          <div class="rp-side-block">
            <div class="rp-side-title">求职意向</div>
            <div class="rp-side-row">
              <span class="k">期望职位</span>
              <span class="v">{{ resume.expectPosition || '未填写' }}</span>
            </div>
            <div class="rp-side-row">
              <span class="k">期望城市</span>
              <span class="v">{{ resume.expectCity || '未填写' }}</span>
            </div>
            <div class="rp-side-row">
              <span class="k">期望薪资</span>
              <span class="v">{{ resume.expectSalary || '面议' }}</span>
            </div>
          </div>

          <div class="rp-side-block">
            <div class="rp-side-title">联系方式</div>
            <div class="rp-side-row">
              <span class="k"><mobile-outlined/> 手机</span>
              <span class="v">{{ resume.mobile || '未填写' }}</span>
            </div>
            <div class="rp-side-row">
              <span class="k"><mail-outlined/> 邮箱</span>
              <span class="v">{{ resume.email || '未填写' }}</span>
            </div>
          </div>

          <div class="rp-side-block" v-if="skillList.length">
            <div class="rp-side-title">技能标签</div>
            <div class="rp-skills">
              <span class="rp-skill" v-for="skill in skillList" :key="skill">{{ skill }}</span>
            </div>
          </div>
        </div>

        <!-- ---------------- 右侧：简历正文 ---------------- -->
        <div class="rp-main">
          <div class="rp-block" v-if="resume.advantage">
            <div class="rp-block-title">个人优势</div>
            <div class="rp-advantage">{{ resume.advantage }}</div>
          </div>

          <div class="rp-block" v-if="workList.length">
            <div class="rp-block-title">工作经历</div>
            <div class="rp-timeline">
              <div class="rp-item" v-for="(item, index) in workList" :key="'w' + index">
                <div class="rp-dot"></div>
                <div class="rp-item-head">
                  <span class="rp-item-title">{{ item.title }}</span>
                  <span class="rp-item-date">{{ dateRange(item) }}</span>
                </div>
                <div class="rp-item-sub" v-if="item.subtitle">{{ item.subtitle }}</div>
                <div class="rp-item-desc" v-if="item.description">{{ item.description }}</div>
              </div>
            </div>
          </div>

          <div class="rp-block" v-if="projectList.length">
            <div class="rp-block-title">项目经历</div>
            <div class="rp-timeline">
              <div class="rp-item" v-for="(item, index) in projectList" :key="'p' + index">
                <div class="rp-dot"></div>
                <div class="rp-item-head">
                  <span class="rp-item-title">{{ item.title }}</span>
                  <span class="rp-item-date">{{ dateRange(item) }}</span>
                </div>
                <div class="rp-item-sub" v-if="item.subtitle">{{ item.subtitle }}</div>
                <div class="rp-item-desc" v-if="item.description">{{ item.description }}</div>
              </div>
            </div>
          </div>

          <div class="rp-block" v-if="eduList.length">
            <div class="rp-block-title">教育经历</div>
            <div class="rp-timeline">
              <div class="rp-item" v-for="(item, index) in eduList" :key="'e' + index">
                <div class="rp-dot"></div>
                <div class="rp-item-head">
                  <span class="rp-item-title">{{ item.title }}</span>
                  <span class="rp-item-date">{{ dateRange(item) }}</span>
                </div>
                <div class="rp-item-sub" v-if="item.subtitle">{{ item.subtitle }}</div>
                <div class="rp-item-desc" v-if="item.description">{{ item.description }}</div>
              </div>
            </div>
          </div>

          <a-empty v-if="!hasContent" description="该求职者尚未填写简历正文"/>
        </div>
      </div>
    </div>
  </a-modal>
</template>

<script setup>
import {message} from "ant-design-vue";
import {
  CloseOutlined, FilePdfOutlined, MailOutlined, MobileOutlined
} from '@ant-design/icons-vue';
import {viewApi, downloadAttachmentApi} from '/@/api/resume';
import {BASE_URL} from "/@/store/constants";
import DefaultAvatar from '/@/assets/images/avatar.jpg'
import {createLogger} from '/@/utils/logger';

const log = createLogger('resume-preview');

const props = defineProps({
  open: {type: Boolean, default: false},
  resumeId: {type: [String, Number], default: ''},
})
const emit = defineEmits(['update:open'])

const loading = ref(false)
const resume = ref(null)

watch(() => props.open, (val) => {
  if (val) {
    load()
  }
})
watch(() => props.resumeId, () => {
  if (props.open) {
    load()
  }
})

const load = () => {
  if (!props.resumeId) {
    resume.value = null
    return
  }
  loading.value = true
  log.debug('请求在线简历 resumeId=%s', props.resumeId)
  viewApi({resumeId: props.resumeId}).then(res => {
    if (res.data) {
      resume.value = res.data
      log.debug('在线简历加载完成 resumeId=%s 姓名=%s', props.resumeId, res.data.name)
    } else {
      log.warn('在线简历加载失败 resumeId=%s : %s', props.resumeId, res.msg)
      message.warn(res.msg || '简历加载失败')
      resume.value = null
    }
    loading.value = false
  }).catch(err => {
    // 走到这里最常见的两种原因：简历不存在 / 越权（该简历没有投递过我发布的岗位）
    log.error('在线简历请求被拒绝或失败 resumeId=%s : %s', props.resumeId, err && err.msg, err)
    message.error(err?.msg || '简历加载失败，请稍后重试')
    resume.value = null
    loading.value = false
  })
}

const handleClose = () => {
  emit('update:open', false)
}

// ---------------- 展示用计算属性 ----------------

/** 简历头像仍使用静态图片地址；附件通过受保护接口下载 */
const avatarUrl = computed(() => {
  if (resume.value && resume.value.cover) {
    return BASE_URL + '/api/staticfiles/resume-cover/' + resume.value.cover
  }
  return DefaultAvatar
})

const handleRaw = async () => {
  if (!resume.value || !resume.value.raw || !resume.value.id) {
    message.warn('该简历没有可下载的附件')
    return
  }
  const previewWindow = window.open('', '_blank')
  try {
    const file = await downloadAttachmentApi(resume.value.id)
    const url = URL.createObjectURL(file.blob)
    log.info('打开受保护的简历附件 resumeId=%s', resume.value.id)
    if (previewWindow) {
      previewWindow.location.href = url
    } else {
      window.open(url, '_blank')
    }
    window.setTimeout(() => URL.revokeObjectURL(url), 60_000)
  } catch (err) {
    previewWindow?.close()
    log.warn('简历附件下载失败 resumeId=%s : %s', resume.value.id, err && err.msg, err)
    message.error(err?.msg || '简历附件下载失败')
  }
}

/** 出生日期换算年龄；格式不对就返回空，避免显示出奇怪的数字 */
const ageText = computed(() => {
  const birthday = resume.value && resume.value.birthday
  if (!birthday) {
    return ''
  }
  const date = new Date(String(birthday).replace(/-/g, '/'))
  if (isNaN(date.getTime())) {
    return ''
  }
  const age = new Date().getFullYear() - date.getFullYear()
  return age > 0 && age < 100 ? age + '岁' : ''
})

/** 姓名下方那一行：性别 · 年龄 · 学历 · 工作年限 */
const briefText = computed(() => {
  if (!resume.value) {
    return ''
  }
  return [resume.value.sex, ageText.value, resume.value.education, resume.value.workYears]
      .filter(Boolean)
      .join(' · ')
})

const skillList = computed(() => {
  const skills = resume.value && resume.value.skills
  if (!skills) {
    return []
  }
  return String(skills)
      .split(/[,，]/)
      .map(s => s.trim())
      .filter(Boolean)
})

const sections = computed(() => (resume.value && resume.value.sections) || [])
const byType = (type) => sections.value.filter(s => s && s.type === type)
const workList = computed(() => byType('WORK'))
const projectList = computed(() => byType('PROJECT'))
const eduList = computed(() => byType('EDU'))

const hasContent = computed(() =>
    !!(resume.value && resume.value.advantage) ||
    workList.value.length > 0 || projectList.value.length > 0 || eduList.value.length > 0)

/** 起止时间：结束时间为空表示"至今" */
const dateRange = (item) => {
  const start = item.startDate || ''
  const end = item.endDate || '至今'
  if (!start && !item.endDate) {
    return ''
  }
  return start ? `${start} ~ ${end}` : end
}
</script>

<style scoped lang="less">
.rp-loading,
.rp-empty {
  padding: 120px 0;
  text-align: center;
}

.rp-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 56px;
  padding: 0 20px;
  border-bottom: 1px solid #eef2f6;
  background: #fff;

  .rp-title {
    color: #152844;
    font-size: 16px;
    font-weight: 600;
  }

  .rp-tip {
    margin-left: 12px;
    color: #a1adc5;
    font-size: 12px;
  }

  .rp-header-right {
    display: flex;
    align-items: center;
  }

  .rp-file-btn {
    display: inline-flex;
    align-items: center;
    height: 30px;
    padding: 0 14px;
    margin-right: 8px;
    border: 1px solid #4684e2;
    border-radius: 15px;
    color: #4684e2;
    font-size: 13px;
    line-height: 30px;

    &:hover {
      background: #f2f7fe;
    }

    .anticon {
      margin-right: 4px;
    }
  }

  .rp-file-none {
    margin-right: 12px;
    color: #a1adc5;
    font-size: 12px;
  }
}

.rp-body {
  display: flex;
  max-height: 640px;
  overflow-y: auto;
  background: #fff;
}

/* ---------------- 左侧信息栏 ---------------- */
.rp-side {
  flex: 0 0 260px;
  width: 260px;
  padding: 24px 20px;
  background: #f7f9fb;
  border-right: 1px solid #eef2f6;

  .rp-avatar {
    display: block;
    width: 84px;
    height: 84px;
    margin: 0 auto 12px;
    border-radius: 50%;
    object-fit: cover;
    background: #e8eef5;
  }

  .rp-name {
    color: #152844;
    font-size: 20px;
    font-weight: 600;
    text-align: center;
  }

  .rp-brief {
    margin-top: 6px;
    color: #6f6f6f;
    font-size: 13px;
    text-align: center;
  }

  .rp-side-block {
    margin-top: 22px;
  }

  .rp-side-title {
    padding-bottom: 8px;
    margin-bottom: 10px;
    border-bottom: 1px dashed #dfe6ee;
    color: #152844;
    font-size: 14px;
    font-weight: 600;
  }

  .rp-side-row {
    display: flex;
    align-items: flex-start;
    margin-bottom: 8px;
    font-size: 13px;
    line-height: 20px;

    .k {
      flex: 0 0 66px;
      color: #8d9aad;
    }

    .v {
      flex: 1;
      color: #152844;
      word-break: break-all;
    }
  }

  .rp-skills {
    display: flex;
    flex-wrap: wrap;

    .rp-skill {
      padding: 3px 10px;
      margin: 0 6px 6px 0;
      border-radius: 12px;
      background: #eaf2fe;
      color: #4684e2;
      font-size: 12px;
    }
  }
}

/* ---------------- 右侧正文 ---------------- */
.rp-main {
  flex: 1;
  padding: 20px 24px 28px;
  min-width: 0;

  .rp-block {
    margin-bottom: 26px;
  }

  .rp-block-title {
    position: relative;
    padding-left: 10px;
    margin-bottom: 14px;
    color: #152844;
    font-size: 15px;
    font-weight: 600;

    &::before {
      position: absolute;
      top: 3px;
      left: 0;
      width: 3px;
      height: 14px;
      border-radius: 2px;
      background: #4684e2;
      content: '';
    }
  }

  .rp-advantage {
    color: #4a5a72;
    font-size: 13px;
    line-height: 24px;
    white-space: pre-wrap;
  }

  .rp-timeline {
    position: relative;
    padding-left: 16px;
    border-left: 2px solid #eef2f6;

    .rp-item {
      position: relative;
      padding-bottom: 18px;

      &:last-child {
        padding-bottom: 0;
      }

      .rp-dot {
        position: absolute;
        top: 5px;
        left: -23px;
        width: 8px;
        height: 8px;
        border-radius: 50%;
        background: #4684e2;
      }

      .rp-item-head {
        display: flex;
        align-items: baseline;
        justify-content: space-between;
      }

      .rp-item-title {
        color: #152844;
        font-size: 14px;
        font-weight: 600;
      }

      .rp-item-date {
        flex: none;
        margin-left: 12px;
        color: #a1adc5;
        font-size: 12px;
      }

      .rp-item-sub {
        margin-top: 4px;
        color: #4684e2;
        font-size: 13px;
      }

      .rp-item-desc {
        margin-top: 6px;
        color: #4a5a72;
        font-size: 13px;
        line-height: 22px;
        white-space: pre-wrap;
      }
    }
  }
}
</style>
