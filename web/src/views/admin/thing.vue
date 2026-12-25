<template>
  <div>
    <!--页面区域-->
    <div class="page-view">
      <div class="table-operations">
        <a-space>
          <a-button @click="handleBatchDelete">批量删除</a-button>
          <a-input-search addon-before="名称" enter-button @search="onSearch" @change="onSearchChange" />
        </a-space>
      </div>
      <a-table
          size="middle"
          rowKey="id"
          :loading="data.loading"
          :columns="columns"
          :data-source="data.dataList"
          :scroll="{ x: 'max-content' }"
          :row-selection="rowSelection"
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
              <a-popconfirm v-if="record.auditStatus !== 'APPROVED'" title="确定审核通过?" ok-text="通过" cancel-text="取消"
                            @confirm="handleAudit(record, 'APPROVED')">
                <a href="#">通过</a>
              </a-popconfirm>
              <template v-if="record.auditStatus !== 'APPROVED'">
                <a-divider type="vertical" />
              </template>
              <a-popconfirm v-if="record.auditStatus !== 'REJECTED'" title="确定驳回该岗位?" ok-text="驳回" cancel-text="取消"
                            @confirm="handleAudit(record, 'REJECTED')">
                <a href="#">驳回</a>
              </a-popconfirm>
              <template v-if="record.auditStatus !== 'REJECTED'">
                <a-divider type="vertical" />
              </template>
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
                  <a-select mode="multiple" placeholder="请选择" allowClear v-model:value="modal.form.tags">
                    <template v-for="item in modal.tagData">
                      <a-select-option :value="item.id">{{item.title}}</a-select-option>
                    </template>
                  </a-select>
                </a-form-item>
              </a-col>
              <a-col span="24">
                <a-form-item label="岗位图片">
                  <div class="cover-picker">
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
              <a-col span="12">
                <a-form-item label="状态" name="status">
                  <a-select placeholder="请选择" allowClear v-model:value="modal.form.status">
                    <a-select-option key="1" value="1">上架</a-select-option>
                    <a-select-option key="0" value="0">下架</a-select-option>
                  </a-select>
                </a-form-item>
              </a-col>
            </a-row>
          </a-form>
        </div>
      </a-modal>
    </div>
  </div>
</template>

<script setup lang="ts">
import {createLogger} from '/@/utils/logger';
const log = createLogger('admin:thing');

import { FormInstance, message, SelectProps } from 'ant-design-vue';
import { createApi, listApi, updateApi, deleteApi, auditApi } from '/@/api/thing';
import {listApi as listClassificationApi} from '/@/api/classification'
import {listApi as listTagApi} from '/@/api/tag'
import {listApi as listCompanyApi} from '/@/api/company'
import {BASE_URL} from "/@/store/constants";
import { FileImageOutlined } from '@ant-design/icons-vue';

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
    width: 240,
  },
]);
const beforeUpload = (file: File) => {
  // 改文件名
  const fileName = new Date().getTime().toString() + '.' + file.type.substring(6);
  const copyFile = new File([file], fileName);
  log.debug(copyFile);
  modal.form.imageFile = copyFile;
  // 本地即时预览
  if (localPreview.value) {
    URL.revokeObjectURL(localPreview.value);
  }
  localPreview.value = URL.createObjectURL(copyFile);
  return false;
};

// 文件列表
const fileList = ref<any[]>([]);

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
    tags: [],
    status: undefined,
    location: undefined,
    salary: undefined,
    workExpe: undefined,
    education: undefined,
    // ---- 岗位图片 ----
    // coverMode：logo=用岗位所属公司的 Logo / custom=自定义上传 / none=不显示图片
    coverMode: 'logo',
    cover: undefined,      // 提交给后端的封面文件名
    coverUrl: undefined,   // 编辑时回显用的完整地址
    imageFile: undefined,  // 自定义上传的文件
  },
  rules: {
    title: [{ required: true, message: '请输入名称', trigger: 'change' }],
    classificationId: [{ required: true, message: '请选择分类', trigger: 'change' }]
  },
});

const myform = ref<FormInstance>();

// 公司 id -> {title, cover}：管理员表单没有公司下拉，只能按岗位的 companyId 反查 Logo
const companyMap = ref<Record<string, any>>({});

// 当前编辑岗位所属公司的 Logo 文件名
const currentCompanyCover = computed(() => {
  const cid = modal.form.companyId;
  if (!cid) {
    return '';
  }
  const c = companyMap.value[String(cid)];
  return c ? (c.cover || '') : '';
});

// 图片预览地址：按当前模式算出该显示哪张图
const coverPreview = computed(() => {
  if (modal.form.coverMode === 'none') {
    return '';
  }
  if (modal.form.coverMode === 'custom') {
    return localPreview.value || modal.form.coverUrl || '';
  }
  return currentCompanyCover.value
      ? BASE_URL + '/api/staticfiles/image/' + currentCompanyCover.value
      : '';
});

const coverPreviewText = computed(() => (modal.form.coverMode === 'none' ? '不显示' : '无图'));

const coverTip = computed(() => {
  if (modal.form.coverMode === 'logo') {
    return currentCompanyCover.value
        ? '将使用该岗位所属公司的 Logo，无需上传图片。'
        : '该岗位未关联公司（或公司未设置 Logo），无法使用公司 Logo，请改用自定义上传。';
  }
  if (modal.form.coverMode === 'custom') {
    return '上传一张自定义图片（建议正方形，jpg/png，小于 1MB）。';
  }
  return '该岗位不展示图片，列表与详情页显示默认占位。';
});

/** 清掉本地 blob 预览，避免内存泄漏 */
const clearLocalPreview = () => {
  if (localPreview.value) {
    URL.revokeObjectURL(localPreview.value);
    localPreview.value = '';
  }
};

onMounted(() => {
  getDataList();
  getCDataList();
  getTagDataList();
  loadCompanies();
});

/** 拉一次公司列表缓存起来，供"使用公司 Logo"按 companyId 取图 */
const loadCompanies = () => {
  listCompanyApi().then((res) => {
    const map: Record<string, any> = {};
    (res.data || []).forEach((c: any) => {
      map[String(c.id)] = c;
    });
    companyMap.value = map;
  }).catch((err) => {
    log.debug('读取公司列表失败', err);
  });
};

const getDataList = () => {
  data.loading = true;
  listApi({
    keyword: data.keyword,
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
    modal.form.coverMode = 'none';
    modal.form.coverUrl = undefined;
  } else if (!cov || String(cov).indexOf('company-logo-') === 0) {
    modal.form.coverMode = 'logo';
    modal.form.coverUrl = undefined;
  } else {
    modal.form.coverMode = 'custom';
    modal.form.coverUrl = BASE_URL + '/api/staticfiles/image/' + cov;
  }
  modal.form.cover = undefined;
};

const handleAudit = (record: any, auditStatus: string) => {
  auditApi({id: record.id, auditStatus})
      .then((res) => {
        message.success(auditStatus === 'APPROVED' ? '审核通过' : '已驳回');
        getDataList();
      })
      .catch((err) => {
        message.error(err.msg || '操作失败');
      });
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

const handleOk = () => {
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
        if (modal.form.tags) {
          modal.form.tags.forEach(function (value) {
            if(value){
              formData.append('tags[]', value)
            }
          })
        }
        // 岗位图片：三种来源各走各的通道（与 my-thing-view.vue 逻辑一致）
        //   custom —— 上传文件（后端存入 upload/image 并把文件名写回 cover）
        //   logo   —— 直接传所属公司 Logo 的文件名，零上传
        //   none   —— 传哨兵值 'none'，前端据此只渲染默认占位
        // 自定义模式下未选新文件时不传任何封面字段，后端"空字段不更新"，原封面保持不变。
        if (modal.form.coverMode === 'none') {
          formData.append('cover', 'none')
        } else if (modal.form.coverMode === 'logo') {
          if (currentCompanyCover.value) {
            formData.append('cover', currentCompanyCover.value)
          }
        } else if (modal.form.imageFile) {
          formData.append('imageFile', modal.form.imageFile)
        }
        formData.append('description', modal.form.description || '')
        formData.append('price', modal.form.price || '')
        if (modal.form.repertory >= 0) {
          formData.append('repertory', modal.form.repertory)
        }
        if (modal.form.status) {
          formData.append('status', modal.form.status)
        }
        if (modal.form.location) {
          formData.append('location', modal.form.location)
        } if (modal.form.salary) {
          formData.append('salary', modal.form.salary)
        } if (modal.form.workExpe) {
          formData.append('workExpe', modal.form.workExpe)
        } if (modal.form.education) {
          formData.append('education', modal.form.education)
        }

        if (modal.editFlag) {
          updateApi(formData)
              .then((res) => {
                hideModal();
                getDataList();
              })
              .catch((err) => {
                log.debug(err);
                message.error(err.msg || '操作失败');
              });
        } else {
          createApi(formData)
              .then((res) => {
                hideModal();
                getDataList();
              })
              .catch((err) => {
                log.debug(err);
                message.error(err.msg || '操作失败');
              });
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
