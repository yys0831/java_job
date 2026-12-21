<template>
  <div class="search">
    <Header />
    <div class="search-content">
      <SearchContentView />
    </div>
    <Footer />
  </div>
</template>

<script setup>
import Header from '/@/views/index/components/header.vue'
import Footer from '/@/views/index/components/footer.vue'
import SearchContentView from '/@/views/index/components/search-content-view.vue'

</script>

<style scoped lang="less">

.search-content {
  // 不能限制宽度：search-content-view 内部自带 .search-bar(通栏) + .page-container(1200px)，
  // 外面再套 1100px 会把灰底压成一条窄带，下方露出大片白底。
  width: 100%;
}
</style>
