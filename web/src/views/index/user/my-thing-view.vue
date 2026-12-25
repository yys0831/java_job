<template>
  <div class="content-list">
<!--    <div class="list-title">岗位管理</div>-->
    <div>
      <!--页面区域-->
      <div class="page-view">
        <div v-if="companyLoaded && !companyReady" class="company-missing-banner">
          <div>当前账号还没有绑定企业资料，完善企业资料后才能发布岗位。</div>
          <a-button type="link" @click="goCompany">去完善企业资料</a-button>
        </div>
        <div class="table-operations">
          <a-space>
            <a-button type="primary" :disabled="companyLoaded && !companyReady" @click="handleAdd">新增岗位</a-button>
          </a-space>
        </div>
        <a-table
            size="middle"
            rowKey="id"
            :loading="data.loading"
            :columns="columns"
            :data-source="data.dataList"
            :scroll="{ x: 'max-content' }"
            :pagination="{
          size: 'default',
          current: data.page,
          pageSize: data.pageSize,
          onChange: (current) => (data.page = current),
          showSizeChanger: false,
          showTotal: (total) => `共${total}条数据`,
        }"
        >
          <template #bodyCell="{ text, record, index, column }">
            <template v-if="column.key === 'cover'">
              <img v-if="record.cover && record.cover !== 'none'"
                   :src="BASE_URL + '/api/staticfiles/image/' + record.cover"
                   class="table-cover" alt="">
              <span v-else class="table-cover table-cover--empty">
                {{ (record.companyTitle || record.title || '岗').charAt(0) }}
              </span>
            </template>
            <template v-if="column.key === 'audit'">
              <a-tag v-if="record.auditStatus === 'PENDING'" color="orange">待审核</a-tag>
              <a-tag v-else-if="record.auditStatus === 'REJECTED'" color="red">已驳回</a-tag>
              <a-tag v-else color="green">已通过</a-tag>
            </template>
            <template v-if="column.key === 'operation'">
            <span>
              <a @click="handleEdit(record)">编辑</a>
              <a-divider type="vertical" />
              <a-popconfirm title="确定删除?" ok-text="是" cancel-text="否" @confirm="confirmDelete(record)">
                <a href="#">删除</a>
              </a-popconfirm>
            </span>
            </template>
          </template>
        </a-table>
      </div>

      <!--弹窗区域-->
      <div>
        <a-modal
            :visible="modal.visile"
            :forceRender="true"
            :title="modal.title"
            width="880px"
            ok-text="确认"
            cancel-text="取消"
            @cancel="handleCancel"
            @ok="handleOk"
        >
          <div>
            <a-form ref="myform" :label-col="{ style: { width: '80px' } }" :model="modal.form" :rules="modal.rules">
              <a-row :gutter="24">
                <a-col span="24">
                  <a-form-item label="岗位名称" name="title">
                    <a-input placeholder="请输入" v-model:value="modal.form.title"></a-input>
                  </a-form-item>
                </a-col>
                <a-col span="12">
                  <a-form-item label="分类" name="classificationId">
                    <a-select placeholder="请选择"
                              allowClear
                              :options="modal.cData"
                              :field-names="{ label: 'title', value: 'id',}"
                              v-model:value="modal.form.classificationId">
                    </a-select>
                  </a-form-item>
                </a-col>
                <a-col span="12">
                  <a-form-item label="标签">
                    <a-select mode="multiple" placeholder="请选择" allowClear v-model:value="modal.form.tag">
                      <template v-for="item in modal.tagData">
                        <a-select-option :value="item.id">{{item.title}}</a-select-option>
                      </template>
                    </a-select>
                  </a-form-item>
                </a-col>
                <a-col span="24">
                  <a-form-item label="岗位图片">
                    <div class="cover-picker">
                      <!-- 图片来源三选一：用公司 Logo（免上传，默认）/ 自己上传 / 不显示 -->
                      <a-radio-group v-model:value="modal.form.coverMode" button-style="solid" size="small">
                        <a-radio-button value="logo">使用公司 Logo</a-radio-button>
                        <a-radio-button value="custom">自定义上传</a-radio-button>
                        <a-radio-button value="none">不显示图片</a-radio-button>
                      </a-radio-group>

                      <div class="cover-picker__row">
                        <div class="cover-picker__preview">
                          <img v-if="coverPreview" :src="coverPreview" alt="">
                          <span v-else>{{ coverPreviewText }}</span>
                        </div>
                        <div class="cover-picker__side">
                          <a-upload
                              v-if="modal.form.coverMode === 'custom'"
                              name="file"
                              accept="image/*"
                              :multiple="false"
                              :show-upload-list="false"
                              :before-upload="beforeUpload">
                            <a-button size="small">
                              <template #icon><file-image-outlined/></template>
                              选择本地图片
                            </a-button>
                          </a-upload>
                          <div class="cover-picker__tip">{{ coverTip }}</div>
                        </div>
                      </div>
                    </div>
                  </a-form-item>
                </a-col>
                <a-col span="24">
                  <a-form-item label="岗位简介">
                    <a-textarea placeholder="请输入" v-model:value="modal.form.description"></a-textarea>
                  </a-form-item>
                </a-col>
                <a-col span="12">
                  <a-form-item label="工作地点" >
                    <a-input placeholder="请输入" v-model:value="modal.form.location"></a-input>
                  </a-form-item>
                </a-col>
                <a-col span="12">
                  <a-form-item label="薪资" name="status">
                    <a-input placeholder="请输入" v-model:value="modal.form.salary"></a-input>
                  </a-form-item>
                </a-col>
                <a-col span="12">
                  <a-form-item label="学历要求" name="status">
                    <a-select placeholder="请选择" allowClear v-model:value="modal.form.education">
                      <a-select-option key="不限" value="不限">不限</a-select-option>
                      <a-select-option key="专科" value="专科">专科</a-select-option>
                      <a-select-option key="本科" value="本科">本科</a-select-option>
                      <a-select-option key="研究生" value="研究生">研究生</a-select-option>
                    </a-select>
                  </a-form-item>
                </a-col>
                <a-col span="12">
                  <a-form-item label="经验要求" name="status">
                    <a-select placeholder="请选择" allowClear v-model:value="modal.form.workExpe">
                      <a-select-option key="不限" value="不限">不限</a-select-option>
                      <a-select-option key="1-3年" value="1-3年">1-3年</a-select-option>
                      <a-select-option key="3-5年" value="3-5年">3-5年</a-select-option>
                      <a-select-option key="5年以上" value="5年以上">5年以上</a-select-option>
                    </a-select>
                  </a-form-item>
                </a-col>
<!--                <a-col span="12">-->
<!--                  <a-form-item label="状态" name="status">-->
<!--                    <a-select placeholder="请选择" allowClear v-model:value="modal.form.status">-->
<!--                      <a-select-option key="0" value="0">上架</a-select-option>-->
<!--                      <a-select-option key="1" value="1">下架</a-select-option>-->
<!--                    </a-select>-->
<!--                  </a-form-item>-->
<!--                </a-col>-->
              </a-row>
            </a-form>
          </div>
        </a-modal>
      </div>
    </div>
  </div>
</template>


<script setup lang="ts">
import {createLogger} from '/@/utils/logger';
const log = createLogger('index:user:my-thing-view');

import { FormInstance, message, SelectProps } from 'ant-design-vue';
import { createApi, listUserThingApi, updateApi, deleteApi } from '/@/api/thing';
import { listUserCompanyApi } from '/@/api/company';
import {listApi as listClassificationApi} from '/@/api/classification'
import {listApi as listTagApi} from '/@/api/tag'
import {BASE_URL} from "/@/store/constants";
import { FileImageOutlined } from '@ant-design/icons-vue';
import {useUserStore} from "/@/store";
const userStore = useUserStore();
const router = useRouter();


const columns = reactive([

  {
    title: '序号',
    dataIndex: 'index',
    key: 'index',
    width: 60
  },
  {
    title: '岗位名称',
    dataIndex: 'title',
    key: 'title'
  },
  {
    title: '图片',
    dataIndex: 'cover',
    key: 'cover',
    width: 76,
    align: 'center'
  },
  {
    title: '公司名称',
    dataIndex: 'companyTitle',
    key: 'companyTitle'
  },
  {
    title: '薪资水平',
    dataIndex: 'salary',
    key: 'salary'
  },
  {
    title: '岗位描述',
    dataIndex: 'description',
    key: 'description',
    customRender:  ({ text, record, index, column }) => text ? text.substring(0, 10) + '...' : '--'
  },
  {
    title: '学历要求',
    dataIndex: 'education',
    key: 'education'
  },
  {
    title: '经验要求',
    dataIndex: 'workExpe',
    key: 'workExpe'
  },
  {
    title: '工作地点',
    dataIndex: 'location',
    key: 'location'
  },
  {
    title: '审核状态',
    dataIndex: 'auditStatus',
    key: 'audit',
    align: 'center',
    width: 100
  },
  {
    title: '操作',
    dataIndex: 'action',
    key: 'operation',
    align: 'center',
    fixed: 'right',
    width: 140,
  },
]);

const beforeUpload = (file: File) => {
  // 改文件名
  const fileName = new Date().getTime().toString() + '.' + file.type.substring(6);
  const copyFile = new File([file], fileName);
  log.debug(copyFile);
  modal.form.imageFile = copyFile;
  // 本地即时预览（还没提交，先用 blob 地址显示选中的图）
  if (localPreview.value) {
    URL.revokeObjectURL(localPreview.value);
  }
  localPreview.value = URL.createObjectURL(copyFile);
  return false;
};

// 文件列表
const fileList = ref<any[]>([]);

// 本公司 Logo（"使用公司 Logo"模式直接复用，免上传）
const companyCover = ref('');
const companyName = ref('');
const companyReady = ref(false);
const companyLoaded = ref(false);
// 新选图片的本地 blob 预览地址
const localPreview = ref('');

// 页面数据
const data = reactive({
  dataList: [],
  loading: false,
  keyword: '',
  selectedRowKeys: [] as any[],
  pageSize: 10,
  page: 1,
});

// 弹窗数据源
const modal = reactive({
  visile: false,
  editFlag: false,
  title: '',
  cData: [],
  tagData: [{}],
  form: {
    id: undefined,
    title: undefined,
    classificationId: undefined,
    tag: [],
    status: undefined,
    location: undefined,
    salary: undefined,
    workExpe: undefined,
    education: undefined,
    // ---- 岗位图片 ----
    // coverMode：logo=用公司 Logo（默认） / custom=自定义上传 / none=不显示图片
    coverMode: 'logo',
    cover: undefined,      // 提交给后端的封面文件名
    coverUrl: undefined,   // 编辑时回显用的完整地址
    imageFile: undefined,  // 自定义上传的文件
  },
  rules: {
    title: [{ required: true, message: '请输入名称', trigger: 'change' }],
    classificationId: [{ required: true, message: '请选择分类', trigger: 'change' }],
  },
});

const myform = ref<FormInstance>();

// 图片预览地址：按当前选择模式算出该显示哪张图
const coverPreview = computed(() => {
  if (modal.form.coverMode === 'none') {
    return '';
  }
  if (modal.form.coverMode === 'custom') {
    return localPreview.value || modal.form.coverUrl || '';
  }
  // 公司 Logo 模式
  return companyCover.value ? BASE_URL + '/api/staticfiles/image/' + companyCover.value : '';
});

const coverPreviewText = computed(() => (modal.form.coverMode === 'none' ? '不显示' : '无图'));

const coverTip = computed(() => {
  if (modal.form.coverMode === 'logo') {
    return companyCover.value
        ? `将直接使用「${companyName.value || '本公司'}」的 Logo，无需上传图片。`
        : '尚未设置公司 Logo，请先到「公司资料」上传 Logo，或改用自定义上传。';
  }
  if (modal.form.coverMode === 'custom') {
    return '上传一张自定义图片（建议正方形，jpg/png，小于 1MB）。';
  }
  return '该岗位不展示图片，列表与详情页显示默认占位。';
});

onMounted(() => {
  getDataList();
  getCDataList();
  getTagDataList();
  loadCompany();
});

/** 读取当前 HR 所属公司信息，拿到 Logo 供"使用公司 Logo"复用 */
const loadCompany = () => {
  const userId = userStore.user_id;
  if (!userId) {
    return Promise.resolve();
  }
  return listUserCompanyApi({ userId: userId })
      .then((res) => {
        companyLoaded.value = true;
        if (res.data && res.data.length > 0) {
          companyReady.value = true;
          companyCover.value = res.data[0].cover || '';
          companyName.value = res.data[0].title || '';
        } else {
          companyReady.value = false;
        }
      })
      .catch((err) => {
        companyLoaded.value = true;
        companyReady.value = false;
        log.debug('读取公司信息失败', err);
      });
};

const getDataList = () => {
  data.loading = true;

  let userId = userStore.user_id
  listUserThingApi({
    userId: userId,
  })
      .then((res) => {
        data.loading = false;
        log.debug(res);
        res.data.forEach((item: any, index: any) => {
          item.index = index + 1;
        });
        data.dataList = res.data;
      })
      .catch((err) => {
        data.loading = false;
        log.debug(err);
      });
}

const getCDataList = () => {
  listClassificationApi({}).then(res => {
    modal.cData = res.data
  })
}
const getTagDataList = ()=> {
  listTagApi({}).then(res => {
    res.data.forEach((item, index) => {
      item.index = index + 1
    })
    modal.tagData = res.data
  })
}

const onSearchChange = (e: Event) => {
  data.keyword = e?.target?.value;
  log.debug(data.keyword);
};

const onSearch = () => {
  getDataList();
};

const rowSelection = ref({
  onChange: (selectedRowKeys: (string | number)[], selectedRows: DataItem[]) => {
    log.debug(`selectedRowKeys: ${selectedRowKeys}`, 'selectedRows: ', selectedRows);
    data.selectedRowKeys = selectedRowKeys;
  },
});

const handleAdd = () => {
  if (companyLoaded.value && !companyReady.value) {
    message.warn('请先完善企业资料');
    goCompany();
    return;
  }
  resetModal();
  modal.visile = true;
  modal.editFlag = false;
  modal.title = '新增';
  // 重置
  for (const key in modal.form) {
    modal.form[key] = undefined;
  }
  // 默认「使用公司 Logo」——不用找图、不用上传，发布最快
  modal.form.coverMode = 'logo';
  modal.form.cover = undefined;
  modal.form.coverUrl = undefined;
  modal.form.imageFile = undefined;
  clearLocalPreview();
};

const goCompany = () => {
  router.push({name: 'myCompanyView'});
};
const handleEdit = (record: any) => {
  resetModal();
  modal.visile = true;
  modal.editFlag = true;
  modal.title = '编辑';
  // 重置
  for (const key in modal.form) {
    modal.form[key] = undefined;
  }
  for (const key in record) {
    if(record[key]) {
      modal.form[key] = record[key];
    }
  }
  // 还原「岗位图片」的选择状态
  const cov = record.cover;
  modal.form.imageFile = undefined;
  clearLocalPreview();
  if (cov === 'none') {
    // 显式选择了不显示
    modal.form.coverMode = 'none';
    modal.form.coverUrl = undefined;
  } else if (!cov || String(cov).indexOf('company-logo-') === 0) {
    // 没有图、或用的就是批量兜底的公司 Logo
    modal.form.coverMode = 'logo';
    modal.form.coverUrl = undefined;
  } else {
    // 自己上传过的图
    modal.form.coverMode = 'custom';
    modal.form.coverUrl = BASE_URL + '/api/staticfiles/image/' + cov;
  }
  modal.form.cover = undefined;
};

/** 清掉本地 blob 预览，避免内存泄漏 */
const clearLocalPreview = () => {
  if (localPreview.value) {
    URL.revokeObjectURL(localPreview.value);
    localPreview.value = '';
  }
};

const confirmDelete = (record: any) => {
  log.debug('delete', record);
  deleteApi({ ids: record.id })
      .then((res) => {
        getDataList();
      })
      .catch((err) => {
        message.error(err.msg || '操作失败');
      });
};

const handleBatchDelete = () => {
  log.debug(data.selectedRowKeys);
  if (data.selectedRowKeys.length <= 0) {
    log.debug('hello');
    message.warn('请勾选删除项');
    return;
  }
  deleteApi({ ids: data.selectedRowKeys.join(',') })
      .then((res) => {
        message.success('删除成功');
        data.selectedRowKeys = [];
        getDataList();
      })
      .catch((err) => {
        message.error(err.msg || '操作失败');
      });
};

const handleOk = async () => {
  // 「使用公司 Logo」模式下若还没拿到公司 Logo（例如页面刚打开就提交），先补拉一次
  if (modal.form.coverMode === 'logo' && !companyCover.value) {
    await loadCompany();
  }
  myform.value
      ?.validate()
      .then(() => {
        const formData = new FormData();
        if(modal.editFlag) {
          formData.append('id', modal.form.id)
        }
        formData.append('title', modal.form.title)
        if (modal.form.classificationId) {
          formData.append('classificationId', modal.form.classificationId)
        }
        if (modal.form.tag) {
          modal.form.tag.forEach(function (value) {
            if(value){
              formData.append('tags[]', value)
            }
          })
        }

        let userId = userStore.user_id
        formData.append('userId', userId || '')

        formData.append('description', modal.form.description || '')

        // if (modal.form.status) {
        //   formData.append('status', modal.form.status)
        // }
        formData.append('status', '1')

        if (modal.form.location) {
          formData.append('location', modal.form.location)
        } if (modal.form.salary) {
          formData.append('salary', modal.form.salary)
        } if (modal.form.workExpe) {
          formData.append('workExpe', modal.form.workExpe)
        } if (modal.form.education) {
          formData.append('education', modal.form.education)
        }

        // 岗位图片：三种来源各走各的通道
        //   custom —— 上传文件（后端存到 upload/image 并写回 cover）
        //   logo   —— 直接传公司 Logo 的文件名，后端原样入库，零上传
        //   none   —— 传哨兵值 'none'，前端据此只渲染默认占位
        // 自定义模式下若没选新文件（编辑时未改动图片），则一个都不传，
        // 后端按"字段为空不更新"处理，原有封面保持不变。
        if (modal.form.coverMode === 'none') {
          formData.append('cover', 'none')
        } else if (modal.form.coverMode === 'logo') {
          if (companyCover.value) {
            formData.append('cover', companyCover.value)
          }
        } else if (modal.form.imageFile) {
          formData.append('imageFile', modal.form.imageFile)
        }

        if (modal.editFlag) {
          updateApi(formData)
              .then((res) => {
                hideModal();
                message.success('已提交，等待管理员重新审核');
                getDataList();
              })
              .catch((err) => {
                log.debug(err);
                message.error(err.msg || '操作失败');
              });
        } else {
          listUserCompanyApi({userId:userId}).then(res => {
            if(res.data.length>0){
              formData.append("companyId", res.data[0].id)
              createApi(formData)
                  .then((res) => {
                    hideModal();
                    message.success('提交成功，等待管理员审核');
                    getDataList();
                  })
                  .catch((err) => {
                    log.debug(err);
                    message.error(err.msg || '操作失败');
                  });
            }else {
              message.warn("请完善公司资料")
            }

          }).catch(err=>{

          })

        }
      })
      .catch((err) => {
        log.debug('不能为空');
      });
};

const handleCancel = () => {
  hideModal();
};

// 恢复表单初始状态
const resetModal = () => {
  myform.value?.resetFields();
  fileList.value = []
};

// 关闭弹窗
const hideModal = () => {
  modal.visile = false;
};
</script>

<style scoped lang="less">

.list-title {
  color: #152844;
  font-weight: 600;
  font-size: 18px;
  line-height: 24px;
  height: 24px;
  margin-bottom: 4px;
}

.page-view {
  min-height: 100%;
  background: #fff;
  padding: 24px;
  display: flex;
  flex-direction: column;
}

.table-operations {
  margin-bottom: 16px;
  text-align: right;
}

.table-operations > button {
  margin-right: 8px;
}

.company-missing-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 14px;
  margin-bottom: 14px;
  border: 1px solid #ffe7ba;
  border-radius: 6px;
  background: #fffbe6;
  color: #8c6d1f;
  font-size: 13px;
}

/* ---- 岗位管理表格里的缩略图 ---- */
.table-cover {
  width: 40px;
  height: 40px;
  border-radius: 8px;
  object-fit: cover;
  display: block;
  margin: 0 auto;
}

.table-cover--empty {
  display: flex;
  align-items: center;
  justify-content: center;
  background: #eef3f4;
  color: #00a6a7;
  font-size: 15px;
  font-weight: 700;
}

/* ---- 岗位图片选择器 ---- */
.cover-picker__row {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  margin-top: 10px;
}

.cover-picker__preview {
  flex: 0 0 64px;
  width: 64px;
  height: 64px;
  border-radius: 10px;
  background: #f2f5f7;
  border: 1px dashed #d6dde3;
  color: #9aa7b2;
  font-size: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
}

.cover-picker__preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.cover-picker__side {
  flex: 1;
  min-width: 0;
}

.cover-picker__tip {
  margin-top: 8px;
  color: #8c9aa6;
  font-size: 12px;
  line-height: 18px;
}
</style>
