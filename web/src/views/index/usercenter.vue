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
}

.user-center {
  max-width: 1200px;
  min-width: 800px;
  margin: 80px auto;
}

.back-button {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 12px;
  padding: 7px 12px;
  border: 1px solid #cedce4;
  border-radius: 4px;
  background: #fff;
  color: #152844;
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
  .user-content-left {
  }
  .user-content-right{
     flex: 1;
    padding-right: 20px;
  }

}
</style>
