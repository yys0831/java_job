<template>
  <a-layout class="admin-shell">
    <a-layout-sider class="admin-sider" v-model:collapsed="collapsed" :trigger="null" collapsible :width="224">
      <div class="brand">
        <img class="brand-logo" :src="logo" alt="">
        <div class="brand-text" v-if="!collapsed">
          <div class="brand-title">求职招聘管理系统</div>
          <div class="brand-sub">后台管理</div>
        </div>
      </div>
      <div class="menu-scroll">
        <a-menu v-model:selectedKeys="selectedKeys" theme="light" mode="inline" @click="handleClick">
          <a-menu-item key="thing">
            <database-outlined/>
            <span>岗位管理</span>
          </a-menu-item>
          <a-menu-item key="resume">
            <database-outlined/>
            <span>简历管理</span>
          </a-menu-item>
          <a-menu-item key="user">
            <user-outlined/>
            <span>用户管理</span>
          </a-menu-item>
          <a-menu-item key="classification">
            <layout-outlined/>
            <span>分类管理</span>
          </a-menu-item>
          <a-menu-item key="tag">
            <tag-outlined/>
            <span>标签管理</span>
          </a-menu-item>
          <a-menu-item key="comment">
            <comment-outlined/>
            <span>评论管理</span>
          </a-menu-item>
          <a-sub-menu>
            <template #icon>
              <folder-outlined/>
            </template>
            <template #title>运营管理</template>
            <a-menu-item key="ad">
              <appstore-outlined/>
              <span>广告管理</span>
            </a-menu-item>
            <a-menu-item key="notice">
              <appstore-outlined/>
              <span>通知公告</span>
            </a-menu-item>
          </a-sub-menu>
          <a-sub-menu>
            <template #icon>
              <folder-outlined/>
            </template>
            <template #title>日志管理</template>
            <a-menu-item key="loginLog">
              <appstore-outlined/>
              <span>登录日志</span>
            </a-menu-item>
            <a-menu-item key="opLog">
              <appstore-outlined/>
              <span>操作日志</span>
            </a-menu-item>
            <a-menu-item key="errorLog">
              <appstore-outlined/>
              <span>错误日志</span>
            </a-menu-item>
          </a-sub-menu>
          <a-menu-item key="overview">
            <home-outlined/>
            <span>统计分析</span>
          </a-menu-item>
          <a-menu-item key="sysInfo">
            <info-circle-outlined/>
            <span>系统信息</span>
          </a-menu-item>
        </a-menu>
      </div>
    </a-layout-sider>
    <a-layout class="admin-main">
      <a-layout-header class="admin-header">
        <div class="header-left">
          <span class="collapse-btn" @click="collapsed = !collapsed">
            <menu-unfold-outlined v-if="collapsed"/>
            <menu-fold-outlined v-else/>
          </span>
          <span class="page-title">{{ currentTitle }}</span>
        </div>
        <div class="header-right">
          <a-button class="preview-btn" @click="handlePreview">前台预览</a-button>
          <div class="admin-chip">
            <span class="admin-avatar">{{ adminInitial }}</span>
            <span class="admin-name">{{ userStore.admin_user_name || '管理员' }}</span>
          </div>
          <button class="logout-btn" type="button" @click="handleLogout">退出登录</button>
        </div>
      </a-layout-header>
      <a-layout-content class="admin-content">
        <router-view/>
      </a-layout-content>
    </a-layout>
  </a-layout>
</template>
<script setup lang="ts">
import {createLogger} from '/@/utils/logger';
const log = createLogger('admin:main');

import {useRouter, useRoute} from 'vue-router'
import logo from '/@/assets/images/k-logo.png'

import {
  HomeOutlined,
  AppstoreOutlined,
  FolderOutlined,
  UserOutlined,
  CommentOutlined,
  InfoCircleOutlined,
  TagOutlined,
  LayoutOutlined,
  DatabaseOutlined,
  MenuFoldOutlined,
  MenuUnfoldOutlined
} from '@ant-design/icons-vue';

import {ref, computed} from 'vue';
import {useUserStore} from "/@/store";

const userStore = useUserStore();

const selectedKeys = ref<any[]>([])
const collapsed = ref<boolean>(false)

const router = useRouter()
const route = useRoute()

const routeTitles: Record<string, string> = {
  thing: '岗位管理',
  resume: '简历管理',
  user: '用户管理',
  classification: '分类管理',
  tag: '标签管理',
  comment: '评论管理',
  ad: '广告管理',
  notice: '通知公告',
  loginLog: '登录日志',
  opLog: '操作日志',
  errorLog: '错误日志',
  overview: '统计分析',
  sysInfo: '系统信息',
}

const currentTitle = computed(() => routeTitles[String(route.name || '')] || '后台管理')

const adminInitial = computed(() => {
  const name = String(userStore.admin_user_name || '管')
  return name.charAt(0).toUpperCase()
})

const handleClick = ({item, key, keyPath}) => {
  log.debug('点击路由===>', key)
  router.push({
    name: key,
  })
}

const handlePreview = ()=>{
  // 当前页面内跳转回前台，不再新开标签页
  router.push({name: 'index'})
}

onMounted(() => {
  log.debug('当前路由===>', route.name)
  selectedKeys.value = [route.name]
})


const handleLogout = () => {
  userStore.adminLogout().then(res => {
    // 退出后台后回到前台登录页，不再跳转到独立的后台登录页
    router.push({name: 'login'})
  })
}

</script>
<style lang="less">
.admin-shell {
  min-height: 100vh;
  background: #f4f7fb;

  // ==================== 侧边栏 ====================
  .admin-sider {
    background: #fff !important;
    border-right: 1px solid #edf1f7;
    box-shadow: 2px 0 12px rgba(15, 35, 55, .03);
    z-index: 3;

    .ant-layout-sider-children {
      display: flex;
      flex-direction: column;
      height: 100vh;
      position: sticky;
      top: 0;
    }
  }

  .brand {
    display: flex;
    align-items: center;
    gap: 12px;
    height: 64px;
    padding: 0 20px;
    flex: none;
    cursor: pointer;
    overflow: hidden;

    .brand-logo {
      flex: none;
      width: 34px;
      height: 34px;
      border-radius: 10px;
      object-fit: contain;
    }

    .brand-title {
      font-size: 15px;
      font-weight: 700;
      color: #14213d;
      letter-spacing: .3px;
      white-space: nowrap;
    }

    .brand-sub {
      margin-top: 2px;
      font-size: 11px;
      color: #93a0b4;
      letter-spacing: 1.5px;
    }
  }

  .menu-scroll {
    flex: 1;
    overflow-y: auto;
    padding: 6px 12px 16px;

    &::-webkit-scrollbar {
      width: 5px;
    }

    &::-webkit-scrollbar-thumb {
      background: rgba(15, 35, 55, .1);
      border-radius: 3px;
    }
  }

  .ant-menu {
    border-right: 0 !important;
    background: transparent !important;
    color: #4b5b70;

    .ant-menu-item,
    .ant-menu-submenu-title {
      width: auto !important;
      height: 42px;
      line-height: 42px;
      margin: 4px 0 !important;
      border-radius: 10px;
      font-size: 13.5px;
      color: #4b5b70;
      transition: background .18s, color .18s;

      .anticon {
        font-size: 16px;
      }

      &:hover {
        background: #f2f6fc !important;
        color: #1677ff !important;
      }
    }

    .ant-menu-item-selected {
      position: relative;
      background: #eaf3ff !important;
      color: #1677ff !important;
      font-weight: 600;

      &::before {
        content: '';
        position: absolute;
        left: 0;
        top: 11px;
        bottom: 11px;
        width: 3px;
        border-radius: 0 3px 3px 0;
        background: #1677ff;
      }
    }

    .ant-menu-submenu > .ant-menu {
      background: transparent !important;
      padding: 0;
    }

    .ant-menu-sub .ant-menu-item {
      height: 38px;
      line-height: 38px;
      padding-left: 46px !important;
      font-size: 13px;
    }
  }

  // ==================== 顶栏 ====================
  .admin-main {
    background: transparent;
    min-width: 0;
  }

  .admin-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    height: 64px;
    line-height: normal;
    padding: 0 24px;
    background: #fff;
    border-bottom: 1px solid #edf1f7;
    position: sticky;
    top: 0;
    z-index: 10;

    .header-left {
      display: flex;
      align-items: center;
      gap: 14px;
      min-width: 0;
    }

    .collapse-btn {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      width: 34px;
      height: 34px;
      border-radius: 9px;
      color: #5b6b80;
      font-size: 17px;
      cursor: pointer;
      transition: background .18s, color .18s;

      &:hover {
        background: #f2f6fc;
        color: #1677ff;
      }
    }

    .page-title {
      font-size: 17px;
      font-weight: 700;
      color: #14213d;
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }

    .header-right {
      display: flex;
      align-items: center;
      gap: 12px;
      flex: none;
    }

    .preview-btn {
      height: 34px;
      border-radius: 9px;
      border-color: #e2e8f0;
      color: #4b5b70;
      font-size: 13px;

      &:hover {
        border-color: #1677ff;
        color: #1677ff;
      }
    }

    .admin-chip {
      display: inline-flex;
      align-items: center;
      gap: 8px;
      height: 36px;
      padding: 0 12px 0 4px;
      border-radius: 18px;
      background: #f4f7fb;

      .admin-avatar {
        width: 28px;
        height: 28px;
        border-radius: 50%;
        background: linear-gradient(135deg, #1677ff, #3aa0ff);
        color: #fff;
        font-size: 13px;
        font-weight: 600;
        display: inline-flex;
        align-items: center;
        justify-content: center;
      }

      .admin-name {
        font-size: 13px;
        color: #334155;
      }
    }

    .logout-btn {
      height: 34px;
      padding: 0 14px;
      border-radius: 9px;
      border: 1px solid #e2e8f0;
      background: #fff;
      color: #5b6b80;
      font-size: 13px;
      cursor: pointer;
      transition: all .18s;

      &:hover {
        border-color: #ffb4b4;
        color: #e5484d;
        background: #fff7f7;
      }
    }
  }

  // ==================== 内容区 ====================
  .admin-content {
    margin: 0;
    padding: 20px 24px 28px;
    overflow-x: hidden;

    .page-view {
      min-height: calc(100vh - 112px);
      padding: 20px;
      background: #fff;
      border-radius: 14px;
      border: 1px solid #edf1f7;
      box-shadow: 0 6px 20px rgba(15, 35, 55, .04);
      box-sizing: border-box;
    }

    .table-operations {
      display: flex;
      justify-content: flex-end;
      align-items: center;
      margin-bottom: 16px;
      text-align: right;

      .ant-space {
        flex-wrap: wrap;
      }

      .ant-input-search {
        width: 300px;
      }

      .ant-input-group-addon {
        background: #f5f8fc;
        color: #5b6b80;
        border-color: #e5eaf2;
        border-radius: 9px 0 0 9px;
      }

      .ant-input {
        height: 34px;
        border-color: #e5eaf2;
      }

      .ant-input-search-button {
        height: 34px;
        border-radius: 0 9px 9px 0 !important;
      }

      .ant-btn {
        height: 34px;
        border-radius: 9px;
      }
    }

    .ant-table-wrapper {
      .ant-table {
        color: #334155;
        font-size: 13px;
      }

      .ant-table-thead > tr > th {
        background: #f7f9fc !important;
        color: #5b6b80;
        font-weight: 600;
        font-size: 12.5px;
        border-bottom: 1px solid #edf1f7 !important;
        padding: 11px 12px !important;
        white-space: nowrap;
      }

      .ant-table-tbody > tr > td {
        border-bottom: 1px solid #f2f5f9 !important;
        padding: 10px 12px !important;
      }

      .ant-table-tbody > tr:hover > td {
        background: #f8fbff !important;
      }

      .ant-table-tbody > tr.ant-table-row-selected > td {
        background: #f0f7ff !important;
      }

      .ant-tag {
        margin: 0;
        padding: 1px 8px;
        border-radius: 6px;
        font-size: 12px;
      }

      .ant-pagination {
        margin-top: 18px !important;
        justify-content: center;
      }

      .ant-pagination-item,
      .ant-pagination-prev,
      .ant-pagination-next {
        border-radius: 8px;
      }

      .ant-pagination-item-active {
        background: #1677ff;
        border-color: #1677ff;

        a {
          color: #fff !important;
        }
      }

      a {
        color: #1677ff;
      }
    }

    // 统计页的卡片统一圆角与边框
    .ant-card {
      border-radius: 14px;
      border: 1px solid #edf1f7;
      box-shadow: 0 6px 20px rgba(15, 35, 55, .04);

      .ant-card-head {
        border-bottom: 1px solid #f0f3f8;
        font-weight: 600;
      }
    }

    .ant-modal-content {
      border-radius: 14px;
      overflow: hidden;
    }

    .ant-modal-header {
      border-bottom: 1px solid #f0f3f8;
      padding-bottom: 12px;
    }

    .ant-modal-title {
      font-weight: 700;
      color: #14213d;
    }
  }
}
</style>
