<template>
  <div class="login-view">
    <span class="bg-blob blob-1"></span>
    <span class="bg-blob blob-2"></span>
    <span class="bg-dots"></span>

    <div class="float-tags" aria-hidden="true">
      <div class="orb orb-1">
        <span class="float-tag"><i class="dot dot-teal"></i>医疗健康</span>
      </div>
      <div class="orb orb-2">
        <span class="float-tag"><i class="dot dot-blue"></i>财务会计</span>
      </div>
      <div class="orb orb-3">
        <span class="float-tag"><i class="dot dot-amber"></i>酒店服务</span>
      </div>
      <div class="orb orb-4">
        <span class="float-tag"><i class="dot dot-violet"></i>机械制造</span>
      </div>
    </div>

    <div class="login-card">
      <!-- 左侧品牌区 -->
      <div class="brand-side">
        <div class="brand-top" @click="handleBackHome">
          <div class="brand-logo">
            <svg viewBox="0 0 24 24" width="24" height="24" fill="none" aria-hidden="true">
              <rect x="4.9" y="9.4" width="14.2" height="9.4" rx="2.6" stroke="#fff" stroke-width="1.5" />
              <path
                d="M9 9.4V7.5a1.9 1.9 0 0 1 1.9-1.9h2.2A1.9 1.9 0 0 1 15 7.5v1.9"
                stroke="#fff"
                stroke-width="1.5"
                stroke-linecap="round"
              />
              <path d="M18.4 3c.2 1.5 1.1 2.4 2.6 2.6-1.5.2-2.4 1.1-2.6 2.6-.2-1.5-1.1-2.4-2.6-2.6 1.5-.2 2.4-1.1 2.6-2.6Z" fill="#fff" />
            </svg>
          </div>
          <div class="brand-name">
            智聘
            <span>岗位智能推荐</span>
          </div>
        </div>

        <div class="brand-main">
          <h1>找到更合适的<br />下一份工作</h1>
          <p>智能匹配岗位，让求职更高效、更精准。</p>
        </div>

        <ul class="brand-points">
          <li>
            <span class="point-icon">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none">
                <path
                  d="M12 3l2.2 4.6L19 8.4l-3.5 3.4.8 4.9L12 14.4 7.7 16.7l.8-4.9L5 8.4l4.8-.8L12 3Z"
                  stroke="#fff"
                  stroke-width="1.6"
                  stroke-linejoin="round"
                />
              </svg>
            </span>
            <div>
              <strong>智能岗位推荐</strong>
              <em>内容召回 + 协同过滤，匹配更懂你</em>
            </div>
          </li>
          <li>
            <span class="point-icon">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none">
                <path d="M7 4h10a1 1 0 0 1 1 1v15l-6-3-6 3V5a1 1 0 0 1 1-1Z" stroke="#fff" stroke-width="1.6" stroke-linejoin="round" />
              </svg>
            </span>
            <div>
              <strong>简历一键投递</strong>
              <em>在线维护简历，投递进度随时可查</em>
            </div>
          </li>
          <li>
            <span class="point-icon">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none">
                <path d="M5 6h14v10H9l-4 3V6Z" stroke="#fff" stroke-width="1.6" stroke-linejoin="round" />
              </svg>
            </span>
            <div>
              <strong>求职沟通更直接</strong>
              <em>岗位详情、企业信息、投递反馈一目了然</em>
            </div>
          </li>
        </ul>
      </div>

      <!-- 右侧登录表单 -->
      <div class="form-side">
        <div class="form-head">
          <h2>欢迎回来</h2>
          <p>登录智聘，继续你的求职之旅</p>
        </div>

        <div class="form-item">
          <label>账号</label>
          <div class="input-wrap">
            <svg class="input-icon" viewBox="0 0 24 24" width="18" height="18" fill="none">
              <circle cx="12" cy="8" r="3.5" stroke="currentColor" stroke-width="1.6" />
              <path d="M5 19.5c.8-3.2 3.6-5 7-5s6.2 1.8 7 5" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" />
            </svg>
            <input
              v-model="pageData.loginForm.username"
              type="text"
              placeholder="请输入账号 / 注册邮箱"
              autocomplete="username"
              @keyup.enter="handleLogin"
            />
          </div>
        </div>

        <div class="form-item">
          <label>密码</label>
          <div class="input-wrap">
            <svg class="input-icon" viewBox="0 0 24 24" width="18" height="18" fill="none">
              <rect x="5" y="10.5" width="14" height="9" rx="2" stroke="currentColor" stroke-width="1.6" />
              <path d="M8.5 10.5V8a3.5 3.5 0 0 1 7 0v2.5" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" />
            </svg>
            <input
              v-model="pageData.loginForm.password"
              :type="showPwd ? 'text' : 'password'"
              placeholder="请输入密码"
              autocomplete="current-password"
              @keyup.enter="handleLogin"
            />
            <button type="button" class="pwd-toggle" :aria-label="showPwd ? '隐藏密码' : '显示密码'" @click="showPwd = !showPwd">
              <svg v-if="!showPwd" viewBox="0 0 24 24" width="18" height="18" fill="none">
                <path
                  d="M3 12s3.2-5.5 9-5.5S21 12 21 12s-3.2 5.5-9 5.5S3 12 3 12Z"
                  stroke="currentColor"
                  stroke-width="1.6"
                  stroke-linejoin="round"
                />
                <circle cx="12" cy="12" r="2.4" stroke="currentColor" stroke-width="1.6" />
              </svg>
              <svg v-else viewBox="0 0 24 24" width="18" height="18" fill="none">
                <path
                  d="M4 4l16 16M9.8 6.7A9.6 9.6 0 0 1 12 6.5c5.8 0 9 5.5 9 5.5a15.6 15.6 0 0 1-3.2 3.8M6.2 8.4A15.3 15.3 0 0 0 3 12s3.2 5.5 9 5.5c1 0 1.9-.2 2.7-.4"
                  stroke="currentColor"
                  stroke-width="1.6"
                  stroke-linecap="round"
                  stroke-linejoin="round"
                />
              </svg>
            </button>
          </div>
        </div>

        <div class="form-row">
          <a class="link" @click="handleForgot">忘记密码？</a>
        </div>

        <button class="login-btn" type="button" :disabled="loading" @click="handleLogin">
          {{ loading ? '登录中...' : '登 录' }}
        </button>

        <div class="form-foot"> 还没有账号？<a class="link" @click="handleCreateUser">立即注册</a> </div>

        <div class="back-home" @click="handleBackHome">
          <svg viewBox="0 0 24 24" width="15" height="15" fill="none">
            <path d="M15 5 8 12l7 7" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" />
          </svg>
          返回首页
        </div>
      </div>
    </div>

    <p class="login-copy">2026-2027 © 基于SpringBoot的求职招聘系统的设计与实现</p>
  </div>
</template>

<script setup lang="ts">
  import { useUserStore } from '/@/store';
  import { message } from 'ant-design-vue';
  import { createLogger } from '/@/utils/logger';

  const log = createLogger('login');

  const router = useRouter();
  const route = useRoute();
  const userStore = useUserStore();

  const loading = ref(false);
  const showPwd = ref(false);

  const pageData = reactive({
    loginForm: {
      username: '',
      password: '',
    },
  });

  const handleLogin = () => {
    if (loading.value) {
      return;
    }
    if (!pageData.loginForm.username || !pageData.loginForm.username.trim()) {
      message.warn('请输入账号');
      return;
    }
    if (!pageData.loginForm.password) {
      message.warn('请输入密码');
      return;
    }
    loading.value = true;
    userStore
      .login({
        username: pageData.loginForm.username.trim(),
        password: pageData.loginForm.password,
      })
      .then(() => {
        // 登录成败的细节由 user store 统一记录（那里能拿到 code 与 msg），
        // 这里只补一条"页面侧"的动作日志，排查时能看出是登录成功后才跳转的。
        log.info('登录流程完成，跳转前台首页 userId=%s', userStore.user_id);
        loginSuccess();
      })
      .catch((err) => {
        log.warn('登录请求失败：%s', err && err.msg);
        message.warn(err.msg || '登录失败');
      })
      .finally(() => {
        loading.value = false;
      });
  };

  const handleCreateUser = () => {
    router.push({ name: 'register' });
  };

  const handleForgot = () => {
    message.info('请联系管理员重置密码');
  };

  // 不打算登录时的"退路"：直接回前台首页
  const handleBackHome = () => {
    router.push({ name: 'portal' });
  };

  const loginSuccess = () => {
    const redirect = route.query.redirect;
    if (typeof redirect === 'string' && redirect.startsWith('/index/')) {
      router.replace(redirect);
    } else if (typeof redirect === 'string' && router.hasRoute(redirect)) {
      router.replace({ name: redirect });
    } else {
      router.replace({ name: 'portal' });
    }
    message.success('登录成功！');
  };
</script>

<style scoped lang="less">
  .login-view {
    position: relative;
    min-height: 100vh;
    padding: 40px 24px 28px;
    box-sizing: border-box;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    overflow: hidden;
    background: radial-gradient(circle at 12% 12%, rgba(0, 184, 176, 0.12), transparent 42%),
      radial-gradient(circle at 88% 88%, rgba(56, 132, 255, 0.1), transparent 42%), #f4f8f9;
  }

  .bg-blob {
    position: absolute;
    border-radius: 50%;
    filter: blur(8px);
    pointer-events: none;
  }

  .blob-1 {
    width: 360px;
    height: 360px;
    left: -120px;
    bottom: -140px;
    background: radial-gradient(circle, rgba(0, 184, 176, 0.16), transparent 68%);
  }

  .blob-2 {
    width: 420px;
    height: 420px;
    right: -160px;
    top: -160px;
    background: radial-gradient(circle, rgba(56, 132, 255, 0.12), transparent 68%);
  }

  /* 背景点阵：中间镂空，避免干扰卡片 */
  .bg-dots {
    position: absolute;
    inset: 0;
    pointer-events: none;
    background-image: radial-gradient(rgba(0, 140, 150, 0.18) 1px, transparent 1px);
    background-size: 26px 26px;
    -webkit-mask-image: radial-gradient(circle at 50% 50%, transparent 0%, transparent 30%, #000 84%);
    mask-image: radial-gradient(circle at 50% 50%, transparent 0%, transparent 30%, #000 84%);
    opacity: 0.75;
  }

  /* 四个对称的行业标签圆环 */
  .float-tags {
    position: absolute;
    inset: 0;
    pointer-events: none;
  }

  .orb {
    position: absolute;
    width: 170px;
    height: 170px;
    display: flex;
    align-items: center;
    justify-content: center;
    animation: floatY 7s ease-in-out infinite;

    &::before {
      content: '';
      position: absolute;
      inset: 0;
      border-radius: 50%;
      border: 1px dashed rgba(0, 166, 167, 0.28);
    }

    &::after {
      content: '';
      position: absolute;
      inset: 26px;
      border-radius: 50%;
      border: 1px solid rgba(0, 166, 167, 0.12);
      background: radial-gradient(circle, rgba(255, 255, 255, 0.6), rgba(255, 255, 255, 0) 70%);
    }
  }

  .orb-1 {
    top: 10%;
    left: calc(50% - 650px);
  }

  .orb-2 {
    top: 10%;
    right: calc(50% - 650px);
    animation-delay: -2s;

    &::before {
      border-color: rgba(56, 132, 255, 0.26);
    }

    &::after {
      border-color: rgba(56, 132, 255, 0.12);
    }
  }

  .orb-3 {
    bottom: 10%;
    left: calc(50% - 650px);
    animation-delay: -4s;

    &::before {
      border-color: rgba(245, 158, 11, 0.3);
    }

    &::after {
      border-color: rgba(245, 158, 11, 0.14);
    }
  }

  .orb-4 {
    bottom: 10%;
    right: calc(50% - 650px);
    animation-delay: -1s;

    &::before {
      border-color: rgba(139, 92, 246, 0.26);
    }

    &::after {
      border-color: rgba(139, 92, 246, 0.12);
    }
  }

  .float-tag {
    position: relative;
    z-index: 1;
    display: inline-flex;
    align-items: center;
    gap: 8px;
    padding: 9px 15px;
    border-radius: 999px;
    background: rgba(255, 255, 255, 0.88);
    border: 1px solid rgba(255, 255, 255, 0.95);
    box-shadow: 0 10px 26px rgba(12, 62, 78, 0.1);
    backdrop-filter: blur(8px);
    font-size: 13px;
    font-weight: 500;
    color: #3c545c;
    white-space: nowrap;
  }

  .float-tag .dot {
    width: 8px;
    height: 8px;
    border-radius: 50%;
  }

  .dot-teal {
    background: #00b3ad;
  }

  .dot-blue {
    background: #3b82f6;
  }

  .dot-amber {
    background: #f59e0b;
  }

  .dot-violet {
    background: #8b5cf6;
  }

  @keyframes floatY {
    0%,
    100% {
      transform: translateY(0);
    }

    50% {
      transform: translateY(-10px);
    }
  }

  .login-card {
    position: relative;
    z-index: 1;
    width: min(940px, 100%);
    display: flex;
    border-radius: 24px;
    overflow: hidden;
    background: #fff;
    box-shadow: 0 24px 64px rgba(12, 62, 78, 0.14);
    border: 1px solid rgba(255, 255, 255, 0.8);
  }

  /* ---------------- 左侧品牌区 ---------------- */
  .brand-side {
    position: relative;
    width: 44%;
    flex: none;
    padding: 40px 38px;
    box-sizing: border-box;
    display: flex;
    flex-direction: column;
    justify-content: space-between;
    color: #fff;
    background: linear-gradient(155deg, #00b8b0 0%, #009aa5 48%, #006e86 100%);
    overflow: hidden;

    &::before {
      content: '';
      position: absolute;
      width: 260px;
      height: 260px;
      right: -110px;
      top: -100px;
      border-radius: 50%;
      background: rgba(255, 255, 255, 0.1);
    }

    &::after {
      content: '';
      position: absolute;
      width: 320px;
      height: 320px;
      left: -150px;
      bottom: -170px;
      border-radius: 50%;
      background: rgba(255, 255, 255, 0.08);
    }
  }

  .brand-top {
    position: relative;
    z-index: 1;
    display: flex;
    align-items: center;
    cursor: pointer;
    width: fit-content;

    .brand-logo {
      width: 40px;
      height: 40px;
      border-radius: 11px;
      background: rgba(255, 255, 255, 0.2);
      border: 1px solid rgba(255, 255, 255, 0.3);
      display: flex;
      align-items: center;
      justify-content: center;
      margin-right: 10px;
    }

    .brand-name {
      font-size: 21px;
      font-weight: 700;
      letter-spacing: 0.5px;
      line-height: 21px;

      span {
        display: block;
        font-size: 11px;
        font-weight: 400;
        opacity: 0.82;
        letter-spacing: 0;
        margin-top: 3px;
      }
    }
  }

  .brand-main {
    position: relative;
    z-index: 1;
    margin: 36px 0 30px;

    h1 {
      margin: 0;
      font-size: 30px;
      line-height: 1.38;
      font-weight: 700;
      letter-spacing: 0.5px;
    }

    p {
      margin: 14px 0 0;
      font-size: 14px;
      line-height: 22px;
      opacity: 0.86;
    }
  }

  .brand-points {
    position: relative;
    z-index: 1;
    margin: 0;
    padding: 0;
    list-style: none;

    li {
      display: flex;
      align-items: flex-start;

      & + li {
        margin-top: 18px;
      }
    }

    .point-icon {
      flex: none;
      width: 34px;
      height: 34px;
      border-radius: 10px;
      background: rgba(255, 255, 255, 0.18);
      display: flex;
      align-items: center;
      justify-content: center;
      margin-right: 12px;
    }

    strong {
      display: block;
      font-size: 14px;
      font-weight: 600;
      line-height: 20px;
    }

    em {
      display: block;
      margin-top: 3px;
      font-style: normal;
      font-size: 12px;
      line-height: 18px;
      opacity: 0.78;
    }
  }

  /* ---------------- 右侧表单区 ---------------- */
  .form-side {
    flex: 1;
    min-width: 0;
    padding: 46px 46px 38px;
    box-sizing: border-box;
    display: flex;
    flex-direction: column;
    justify-content: center;
  }

  .form-head {
    margin-bottom: 28px;

    h2 {
      margin: 0;
      font-size: 24px;
      font-weight: 700;
      color: #12252b;
      letter-spacing: 0.5px;
    }

    p {
      margin: 8px 0 0;
      font-size: 13px;
      color: #7b8f97;
    }
  }

  .form-item {
    margin-bottom: 18px;

    label {
      display: block;
      margin-bottom: 8px;
      font-size: 13px;
      font-weight: 500;
      color: #43565d;
    }
  }

  .input-wrap {
    display: flex;
    align-items: center;
    height: 46px;
    padding: 0 14px;
    border: 1px solid #dfe8ec;
    border-radius: 12px;
    background: #f9fbfc;
    transition: border-color 0.18s ease, background 0.18s ease, box-shadow 0.18s ease;

    &:focus-within {
      border-color: var(--brand);
      background: #fff;
      box-shadow: 0 0 0 3px rgba(0, 166, 167, 0.12);
    }

    .input-icon {
      flex: none;
      margin-right: 10px;
      color: #9bb0b8;
    }

    input {
      flex: 1;
      min-width: 0;
      height: 100%;
      border: none;
      outline: none;
      background: transparent;
      font-size: 14px;
      color: #1b2b31;

      &::placeholder {
        color: #a9b8be;
      }
    }

    .pwd-toggle {
      flex: none;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 4px;
      margin-left: 6px;
      border: none;
      background: transparent;
      color: #9bb0b8;
      cursor: pointer;
      transition: color 0.18s ease;

      &:hover {
        color: var(--brand);
      }
    }
  }

  .form-row {
    display: flex;
    justify-content: flex-end;
    margin: -4px 0 18px;
  }

  .link {
    font-size: 13px;
    color: var(--brand);
    font-weight: 500;
    cursor: pointer;
    transition: opacity 0.18s ease;

    &:hover {
      opacity: 0.78;
    }
  }

  .login-btn {
    width: 100%;
    height: 46px;
    border: none;
    border-radius: 12px;
    background: linear-gradient(135deg, #00b3ad 0%, #009aa5 100%);
    color: #fff;
    font-size: 15px;
    font-weight: 600;
    letter-spacing: 2px;
    cursor: pointer;
    box-shadow: 0 8px 20px rgba(0, 166, 167, 0.28);
    transition: transform 0.18s ease, box-shadow 0.18s ease, opacity 0.18s ease;

    &:hover:not(:disabled) {
      transform: translateY(-1px);
      box-shadow: 0 10px 24px rgba(0, 166, 167, 0.34);
    }

    &:active:not(:disabled) {
      transform: translateY(0);
    }

    &:disabled {
      opacity: 0.72;
      cursor: not-allowed;
    }
  }

  .form-foot {
    margin-top: 22px;
    text-align: center;
    font-size: 13px;
    color: #7b8f97;

    .link {
      margin-left: 4px;
    }
  }

  .back-home {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 5px;
    margin-top: 26px;
    font-size: 13px;
    color: #7b8f97;
    cursor: pointer;
    transition: color 0.18s ease;

    &:hover {
      color: var(--brand);
    }
  }

  .login-copy {
    position: relative;
    z-index: 1;
    margin: 22px 0 0;
    font-size: 12px;
    color: #9bb0b8;
    text-align: center;
  }

  @media (max-width: 1320px) {
    .bg-ring,
    .float-tags {
      display: none;
    }
  }

  @media (max-width: 860px) {
    .login-view {
      padding: 24px 16px;
    }

    .login-card {
      width: min(440px, 100%);
      border-radius: 20px;
    }

    .brand-side {
      display: none;
    }

    .form-side {
      padding: 34px 28px 30px;
    }
  }
</style>
