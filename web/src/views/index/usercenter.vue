<template>
  <div class="user">

    <Header />

    <div class="user-center">
      <button class="back-button" type="button" @click="goBack">
        <arrow-left-outlined />
        返回
      </button>
      <div class="user-content">
        <div class="user-content-left">
          <MineInfosView />
        </div>
        <div class="user-content-right">
          <router-view />
        </div>
      </div>
    </div>

    <Footer />

  </div>
</template>
<script>
import { ArrowLeftOutlined } from '@ant-design/icons-vue'
import { useRouter } from 'vue-router'
import Header from '/@/views/index/components/header.vue'
import Footer from '/@/views/index/components/footer.vue'
import MineInfosView from '/@/views/index/user/mine-infos-view.vue'

export default {
  components: {
    ArrowLeftOutlined,
    MineInfosView,
    Footer,
    Header
  },
  setup () {
    const router = useRouter()
    const goBack = () => {
      if (router.options.history.state.back) {
        router.back()
      } else {
        router.push({ name: 'portal' })
      }
    }
    return { goBack }
  }
}
</script>
<style scoped lang="less">

.user {
  display: block;
  min-height: 100vh;
  background: var(--page-bg);
}

.user-center {
  width: min(1200px, calc(100% - 48px));
  margin: 88px auto 48px;
}

.back-button {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 12px;
  padding: 7px 12px;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: #fff;
  color: var(--text-2);
  font-size: 14px;
  cursor: pointer;

  &:hover {
    border-color: #0aa6a6;
    color: #0a9999;
  }
}

.user-content {
  display: flex;
  flex-direction: row;
  gap: 20px;
  align-items: flex-start;

  .user-content-left {
    flex: 0 0 235px;
  }

  .user-content-right{
    flex: 1;
    min-width: 0;
    padding: 20px 24px 28px;
    border: 1px solid var(--line);
    border-radius: var(--radius);
    background: #fff;
    box-shadow: var(--shadow-card);
  }
}

@media (max-width: 820px) {
  .user-center {
    width: calc(100% - 32px);
    margin-top: 76px;
  }

  .user-content {
    flex-direction: column;
  }

  .user-content-left, .user-content-right {
    width: 100%;
    flex-basis: auto !important;
  }

  .user-content .user-content-right {
    padding: 16px 18px 24px;
  }
}
</style>
