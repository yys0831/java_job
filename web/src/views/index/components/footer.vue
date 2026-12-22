<template>
  <div class="footer-view">
    <div class="footer-inner">
      <div class="foot-link-box">
        <a class="foot-link" @click="$router.push({name:'portal'})">首页</a>
        <span class="link-split"></span>
        <a class="foot-link" @click="$router.push({name:'search', query:{keyword:''}})">全部职位</a>
        <span class="link-split"></span>
        <a href="/admin" class="foot-link" target="_blank">后台管理</a>
        <span class="link-split"></span>
        <a href="/api/doc.html" class="foot-link" target="_blank">接口文档</a>
      </div>
      <div class="footer-infos">
        本站为「基于 SpringBoot 的岗位智能推荐求职招聘系统」毕业设计作品，数据均为演示数据
      </div>
      <div class="address">2025-2026 © 智聘 ZhiPin · 岗位智能推荐系统 · All Rights Reserved</div>
    </div>
  </div>
</template>

<script>
export default {
  name: 'Footer',
  data () {
    return {}
  },
  methods: {}
}
</script>

<style scoped lang="less">
.footer-view {
  margin-top: 48px;
  padding: 28px 0 32px;
  background: #fff;
  border-top: 1px solid var(--line);
}

.footer-inner {
  width: min(1200px, calc(100% - 48px));
  margin: 0 auto;
  text-align: center;
}

.foot-link-box {
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 14px;

  .foot-link {
    margin: 0 14px;
    font-size: 13px;
    color: var(--text-2);
    cursor: pointer;

    &:hover {
      color: var(--brand);
    }
  }

  .link-split {
    width: 1px;
    height: 12px;
    background: var(--line);
  }
}

.footer-infos {
  font-size: 12px;
  line-height: 20px;
  color: var(--text-3);
}

.address {
  margin-top: 6px;
  font-size: 12px;
  line-height: 20px;
  color: var(--text-3);
}

@media (max-width: 600px) {
  .footer-view {
    margin-top: 32px;
    padding: 24px 0;
  }

  .footer-inner {
    width: calc(100% - 32px);
  }

  .foot-link-box {
    flex-wrap: wrap;
    row-gap: 10px;
  }

  .foot-link-box .foot-link {
    margin: 0 9px;
  }
}
</style>
