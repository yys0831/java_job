<template>
  <div class="home">

    <!-- ============ 顶部搜索区 ============ -->
    <section class="hero">
      <div class="hero-inner">
        <div class="hero-main">
          <h1 class="hero-title">好工作，任你挑</h1>
          <p class="hero-sub">智能匹配 · 为每一位求职者推荐最合适的岗位</p>

          <div class="hero-search">
            <a-select v-model:value="filter.city" class="city-select" :bordered="false"
                      show-search :options="cityOptions" :filter-option="filterCityOption"
                      :dropdownMatchSelectWidth="false">
            </a-select>
            <span class="divider"></span>
            <input class="hero-input" v-model="filter.keyword" placeholder="搜索职位名称、公司或技能，如：Java 后端"
                   @keyup.enter="doSearch"/>
            <button class="hero-btn" @click="doSearch">搜索</button>
          </div>

          <div class="hot-words">
            <span class="label">热门搜索</span>
            <a v-for="w in hotWords" :key="w" @click="doSearchWord(w)">{{ w }}</a>
          </div>
        </div>

        <!-- 右侧特性说明：填充英雄区右侧留白，让首屏信息更完整 -->
        <ul class="hero-aside">
          <li>
            <span class="dot"></span>
            <div>
              <b>智能匹配</b>
              <em>技能、简历与行为三路召回排序</em>
            </div>
          </li>
          <li>
            <span class="dot"></span>
            <div>
              <b>在线简历</b>
              <em>投递后招聘方即可查看在线简历</em>
            </div>
          </li>
          <li>
            <span class="dot"></span>
            <div>
              <b>即时沟通</b>
              <em>站内直聊，简历附件按需分享</em>
            </div>
          </li>
        </ul>
      </div>
      <div class="hero-deco deco-1"></div>
      <div class="hero-deco deco-2"></div>
    </section>

    <!-- ============ 主体 ============ -->
    <div class="home-main">

      <!-- 左侧筛选 -->
      <aside class="side">
        <div class="side-panel">
          <h4>岗位分类</h4>
          <ul class="cate-list">
            <li v-for="c in side.cData" :key="c.key"
                :class="{ active: side.selectedKey === c.key }"
                @click="selectCategory(c.key)">
              {{ c.title }}
            </li>
          </ul>
        </div>
        <div class="side-panel">
          <h4>热门技能</h4>
          <div class="tag-view">
            <span class="tag" v-for="t in side.tagData" :key="t.id"
                  :class="{ 'tag-select': side.selectTagId === t.id }"
                  @click="clickTag(t.id)">{{ t.title }}</span>
          </div>
        </div>
      </aside>

      <!-- 右侧职位列表 -->
      <main class="main">
        <div class="tab-bar">
          <span v-for="(tab, index) in tabs" :key="tab"
                :class="{ active: filter.tabIndex === index }"
                @click="selectTab(index)">
            {{ tab }}
            <em v-if="index === 2" class="tab-dot"></em>
          </span>
        </div>

        <div v-if="filter.tabIndex === 2" class="recommend-tip">
          <template v-if="userStore.user_token">
            已根据你的<strong>技能标签、在线简历</strong>与<strong>投递 / 收藏行为</strong>生成个性化推荐
          </template>
          <template v-else>
            当前为热门推荐，<a @click="$router.push({name:'login'})">登录</a>后可获得基于你技能与行为的精准匹配
          </template>
        </div>

        <a-spin :spinning="filter.loading">
          <div class="job-list">
            <div class="job-card" v-for="item in filter.pageData" :key="item.id" @click="handleDetail(item)">
              <div class="match-badge" v-if="filter.tabIndex === 2 && item.matchPercent">
                推荐指数 {{ item.matchPercent }}%
              </div>
              <div class="job-card__logo">
                <img v-if="item.cover" :src="item.cover" alt="">
                <span v-else>{{ (item.companyTitle || '企').charAt(0) }}</span>
              </div>
              <div class="job-card__body">
                <div class="job-card__head">
                  <div class="job-card__title">{{ item.title }}</div>
                  <div class="job-card__salary">{{ item.salary }}</div>
                </div>
                <div class="job-card__company">
                  {{ item.companyTitle || '未知企业' }}
                </div>
                <div class="job-card__tags">
                  <span>{{ item.location }}</span>
                  <span>{{ item.workExpe }}</span>
                  <span>{{ item.education }}</span>
                </div>
                <div class="job-card__skills" v-if="item.tagTitles && item.tagTitles.length">
                  <span v-for="t in item.tagTitles" :key="t">{{ t }}</span>
                </div>
                <div class="job-card__reason" v-if="filter.tabIndex === 2 && item.reason">
                  <span class="reason-mark">✦</span> 推荐理由：{{ item.reason }}
                </div>
              </div>
            </div>

            <div v-if="filter.pageData.length === 0 && !filter.loading" class="empty-box">
              暂无符合条件的岗位
            </div>
          </div>
        </a-spin>

        <div class="page-view job-pagination">
          <a-pagination v-model:value="filter.page" @change="changePage"
                        :hideOnSinglePage="true" :defaultPageSize="filter.pageSize"
                        :total="filter.total" :showSizeChanger="false"
                        :showTotal="showTotal"/>
        </div>
      </main>
    </div>
  </div>
</template>

<script setup>
import {createLogger} from '/@/utils/logger';
const log = createLogger('index:components:content');

import {listApi as listClassificationList} from '/@/api/classification'
import {listApi as listTagList} from '/@/api/tag'
import {listApi as listThingList} from '/@/api/thing'
import {recommendApi} from '/@/api/recommend'
import {BASE_URL} from "/@/store/constants";
import {useUserStore} from "/@/store";
import {CITY_OPTIONS, filterCity} from '/@/utils/cities'

const userStore = useUserStore()
const router = useRouter();

const tabs = ['最新职位', '最热职位', '为你推荐']

// 地区下拉：支持中文 / 拼音 / 首字母搜索，选项与简历的期望城市保持一致
const cityOptions = [
  {value: '全国', label: '全国', province: '', pinyin: 'quanguo qg'},
  ...CITY_OPTIONS,
]
const filterCityOption = (input, option) => {
  const keyword = (input || '').trim().toLowerCase()
  if (!keyword) return true
  if (option?.value === '全国') {
    return '全国'.includes(input) || 'quanguo'.includes(keyword) || 'qg'.includes(keyword)
  }
  return filterCity(input, option)
}
// 热门搜索词：覆盖站内主要行业，点任意一个都能搜到结果
const hotWords = ['Java', '前端', '护士', '会计', '机械', '销售', '酒店', '电商']

const filter = reactive({
  keyword: '',
  city: '全国',
  tabIndex: 0,
  loading: false,

  // 后端返回的全量数据（已按当前 tab 排序）
  allData: [],
  // 追加了城市过滤后的数据
  filtered: [],
  pageData: [],

  page: 1,
  total: 0,
  pageSize: 12,
})

const side = reactive({
  cData: [],
  selectedKey: '-1',
  tagData: [],
  selectTagId: -1,
})

onMounted(() => {
  initSide()
  getThingList({})
})

const initSide = () => {
  side.cData = [{key: '-1', title: '全部'}]
  listClassificationList().then(res => {
    res.data.forEach(item => {
      side.cData.push({key: String(item.id), title: item.title})
    })
  })
  listTagList().then(res => {
    side.tagData = res.data
  })
}

const selectCategory = (key) => {
  side.selectedKey = key
  side.selectTagId = -1
  reload()
}

const clickTag = (id) => {
  side.selectTagId = side.selectTagId === id ? -1 : id
  side.selectedKey = '-1'
  reload()
}

const selectTab = (index) => {
  filter.tabIndex = index
  reload()
}

/** 按当前筛选条件重新请求数据 */
const reload = () => {
  const data = {}
  if (side.selectTagId !== -1) {
    data.tag = side.selectTagId
  } else if (side.selectedKey !== '-1') {
    data.c = side.selectedKey
  }
  data.sort = filter.tabIndex === 0 ? 'recent' : filter.tabIndex === 1 ? 'hot' : 'recommend'
  getThingList(data)
}

const doSearch = () => {
  const kw = (filter.keyword || '').trim()
  // 路由内跳转（不开新标签、不整页重载）
  const searchQuery = {keyword: kw}
  if (filter.city && filter.city !== '全国') {
    searchQuery.city = filter.city
  }
  router.push({name: 'search', query: searchQuery})
}
const doSearchWord = (w) => {
  filter.keyword = w
  doSearch()
}

const handleDetail = (item) => {
  // 路由内跳转，避免新标签整页重载
  router.push({name: 'detail', query: {id: item.id}})
}

const changePage = (page) => {
  filter.page = page
  const start = (page - 1) * filter.pageSize
  filter.pageData = filter.filtered.slice(start, start + filter.pageSize)
}

const getThingList = (data) => {
  filter.loading = true
  const isRecommend = filter.tabIndex === 2

  // 「为你推荐」走智能推荐接口：三路召回（CB + Item-CF + 热度）加权融合
  const req = isRecommend
      ? recommendApi({
        userId: userStore.user_id || undefined,
        token: userStore.user_token || undefined,
        size: 100,
      })
      : listThingList(data)

  req.then(res => {
    filter.loading = false
    let list = res.data || []
    // 推荐接口给的是全量打分结果，这里按左侧筛选条件做二次过滤
    if (isRecommend) {
      if (side.selectTagId !== -1) {
        list = list.filter(i => (i.tags || []).indexOf(side.selectTagId) > -1)
      } else if (side.selectedKey !== '-1') {
        list = list.filter(i => String(i.classificationId) === String(side.selectedKey))
      }
    }
    list.forEach(item => {
      // 有封面才拼静态资源地址；哨兵值 'none'（岗位选择"不显示图片"）置空，
      // 交给模板的 v-if 走"公司首字"占位分支，避免请求不存在的图片
      if (item.cover && item.cover !== 'none') {
        item.cover = BASE_URL + '/api/staticfiles/image/' + item.cover
      } else {
        item.cover = ''
      }
    })
    filter.allData = list
    applyCityFilter()
  }).catch(err => {
    log.debug(err)
    filter.loading = false
  })
}

/** 城市在前端做二次过滤（后端未提供按城市检索的接口） */
const applyCityFilter = () => {
  if (!filter.city || filter.city === '全国') {
    filter.filtered = filter.allData
  } else {
    filter.filtered = filter.allData.filter(item =>
        (item.location || '').indexOf(filter.city) > -1)
  }
  filter.total = filter.filtered.length
  changePage(1)
}

watch(() => filter.city, () => applyCityFilter())

const showTotal = (total) => `共 ${total} 个职位`
</script>

<style scoped lang="less">
.home {
  padding-top: 64px;
  background: var(--page-bg);
  min-height: 100vh;
}

// ================= Hero =================
.hero {
  position: relative;
  overflow: hidden;
  background: var(--brand-gradient);
  padding: 52px 0 58px;
}

.hero-inner {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 48px;
  width: min(1200px, calc(100% - 48px));
  margin: 0 auto;
}

.hero-main {
  flex: 1;
  min-width: 0;
}

/* 英雄区右侧特性卡片：半透明玻璃质感，与渐变底色叠加 */
.hero-aside {
  flex: 0 0 300px;
  display: flex;
  flex-direction: column;
  gap: 16px;
  margin: 0;
  padding: 22px 24px;
  list-style: none;
  border: 1px solid rgba(255, 255, 255, .28);
  border-radius: 18px;
  background: rgba(255, 255, 255, .12);
  backdrop-filter: blur(6px);

  li {
    display: flex;
    align-items: flex-start;
    gap: 10px;

    .dot {
      flex: none;
      width: 7px;
      height: 7px;
      margin-top: 7px;
      border-radius: 50%;
      background: #fff;
      box-shadow: 0 0 0 4px rgba(255, 255, 255, .18);
    }

    b {
      display: block;
      font-size: 14px;
      font-weight: 600;
      color: #fff;
      line-height: 20px;
    }

    em {
      display: block;
      margin-top: 2px;
      font-size: 12px;
      font-style: normal;
      line-height: 18px;
      color: rgba(255, 255, 255, .82);
    }
  }
}

.hero-title {
  margin: 0 0 8px;
  font-size: 36px;
  font-weight: 700;
  color: #fff;
  letter-spacing: 1px;
}

.hero-sub {
  margin: 0 0 26px;
  font-size: 14px;
  color: rgba(255, 255, 255, .86);
}

.hero-search {
  display: flex;
  align-items: center;
  width: 680px;
  height: 52px;
  padding: 0 6px 0 6px;
  background: #fff;
  border-radius: 16px;
  box-shadow: 0 14px 32px rgba(0, 72, 78, .2);

  .city-select {
    width: 106px;
    margin-right: 2px;

    :deep(.ant-select-selector) {
      border-radius: 12px !important;
      box-shadow: none !important;
      background: transparent !important;
    }

    :deep(.ant-select-selection-item) {
      font-size: 14px;
      color: var(--text-1);
      font-weight: 500;
    }
  }

  .divider {
    flex: none;
    width: 1px;
    height: 22px;
    background: #e6e6e6;
    margin-right: 12px;
  }

  .hero-input {
    flex: 1;
    min-width: 0;
    height: 100%;
    border: 0;
    outline: none;
    font-size: 14px;
    color: var(--text-1);

    &::placeholder {
      color: var(--text-3);
    }
  }

  .hero-btn {
    flex: none;
    height: 42px;
    padding: 0 34px;
    border: 0;
    border-radius: 12px;
    background: var(--brand);
    color: #fff;
    font-size: 15px;
    font-weight: 500;
    cursor: pointer;
    transition: background .2s;

    &:hover {
      background: var(--brand-hover);
    }
  }
}

.hot-words {
  margin-top: 16px;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 16px;

  .label {
    font-size: 13px;
    color: rgba(255, 255, 255, .78);
  }

  a {
    font-size: 13px;
    color: rgba(255, 255, 255, .95);
    cursor: pointer;

    &:hover {
      text-decoration: underline;
    }
  }
}

.hero-deco {
  position: absolute;
  border-radius: 50%;
  background: rgba(255, 255, 255, .08);
}

.deco-1 {
  width: 260px;
  height: 260px;
  right: -60px;
  top: -90px;
}

.deco-2 {
  width: 160px;
  height: 160px;
  right: 190px;
  bottom: -90px;
}

// ================= 主体 =================
.home-main {
  display: flex;
  align-items: stretch;
  gap: 20px;
  width: min(1200px, calc(100% - 48px));
  margin: 28px auto 0;
}

.side {
  flex: none;
  width: 220px;
  display: flex;
  flex-direction: column;
  // 底部让出分页区高度（padding-top 24 + 分页 38 + padding-bottom 24），使侧栏底边与岗位列表底边对齐
  margin-bottom: 86px;

  // 让最后一个面板撑满侧栏，底部与右侧岗位列表对齐
  .side-panel:last-child {
    flex: 1;
  }
}

.side-panel {
  background: #fff;
  border-radius: var(--radius);
  padding: 16px 18px 20px;
  box-shadow: var(--shadow-card);
  border: 1px solid var(--line);

  & + .side-panel {
    margin-top: 16px;
  }

  h4 {
    margin: 0 0 12px;
    font-size: 15px;
    font-weight: 600;
    color: var(--text-1);
  }
}

.cate-list {
  margin: 0;
  padding: 0;
  list-style: none;

  li {
    padding: 8px 10px;
    margin-left: -10px;
    font-size: 14px;
    color: var(--text-2);
    border-radius: 6px;
    cursor: pointer;
    transition: all .18s;

    &:hover {
      color: var(--brand);
      background: var(--brand-soft);
    }

    &.active {
      color: var(--brand);
      background: var(--brand-soft);
      font-weight: 600;
    }
  }
}

.tag-view {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;

  .tag {
    padding: 3px 10px;
    font-size: 12px;
    line-height: 20px;
    color: var(--text-2);
    background: #f5f6f8;
    border: 1px solid transparent;
    border-radius: 12px;
    cursor: pointer;
    transition: all .18s;

    &:hover {
      color: var(--brand);
      border-color: rgba(0, 166, 167, .4);
    }

    &.tag-select {
      color: #fff;
      background: var(--brand);
      border-color: var(--brand);
    }
  }
}

.main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.tab-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 16px;

  span {
    position: relative;
    padding: 9px 18px;
    font-size: 14px;
    color: var(--text-2);
    background: #fff;
    border-radius: 12px;
    cursor: pointer;
    transition: all .18s;

    &:hover {
      color: var(--brand);
    }

    &.active {
      color: #fff;
      background: var(--brand);
      font-weight: 500;
    }
  }

  .tab-dot {
    position: absolute;
    top: 4px;
    right: 8px;
    width: 6px;
    height: 6px;
    border-radius: 50%;
    background: #ff6000;
  }
}

.recommend-tip {
  margin-bottom: 14px;
  padding: 10px 14px;
  font-size: 13px;
  color: var(--text-2);
  background: var(--brand-soft);
  border-left: 3px solid var(--brand);
  border-radius: 4px;

  strong {
    color: var(--brand);
    font-weight: 600;
  }

  a {
    color: var(--brand);
    font-weight: 600;
    cursor: pointer;
  }
}

.job-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.page-view {
  margin-top: auto;
  padding: 24px 0 24px;
  text-align: center;
}

@media (max-width: 1248px) {
  .hero-inner, .home-main {
    width: min(1200px, calc(100% - 48px));
  }
}

/* 中等屏幕收起右侧特性卡片，保证搜索框有足够宽度 */
@media (max-width: 980px) {
  .hero-aside {
    display: none;
  }
}

@media (max-width: 760px) {
  .hero {
    padding: 34px 0 38px;
  }

  .hero-title {
    font-size: 28px;
  }

  .hero-search {
    width: 100%;
  }

  .hero-search .hero-btn {
    padding: 0 18px;
  }

  .hero-search {
    border-radius: 14px;
  }

  .home-main {
    flex-direction: column;
  }

  .home-main > .side {
    width: 100%;
  }

  .side-panel {
    padding: 12px 14px;
  }

  .cate-list {
    display: flex;
    gap: 6px;
    overflow-x: auto;
    padding-bottom: 2px;

    li {
      flex: none;
      margin-left: 0;
      padding: 7px 10px;
      white-space: nowrap;
    }
  }

  .home-main > .main {
    width: 100%;
  }
}

@media (max-width: 480px) {
  .hero {
    padding: 30px 0 34px;
  }

  .hero-inner, .home-main {
    width: calc(100% - 32px);
  }

  .hero-title {
    font-size: 26px;
  }

  .hero-sub {
    max-width: 300px;
    line-height: 21px;
  }

  .hero-search .city-select {
    width: 82px;
  }

  .hero-search .divider {
    margin-right: 8px;
  }

  .hero-search .hero-input {
    font-size: 13px;
  }

  .hero-search .hero-btn {
    padding: 0 13px;
  }
}
</style>
