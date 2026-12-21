<template>
  <div class="content-list">
    <div class="list-title">我的简历</div>
    <a-spin :spinning="loading" style="min-height: 200px;">
      <div class="list-content">
      <div class="edit-view">

        <!-- ==================== 基本信息 ==================== -->
        <div class="group-title">基本信息</div>
        <div class="item flex-view">
          <div class="label">头像</div>
          <div class="right-box avatar-box flex-view">
            <img :src="avatarUrl" class="avatar">
            <div class="change-tips flex-view">
                <a-upload
                  name="file"
                  accept="image/*"
                  :multiple="false"
                  :before-upload="beforeUpload"
                >
                  <label>点击更换头像</label>
                </a-upload>
              <p class="tip">图片格式支持 GIF、PNG、JPEG，尺寸不小于 200 PX，小于 4 MB</p>
            </div>
          </div>
        </div>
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
            <input type="text" v-model="tData.form.expectCity" placeholder="如：厦门" maxlength="64" class="input-dom web-input">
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
        <div class="group-title" v-for="group in sectionGroups" :key="group.type">
          <span>{{group.label}}</span>
          <button class="add-btn" @click="addSection(group.type)">+ 添加{{group.label}}</button>
        </div>
        <div class="section-list" v-for="group in sectionGroups" :key="'list-' + group.type">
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

        <!-- ==================== 简历附件 ==================== -->
        <div class="group-title">简历附件</div>
        <div class="item flex-view">
          <div class="label">简历附件</div>
          <div class="right-box" style="display: flex;flex-direction: row;align-items: center;">
            <a-upload
                name="file1"
                accept=".pdf,.doc,.docx,.png,.jpg,.jpeg,.gif,.webp"
                :multiple="false"
                :before-upload="beforeUpload1"
            >
              <a-button>
                <upload-outlined></upload-outlined>
                点击选择文件
              </a-button>
            </a-upload>
            <span class="tip-inline">（支持 pdf / doc / docx / 图片）</span>
            <span v-if="tData.form.rawFile" class="tip-inline">已选择：{{ tData.form.rawFile.name }}</span>
            <a v-if="tData.form.raw" href="#" @click.prevent="openCurrentAttachment" class="tip-inline">查看当前附件</a>
          </div>
        </div>

        <button class="save mg" @click="submit()">保存</button>
      </div>
    </div>
    </a-spin>
  </div>
</template>

<script setup>
import {message} from "ant-design-vue";
import {UploadOutlined} from '@ant-design/icons-vue';
import {
  detailApi, createApi, updateApi, downloadAttachmentApi
} from '/@/api/resume'
import {BASE_URL} from "/@/store/constants";
import {useUserStore} from "/@/store";
import AvatarIcon from '/@/assets/images/avatar.jpg'
import {createLogger} from '/@/utils/logger'

const log = createLogger('resume-edit')

const router = useRouter();
const userStore = useUserStore();

let loading = ref(false)

// 头像预览地址：选了新头像但还没点保存时，也能立刻看到效果
const avatarPreview = ref('')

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
    // 头像与附件（后端列名分别是 cover / raw）
    cover: '',
    raw: '',
    avatarFile: undefined,
    rawFile: undefined,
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

const avatarUrl = computed(() => {
  if (avatarPreview.value) {
    return avatarPreview.value
  }
  if (tData.form.cover) {
    return BASE_URL + '/api/staticfiles/resume-cover/' + tData.form.cover
  }
  return AvatarIcon
})

const openCurrentAttachment = async () => {
  if (!tData.form.id || !tData.form.raw) {
    message.warn('当前没有简历附件')
    return
  }
  const previewWindow = window.open('', '_blank')
  try {
    const file = await downloadAttachmentApi(tData.form.id)
    const url = URL.createObjectURL(file.blob)
    log.info('打开自己的简历附件 resumeId=%s', tData.form.id)
    if (previewWindow) {
      previewWindow.location.href = url
    } else {
      window.open(url, '_blank')
    }
    window.setTimeout(() => URL.revokeObjectURL(url), 60_000)
  } catch (err) {
    previewWindow?.close()
    log.warn('打开自己的简历附件失败 resumeId=%s : %s', tData.form.id, err && err.msg, err)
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

const beforeUpload =(file)=> {
  // 直接用原文件：后端按扩展名白名单校验，自己重命名反而容易把扩展名弄丢
  tData.form.avatarFile = file
  avatarPreview.value = URL.createObjectURL(file)
  return false
}

const beforeUpload1 =(file)=> {
  const name = String(file.name || '').toLowerCase()
  const allowed = /\.(pdf|doc|docx|png|jpg|jpeg|gif|webp)$/i.test(name)
  if (!allowed) {
    message.error('简历附件仅支持 PDF、DOC、DOCX 或图片格式')
    tData.form.rawFile = undefined
    return false
  }
  if (file.size > 50 * 1024 * 1024) {
    message.error('简历附件不能超过 50MB')
    tData.form.rawFile = undefined
    return false
  }
  tData.form.rawFile = file
  return false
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
      avatarPreview.value = ''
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
  if (tData.form.avatarFile) {
    formData.append('coverFile', tData.form.avatarFile)
  }
  if (tData.form.rawFile) {
    formData.append('rawFile', tData.form.rawFile)
  }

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
    color: #152844;
    font-weight: 600;
    font-size: 18px;
    line-height: 48px;
    height: 48px;
    margin-bottom: 4px;
    border-bottom: 1px solid #cedce4;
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
    border-bottom: 1px solid #cedce4;

    .add-btn {
      height: 26px;
      padding: 0 12px;
      border: 1px solid #4684e2;
      border-radius: 13px;
      background: #fff;
      color: #4684e2;
      font-size: 12px;
      cursor: pointer;
      outline: none;

      &:hover {
        background: #f2f7fe;
      }
    }
  }

  .section-empty {
    padding: 12px 0;
    color: #a1adc5;
    font-size: 13px;
  }

  .section-card {
    padding: 16px;
    margin-top: 12px;
    background: #f8fafb;
    border-radius: 4px;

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

      .avatar {
        width: 64px;
        height: 64px;
        border-radius: 50%;
        margin-right: 16px;
        object-fit: cover;
      }

      .change-tips {
        -webkit-box-align: center;
        align-items: center;
        -ms-flex-wrap: wrap;
        flex-wrap: wrap;
      }

      label {
        color: #4684e2;
        font-size: 14px;
        line-height: 22px;
        height: 22px;
        cursor: pointer;
        width: 100px;
        display: block;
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

      .input-dom {
        width: 400px;
      }

      .input-dom {
        background: #f8fafb;
        border-radius: 4px;
        height: 40px;
        line-height: 40px;
        font-size: 14px;
        color: #152844;
        padding: 0 12px;
      }

      .tip {
        font-size: 12px;
        line-height: 16px;
        color: #6f6f6f;
        height: 16px;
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
      }
    }

    .save {
      background: #4684e2;
      border-radius: 32px;
      width: 96px;
      height: 32px;
      line-height: 32px;
      font-size: 14px;
      color: #fff;
      border: none;
      outline: none;
      cursor: pointer;
    }

    .mg {
      margin-left: 100px;
      margin-top: 32px;
    }
  }
}
</style>
