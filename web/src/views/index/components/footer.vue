<template>
  <div class="footer-view">
    <div class="footer-inner">
      <div class="footer-main">
        <div class="footer-brand">
          <div class="brand-row" @click="$router.push({name:'portal'})">
            <div class="brand-logo">
              <svg viewBox="0 0 24 24" width="22" height="22" fill="none" aria-hidden="true">
                <rect x="4.9" y="9.4" width="14.2" height="9.4" rx="2.6" stroke="#fff" stroke-width="1.5"/>
                <path d="M9 9.4V7.5a1.9 1.9 0 0 1 1.9-1.9h2.2A1.9 1.9 0 0 1 15 7.5v1.9"
                      stroke="#fff" stroke-width="1.5" stroke-linecap="round"/>
                <path d="M18.4 3c.2 1.5 1.1 2.4 2.6 2.6-1.5.2-2.4 1.1-2.6 2.6-.2-1.5-1.1-2.4-2.6-2.6 1.5-.2 2.4-1.1 2.6-2.6Z"
                      fill="#fff"/>
              </svg>
            </div>
            <div class="brand-name">
              智聘
              <span>岗位智能推荐</span>
            </div>
          </div>
          <p class="brand-desc">AI 智能匹配，为每一位求职者推荐更合适的岗位，也为企业找到更合适的人才。</p>
        </div>

        <div class="footer-col">
          <h4>快速导航</h4>
          <a @click="$router.push({name:'portal'})">首页</a>
          <a @click="$router.push({name:'search', query:{keyword:''}})">全部职位</a>
          <a @click="$router.push({name:'resumeEditView'})">我的简历</a>
          <a @click="$router.push({name:'myPostView'})">投递记录</a>
        </div>

        <div class="footer-col">
          <h4>热门搜索</h4>
          <a @click="goSearch('Java')">Java 后端</a>
          <a @click="goSearch('前端')">前端开发</a>
          <a @click="goSearch('数据分析')">数据分析</a>
          <a @click="goSearch('测试')">测试工程师</a>
        </div>

        <div class="footer-col footer-about">
          <h4>关于本站</h4>
          <p>基于 SpringBoot + Vue3 的求职招聘系统</p>
          <p>核心特色：内容召回 + 协同过滤的岗位智能推荐</p>
          <p>本站数据均为演示数据，仅用于毕业设计展示</p>
        </div>
      </div>

      <div class="footer-bottom">
        <span>2026-2027 © 基于SpringBoot的求职招聘系统的设计与实现</span>
        <span class="footer-bottom-tip">毕业设计作品 · 仅供学习交流</span>
      </div>
    </div>
  </div>
</template>

<script>
export default {
  name: 'Footer',
  data () {
    return {}
  },
  methods: {
    goSearch (keyword) {
      this.$router.push({name: 'search', query: {keyword}})
    }
  }
}
</script>

<style scoped lang="less">
.footer-view {
  margin-top: 56px;
  padding: 44px 0 24px;
  background: linear-gradient(180deg, #f8fbfc 0%, #ffffff 100%);
  border-top: 1px solid var(--line);
}

.footer-inner {
  width: min(1200px, calc(100% - 48px));
  margin: 0 auto;
}

.footer-main {
  display: grid;
  grid-template-columns: 1.6fr 1fr 1fr 1.5fr;
  gap: 40px;
  padding-bottom: 32px;
}

.footer-brand {
  .brand-row {
    display: flex;
    align-items: center;
    cursor: pointer;
    width: fit-content;
  }

  .brand-logo {
    width: 36px;
    height: 36px;
    border-radius: 9px;
    background: var(--brand-gradient);
    display: flex;
    align-items: center;
    justify-content: center;
    margin-right: 10px;
    box-shadow: 0 3px 8px rgba(0, 166, 167, .28);
  }

  .brand-name {
    font-size: 19px;
    font-weight: 700;
    color: var(--text-1);
    letter-spacing: .5px;
    line-height: 20px;

    span {
      display: block;
      font-size: 11px;
      font-weight: 400;
      color: var(--text-3);
      letter-spacing: 0;
      margin-top: 2px;
    }
  }

  .brand-desc {
    margin: 16px 0 0;
    max-width: 300px;
    font-size: 13px;
    line-height: 24px;
    color: var(--text-2);
  }
}

.footer-col {
  h4 {
    margin: 2px 0 14px;
    font-size: 13px;
    font-weight: 600;
    color: var(--text-1);
  }

  a {
    display: block;
    width: fit-content;
    font-size: 13px;
    line-height: 30px;
    color: var(--text-2);
    cursor: pointer;
    transition: color .18s ease;

    &:hover {
      color: var(--brand);
    }
  }
}

.footer-about {
  p {
    margin: 0 0 8px;
    font-size: 13px;
    line-height: 22px;
    color: var(--text-2);
  }
}

.footer-bottom {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-top: 18px;
  border-top: 1px solid var(--line);
  font-size: 12px;
  line-height: 20px;
  color: var(--text-3);
}

@media (max-width: 900px) {
  .footer-main {
    grid-template-columns: 1fr 1fr;
    gap: 28px 32px;
  }

  .footer-brand {
    grid-column: 1 / -1;

    .brand-desc {
      max-width: none;
    }
  }
}

@media (max-width: 600px) {
  .footer-view {
    margin-top: 36px;
    padding: 32px 0 20px;
  }

  .footer-inner {
    width: calc(100% - 32px);
  }

  .footer-main {
    gap: 24px 20px;
  }

  .footer-bottom {
    flex-direction: column;
    align-items: flex-start;
    gap: 6px;
  }
}
</style>
