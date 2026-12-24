<template>
  <div class="hr-workbench">
    <div class="wb-head">
      <div>
        <h1>招聘工作台</h1>
        <p>
          {{ company ? company.name : '尚未完善企业资料' }}
          <span v-if="!company"> · 完善企业资料后即可发布岗位、接收投递</span>
        </p>
      </div>
      <a-button type="primary" @click="goMyThing">发布 / 管理岗位</a-button>
    </div>

    <div class="stat-grid">
      <div class="stat-card">
        <span class="stat-label">在招岗位</span>
        <strong class="stat-num">{{ things.length }}</strong>
        <span class="stat-tip">我发布的岗位</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">收到投递</span>
        <strong class="stat-num">{{ posts.length }}</strong>
        <span class="stat-tip">求职者投递的简历</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">沟通会话</span>
        <strong class="stat-num">{{ conversations.length }}</strong>
        <span class="stat-tip">主动联系我的求职者</span>
      </div>
      <div class="stat-card stat-unread">
        <span class="stat-label">未读消息</span>
        <strong class="stat-num">{{ unreadCount }}</strong>
        <span class="stat-tip">待回复的沟通消息</span>
      </div>
    </div>

    <div class="wb-grid">
      <!-- 最近沟通 -->
      <section class="wb-card">
        <div class="card-head">
          <h3>最近沟通</h3>
          <a @click="goChat">查看全部</a>
        </div>
        <div v-if="conversations.length" class="conv-list">
          <div v-for="conv in conversations.slice(0, 5)" :key="conv.id" class="conv-item" @click="openChat(conv)">
            <div class="conv-avatar">{{ firstChar(conv.peerName) }}</div>
            <div class="conv-main">
              <div class="conv-row">
                <span class="conv-name">{{ conv.peerName || '求职者' }}</span>
                <span class="conv-time">{{ formatTime(conv.lastTime) }}</span>
              </div>
              <div class="conv-row">
                <span class="conv-last">{{ conv.lastContent || '暂无消息' }}</span>
                <span v-if="Number(conv.unread) > 0" class="conv-badge">{{ conv.unread }}</span>
              </div>
              <div v-if="conv.thingTitle" class="conv-thing">沟通岗位：{{ conv.thingTitle }}</div>
            </div>
          </div>
        </div>
        <a-empty v-else description="暂无沟通记录，可从投递记录或人才库主动联系求职者" class="wb-empty" />
      </section>

      <!-- 最新投递 -->
      <section class="wb-card">
        <div class="card-head">
          <h3>最新投递</h3>
          <a @click="goPosts">查看全部</a>
        </div>
        <div v-if="posts.length" class="post-list">
          <div v-for="post in posts.slice(0, 5)" :key="post.id" class="post-item">
            <div class="post-main">
              <div class="post-row">
                <span class="post-name">{{ post.name || '求职者' }}</span>
                <span class="post-time">{{ formatTime(post.createTime) }}</span>
              </div>
              <div class="post-thing">投递岗位：{{ thingTitle(post.thingId) }}</div>
            </div>
            <div class="post-actions">
              <a @click="openResume(post.resumeId)">在线简历</a>
              <a @click="contactPoster(post)">联系</a>
            </div>
          </div>
        </div>
        <a-empty v-else description="暂时没有收到投递" class="wb-empty" />
      </section>
    </div>

    <!-- 人才库 -->
    <section class="wb-card talent-card">
      <div class="card-head talent-head">
        <div>
          <h3>本企业人才库</h3>
          <p class="talent-sub"> 共 {{ talents.length }} 位投递过本企业岗位或沟通过的求职者 · 可查看在线简历，附件简历需求职者在沟通中主动分享 </p>
        </div>
        <div class="talent-search">
          <a-input v-model:value="keyword" placeholder="搜索姓名、期望职位、技能" allow-clear @press-enter="loadTalents" />
          <a-button @click="loadTalents">搜索</a-button>
        </div>
      </div>

      <div v-if="talents.length" class="talent-grid">
        <div v-for="item in talents" :key="item.id" class="talent-card-item">
          <div class="talent-top">
            <img :src="coverUrl(item.cover)" class="talent-avatar" alt="头像" @error="onCoverError" />
            <div class="talent-info">
              <div class="talent-name">{{ item.name || '未填写姓名' }}</div>
              <div class="talent-brief">{{ briefText(item) }}</div>
            </div>
          </div>
          <div class="talent-expect">
            <span v-if="item.expectPosition">{{ item.expectPosition }}</span>
            <span v-if="item.expectCity">{{ item.expectCity }}</span>
            <span v-if="item.expectSalary">{{ item.expectSalary }}</span>
            <span v-if="!item.expectPosition && !item.expectCity && !item.expectSalary">暂未填写求职意向</span>
          </div>
          <div v-if="skillList(item).length" class="talent-skills">
            <span v-for="skill in skillList(item).slice(0, 5)" :key="skill">{{ skill }}</span>
          </div>
          <div v-if="item.advantage" class="talent-adv">{{ item.advantage }}</div>
          <div class="talent-foot">
            <a-button size="small" type="primary" @click="contactTalent(item)">主动联系</a-button>
            <a-button size="small" type="primary" ghost @click="openResume(item.id)">查看在线简历</a-button>
          </div>
        </div>
      </div>
      <a-empty v-else description="暂无投递过本企业岗位或与本企业沟通过的求职者" class="wb-empty" />
    </section>

    <resume-preview v-model:open="previewOpen" :resume-id="previewResumeId" />
  </div>
</template>

<script setup>
  import { message } from 'ant-design-vue';
  import { conversationsApi, unreadApi } from '/@/api/chat';
  import { listCompanyPostApi } from '/@/api/post';
  import { listUserCompanyApi } from '/@/api/company';
  import { listUserThingApi } from '/@/api/thing';
  import { talentListApi } from '/@/api/resume';
  import { useChatStore, useUserStore } from '/@/store';
  import { BASE_URL } from '/@/store/constants';
  import { getFormatTime } from '/@/utils';
  import DefaultAvatar from '/@/assets/images/avatar.jpg';
  import ResumePreview from './resume-preview.vue';
  import { createLogger } from '/@/utils/logger';

  const log = createLogger('hr-workbench');

  const router = useRouter();
  const userStore = useUserStore();
  const chatStore = useChatStore();

  const company = ref(null);
  const things = ref([]);
  const posts = ref([]);
  const conversations = ref([]);
  const unreadCount = ref(0);
  const talents = ref([]);
  const keyword = ref('');

  const previewOpen = ref(false);
  const previewResumeId = ref('');

  onMounted(() => {
    loadOverview();
    loadTalents();
  });

  const loadOverview = async () => {
    const userId = userStore.user_id;
    try {
      const res = await listUserThingApi({ userId });
      things.value = res.data || [];
    } catch (err) {
      log.warn('加载岗位失败：%s', err && err.msg);
    }
    try {
      const res = await conversationsApi();
      conversations.value = res.data || [];
    } catch (err) {
      log.warn('加载会话失败：%s', err && err.msg);
    }
    try {
      const res = await unreadApi();
      unreadCount.value = Number(res.data) || 0;
    } catch (err) {
      log.warn('加载未读数失败：%s', err && err.msg);
    }
    try {
      const res = await listUserCompanyApi({ userId });
      if (res.data && res.data.length > 0) {
        company.value = res.data[0];
        const postRes = await listCompanyPostApi({ companyId: company.value.id });
        posts.value = postRes.data || [];
      }
    } catch (err) {
      log.warn('加载企业投递失败：%s', err && err.msg);
    }
  };

  const loadTalents = async () => {
    try {
      const res = await talentListApi({ keyword: keyword.value });
      talents.value = res.data || [];
      log.debug('人才库加载完成 共 %s 人', talents.value.length);
    } catch (err) {
      log.warn('加载人才库失败：%s', err && err.msg);
      message.error(err?.msg || '人才库加载失败');
    }
  };

  const goMyThing = () => router.push({ name: 'myThingView' });
  const goPosts = () => router.push({ name: 'companyPostView' });
  const goChat = () => router.push({ name: 'chat' });

  const firstChar = (name) => (name ? String(name).trim().slice(0, 1).toUpperCase() : '求');

  const formatTime = (ts) => {
    if (!ts) {
      return '';
    }
    try {
      return getFormatTime(ts, true);
    } catch (e) {
      return '';
    }
  };

  const thingTitle = (thingId) => {
    const found = things.value.find((item) => String(item.id) === String(thingId));
    return found && found.title ? found.title : '岗位 #' + thingId;
  };

  const openChat = (conv) => {
    router.push({ name: 'chat', query: { conversationId: conv.id } });
  };

  const contactPoster = async (post) => {
    if (!post.userId) {
      message.warn('该投递记录缺少投递人信息');
      return;
    }
    try {
      const conversationId = await chatStore.openConversation(post.userId, post.thingId);
      if (conversationId) {
        router.push({ name: 'chat', query: { conversationId } });
      }
    } catch (err) {
      message.error(err?.msg || '打开会话失败');
    }
  };

  /** 主动联系人才库里的求职者：已有会话直接进入，没有则新建一条会话 */
  const contactTalent = async (item) => {
    if (!item || !item.userId) {
      message.warn('该求职者缺少联系信息');
      return;
    }
    const existing = conversations.value.find((conv) => String(conv.peerId) === String(item.userId));
    if (existing) {
      openChat(existing);
      return;
    }
    try {
      const conversationId = await chatStore.openConversation(item.userId, '0');
      if (conversationId) {
        router.push({ name: 'chat', query: { conversationId } });
      }
    } catch (err) {
      message.error(err?.msg || '发起沟通失败');
    }
  };

  const openResume = (resumeId) => {
    if (!resumeId) {
      message.warn('该求职者还没有在线简历');
      return;
    }
    previewResumeId.value = resumeId;
    previewOpen.value = true;
  };

  const coverUrl = (cover) => {
    return cover ? BASE_URL + '/api/staticfiles/resume-cover/' + cover : DefaultAvatar;
  };

  const onCoverError = (e) => {
    if (e && e.target) {
      e.target.src = DefaultAvatar;
    }
  };

  const briefText = (item) => {
    return [item.sex, item.education, item.school, item.workYears].filter(Boolean).join(' · ') || '暂无基本信息';
  };

  const skillList = (item) => {
    if (!item || !item.skills) {
      return [];
    }
    return String(item.skills)
      .split(/[,，]/)
      .map((s) => s.trim())
      .filter(Boolean);
  };
</script>

<style scoped lang="less">
  .hr-workbench {
    display: flex;
    flex-direction: column;
    gap: 20px;
  }

  .wb-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 16px;

    h1 {
      margin: 0;
      font-size: 20px;
      font-weight: 700;
      color: #12252b;
    }

    p {
      margin: 6px 0 0;
      font-size: 13px;
      color: #7b8f97;
    }
  }

  .stat-grid {
    display: grid;
    grid-template-columns: repeat(4, minmax(0, 1fr));
    gap: 14px;
  }

  .stat-card {
    display: flex;
    flex-direction: column;
    padding: 16px 18px;
    border-radius: 14px;
    border: 1px solid var(--line);
    background: linear-gradient(180deg, #f8fbfc 0%, #fff 100%);

    .stat-label {
      font-size: 13px;
      color: #7b8f97;
    }

    .stat-num {
      margin: 6px 0 4px;
      font-size: 26px;
      font-weight: 700;
      line-height: 30px;
      color: var(--brand);
    }

    .stat-tip {
      font-size: 12px;
      color: #9bb0b8;
    }
  }

  .stat-unread .stat-num {
    color: #ff7b31;
  }

  .wb-grid {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 16px;
  }

  .wb-card {
    border: 1px solid var(--line);
    border-radius: 14px;
    padding: 16px 18px;
    background: #fff;
  }

  .card-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 12px;

    h3 {
      margin: 0;
      font-size: 15px;
      font-weight: 600;
      color: #12252b;
    }

    a {
      font-size: 13px;
      color: var(--brand);
      cursor: pointer;
    }
  }

  .wb-empty {
    padding: 24px 0;
  }

  /* 会话列表 */
  .conv-item {
    display: flex;
    align-items: flex-start;
    gap: 12px;
    padding: 10px 8px;
    margin: 0 -8px;
    border-radius: 10px;
    cursor: pointer;
    transition: background 0.18s ease;

    &:hover {
      background: #f5fbfb;
    }

    & + .conv-item {
      border-top: 1px dashed var(--line);
      border-radius: 0;
    }
  }

  .conv-avatar {
    flex: none;
    width: 38px;
    height: 38px;
    border-radius: 50%;
    background: var(--brand-gradient);
    color: #fff;
    font-size: 15px;
    font-weight: 600;
    display: flex;
    align-items: center;
    justify-content: center;
  }

  .conv-main {
    flex: 1;
    min-width: 0;
  }

  .conv-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
  }

  .conv-name {
    font-size: 14px;
    font-weight: 600;
    color: #1b2b31;
  }

  .conv-time {
    flex: none;
    font-size: 12px;
    color: #9bb0b8;
  }

  .conv-last {
    font-size: 13px;
    color: #6f7f86;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .conv-badge {
    flex: none;
    min-width: 18px;
    height: 18px;
    padding: 0 5px;
    border-radius: 9px;
    background: #ff5b5b;
    color: #fff;
    font-size: 11px;
    line-height: 18px;
    text-align: center;
  }

  .conv-thing {
    margin-top: 4px;
    font-size: 12px;
    color: #9bb0b8;
  }

  /* 投递列表 */
  .post-item {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    padding: 12px 0;

    & + .post-item {
      border-top: 1px dashed var(--line);
    }
  }

  .post-main {
    min-width: 0;
  }

  .post-row {
    display: flex;
    align-items: center;
    gap: 10px;
  }

  .post-name {
    font-size: 14px;
    font-weight: 600;
    color: #1b2b31;
  }

  .post-time {
    font-size: 12px;
    color: #9bb0b8;
  }

  .post-thing {
    margin-top: 4px;
    font-size: 12px;
    color: #7b8f97;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .post-actions {
    flex: none;
    display: flex;
    gap: 14px;

    a {
      font-size: 13px;
      color: var(--brand);
      cursor: pointer;
      white-space: nowrap;
    }
  }

  /* 人才库 */
  .talent-head {
    align-items: flex-start;
    gap: 16px;
  }

  .talent-sub {
    margin: 6px 0 0;
    font-size: 12px;
    color: #9bb0b8;
  }

  .talent-search {
    display: flex;
    gap: 8px;
    width: 320px;
    max-width: 100%;

    :deep(.ant-input-affix-wrapper) {
      border-radius: 10px;
    }
  }

  .talent-grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
    gap: 14px;
  }

  .talent-card-item {
    display: flex;
    flex-direction: column;
    padding: 14px 16px;
    border: 1px solid var(--line);
    border-radius: 12px;
    background: #fbfdfd;
    transition: border-color 0.18s ease, box-shadow 0.18s ease;

    &:hover {
      border-color: rgba(0, 166, 167, 0.35);
      box-shadow: 0 8px 22px rgba(12, 62, 78, 0.08);
    }
  }

  .talent-top {
    display: flex;
    align-items: center;
    gap: 12px;
  }

  .talent-avatar {
    flex: none;
    width: 46px;
    height: 46px;
    border-radius: 50%;
    object-fit: cover;
    background: #eef4f5;
  }

  .talent-info {
    min-width: 0;
  }

  .talent-name {
    font-size: 15px;
    font-weight: 600;
    color: #12252b;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .talent-brief {
    margin-top: 4px;
    font-size: 12px;
    color: #7b8f97;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .talent-expect {
    display: flex;
    flex-wrap: wrap;
    gap: 6px 12px;
    margin-top: 12px;
    font-size: 13px;
    color: #3f545b;

    span:first-child {
      color: var(--brand);
      font-weight: 500;
    }
  }

  .talent-skills {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    margin-top: 10px;

    span {
      padding: 2px 8px;
      border-radius: 6px;
      background: #eef8f8;
      color: #4a7a7c;
      font-size: 12px;
      line-height: 20px;
    }
  }

  .talent-adv {
    margin-top: 10px;
    font-size: 12px;
    line-height: 20px;
    color: #7b8f97;
    display: -webkit-box;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
  }

  .talent-foot {
    display: flex;
    gap: 8px;
    margin-top: 12px;
    padding-top: 10px;
    border-top: 1px dashed var(--line);
  }

  @media (max-width: 900px) {
    .stat-grid {
      grid-template-columns: repeat(2, minmax(0, 1fr));
    }

    .wb-grid {
      grid-template-columns: 1fr;
    }

    .talent-head {
      flex-direction: column;
    }

    .talent-search {
      width: 100%;
    }
  }

  @media (max-width: 600px) {
    .wb-head {
      flex-direction: column;
      align-items: flex-start;
    }
  }
</style>
