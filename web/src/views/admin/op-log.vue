<template>
  <div>
    <!--页面区域-->
    <div class="page-view">
      <div class="table-operations">
        <a-space>
          <a-input-search
              v-model:value="data.keyword"
              addon-before="关键词"
              placeholder="搜索接口、IP或操作人"
              enter-button="查询"
              @search="getDataList"
          />
          <a-button @click="getDataList">刷新</a-button>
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
      </a-table>
    </div>
  </div>
</template>

<script setup lang="ts">
import {createLogger} from '/@/utils/logger';
const log = createLogger('admin:op-log');

import { listOpLogListApi } from '/@/api/log';


const columns = reactive([
  {
    title: '序号',
    dataIndex: 'index',
    key: 'index',
    align: 'center'
  },
  {
    title: '请求方式',
    dataIndex: 'reMethod',
    key: 'reMethod',
    align: 'center'
  },
  {
    title: '请求URL',
    dataIndex: 'reUrl',
    key: 'reUrl',
    align: 'center'
  },
  {
    title: '操作人/结果',
    dataIndex: 'reContent',
    key: 'reContent',
    align: 'center',
    ellipsis: true,
  },
  {
    title: '操作IP',
    dataIndex: 'reIp',
    key: 'reIp',
    align: 'center'
  },
  {
    title: '操作时间',
    dataIndex: 'reTime',
    key: 'reTime',
    align: 'center'
  },
  {
    title: '耗时',
    dataIndex: 'accessTime',
    key: 'accessTime',
    align: 'center',
    customRender: ({ text }) => text ? text + 'ms' : '--',
  }
]);

// 页面数据
const data = reactive({
  dataList: [],
  loading: false,
  keyword: '',
  selectedRowKeys: [] as any[],
  pageSize: 10,
  page: 1,
});


onMounted(() => {
  getDataList();
});

const getDataList = () => {
  data.loading = true;
  listOpLogListApi({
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
};


const rowSelection = ref({
  onChange: (selectedRowKeys: (string | number)[], selectedRows: DataItem[]) => {
    log.debug(`selectedRowKeys: ${selectedRowKeys}`, 'selectedRows: ', selectedRows);
    data.selectedRowKeys = selectedRowKeys;
  },
});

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
</style>
