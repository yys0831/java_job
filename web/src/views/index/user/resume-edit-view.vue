<template>
  <div class="content-list">
    <div class="list-title">我的简历</div>
    <a-spin :spinning="loading" style="min-height: 200px;">
      <div class="list-content">
      <div class="edit-view">

        <!-- ==================== 基本信息 ==================== -->
        <div class="group-title">基本信息</div>
        <div class="item flex-view">
          <div class="label">姓名</div>
          <div class="right-box">
            <input type="text" v-model="tData.form.name" placeholder="请输入姓名" maxlength="20" class="input-dom">
            <p class="tip">支持中英文，长度不能超过 20 个字符</p>
          </div>
        </div>
        <div class="item flex-view">
          <div class="label">性别</div>
          <div class="right-box">
            <input type="text" v-model="tData.form.sex" placeholder="如：男 / 女" maxlength="8" class="input-dom web-input">
          </div>
        </div>
        <div class="item flex-view">
          <div class="label">出生日期</div>
          <div class="right-box">
            <input type="text" v-model="tData.form.birthday" placeholder="如：2003-05-12" maxlength="32" class="input-dom web-input">
          </div>
        </div>
        <div class="item flex-view">
          <div class="label">学历</div>
          <div class="right-box">
            <input type="text" v-model="tData.form.education" placeholder="如：本科 / 硕士" maxlength="32" class="input-dom web-input">
          </div>
        </div>
        <div class="item flex-view">
          <div class="label">毕业学校</div>
          <div class="right-box">
            <input type="text" v-model="tData.form.school" placeholder="请输入学校" maxlength="100" class="input-dom web-input">
          </div>
        </div>
        <div class="item flex-view">
          <div class="label">手机号</div>
          <div class="right-box">
            <input type="text" v-model="tData.form.mobile" placeholder="请输入手机号" maxlength="32" class="input-dom web-input">
          </div>
        </div>
        <div class="item flex-view">
          <div class="label">邮箱</div>
          <div class="right-box">
            <input type="text" v-model="tData.form.email" placeholder="请输入邮箱" maxlength="128" class="input-dom web-input">
          </div>
        </div>

        <!-- ==================== 求职意向 ==================== -->
        <div class="group-title">求职意向</div>
        <div class="item flex-view">
          <div class="label">期望职位</div>
          <div class="right-box">
            <input type="text" v-model="tData.form.expectPosition" placeholder="如：Java 后端开发工程师" maxlength="64" class="input-dom">
          </div>
        </div>
        <div class="item flex-view">
          <div class="label">期望城市</div>
          <div class="right-box">
            <a-auto-complete
                v-model:value="tData.form.expectCity"
                :options="CITY_OPTIONS"
                :filter-option="filterCity"
                placeholder="输入城市名或拼音搜索，如：厦门 / xm"
                allow-clear
                class="city-select"
            >
              <template #option="item">
                <div class="city-option">
                  <span>{{ item.value }}</span>
                  <span class="city-province">{{ item.province }}</span>
                </div>
              </template>
            </a-auto-complete>
            <p class="tip">支持输入中文、拼音或首字母搜索，如 xiamen、xm</p>
          </div>
        </div>
        <div class="item flex-view">
          <div class="label">期望薪资</div>
          <div class="right-box">
            <input type="text" v-model="tData.form.expectSalary" placeholder="如：8-12K" maxlength="32" class="input-dom web-input">
          </div>
        </div>
        <div class="item flex-view">
          <div class="label">工作年限</div>
          <div class="right-box">
            <input type="text" v-model="tData.form.workYears" placeholder="如：应届生 / 2 年" maxlength="32" class="input-dom web-input">
          </div>
        </div>

        <!-- ==================== 个人优势 ==================== -->
        <div class="group-title">个人优势</div>
        <div class="item flex-view">
          <div class="label">个人优势</div>
          <div class="right-box">
            <textarea v-model="tData.form.advantage" class="intro"
                      placeholder="一句话讲清你会什么、做过什么、能解决什么问题（建议 100 字以内）"
                      maxlength="1000"></textarea>
          </div>
        </div>
        <div class="item flex-view">
          <div class="label">技能标签</div>
          <div class="right-box">
            <input type="text" v-model="tData.form.skills" placeholder="用英文逗号分隔，如：Java,Spring Boot,MySQL"
                   maxlength="512" class="input-dom web-input">
            <p class="tip">展示在简历侧栏，建议 4-8 个</p>
          </div>
        </div>

        <!-- ==================== 经历段落 ==================== -->
        <div class="section-group" v-for="group in sectionGroups" :key="group.type">
          <div class="group-title">
            <span>{{group.label}}</span>
            <button class="add-btn" type="button" @click="addSection(group.type)">+ 添加{{group.label}}</button>
          </div>
          <div class="section-list">
            <div class="section-empty" v-if="listByType(group.type).length <= 0">
              还没有{{group.label}}，点上面的按钮添加
            </div>
            <div class="section-card" v-for="section in listByType(group.type)" :key="section._key">
              <div class="row">
                <div class="field">
                  <div class="field-label">{{group.titleLabel}}</div>
                  <input type="text" v-model="section.title" :placeholder="group.titlePlaceholder" maxlength="128">
                </div>
                <div class="field">
                  <div class="field-label">{{group.subtitleLabel}}</div>
                  <input type="text" v-model="section.subtitle" :placeholder="group.subtitlePlaceholder" maxlength="128">
                </div>
              </div>
              <div class="row">
                <div class="field">
                  <div class="field-label">开始时间</div>
                  <input type="text" v-model="section.startDate" placeholder="如：2024-07" maxlength="32">
                </div>
                <div class="field">
                  <div class="field-label">结束时间</div>
                  <input type="text" v-model="section.endDate" placeholder="留空表示至今" maxlength="32">
                </div>
                <div class="field-btn">
                  <span class="del-btn" @click="removeSection(section._key)">删除</span>
                </div>
              </div>
              <div class="row">
                <div class="field">
                  <div class="field-label">描述</div>
                  <textarea v-model="section.description" maxlength="1000"
                            placeholder="职责与成果，建议用数字量化，如：接口响应时间从 800ms 降到 120ms"></textarea>
                </div>
              </div>
            </div>
          </div>
        </div>

        <!-- ==================== 简历附件 ==================== -->
        <div class="group-title">简历附件</div>
        <div class="item flex-view">
          <div class="label">简历附件</div>
          <div class="right-box attachment-actions">
            <a-upload
                name="file1"
                accept=".pdf,.doc,.docx,.png,.jpg,.jpeg,.gif,.webp"
                :multiple="true"
                :show-upload-list="false"
                :disabled="attachmentCount >= 3"
                :before-upload="beforeUpload1"
            >
              <a-button>
                <upload-outlined></upload-outlined>
                点击选择文件
              </a-button>
            </a-upload>
            <span class="tip-inline attachment-support">支持 PDF、DOC、DOCX 或图片，最多 3 份（单份不超过 50 MB）。附件默认仅自己可见，可在聊天中主动发送给招聘方。</span>
            <div v-if="tData.form.attachments.length" class="attachment-list">
              <div v-for="attachment in tData.form.attachments" :key="attachment.id + '-' + attachment.storedName" class="attachment-item">
                <span class="attachment-filename" :title="attachmentName(attachment)">
                  <paper-clip-outlined />
                  <span>{{ attachmentName(attachment) }}</span>
                </span>
                <a-button class="view-attachment-btn" size="small" @click="openAttachment(attachment)">
                  <eye-outlined />查看
                </a-button>
                <a-button class="remove-attachment-btn" type="link" size="small" @click="removeAttachment(attachment)">删除</a-button>
              </div>
            </div>
            <div v-if="tData.form.rawFiles.length" class="attachment-list pending-list">
              <div v-for="(file, index) in tData.form.rawFiles" :key="file.name + '-' + index" class="attachment-item">
                <span class="attachment-filename" :title="file.name">
                  <paper-clip-outlined />
                  <span>待保存：{{ file.name }}</span>
                </span>
                <a-button class="remove-attachment-btn" type="link" size="small" @click="removeSelectedFile(index)">移除</a-button>
              </div>
            </div>
            <span v-if="attachmentCount >= 3" class="attachment-limit">已达到 3 份上限，可删除已有附件后再上传。</span>
          </div>
        </div>

        <button class="save mg" @click="submit()">保存</button>
      </div>
    </div>
    </a-spin>
  </div>
</template>

<script setup>
import {message, Modal} from "ant-design-vue";
import {EyeOutlined, PaperClipOutlined, UploadOutlined} from '@ant-design/icons-vue';
import {
  detailApi, createApi, updateApi, downloadAttachmentApi, deleteAttachmentApi
} from '/@/api/resume'
import {useUserStore} from "/@/store";
import {createLogger} from '/@/utils/logger'
import {CITY_OPTIONS, filterCity} from '/@/utils/cities'

const log = createLogger('resume-edit')

const userStore = useUserStore();

let loading = ref(false)

let tData = reactive({
  form:{
    id: undefined,
    name: '',
    sex: '',
    birthday: '',
    education: '',
    school: '',
    email: '',
    mobile: '',
    // 在线简历扩展字段
    expectPosition: '',
    expectCity: '',
    expectSalary: '',
    workYears: '',
    advantage: '',
    skills: '',
    // 附件字段（后端列名是 raw）
    raw: '',
    rawFiles: [],
    attachments: [],
  },
  // 工作 / 项目 / 教育经历段落。_key 仅用于前端 v-for，提交前会剥掉
  sections: []
})

/**
 * 三段经历共用同一套表单结构，只是文案与字段含义不同，
 * 因此用配置驱动渲染，避免把同样的模板抄三遍。
 */
const sectionGroups = [
  {type: 'WORK', label: '工作经历', titleLabel: '公司名称', titlePlaceholder: '如：云创网络科技（泉州）有限公司',
    subtitleLabel: '职位', subtitlePlaceholder: '如：Java 后端实习生'},
  {type: 'PROJECT', label: '项目经历', titleLabel: '项目名称', titlePlaceholder: '如：岗位智能推荐求职招聘系统',
    subtitleLabel: '担任角色', subtitlePlaceholder: '如：后端开发'},
  {type: 'EDU', label: '教育经历', titleLabel: '学校名称', titlePlaceholder: '如：泉州师范学院',
    subtitleLabel: '专业 / 学历', subtitlePlaceholder: '如：计算机科学与技术（本科）'},
]

onMounted(()=>{
  getDetail()
})

const attachmentCount = computed(() =>
  tData.form.attachments.length + tData.form.rawFiles.length
)

const attachmentName = (attachment) => {
  if (attachment.originalName && attachment.originalName !== attachment.storedName) {
    return attachment.originalName
  }
  const extension = String(attachment.storedName || '').match(/\.[^.]+$/)?.[0] || ''
  return extension ? `历史附件（${extension.toUpperCase()}）` : '历史附件'
}

const openAttachment = async (attachment) => {
  if (!tData.form.id || !attachment) {
    message.warn('当前没有简历附件')
    return
  }
  const previewWindow = window.open('', '_blank')
  try {
    const file = await downloadAttachmentApi(tData.form.id, attachment.id)
    const url = URL.createObjectURL(file.blob)
    log.info('打开自己的简历附件 resumeId=%s attachmentId=%s', tData.form.id, attachment.id)
    if (previewWindow) {
      previewWindow.location.href = url
    } else {
      window.open(url, '_blank')
    }
    window.setTimeout(() => URL.revokeObjectURL(url), 60_000)
  } catch (err) {
    previewWindow?.close()
    log.warn('打开自己的简历附件失败 resumeId=%s attachmentId=%s : %s', tData.form.id, attachment.id, err && err.msg, err)
    message.error(err?.msg || '简历附件打开失败')
  }
}

const listByType = (type) => tData.sections.filter(s => s.type === type)

const newSection = (type) => ({
  _key: type + '-' + Date.now() + '-' + Math.floor(Math.random() * 1000),
  type,
  title: '',
  subtitle: '',
  startDate: '',
  endDate: '',
  description: '',
  sortNo: undefined,
})

const addSection = (type) => {
  tData.sections.push(newSection(type))
}

const removeSection = (key) => {
  tData.sections = tData.sections.filter(s => s._key !== key)
}

const beforeUpload1 =(file)=> {
  const name = String(file.name || '').toLowerCase()
  const allowed = /\.(pdf|doc|docx|png|jpg|jpeg|gif|webp)$/i.test(name)
  if (!allowed) {
    message.error('简历附件仅支持 PDF、DOC、DOCX 或图片格式')
    return false
  }
  if (file.size > 50 * 1024 * 1024) {
    message.error('简历附件不能超过 50MB')
    return false
  }
  if (attachmentCount.value >= 3) {
    message.warning('每份简历最多上传 3 份附件')
    return false
  }
  tData.form.rawFiles.push(file)
  return false
}

const removeSelectedFile = (index) => {
  tData.form.rawFiles.splice(index, 1)
}

const removeAttachment = async (attachment) => {
  if (!tData.form.id || !attachment) return
  Modal.confirm({
    title: '删除这份附件？',
    content: '删除后无法恢复。',
    okText: '删除',
    cancelText: '取消',
    okButtonProps: {danger: true},
    onOk: async () => {
      try {
        await deleteAttachmentApi(tData.form.id, attachment.id)
        tData.form.attachments = tData.form.attachments.filter(item => item.id !== attachment.id)
        message.success('附件已删除')
      } catch (err) {
        message.error(err?.msg || '删除附件失败，请重试')
      }
    },
  })
}

const getDetail =()=> {
  loading.value = true
  let userId = userStore.user_id
  detailApi({userId: userId}).then(res => {
    if(res.data){
      const detail = res.data
      // 逐个赋值，保持 reactive 对象引用不变
      Object.keys(tData.form).forEach(key => {
        if (detail[key] !== undefined && detail[key] !== null) {
          tData.form[key] = detail[key]
        }
      })
      tData.sections = (detail.sections || []).map(section => ({
        ...section,
        _key: section.type + '-' + (section.id || Date.now() + '-' + Math.floor(Math.random() * 1000)),
      }))
      tData.form.attachments = detail.attachments || []
      tData.form.rawFiles = []
    }

    loading.value = false
    log.debug('简历详情加载完成 段落 %s 条', tData.sections.length)
  }).catch(err => {
    // 没有简历时后端会返回业务失败，属于首次填写的正常情况，用 warn 即可
    log.warn('简历详情加载失败（首次填写时属正常）：%s', err && err.msg)
    loading.value = false
  })
}
const submit =()=> {
  let formData = new FormData()
  let userId = userStore.user_id
  formData.append('userId', userId)

  if (tData.form.id) {
    formData.append('id', tData.form.id)
  }
  tData.form.rawFiles.forEach(file => formData.append('rawFiles', file))

  // 文本字段统一遍历提交（空串也提交，这样用户才能把填错的内容清空）
  const textFields = ['name', 'sex', 'birthday', 'education', 'school', 'email', 'mobile',
    'expectPosition', 'expectCity', 'expectSalary', 'workYears', 'advantage', 'skills']
  textFields.forEach(field => {
    if (tData.form[field] !== undefined && tData.form[field] !== null) {
      formData.append(field, tData.form[field])
    }
  })

  // 经历段落：multipart 表单没法直接绑定 List，序列化成 JSON 字符串交给后端解析。
  // 这里显式挑字段，把仅用于 v-for 的 _key 留在前端。
  const sections = tData.sections.map(item => ({
    type: item.type,
    title: item.title,
    subtitle: item.subtitle,
    startDate: item.startDate,
    endDate: item.endDate,
    description: item.description,
    sortNo: item.sortNo,
  }))
  formData.append('sectionsJson', JSON.stringify(sections))

  const request = tData.form.id ? updateApi : createApi
  log.info('保存简历 userId=%s 模式=%s 经历段落=%s 条',
    userId, tData.form.id ? '更新' : '新建', sections.length)
  request(formData).then(res => {
    message.success('保存成功')
    getDetail()
  }).catch(err => {
    log.error('简历保存失败 userId=%s : %s', userId, err && err.msg, err)
    message.error(err?.msg || '保存失败，请检查后重试')
  })
}

</script>

<style scoped lang="less">
input, textarea {
  border-style: none;
  outline: none;
  margin: 0;
  padding: 0;
  font-family: inherit;
}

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
    color: var(--text-1);
    font-weight: 600;
    font-size: 18px;
    line-height: 48px;
    height: 48px;
    margin-bottom: 4px;
    border-bottom: 1px solid var(--line);
  }

  .group-title {
    display: flex;
    -webkit-box-align: center;
    align-items: center;
    -webkit-box-pack: justify;
    justify-content: space-between;
    height: 40px;
    line-height: 40px;
    margin-top: 28px;
    color: #152844;
    font-size: 15px;
    font-weight: 600;
    border-bottom: 1px solid var(--line);

    .add-btn {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      height: 26px;
      padding: 0 12px;
      border: 1px solid var(--brand);
      border-radius: 13px;
      background: #fff;
      color: var(--brand);
      font-size: 12px;
      line-height: 1;
      white-space: nowrap;
      cursor: pointer;
      outline: none;

      &:hover {
        background: var(--brand-soft);
      }
    }
  }

  .section-empty {
    padding: 12px 0;
    color: #a1adc5;
    font-size: 13px;
    line-height: 20px;
  }

  .section-card {
    padding: 16px;
    margin-top: 12px;
    background: #f8fafb;
    border-radius: 10px;
    border: 1px solid var(--line);

    .row {
      display: flex;
      margin-bottom: 10px;

      &:last-child {
        margin-bottom: 0;
      }
    }

    .field {
      -webkit-box-flex: 1;
      flex: 1;
      margin-right: 12px;

      &:last-child {
        margin-right: 0;
      }
    }

    .field-btn {
      display: flex;
      -webkit-box-align: end;
      align-items: flex-end;
      padding-bottom: 8px;
    }

    .field-label {
      margin-bottom: 4px;
      color: #6f6f6f;
      font-size: 12px;
    }

    input,
    textarea {
      width: 100%;
      height: 36px;
      padding: 0 10px;
      border-radius: 4px;
      background: #fff;
      color: #152844;
      font-size: 13px;
    }

    textarea {
      height: 72px;
      padding: 8px 10px;
      line-height: 20px;
      resize: vertical;
    }

    .del-btn {
      color: #e0403c;
      font-size: 13px;
      cursor: pointer;
    }
  }

  .edit-view {
    .item {
      -webkit-box-align: center;
      align-items: center;
      margin: 24px 0;

      .label {
        width: 100px;
        color: #152844;
        font-weight: 600;
        font-size: 14px;
      }

      .right-box {
        -webkit-box-flex: 1;
        flex: 1;
      }

      .tip {
        color: #6f6f6f;
        font-size: 14px;
        height: 22px;
        line-height: 22px;
        margin: 0;
        width: 100%;
      }

      .tip-inline {
        margin-left: 10px;
        color: #6f6f6f;
        font-size: 13px;
      }

      .attachment-actions {
        display: flex;
        align-items: center;
        flex-wrap: wrap;
        gap: 10px;

        .tip-inline {
          margin-left: 0;
        }

        .attachment-support {
          color: #8792a3;
        }

        .attachment-filename {
          display: inline-flex;
          align-items: center;
          gap: 5px;
          max-width: 280px;
          padding: 6px 10px;
          border-radius: 6px;
          background: #f5f8fa;
          color: #596579;
          font-size: 13px;

          span {
            overflow: hidden;
            text-overflow: ellipsis;
            white-space: nowrap;
          }
        }

        .attachment-list {
          display: flex;
          flex: 1 1 100%;
          flex-direction: column;
          gap: 8px;
        }

        .attachment-item {
          display: flex;
          align-items: center;
          flex-wrap: wrap;
          gap: 8px;
        }

        .attachment-limit {
          flex-basis: 100%;
          color: #b7791f;
          font-size: 12px;
        }

        :deep(.remove-attachment-btn) {
          padding: 0 4px;
          color: #8b95a5;

          &:hover {
            color: #d35b58;
          }
        }

        :deep(.view-attachment-btn) {
          height: 32px;
          padding: 0 12px;
          border-color: #cde6e4;
          border-radius: 6px;
          color: #168b88;
          box-shadow: none;

          &:hover {
            border-color: #168b88;
            background: #f1fbfa;
            color: #117875;
          }
        }
      }

      .input-dom {
        width: min(400px, 100%);
      }

      .input-dom {
        background: #f7f9fb;
        border: 1px solid var(--line);
        border-radius: 8px;
        height: 40px;
        line-height: 40px;
        font-size: 14px;
        color: #152844;
        padding: 0 12px;
        transition: border-color .18s, box-shadow .18s;

        &:focus {
          border-color: var(--brand);
          box-shadow: 0 0 0 3px rgba(0, 166, 167, .12);
        }
      }

      .city-select {
        width: min(400px, 100%);
      }

      :deep(.city-select .ant-select-selector) {
        min-height: 40px;
        padding: 0 12px;
        display: flex;
        align-items: center;
        font-size: 14px;
        color: #152844;
        background: #f7f9fb;
        border: 1px solid var(--line);
        border-radius: 8px;
      }

      :deep(.city-select.ant-select-focused .ant-select-selector) {
        border-color: var(--brand);
        box-shadow: 0 0 0 3px rgba(0, 166, 167, .12);
      }

      .tip {
        font-size: 12px;
        line-height: 16px;
        color: #6f6f6f;
        min-height: 16px;
        margin-top: 4px;
      }

      .intro {
        resize: none;
        background: #f8fafb;
        width: 100%;
        padding: 8px 12px;
        height: 82px;
        line-height: 22px;
        font-size: 14px;
        color: #152844;
        border: 1px solid var(--line);
        border-radius: 8px;

        &:focus {
          border-color: var(--brand);
          box-shadow: 0 0 0 3px rgba(0, 166, 167, .12);
        }
      }
    }

    .save {
      background: var(--brand-gradient);
      border-radius: 32px;
      width: 96px;
      height: 32px;
      line-height: 32px;
      font-size: 14px;
      color: #fff;
      border: none;
      outline: none;
      cursor: pointer;
      transition: box-shadow .18s, transform .18s;

      &:hover {
        box-shadow: 0 5px 14px rgba(0, 166, 167, .22);
        transform: translateY(-1px);
      }
    }

    .mg {
      margin-left: 100px;
      margin-top: 32px;
    }
  }
}
@media (max-width: 640px) {
  .content-list .edit-view .item {
    align-items: flex-start;
    flex-direction: column;
    gap: 8px;
  }

  .content-list .edit-view .item .label {
    width: auto;
  }

  .content-list .edit-view .item .right-box {
    width: 100%;
    min-width: 0;
  }

  .content-list .edit-view .item .input-dom {
    width: 100%;
  }

  .content-list .edit-view .mg {
    margin-left: 0;
  }

  .content-list .section-card .row {
    flex-direction: column;
    gap: 10px;
  }

  .content-list .section-card .field {
    width: 100%;
    margin-right: 0;
  }

  .content-list .section-card .field-btn {
    padding-bottom: 0;
  }
}
</style>

<style lang="less">
.city-option {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;

  .city-province {
    font-size: 12px;
    color: #93a0b4;
  }
}
</style>
