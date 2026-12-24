<template>
  <div class="search-page">

    <!-- 搜索条 -->
    <div class="search-bar">
      <div class="search-bar-inner">
        <div class="kw-box">
          <img :src="SearchIcon" class="kw-icon">
          <input v-model="query.keyword" placeholder="搜索职位名称、公司或技能" @keyup.enter="doSearch"/>
          <button class="kw-btn" @click="doSearch">搜索</button>
        </div>
        <div class="hot-words">
          <span class="label">热门</span>
          <a v-for="w in hotWords" :key="w" @click="searchWord(w)">{{ w }}</a>
        </div>
      </div>
    </div>

    <!-- 筛选 -->
    <div class="page-container">
      <div class="filter-bar">
        <div class="filter-row">
          <div class="filter-label">工作城市</div>
          <div class="filter-options">
            <a v-for="c in cities" :key="c" :class="{ active: filter.city === c }"
               @click="filter.city = c">{{ c }}</a>
          </div>
        </div>
        <div class="filter-row">
          <div class="filter-label">经验要求</div>
          <div class="filter-options">
            <a v-for="e in experiences" :key="e" :class="{ active: filter.expe === e }"
               @click="filter.expe = e">{{ e }}</a>
          </div>
        </div>
        <div class="filter-row">
          <div class="filter-label">学历要求</div>
          <div class="filter-options">
            <a v-for="d in educations" :key="d" :class="{ active: filter.education === d }"
               @click="filter.education = d">{{ d }}</a>
          </div>
        </div>
        <div class="filter-row">
          <div class="filter-label">薪资范围</div>
          <div class="filter-options">
            <a v-for="s in salaries" :key="s" :class="{ active: filter.salary === s }"
               @click="filter.salary = s">{{ s }}</a>
          </div>
        </div>
      </div>

      <!-- 结果头 -->
      <div class="result-head">
        <div class="result-title">
          <template v-if="query.keyword">
            <em>{{ query.keyword }}</em> 相关的职位
          </template>
          <template v-else>全部职位</template>
          <span class="count">共 {{ filtered.length }} 个</span>
        </div>
        <div class="sort-tabs">
          <span v-for="(s, i) in sorts" :key="s.label"
                :class="{ active: sortIndex === i }" @click="sortIndex = i">{{ s.label }}</span>
          <a v-if="activeFilterCount > 0" class="reset" @click="resetFilter">清空筛选</a>
        </div>
      </div>

      <!-- 列表 -->
      <a-spin :spinning="loading">
        <div class="job-list">
          <div class="job-card" v-for="item in pageData" :key="item.id" @click="handleDetail(item)"
               style="margin-bottom: 14px;">
            <div class="job-card__logo">
              <img v-if="item.cover" :src="item.cover" alt="">
              <span v-else>{{ (item.companyTitle || '企').charAt(0) }}</span>
            </div>
            <div class="job-card__body">
              <div class="job-card__head">
                <div class="job-card__title">{{ item.title }}</div>
                <div class="job-card__salary">{{ item.salary }}</div>
              </div>
              <div class="job-card__company">{{ item.companyTitle || '未知企业' }}</div>
              <div class="job-card__tags">
                <span>{{ item.location }}</span>
                <span>{{ item.workExpe }}</span>
                <span>{{ item.education }}</span>
              </div>
              <div class="job-card__skills" v-if="item.tagTitles && item.tagTitles.length">
                <span v-for="t in item.tagTitles" :key="t">{{ t }}</span>
              </div>
            </div>
          </div>
        </div>
      </a-spin>

      <div v-if="filtered.length === 0 && !loading" class="empty-box">
        没有找到符合条件的职位，试试更换关键词或放宽筛选条件
      </div>

      <div class="page-view job-pagination">
        <a-pagination v-model:value="page" @change="changePage"
                      :hideOnSinglePage="true" :defaultPageSize="pageSize"
                      :total="filtered.length" :showSizeChanger="false"
                      :showTotal="showTotal"/>
      </div>
    </div>
  </div>
</template>

<script setup>
import {createLogger} from '/@/utils/logger';
import {message} from 'ant-design-vue'
const log = createLogger('index:components:search-content-view');

import {listApi as listThingList} from '/@/api/thing'
import {BASE_URL} from "/@/store/constants";
import SearchIcon from '/@/assets/images/search-icon.svg';

const router = useRouter();
const route = useRoute();

const hotWords = ['Java', '前端', 'Vue', '算法', '数据分析', '测试']
const cities = ['全国', '泉州', '福州', '厦门', '深圳', '杭州', '广州', '上海', '北京']
const experiences = ['不限', '应届', '1-3年', '3-5年', '5-10年']
const educations = ['不限', '大专', '本科', '硕士', '博士']
const salaries = ['不限', '5K以下', '5-10K', '10-20K', '20K以上']
const sorts = [
  {label: '综合排序', key: 'recent'},
  {label: '最新发布', key: 'recent'},
  {label: '薪资最高', key: 'salary'},
]

const loading = ref(false)
const allData = ref([])
const page = ref(1)
const pageSize = 10
const sortIndex = ref(0)

const query = reactive({keyword: ''})
const filter = reactive({
  city: '全国',
  expe: '不限',
  education: '不限',
  salary: '不限',
})

onMounted(() => {
  query.keyword = (route.query.keyword || '').toString()
  const initialCity = (route.query.city || '').toString()
  filter.city = cities.includes(initialCity) ? initialCity : '全国'
  search()
})

// 只监听搜索关键词和城市，而不是整个 route.query：后者在每次路由跳转时都会变成新对象，
// 从本页点进职位详情（query 变成 {id: 1}）也会触发一次无意义的搜索请求。
// 再加路由名与同值守卫，避免"路由正在切走"时的多余请求。
watch(() => [route.query.keyword, route.query.city], ([newKeyword, newCity], [oldKeyword, oldCity]) => {
  const kw = (newKeyword || '').toString()
  const city = (newCity || '').toString()
  if (route.name !== 'search') {
    return
  }
  const keywordChanged = kw !== (oldKeyword || '').toString()
  const cityChanged = city !== (oldCity || '').toString()
  if (!keywordChanged && !cityChanged) return

  query.keyword = kw
  filter.city = cities.includes(city) ? city : '全国'
  if (keywordChanged) search()
})

watch(() => filter.city, (city) => {
  if (route.name !== 'search') return
  const nextCity = city === '全国' ? undefined : city
  const currentCity = typeof route.query.city === 'string' ? route.query.city : undefined
  if (currentCity === nextCity) return

  const nextQuery = {...route.query}
  if (nextCity) {
    nextQuery.city = nextCity
  } else {
    delete nextQuery.city
  }
  router.replace({name: 'search', query: nextQuery})
})

watch(() => [filter.city, filter.expe, filter.education, filter.salary, sortIndex.value], () => {
  page.value = 1
})

const doSearch = () => {
  if (route.name === 'search') {
    const searchQuery = {keyword: query.keyword}
    if (filter.city !== '全国') {
      searchQuery.city = filter.city
    }
    router.replace({name: 'search', query: searchQuery})
  }
}
const searchWord = (w) => {
  query.keyword = w
  doSearch()
}

const search = () => {
  loading.value = true
  listThingList({keyword: query.keyword}).then(res => {
    const list = res.data || []
    list.forEach(item => {
      // 哨兵值 'none'（岗位选择"不显示图片"）置空，交给模板的 v-if 走占位分支
      if (item.cover && item.cover !== 'none') {
        item.cover = BASE_URL + '/api/staticfiles/image/' + item.cover
      } else {
        item.cover = ''
      }
    })
    allData.value = list
    loading.value = false
    page.value = 1
  }).catch(err => {
    log.debug(err)
    message.error(err?.msg || '职位加载失败，请稍后重试')
    loading.value = false
  })
}

/** 薪资字符串 "8-12K" 取下限数字，用于区间筛选 */
const salaryLow = (salary) => {
  if (!salary) return null
  const m = String(salary).match(/(\d+)/)
  return m ? parseInt(m[1]) : null
}

const activeFilterCount = computed(() => {
  let n = 0
  if (filter.city !== '全国') n++
  if (filter.expe !== '不限') n++
  if (filter.education !== '不限') n++
  if (filter.salary !== '不限') n++
  return n
})

const filtered = computed(() => {
  let list = allData.value.slice()

  if (filter.city !== '全国') {
    list = list.filter(i => (i.location || '').indexOf(filter.city) > -1)
  }
  if (filter.expe !== '不限') {
    list = list.filter(i => (i.workExpe || '').indexOf(filter.expe) > -1)
  }
  if (filter.education !== '不限') {
    list = list.filter(i => (i.education || '').indexOf(filter.education) > -1)
  }
  if (filter.salary !== '不限') {
    list = list.filter(i => {
      const low = salaryLow(i.salary)
      if (low === null) return false
      switch (filter.salary) {
        case '5K以下':
          return low < 5
        case '5-10K':
          return low >= 5 && low < 10
        case '10-20K':
          return low >= 10 && low < 20
        case '20K以上':
          return low >= 20
        default:
          return true
      }
    })
  }

  if (sortIndex.value === 2) {
    list.sort((a, b) => (salaryLow(b.salary) || 0) - (salaryLow(a.salary) || 0))
  } else if (sortIndex.value === 1) {
    list.sort((a, b) => Number(b.createTime || 0) - Number(a.createTime || 0))
  }
  return list
})

const pageData = computed(() => {
  const start = (page.value - 1) * pageSize
  return filtered.value.slice(start, start + pageSize)
})

const changePage = (p) => {
  page.value = p
}

const showTotal = (total) => `共 ${total} 个职位`

const resetFilter = () => {
  filter.city = '全国'
  filter.expe = '不限'
  filter.education = '不限'
  filter.salary = '不限'
}

const handleDetail = (item) => {
  // 路由内跳转，避免新标签整页重载
  router.push({name: 'detail', query: {id: item.id}})
}
</script>

<style scoped lang="less">
.search-page {
  padding-top: 64px;
  background: var(--page-bg);
  min-height: 100vh;
  padding-bottom: 40px;
}

.search-bar {
  background: #fff;
  border-bottom: 1px solid var(--line);
  padding: 18px 0;
  margin-bottom: 18px;
}

.search-bar-inner {
  width: 1200px;
  max-width: calc(100% - 48px);
  margin: 0 auto;
  display: flex;
  align-items: center;
  gap: 24px;
}

.kw-box {
  display: flex;
  align-items: center;
  width: 520px;
  height: 42px;
  padding: 0 4px 0 14px;
  background: #f2f4f6;
  border-radius: 21px;
  transition: background .2s, box-shadow .2s;

  &:focus-within {
    background: #fff;
    box-shadow: 0 0 0 2px rgba(0, 166, 167, .18);
  }

  .kw-icon {
    width: 16px;
    height: 16px;
    opacity: .5;
    margin-right: 10px;
    flex: none;
  }

  input {
    flex: 1;
    min-width: 0;
    height: 100%;
    border: 0;
    outline: none;
    background: transparent;
    font-size: 14px;
    color: var(--text-1);
  }

  .kw-btn {
    flex: none;
    height: 34px;
    padding: 0 22px;
    border: 0;
    border-radius: 17px;
    background: var(--brand);
    color: #fff;
    font-size: 14px;
    cursor: pointer;

    &:hover {
      background: var(--brand-hover);
    }
  }
}

.hot-words {
  display: flex;
  align-items: center;
  gap: 14px;

  .label {
    font-size: 13px;
    color: var(--text-3);
  }

  a {
    font-size: 13px;
    color: var(--text-2);
    cursor: pointer;

    &:hover {
      color: var(--brand);
    }
  }
}

.result-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 20px 0 14px;

  .result-title {
    font-size: 16px;
    color: var(--text-2);

    em {
      font-style: normal;
      font-weight: 700;
      color: var(--text-1);
    }

    .count {
      margin-left: 10px;
      font-size: 13px;
      color: var(--text-3);
    }
  }

  .sort-tabs {
    display: flex;
    align-items: center;
    gap: 16px;

    span {
      font-size: 14px;
      color: var(--text-2);
      cursor: pointer;

      &:hover {
        color: var(--brand);
      }

      &.active {
        color: var(--brand);
        font-weight: 600;
      }
    }

    .reset {
      padding-left: 12px;
      border-left: 1px solid var(--line);
      font-size: 13px;
      color: var(--text-3);

      &:hover {
        color: var(--brand);
      }
    }
  }
}

.job-list {
  display: flex;
  flex-direction: column;
}

.page-view {
  margin-top: 26px;
  text-align: center;
}

@media (max-width: 900px) {
  .search-bar-inner {
    align-items: stretch;
    flex-direction: column;
    gap: 12px;
  }

  .kw-box {
    width: 100%;
  }

  .hot-words {
    flex-wrap: wrap;
    gap: 8px 12px;
  }

  .result-head {
    align-items: flex-start;
    flex-direction: column;
    gap: 12px;
  }

  .result-head .sort-tabs {
    flex-wrap: wrap;
    gap: 10px 14px;
  }
}
</style>
